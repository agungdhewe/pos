package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class DashboardControllerTest {

    @Test
    @SuppressWarnings("unchecked")
    void adminRoleReceivesSystemMasterAndAuditSummary() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class), eq("admin")))
                .thenReturn(List.of(new DashboardController.UserMetaRow(
                        1L, "admin", "Administrator Pusat", "ADMIN", "Administrator", null, null
                )));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1L))).thenReturn(List.of());
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(12L);
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class))).thenReturn(BigDecimal.TEN);

        DashboardController controller = new DashboardController(jdbc);
        var auth = new TestingAuthenticationToken("admin", "pw", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        Map<String, Object> res = controller.summary(auth);

        assertEquals("ADMIN", res.get("roleCode"));
        assertTrue(res.containsKey("attentionTerminals"));
        assertTrue(res.containsKey("recentAudits"));
        assertEquals(12L, res.get("totalBinsets"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void partnerRoleReceivesScopedConsignmentMetricsOnly() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class), eq("partner_mode")))
                .thenReturn(List.of(new DashboardController.UserMetaRow(
                        11L, "partner_mode", "PIC Mitra Mode", "PARTNER", "Partner", 1, "PT Mitra Mode Nusantara"
                )));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(11L))).thenReturn(List.of());
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1))).thenReturn(List.of());
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(4L);

        DashboardController controller = new DashboardController(jdbc);
        var auth = new TestingAuthenticationToken("partner_mode", "pw", List.of(new SimpleGrantedAuthority("ROLE_PARTNER")));
        Map<String, Object> res = controller.summary(auth);

        assertEquals("PARTNER", res.get("roleCode"));
        assertEquals("PT Mitra Mode Nusantara", res.get("partnerName"));
        assertTrue(res.containsKey("topPartnerSkus"));
        assertTrue(res.containsKey("partnerSiteSales"));
        assertEquals(4L, res.get("partnerBrandsCount"));
    }

    @Test
    // @SuppressWarnings("unchecked")
    void supervisorManagerAndCashierRolesReceiveDistinctPayloads() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(5L);
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(3L);
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class))).thenReturn(BigDecimal.valueOf(4));

        DashboardController controller = new DashboardController(jdbc);

        // Fallback via GrantedAuthority when user row is empty in mock
        var spvAuth = new TestingAuthenticationToken("spv01", "pw", List.of(new SimpleGrantedAuthority("ROLE_SUPERVISOR")));
        Map<String, Object> spvRes = controller.summary(spvAuth);
        assertEquals("SUPERVISOR", spvRes.get("roleCode"));
        assertTrue(spvRes.containsKey("openShifts"));
        assertTrue(spvRes.containsKey("recentVoidReturns"));

        var mgrAuth = new TestingAuthenticationToken("mgr01", "pw", List.of(new SimpleGrantedAuthority("ROLE_MANAGER")));
        Map<String, Object> mgrRes = controller.summary(mgrAuth);
        assertEquals("MANAGER", mgrRes.get("roleCode"));
        assertTrue(mgrRes.containsKey("topSites"));
        assertTrue(mgrRes.containsKey("paymentMix"));
        assertTrue(mgrRes.containsKey("avgBasketSize"));

        var kasirAuth = new TestingAuthenticationToken("kasir01", "pw", List.of(new SimpleGrantedAuthority("ROLE_CASHIER")));
        Map<String, Object> kasirRes = controller.summary(kasirAuth);
        assertEquals("CASHIER", kasirRes.get("roleCode"));
        assertTrue(kasirRes.containsKey("myRecentShifts"));
    }
}
