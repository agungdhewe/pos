package pos.api.repository;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pos.api.dto.UserSyncItem;

@Repository
public class UserSyncRepository {

    private static final String DELTA_USER_SQL = """
            SELECT user_id, username, full_name, role_id, partner_id, pin_hash, is_active, sync_version
            FROM "user"
            WHERE sync_version > ?
            ORDER BY sync_version ASC, user_id ASC
            LIMIT ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public UserSyncRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<UserSyncItem> findDeltaUsers(long sinceVersion, int limitPlusOne) {
        return jdbcTemplate.query(
                DELTA_USER_SQL,
                (rs, rowNum) -> new UserSyncItem(
                        rs.getLong("user_id"),
                        rs.getString("username"),
                        rs.getString("full_name"),
                        rs.getInt("role_id"),
                        rs.getObject("partner_id", Integer.class),
                        rs.getString("pin_hash"),
                        rs.getBoolean("is_active"),
                        rs.getLong("sync_version")
                ),
                sinceVersion,
                limitPlusOne
        );
    }
}
