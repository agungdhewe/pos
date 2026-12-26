package pos.admin.config;

import java.util.Optional;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import pos.admin.entity.UserEntity;
import pos.admin.repository.RoleRepository;
import pos.admin.repository.UserRepository;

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
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/login.html", "/styles.css", "/favicon.ico").permitAll()
                        .requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "SUPERVISOR", "PARTNER", "MANAGER", "CASHIER")
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login.html")
                        .loginProcessingUrl("/login")
                        .defaultSuccessUrl("/", true)
                        .permitAll()
                )
                .build();
    }

    @Bean
    public ApplicationListener<AuthenticationSuccessEvent> loginSuccessListener(JdbcTemplate jdbcTemplate) {
        return event -> {
            String username = event.getAuthentication().getName();
            if (username != null && !username.isBlank()) {
                jdbcTemplate.update(
                        "UPDATE \"user\" SET last_login_at = CURRENT_TIMESTAMP WHERE username = ?",
                        username
                );
            }
        };
    }
}
