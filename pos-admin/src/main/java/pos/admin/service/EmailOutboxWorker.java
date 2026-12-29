package pos.admin.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class EmailOutboxWorker {

    private static final Logger log = LoggerFactory.getLogger(EmailOutboxWorker.class);
    private static final int BATCH_SIZE = 10;

    private final org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final EmailService emailService;
    private final ObjectMapper objectMapper;

    public EmailOutboxWorker(
            org.springframework.jdbc.core.JdbcTemplate jdbcTemplate,
            TransactionTemplate transactionTemplate,
            EmailService emailService,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
        this.emailService = emailService;
        this.objectMapper = objectMapper;
    }

    @Scheduled(fixedDelayString = "${app.email-outbox.poll-ms:10000}")
    public void processPendingBatch() {
        List<OutboxJob> claimed = claimBatch();
        for (OutboxJob job : claimed) {
            dispatchJob(job);
        }
    }

    private List<OutboxJob> claimBatch() {
        List<OutboxJob> jobs = transactionTemplate.execute(status -> {
            List<OutboxJob> rows = jdbcTemplate.query(
                    """
                    SELECT outbox_id, recipient_email, template_type, payload_json, attempt_count, max_attempts
                    FROM email_outbox
                    WHERE status IN ('PENDING', 'FAILED')
                      AND attempt_count < max_attempts
                      AND next_attempt_at <= CURRENT_TIMESTAMP
                    ORDER BY outbox_id ASC
                    LIMIT ?
                    FOR UPDATE SKIP LOCKED
                    """,
                    (rs, rowNum) -> new OutboxJob(
                            rs.getLong("outbox_id"),
                            rs.getString("recipient_email"),
                            rs.getString("template_type"),
                            rs.getString("payload_json"),
                            rs.getInt("attempt_count"),
                            rs.getInt("max_attempts")
                    ),
                    BATCH_SIZE
            );
            for (OutboxJob row : rows) {
                jdbcTemplate.update(
                        "UPDATE email_outbox SET status = 'PROCESSING' WHERE outbox_id = ?",
                        row.outboxId()
                );
            }
            return rows;
        });
        return jobs != null ? jobs : List.of();
    }

    private void dispatchJob(OutboxJob job) {
        try {
            Map<String, String> payload = objectMapper.readValue(
                    job.payloadJson(),
                    new TypeReference<Map<String, String>>() {}
            );
            switch (job.templateType()) {
                case "PASSWORD_CHANGED_NOTIFY" -> emailService.sendPasswordChangedEmail(
                        job.recipientEmail(),
                        payload.getOrDefault("username", ""),
                        payload.getOrDefault("fullName", ""),
                        payload.getOrDefault("changedAt", "")
                );
                case "USER_INVITATION" -> emailService.sendInvitationEmail(
                        job.recipientEmail(),
                        payload.getOrDefault("roleName", ""),
                        payload.get("partnerName"),
                        payload.getOrDefault("rawToken", ""),
                        parseIntOrDefault(payload.get("ttlHours"), 48)
                );
                case "PASSWORD_RESET_LINK" -> emailService.sendPasswordResetEmail(
                        job.recipientEmail(),
                        payload.getOrDefault("username", ""),
                        payload.getOrDefault("rawToken", ""),
                        parseIntOrDefault(payload.get("ttlMinutes"), 45)
                );
                default -> throw new IllegalArgumentException("Template outbox tidak didukung: " + job.templateType());
            }

            jdbcTemplate.update(
                    "UPDATE email_outbox SET status = 'SENT', sent_at = CURRENT_TIMESTAMP, last_error = NULL WHERE outbox_id = ?",
                    job.outboxId()
            );
        } catch (Exception ex) {
            int nextAttempt = job.attemptCount() + 1;
            long delayMinutes = Math.min(60L, 1L << Math.min(6, nextAttempt));
            LocalDateTime nextAttemptAt = LocalDateTime.now().plusMinutes(delayMinutes);
            String err = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            if (err.length() > 500) err = err.substring(0, 500);

            log.warn("Gagal memproses email_outbox #{}: {}", job.outboxId(), err);
            jdbcTemplate.update(
                    """
                    UPDATE email_outbox
                    SET status = 'FAILED', attempt_count = ?, next_attempt_at = ?, last_error = ?
                    WHERE outbox_id = ?
                    """,
                    nextAttempt,
                    Timestamp.valueOf(nextAttemptAt),
                    err,
                    job.outboxId()
            );
        }
    }

    private static int parseIntOrDefault(String raw, int fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private record OutboxJob(
            long outboxId,
            String recipientEmail,
            String templateType,
            String payloadJson,
            int attemptCount,
            int maxAttempts
    ) {}
}
