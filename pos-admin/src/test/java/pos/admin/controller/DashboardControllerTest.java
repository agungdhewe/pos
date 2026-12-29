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
        when(jdbc.queryForObject(anyString(), any(RowMapper.class))).thenReturn(Map.of("totalBinsets", 12L));

        DashboardController controller = new DashboardController(jdbc);
        var auth = new TestingAuthenticationToken("admin", "pw", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        Map<String, Object> meta = controller.summary(auth);
        Map<String, Object> kpi = controller.kpi(auth);
        Map<String, Object> activity = controller.activity(auth);
        Map<String, Object> counts = controller.counts(auth);

        assertEquals("ADMIN", meta.get("roleCode"));
        assertTrue(kpi.containsKey("todaySalesAmount"));
        assertTrue(activity.containsKey("attentionTerminals"));
        assertTrue(activity.containsKey("recentAudits"));
        assertEquals(12L, counts.get("totalBinsets"));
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
        Map<String, Object> meta = controller.summary(auth);
        Map<String, Object> kpi = controller.kpi(auth);
        Map<String, Object> activity = controller.activity(auth);
        Map<String, Object> counts = controller.counts(auth);

        assertEquals("PARTNER", meta.get("roleCode"));
        assertEquals("PT Mitra Mode Nusantara", meta.get("partnerName"));
        assertTrue(kpi.containsKey("partnerTodayAmount"));
        assertTrue(activity.containsKey("topPartnerSkus"));
        assertTrue(activity.containsKey("partnerSiteSales"));
        assertEquals(4L, counts.get("partnerBrandsCount"));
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
        Map<String, Object> spvMeta = controller.summary(spvAuth);
        Map<String, Object> spvActivity = controller.activity(spvAuth);
        assertEquals("SUPERVISOR", spvMeta.get("roleCode"));
        assertTrue(spvActivity.containsKey("openShifts"));
        assertTrue(spvActivity.containsKey("recentVoidReturns"));

        var mgrAuth = new TestingAuthenticationToken("mgr01", "pw", List.of(new SimpleGrantedAuthority("ROLE_MANAGER")));
        Map<String, Object> mgrMeta = controller.summary(mgrAuth);
        Map<String, Object> mgrKpi = controller.kpi(mgrAuth);
        Map<String, Object> mgrActivity = controller.activity(mgrAuth);
        assertEquals("MANAGER", mgrMeta.get("roleCode"));
        assertTrue(mgrActivity.containsKey("topSites"));
        assertTrue(mgrActivity.containsKey("paymentMix"));
        assertTrue(mgrKpi.containsKey("avgBasketSize"));

        var kasirAuth = new TestingAuthenticationToken("kasir01", "pw", List.of(new SimpleGrantedAuthority("ROLE_CASHIER")));
        Map<String, Object> kasirMeta = controller.summary(kasirAuth);
        Map<String, Object> kasirActivity = controller.activity(kasirAuth);
        assertEquals("CASHIER", kasirMeta.get("roleCode"));
        assertTrue(kasirActivity.containsKey("myRecentShifts"));
    }
}
