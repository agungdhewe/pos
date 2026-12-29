package pos.admin.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;
import pos.admin.entity.UserEntity;
import pos.admin.repository.RoleRepository;
import pos.admin.repository.UserRepository;
import pos.admin.service.AuditLogService;
import pos.admin.service.LoginAttemptService;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(UserRepository userRepository, RoleRepository roleRepository) {
        return username -> {
            UserEntity user = userRepository.findByUsername(username)
                    .filter(u -> Boolean.TRUE.equals(u.getIsActive()))
                    .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
            pos.admin.entity.RoleEntity role = Optional.ofNullable(user.getRoleId())
                    .flatMap(roleRepository::findById)
                    .orElseThrow(() -> new DisabledException("Role pengguna tidak ditemukan."));
            String roleCode = Optional.ofNullable(role.getRoleCode())
                    .filter(code -> !code.isBlank())
                    .map(code -> code.trim().toUpperCase())
                    .orElse("CASHIER");
            if (!Boolean.TRUE.equals(role.getAllowWebLogin())) {
                throw new DisabledException("Role " + roleCode + " tidak diizinkan login ke Web Admin.");
            }
            return User.withUsername(user.getUsername())
                    .password(user.getPasswordHash() != null ? user.getPasswordHash() : "")
                    .roles(roleCode)
                    .build();
        };
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SecurityContextRepository securityContextRepository,
            LoginAttemptService loginAttemptService,
            AuditLogService auditLogService,
            UserRepository userRepository
    ) throws Exception {
        OncePerRequestFilter lockoutPreFilter = new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    FilterChain filterChain
            ) throws ServletException, IOException {
                if ("POST".equalsIgnoreCase(request.getMethod()) && "/login".equals(request.getServletPath())) {
                    String username = request.getParameter("username");
                    String clientIp = extractClientIp(request);
                    LoginAttemptService.LockStatus status = loginAttemptService.checkLocked(username, clientIp);
                    if (status.locked()) {
                        response.sendRedirect("/login.html?locked&retryAfter=" + Math.max(1L, status.retryAfterSeconds()));
                        return;
                    }
                }
                filterChain.doFilter(request, response);
            }
        };

        return http
                .csrf(csrf -> csrf.disable())
                .securityContext(ctx -> ctx.securityContextRepository(securityContextRepository))
                .headers(headers -> headers
                        .frameOptions(frame -> frame.deny())
                        .contentTypeOptions(Customizer.withDefaults())
                )
                .addFilterBefore(lockoutPreFilter, UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/login.html",
                                "/onboarding.html",
                                "/forgot-password.html",
                                "/reset-password.html",
                                "/js/onboarding.js",
                                "/js/forgotPassword.js",
                                "/js/resetPassword.js",
                                "/js/core/passwordPolicy.js",
                                "/api/public/onboarding/**",
                                "/api/public/password-reset/**",
                                "/styles.css",
                                "/favicon.ico",
                                "/actuator/health",
                                "/actuator/health/**"
                        ).permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "SUPERVISOR", "PARTNER", "MANAGER", "CASHIER", "MARKETING")
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login.html")
                        .loginProcessingUrl("/login")
                        .defaultSuccessUrl("/", true)
                        .failureHandler((request, response, exception) -> {
                            String rawUsername = request.getParameter("username");
                            String username = rawUsername != null ? rawUsername.trim() : "";
                            String clientIp = extractClientIp(request);
                            LoginAttemptService.FailureResult result = loginAttemptService.recordFailure(username, clientIp);
                            if (result.retryAfterSeconds() > 0L) {
                                if (result.justLocked() && !username.isEmpty()) {
                                    userRepository.findByUsername(username).ifPresent(u -> auditLogService.recordWebAudit(
                                            u.getUserId(),
                                            "LOGIN_LOCKED",
                                            "user",
                                            String.valueOf(u.getUserId()),
                                            "Akun terkunci sementara setelah " + loginAttemptService.getMaxAttempts()
                                                    + " kali gagal login (" + loginAttemptService.getLockDurationMinutes()
                                                    + " menit, IP: " + clientIp + ")"
                                    ));
                                }
                                response.sendRedirect("/login.html?locked&retryAfter=" + Math.max(1L, result.retryAfterSeconds()));
                                return;
                            }
                            response.sendRedirect("/login.html?error");
                        })
                        .permitAll()
                )
                .build();
    }

    @Bean
    public ApplicationListener<AuthenticationSuccessEvent> loginSuccessListener(
            JdbcTemplate jdbcTemplate,
            LoginAttemptService loginAttemptService
    ) {
        return event -> {
            String username = event.getAuthentication().getName();
            if (username != null && !username.isBlank()) {
                jdbcTemplate.update(
                        "UPDATE \"user\" SET last_login_at = CURRENT_TIMESTAMP WHERE username = ?",
                        username
                );
                String remoteIp = null;
                if (event.getAuthentication().getDetails() instanceof WebAuthenticationDetails details) {
                    remoteIp = details.getRemoteAddress();
                }
                loginAttemptService.reset(username, remoteIp);
            }
        };
    }

    private static String extractClientIp(HttpServletRequest request) {
        if (request == null) return "unknown";
        String addr = request.getRemoteAddr();
        return (addr != null && !addr.isBlank()) ? addr : "unknown";
    }
}
