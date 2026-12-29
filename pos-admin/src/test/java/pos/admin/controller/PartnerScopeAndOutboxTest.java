package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.service.AuditLogService;
import pos.admin.service.EmailOutboxService;

class PartnerScopeAndOutboxTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static void setPartnerAuth(String username) {
        var auth = new TestingAuthenticationToken(
                username,
                "pw",
                List.of(new SimpleGrantedAuthority("ROLE_PARTNER"))
        );
        auth.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @SuppressWarnings("unchecked")
    void invitationCreateAndResendEnqueueOutboxWithoutDirectSmtp() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        EmailOutboxService outbox = mock(EmailOutboxService.class);
        AuditLogService audit = mock(AuditLogService.class);
        UserInvitationController controller = new UserInvitationController(jdbc, outbox, audit, 48);

        var adminAuth = new TestingAuthenticationToken("admin", "pw", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        when(jdbc.query(eq("SELECT user_id FROM \"user\" WHERE LOWER(username) = LOWER(?)"), any(RowMapper.class), eq("admin")))
                .thenReturn(List.of(1L));
        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM \"user\" WHERE LOWER(email) = LOWER(?)"), eq(Long.class), eq("mitra@test.co.id")))
                .thenReturn(0L);
        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM user_invitation WHERE LOWER(email) = LOWER(?) AND status = 'PENDING'"), eq(Long.class), eq("mitra@test.co.id")))
                .thenReturn(0L);
        when(jdbc.queryForList(eq("SELECT role_id, role_code, role_name FROM role WHERE role_id = ?"), eq((short) 4)))
                .thenReturn(List.of(Map.of("role_id", (short) 4, "role_code", "PARTNER", "role_name", "Partner")));
        when(jdbc.query(eq("SELECT partner_name FROM partner WHERE partner_id = ?"), any(RowMapper.class), eq(10)))
                .thenReturn(List.of("PT Mitra Jaya"));
        when(jdbc.queryForObject(eq("SELECT nextval('user_invitation_id_seq')"), eq(Long.class))).thenReturn(55L);

        ResponseEntity<?> createRes = controller.create(
                new UserInvitationController.InviteCreateRequest("mitra@test.co.id", (short) 4, 10, List.of(), List.of()),
                adminAuth
        );
        assertEquals(HttpStatus.CREATED, createRes.getStatusCode());
        verify(outbox).enqueueUserInvitation(eq("mitra@test.co.id"), eq("Partner"), eq("PT Mitra Jaya"), anyString(), eq(48));

        when(jdbc.queryForList(anyString(), eq(55L))).thenReturn(List.of(Map.of(
                "invitation_id", 55L,
                "email", "mitra@test.co.id",
                "status", "PENDING",
                "role_name", "Partner",
                "role_code", "PARTNER",
                "partner_name", "PT Mitra Jaya"
        )));
        ResponseEntity<?> resendRes = controller.resend(55L, adminAuth);
        assertEquals(HttpStatus.OK, resendRes.getStatusCode());
        verify(outbox, org.mockito.Mockito.times(2))
                .enqueueUserInvitation(eq("mitra@test.co.id"), eq("Partner"), eq("PT Mitra Jaya"), anyString(), eq(48));
    }

    @Test
    @SuppressWarnings("unchecked")
    void partnerControllerBlocksCrossPartnerDetailAccess() {
        setPartnerAuth("partner_a");
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(eq("SELECT partner_id FROM \"user\" WHERE LOWER(username) = LOWER(?)"), any(RowMapper.class), eq("partner_a")))
                .thenReturn(List.of(1));

        PartnerController controller = new PartnerController(jdbc);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> controller.findById(2));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void salesControllerFiltersPartnerItemsAndHidesOtherPartnerOnMixedReceipt() {
        setPartnerAuth("partner_a");
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(eq("SELECT partner_id FROM \"user\" WHERE LOWER(username) = LOWER(?)"), any(RowMapper.class), eq("partner_a")))
                .thenReturn(List.of(1));
        when(jdbc.query(argThat(s -> s != null && s.contains("FROM user_site")), any(RowMapper.class), eq("partner_a")))
                .thenReturn(List.of());

        SalesController controller = new SalesController(jdbc);

        // Transaksi tidak memiliki item milik partner 1 -> 403
        when(jdbc.query(anyString(), any(RowMapper.class), eq(99L), eq(1))).thenReturn(List.of());
        ResponseStatusException forbidden = assertThrows(ResponseStatusException.class, () -> controller.findDetail(99L));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        // Struk campur -> hanya mengembalikan item partner 1 + partnerSubtotal, payments kosong
        SalesController.SalesItemDto ownItem = new SalesController.SalesItemDto(
                10L, "SKU-1", "Produk A", 1, "Partner A",
                BigDecimal.ONE, new BigDecimal("50000"), BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("50000")
        );
        when(jdbc.query(anyString(), any(RowMapper.class), eq(100L), eq(1))).thenReturn(List.of(ownItem));

        Map<String, Object> detail = controller.findDetail(100L);
        assertEquals(List.of(ownItem), detail.get("items"));
        assertEquals(List.of(), detail.get("payments"));
        assertEquals(new BigDecimal("50000"), detail.get("partnerSubtotal"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void reportControllerScopesSummaryAndExportToCallerPartner() {
        setPartnerAuth("partner_a");
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(eq("SELECT partner_id FROM \"user\" WHERE LOWER(username) = LOWER(?)"), any(RowMapper.class), eq("partner_a")))
                .thenReturn(List.of(7));

        ReportController.GroupSummaryDto siteRow = new ReportController.GroupSummaryDto("S01", 3L, new BigDecimal("150000"));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(7))).thenReturn(List.of(siteRow));

        ReportController controller = new ReportController(jdbc);
        ReportController.ReportSummaryDto summary = controller.summary(null, null);

        assertEquals(List.of(siteRow), summary.bySite());
        assertTrue(summary.byCashier().isEmpty());
        assertTrue(summary.byPaymentMethod().isEmpty());
        assertTrue(summary.shifts().isEmpty());

        ResponseEntity<byte[]> csvRes = controller.exportSalesCsv(null, null);
        assertEquals(HttpStatus.OK, csvRes.getStatusCode());
        String csv = new String(csvRes.getBody(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("tx_number,site_code,terminal_code,status,tx_date,sku_code,sku_name,qty,sellprice,promo_discount,tax_amount,subtotal"));
        assertFalse(csv.contains("net_amount"));
    }

    @Test
    void internalControllersExplicitlyBlockPartnerRoleViaPreAuthorize() {
        List<Class<?>> adminOnlyControllers = List.of(
                UserController.class,
                MenuSidebarController.class,
                RoleController.class
        );
        for (Class<?> clazz : adminOnlyControllers) {
            PreAuthorize auth = clazz.getAnnotation(PreAuthorize.class);
            assertNotNull(auth, clazz.getSimpleName() + " harus memiliki @PreAuthorize");
            assertFalse(auth.value().contains("PARTNER"));
        }

        List<Class<?>> internalControllers = List.of(
                AuditLogController.class,
                CustomerController.class,
                ShiftController.class,
                DeviceController.class,
                PromoPaymentController.class
        );
        for (Class<?> clazz : internalControllers) {
            PreAuthorize auth = clazz.getAnnotation(PreAuthorize.class);
            assertNotNull(auth, clazz.getSimpleName() + " harus memiliki @PreAuthorize");
            assertFalse(auth.value().contains("PARTNER"));
        }
    }
}
