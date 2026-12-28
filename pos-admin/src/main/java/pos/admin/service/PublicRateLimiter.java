package pos.admin.service;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PublicRateLimiter {

    private final ObjectProvider<StringRedisTemplate> redisProvider;
    private final Map<String, WindowCounter> localCounters = new ConcurrentHashMap<>();

    public PublicRateLimiter(ObjectProvider<StringRedisTemplate> redisProvider) {
        this.redisProvider = redisProvider;
    }

    public void checkLimit(String bucket, String key, int maxRequests, Duration window) {
        String safeKey = (key == null || key.isBlank()) ? "unknown" : key.trim().toLowerCase();
        String fullKey = "posadmin:rl:" + bucket + ":" + safeKey;

        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis != null) {
            try {
                Long count = redis.opsForValue().increment(fullKey);
                if (count != null && count == 1L) {
                    redis.expire(fullKey, window);
                }
                if (count != null && count > maxRequests) {
                    throw new ResponseStatusException(
                            HttpStatus.TOO_MANY_REQUESTS,
                            "Terlalu banyak permintaan. Silakan coba lagi beberapa saat lagi."
                    );
                }
                return;
            } catch (ResponseStatusException ex) {
                throw ex;
            } catch (Exception ignored) {
                // Fallback ke counter lokal jika Redis sedang tidak tersedia
            }
        }

        Instant now = Instant.now();
        if (localCounters.size() > 10_000) {
            localCounters.entrySet().removeIf(e -> e.getValue().expiresAt.isBefore(now));
        }
        WindowCounter counter = localCounters.compute(fullKey, (k, existing) -> {
            if (existing == null || existing.expiresAt.isBefore(now)) {
                return new WindowCounter(1, now.plus(window));
            }
            return new WindowCounter(existing.count + 1, existing.expiresAt);
        });
        if (counter.count > maxRequests) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Terlalu banyak permintaan. Silakan coba lagi beberapa saat lagi."
            );
        }
    }

    public String extractClientIp(HttpServletRequest request) {
        if (request == null) return "unknown";
        String addr = request.getRemoteAddr();
        return (addr != null && !addr.isBlank()) ? addr : "unknown";
    }

    private record WindowCounter(int count, Instant expiresAt) {}
}
