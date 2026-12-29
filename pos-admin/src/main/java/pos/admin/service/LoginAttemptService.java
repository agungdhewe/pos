package pos.admin.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Mengelola pembatasan kesalahan login (login lockout) secara terdistribusi via Redis
 * dengan fallback in-memory yang aman bila profil {@code SPRING_SESSION_STORE_TYPE=none} aktif.
 */
@Service
public class LoginAttemptService {

    private static final String USER_FAIL_PREFIX = "posadmin:login:fail:user:";
    private static final String USER_LOCK_PREFIX = "posadmin:login:lock:user:";
    private static final String IP_FAIL_PREFIX = "posadmin:login:fail:ip:";
    private static final String IP_LOCK_PREFIX = "posadmin:login:lock:ip:";

    private final ObjectProvider<StringRedisTemplate> redisProvider;
    private final Clock clock;
    private final int maxAttempts;
    private final int ipMaxAttempts;
    private final Duration lockDuration;

    private final Map<String, LocalEntry> localStore = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptService(
            ObjectProvider<StringRedisTemplate> redisProvider,
            @Value("${app.security.login.max-attempts:5}") int maxAttempts,
            @Value("${app.security.login.lock-duration-minutes:5}") int lockDurationMinutes
    ) {
        this(redisProvider, Clock.systemUTC(), maxAttempts, lockDurationMinutes);
    }

    LoginAttemptService(
            ObjectProvider<StringRedisTemplate> redisProvider,
            Clock clock,
            int maxAttempts,
            int lockDurationMinutes
    ) {
        this.redisProvider = redisProvider;
        this.clock = clock;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.ipMaxAttempts = Math.max(this.maxAttempts * 3, 15);
        this.lockDuration = Duration.ofMinutes(Math.max(1, lockDurationMinutes));
    }

    public LockStatus checkLocked(String username, String clientIp) {
        long userRemaining = 0L;
        String normUser = normalizeUsername(username);
        if (normUser != null) {
            userRemaining = getLockRemainingSeconds(USER_LOCK_PREFIX + normUser);
        }

        long ipRemaining = 0L;
        String normIp = normalizeIp(clientIp);
        if (normIp != null) {
            ipRemaining = getLockRemainingSeconds(IP_LOCK_PREFIX + normIp);
        }

        long maxRemaining = Math.max(userRemaining, ipRemaining);
        return new LockStatus(maxRemaining > 0L, maxRemaining);
    }

    public FailureResult recordFailure(String username, String clientIp) {
        String normUser = normalizeUsername(username);
        String normIp = normalizeIp(clientIp);

        long userAttempts = 0L;
        boolean userJustLocked = false;
        long userRetryAfter = 0L;

        if (normUser != null) {
            String failKey = USER_FAIL_PREFIX + normUser;
            String lockKey = USER_LOCK_PREFIX + normUser;
            userAttempts = incrementWithTtl(failKey, lockDuration);
            if (userAttempts >= maxAttempts) {
                userJustLocked = setLockIfAbsent(lockKey, lockDuration);
                userRetryAfter = getLockRemainingSeconds(lockKey);
                if (userRetryAfter <= 0L) {
                    userRetryAfter = lockDuration.toSeconds();
                }
            }
        }

        boolean ipJustLocked = false;
        long ipRetryAfter = 0L;
        if (normIp != null) {
            String ipFailKey = IP_FAIL_PREFIX + normIp;
            String ipLockKey = IP_LOCK_PREFIX + normIp;
            long ipAttempts = incrementWithTtl(ipFailKey, lockDuration);
            if (ipAttempts >= ipMaxAttempts) {
                ipJustLocked = setLockIfAbsent(ipLockKey, lockDuration);
                ipRetryAfter = getLockRemainingSeconds(ipLockKey);
                if (ipRetryAfter <= 0L) {
                    ipRetryAfter = lockDuration.toSeconds();
                }
            }
        }

        boolean justLocked = userJustLocked || ipJustLocked;
        long retryAfter = Math.max(userRetryAfter, ipRetryAfter);
        return new FailureResult((int) userAttempts, justLocked, retryAfter);
    }

    public void reset(String username) {
        reset(username, null);
    }

    public void reset(String username, String clientIp) {
        String normUser = normalizeUsername(username);
        if (normUser != null) {
            deleteKey(USER_FAIL_PREFIX + normUser);
            deleteKey(USER_LOCK_PREFIX + normUser);
        }
        String normIp = normalizeIp(clientIp);
        if (normIp != null) {
            deleteKey(IP_FAIL_PREFIX + normIp);
            deleteKey(IP_LOCK_PREFIX + normIp);
        }
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public long getLockDurationMinutes() {
        return lockDuration.toMinutes();
    }

    private long getLockRemainingSeconds(String lockKey) {
        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis != null) {
            try {
                Boolean exists = redis.hasKey(lockKey);
                if (!Boolean.TRUE.equals(exists)) {
                    return 0L;
                }
                Long ttl = redis.getExpire(lockKey, TimeUnit.SECONDS);
                if (ttl != null && ttl > 0L) {
                    return ttl;
                }
                return lockDuration.toSeconds();
            } catch (Exception ignored) {
                // Fallback ke store lokal jika Redis sedang tidak tersedia
            }
        }
        Instant now = clock.instant();
        LocalEntry entry = localStore.get(lockKey);
        if (entry == null || !entry.expiresAt().isAfter(now)) {
            localStore.remove(lockKey);
            return 0L;
        }
        return Math.max(1L, Duration.between(now, entry.expiresAt()).getSeconds());
    }

    private long incrementWithTtl(String key, Duration ttl) {
        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis != null) {
            try {
                Long count = redis.opsForValue().increment(key);
                if (count != null && count == 1L) {
                    redis.expire(key, ttl);
                }
                return count != null ? count : 1L;
            } catch (Exception ignored) {
                // Fallback ke store lokal jika Redis sedang tidak tersedia
            }
        }
        Instant now = clock.instant();
        pruneLocalStore(now);
        LocalEntry updated = localStore.compute(key, (k, existing) -> {
            if (existing == null || !existing.expiresAt().isAfter(now)) {
                return new LocalEntry(1L, now.plus(ttl));
            }
            return new LocalEntry(existing.count() + 1L, existing.expiresAt());
        });
        return updated.count();
    }

    private boolean setLockIfAbsent(String lockKey, Duration ttl) {
        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis != null) {
            try {
                Boolean acquired = redis.opsForValue().setIfAbsent(lockKey, "1", ttl);
                return Boolean.TRUE.equals(acquired);
            } catch (Exception ignored) {
                // Fallback ke store lokal jika Redis sedang tidak tersedia
            }
        }
        Instant now = clock.instant();
        pruneLocalStore(now);
        boolean[] newlyLocked = { false };
        localStore.compute(lockKey, (k, existing) -> {
            if (existing == null || !existing.expiresAt().isAfter(now)) {
                newlyLocked[0] = true;
                return new LocalEntry(1L, now.plus(ttl));
            }
            return existing;
        });
        return newlyLocked[0];
    }

    private void deleteKey(String key) {
        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis != null) {
            try {
                redis.delete(key);
            } catch (Exception ignored) {
                // Tetap bersihkan fallback lokal
            }
        }
        localStore.remove(key);
    }

    private void pruneLocalStore(Instant now) {
        if (localStore.size() > 10_000) {
            localStore.entrySet().removeIf(e -> !e.getValue().expiresAt().isAfter(now));
        }
    }

    private static String normalizeUsername(String username) {
        if (username == null || username.isBlank()) return null;
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeIp(String clientIp) {
        if (clientIp == null || clientIp.isBlank() || "unknown".equalsIgnoreCase(clientIp.trim())) {
            return null;
        }
        return clientIp.trim().toLowerCase(Locale.ROOT);
    }

    private record LocalEntry(long count, Instant expiresAt) {}

    public record LockStatus(boolean locked, long retryAfterSeconds) {}

    public record FailureResult(int attempts, boolean justLocked, long retryAfterSeconds) {}
}
