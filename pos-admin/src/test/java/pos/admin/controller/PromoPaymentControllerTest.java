package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.authentication.TestingAuthenticationToken;
import pos.admin.service.AuditLogService;

class PromoPaymentControllerTest {

    @Test
    @SuppressWarnings("unchecked")
    void saveValidatesTimeWindowCostSharingAndScheduleOverlap() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuditLogService auditLogService = mock(AuditLogService.class);
        PromoPaymentController controller = new PromoPaymentController(jdbc, auditLogService);
        var auth = new TestingAuthenticationToken("mkt01", "pw", "ROLE_MARKETING");

        when(jdbc.query(eq("SELECT user_id FROM \"user\" WHERE LOWER(username) = LOWER(?)"), any(RowMapper.class), eq("mkt01")))
                .thenReturn(List.of(10L));

        // 1. Invalid time window (end <= start)
        ResponseEntity<?> badTime = controller.save(new PromoPaymentController.PromoPaymentSaveRequest(
                null, "PP01", "Promo 1", (short) 2, false,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5),
                null, LocalTime.of(21, 0), LocalTime.of(19, 0),
                false, "RATE", BigDecimal.TEN, null, BigDecimal.ZERO, null,
                "COMPANY", new BigDecimal("100"), BigDecimal.ZERO, BigDecimal.ZERO,
                null, true, List.of(), List.of(), List.of()
        ), auth);
        assertEquals(HttpStatus.BAD_REQUEST, badTime.getStatusCode());

        // 2. Invalid cost sharing sum != 100
        ResponseEntity<?> badCost = controller.save(new PromoPaymentController.PromoPaymentSaveRequest(
                null, "PP01", "Promo 1", (short) 2, false,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5),
                null, LocalTime.of(19, 0), LocalTime.of(21, 0),
                false, "RATE", BigDecimal.TEN, null, BigDecimal.ZERO, null,
                "SHARED", new BigDecimal("50"), new BigDecimal("20"), BigDecimal.ZERO,
                null, true, List.of(), List.of(), List.of()
        ), auth);
        assertEquals(HttpStatus.BAD_REQUEST, badCost.getStatusCode());

        // 3. Schedule conflict on same date/days/time -> 409
        when(jdbc.queryForList(anyString(), eq((short) 2), any(Date.class), any(Date.class)))
                .thenReturn(List.of(Map.of(
                        "promopayment_id", 1L,
                        "promopayment_code", "PP_EXISTING",
                        "start_date", Date.valueOf("2026-12-01"),
                        "end_date", Date.valueOf("2026-12-05"),
                        "valid_time_from", Time.valueOf("18:00:00"),
                        "valid_time_to", Time.valueOf("20:00:00")
                )));

        ResponseEntity<?> conflict = controller.save(new PromoPaymentController.PromoPaymentSaveRequest(
                null, "PP02", "Promo 2", (short) 2, false,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5),
                null, LocalTime.of(19, 0), LocalTime.of(21, 0),
                false, "RATE", BigDecimal.TEN, null, BigDecimal.ZERO, null,
                "BANK", BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("100"),
                "PKS BCA", true, List.of(), List.of(), List.of()
        ), auth);
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void approveEnforcesSeparationOfDutiesAndAudits() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuditLogService auditLogService = mock(AuditLogService.class);
        PromoPaymentController controller = new PromoPaymentController(jdbc, auditLogService);

        when(jdbc.queryForList(eq("SELECT * FROM promopayment WHERE promopayment_id = ?"), eq(5L)))
                .thenReturn(List.of(Map.of(
                        "promopayment_id", 5L,
                        "promopayment_code", "PP_BCA_10",
                        "paymentmethod_id", (short) 2,
                        "approval_status", "REQUESTED",
                        "requested_by", 10L,
                        "is_active", true,
                        "is_always", true
                )));
        when(jdbc.query(eq("SELECT user_id FROM \"user\" WHERE LOWER(username) = LOWER(?)"), any(RowMapper.class), eq("mkt01")))
                .thenReturn(List.of(10L));
        when(jdbc.query(eq("SELECT user_id FROM \"user\" WHERE LOWER(username) = LOWER(?)"), any(RowMapper.class), eq("mgr01")))
                .thenReturn(List.of(20L));
        when(jdbc.queryForObject(eq("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM promopayment"), eq(Long.class)))
                .thenReturn(2L);

        var selfAuth = new TestingAuthenticationToken("mkt01", "pw", "ROLE_ADMIN");
        ResponseEntity<?> selfApprove = controller.approve(5L, selfAuth);
        assertEquals(HttpStatus.FORBIDDEN, selfApprove.getStatusCode());

        var mgrAuth = new TestingAuthenticationToken("mgr01", "pw", "ROLE_MANAGER");
        ResponseEntity<?> approved = controller.approve(5L, mgrAuth);
        assertEquals(HttpStatus.OK, approved.getStatusCode());
        verify(auditLogService).recordWebAudit(eq(20L), eq("PROMOPAYMENT_APPROVE"), eq("promopayment"), eq("5"), anyString());
    }
}
