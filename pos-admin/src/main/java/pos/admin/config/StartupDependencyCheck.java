package pos.admin.config;

import java.sql.Connection;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

/**
 * Memastikan posadmin langsung berhenti (fail-fast) saat startup apabila
 * database tidak dapat diakses, atau apabila mode Redis aktif namun Redis tidak dapat diakses.
 */
@Component
public class StartupDependencyCheck implements ApplicationRunner {

    private final DataSource dataSource;
    private final ObjectProvider<RedisConnectionFactory> redisConnectionFactoryProvider;

    public StartupDependencyCheck(
            DataSource dataSource,
            ObjectProvider<RedisConnectionFactory> redisConnectionFactoryProvider
    ) {
        this.dataSource = dataSource;
        this.redisConnectionFactoryProvider = redisConnectionFactoryProvider;
    }

    @Override
    public void run(ApplicationArguments args) {
        verifyDatabase();
        verifyRedisIfEnabled();
    }

    private void verifyDatabase() {
        try (Connection conn = dataSource.getConnection()) {
            if (!conn.isValid(5)) {
                throw new IllegalStateException("Koneksi ke database PostgreSQL tidak valid.");
            }
        } catch (Exception ex) {
            throw new IllegalStateException(
                    "posadmin dihentikan: gagal terhubung ke database PostgreSQL (" + ex.getMessage() + ")",
                    ex
            );
        }
    }

    private void verifyRedisIfEnabled() {
        RedisConnectionFactory factory = redisConnectionFactoryProvider.getIfAvailable();
        if (factory == null) {
            return;
        }
        try (RedisConnection conn = factory.getConnection()) {
            String pong = conn.ping();
            if (!"PONG".equalsIgnoreCase(pong)) {
                throw new IllegalStateException("Respons PING Redis tidak valid: " + pong);
            }
        } catch (Exception ex) {
            throw new IllegalStateException(
                    "posadmin dihentikan: SPRING_SESSION_STORE_TYPE=redis aktif, tetapi gagal terhubung ke Redis (" + ex.getMessage() + ")",
                    ex
            );
        }
    }
}
