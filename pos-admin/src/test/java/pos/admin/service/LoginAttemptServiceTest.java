package pos.admin.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class LoginAttemptServiceTest {

    @SuppressWarnings("unchecked")
    private static ObjectProvider<StringRedisTemplate> emptyRedisProvider() {
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        return provider;
    }

    @Test
    void doesNotLockBeforeMaxAttemptsAndLocksAtMaxAttemptsCaseInsensitively() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-29T08:00:00Z"));
        LoginAttemptService service = new LoginAttemptService(emptyRedisProvider(), clock, 3, 5);

        for (int i = 1; i < 3; i++) {
            LoginAttemptService.FailureResult res = service.recordFailure("AdminUser", "10.0.0.1");
            assertEquals(i, res.attempts());
            assertFalse(res.justLocked());
            assertFalse(service.checkLocked("adminuser", "10.0.0.1").locked());
        }

        LoginAttemptService.FailureResult lockedRes = service.recordFailure("ADMINUSER", "10.0.0.1");
        assertEquals(3, lockedRes.attempts());
        assertTrue(lockedRes.justLocked());
        assertTrue(lockedRes.retryAfterSeconds() > 0);

        LoginAttemptService.LockStatus status = service.checkLocked("adminuser", "10.0.0.2");
        assertTrue(status.locked());
        assertTrue(status.retryAfterSeconds() <= 300);

        // Kegagalan berikutnya saat sudah terkunci tidak memicu justLocked lagi
        LoginAttemptService.FailureResult repeatRes = service.recordFailure("adminuser", "10.0.0.1");
        assertFalse(repeatRes.justLocked());
    }

    @Test
    void resetClearsCounterAndUnlocksUser() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-29T08:00:00Z"));
        LoginAttemptService service = new LoginAttemptService(emptyRedisProvider(), clock, 3, 5);

        service.recordFailure("kasir1", "10.0.0.5");
        service.recordFailure("kasir1", "10.0.0.5");
        service.recordFailure("kasir1", "10.0.0.5");
        assertTrue(service.checkLocked("kasir1", "10.0.0.5").locked());

        service.reset("KASIR1", "10.0.0.5");
        assertFalse(service.checkLocked("kasir1", "10.0.0.5").locked());

        LoginAttemptService.FailureResult afterReset = service.recordFailure("kasir1", "10.0.0.5");
        assertEquals(1, afterReset.attempts());
        assertFalse(afterReset.justLocked());
    }

    @Test
    void unlocksAutomaticallyAfterLockDurationExpires() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-29T08:00:00Z"));
        LoginAttemptService service = new LoginAttemptService(emptyRedisProvider(), clock, 2, 5);

        service.recordFailure("spv01", "10.0.0.9");
        service.recordFailure("spv01", "10.0.0.9");
        assertTrue(service.checkLocked("spv01", "10.0.0.9").locked());

        clock.advance(Duration.ofMinutes(4).plusSeconds(59));
        assertTrue(service.checkLocked("spv01", "10.0.0.9").locked());

        clock.advance(Duration.ofSeconds(1));
        assertFalse(service.checkLocked("spv01", "10.0.0.9").locked());
    }

    @Test
    @SuppressWarnings("unchecked")
    void usesRedisWhenAvailableAndResetsKeys() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);

        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(redis);

        when(ops.increment("posadmin:login:fail:user:mgr1")).thenReturn(1L, 2L);
        when(ops.setIfAbsent(eq("posadmin:login:lock:user:mgr1"), eq("1"), any(Duration.class))).thenReturn(true);
        when(redis.hasKey("posadmin:login:lock:user:mgr1")).thenReturn(true);
        when(redis.getExpire("posadmin:login:lock:user:mgr1", TimeUnit.SECONDS)).thenReturn(295L);

        LoginAttemptService service = new LoginAttemptService(provider, Clock.systemUTC(), 2, 5);

        LoginAttemptService.FailureResult first = service.recordFailure("Mgr1", null);
        assertFalse(first.justLocked());
        verify(redis).expire("posadmin:login:fail:user:mgr1", Duration.ofMinutes(5));

        LoginAttemptService.FailureResult second = service.recordFailure("Mgr1", null);
        assertTrue(second.justLocked());
        assertEquals(295L, second.retryAfterSeconds());

        LoginAttemptService.LockStatus status = service.checkLocked("mgr1", null);
        assertTrue(status.locked());
        assertEquals(295L, status.retryAfterSeconds());

        service.reset("mgr1");
        verify(redis).delete("posadmin:login:fail:user:mgr1");
        verify(redis).delete("posadmin:login:lock:user:mgr1");
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        private void advance(Duration d) {
            this.current = this.current.plus(d);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
