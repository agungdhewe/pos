package pos.admin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class EmailOutboxService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public EmailOutboxService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public void enqueuePasswordChanged(String recipientEmail, String username, String fullName, LocalDateTime changedAt) {
        if (recipientEmail == null || recipientEmail.isBlank()) return;
        String changedAtText = (changedAt != null ? changedAt : LocalDateTime.now()).format(TS_FMT);
        String payloadJson = toJson(Map.of(
                "username", username != null ? username : "",
                "fullName", fullName != null ? fullName : "",
                "changedAt", changedAtText
        ));

        Long nextId = jdbcTemplate.queryForObject("SELECT nextval('email_outbox_id_seq')", Long.class);
        long outboxId = nextId != null ? nextId : 1L;
        jdbcTemplate.update(
                """
                INSERT INTO email_outbox (
                    outbox_id, recipient_email, template_type, subject, payload_json,
                    status, attempt_count, max_attempts, next_attempt_at, created_at
                ) VALUES (?, ?, 'PASSWORD_CHANGED_NOTIFY', ?, ?, 'PENDING', 0, 5, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                outboxId,
                recipientEmail.trim(),
                "Notifikasi Perubahan Password Akun POS Admin",
                payloadJson
        );
    }

    private String toJson(Map<String, String> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Gagal serialisasi payload email_outbox.", ex);
        }
    }
}
