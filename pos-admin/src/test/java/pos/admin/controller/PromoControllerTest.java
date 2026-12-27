package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.entity.PromoEntity;
import pos.admin.repository.PromoRepository;

class PromoControllerTest {

    @Test
    @SuppressWarnings("unchecked")
    void findAllFiltersByScheduleStatusAndReturnsRows() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());

        PromoController controller = new PromoController(repo, jdbc);
        List<PromoController.PromoRowDto> rows = controller.findAll("DISC", 1, 101, 1, "ITEM_DISC", "RUNNING", true);
        assertEquals(0, rows.size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void saveSupportsMultiBrandMixMatchGroupQtyAndBundlePrice() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(5L, 12L);
        when(repo.save(any(PromoEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(102)))
                .thenReturn(List.of(new PromoController.BrandScopeRow(102, 1, 1)));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(117)))
                .thenReturn(List.of(new PromoController.BrandScopeRow(117, 1, 1)));

        PromoController controller = new PromoController(repo, jdbc);

        // 1. Multi-brand Mix & Match 3 Trigger -> 2 Reward within (Unit 1, Partner 1) intersection
        PromoController.PromoSaveRequest multiBrandReq = new PromoController.PromoSaveRequest(
                null,
                "PROMO-MULTI-BRAND",
                "Promo Multi Brand Konsinyasi 3 Dapat 2",
                "BUY_X_GET_Y",
                1,
                1,
                List.of(102, 117),
                LocalDateTime.of(2026, 1, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59),
                10,
                true,
                BigDecimal.ZERO,
                "MIX_MATCH",
                BigDecimal.valueOf(3),
                BigDecimal.valueOf(2),
                "SPECIAL_PRICE",
                BigDecimal.valueOf(99000),
                null,
                null,
                null,
                null,
                null,
                true,
                null,
                null,
                null
        );

        ResponseEntity<?> res = controller.save(multiBrandReq);
        assertEquals(HttpStatus.OK, res.getStatusCode());
        PromoEntity saved = (PromoEntity) res.getBody();
        assertNotNull(saved);
        assertEquals(5L, saved.getPromoId());
        assertEquals(12L, saved.getSyncVersion());
        assertEquals("MIX_MATCH", saved.getItemMatchMode());
        assertEquals(BigDecimal.valueOf(3), saved.getTriggerQty());
        assertEquals(BigDecimal.valueOf(2), saved.getRewardQty());

        // 2. Rejects invalid itemMatchMode or MIX_MATCH with triggerQty == 0 and minTxAmount == 0
        PromoController.PromoSaveRequest invalidModeReq = new PromoController.PromoSaveRequest(
                null, "BAD-MODE", "Bad Mode", "BUNDLE", 1, null, List.of(),
                LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2026, 12, 31, 23, 59),
                20, false, BigDecimal.ZERO, "UNKNOWN_MODE", BigDecimal.valueOf(3), BigDecimal.ZERO,
                "BUNDLE_PRICE", BigDecimal.ZERO, BigDecimal.valueOf(299000), null, null, null, null, true, null, null, null
        );
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(invalidModeReq).getStatusCode());

        PromoController.PromoSaveRequest zeroTriggerMixMatch = new PromoController.PromoSaveRequest(
                null, "ZERO-TRIG", "Zero Trigger", "BUNDLE", 1, null, List.of(),
                LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2026, 12, 31, 23, 59),
                20, false, BigDecimal.ZERO, "MIX_MATCH", BigDecimal.ZERO, BigDecimal.ZERO,
                "BUNDLE_PRICE", BigDecimal.ZERO, BigDecimal.valueOf(299000), null, null, null, null, true, null, null, null
        );
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(zeroTriggerMixMatch).getStatusCode());

        // 3. BUNDLE with BUNDLE_PRICE requires bundlePrice > 0
        PromoController.PromoSaveRequest missingBundlePrice = new PromoController.PromoSaveRequest(
                null,
                "BUNDLE-NO-PRICE",
                "Paket Tanpa Harga",
                "BUNDLE",
                1,
                null,
                List.of(),
                LocalDateTime.of(2026, 1, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59),
                20,
                false,
                BigDecimal.ZERO,
                "MIX_MATCH",
                BigDecimal.valueOf(3),
                BigDecimal.ZERO,
                "BUNDLE_PRICE",
                BigDecimal.ZERO,
                null,
                null,
                null,
                null,
                null,
                true,
                null,
                null,
                null
        );
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(missingBundlePrice).getStatusCode());

        // 4. Valid Mix & Match Member Bundling (min 3 items across SKUs, null unitId)
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(6L, 13L);
        PromoController.PromoSaveRequest validBundleReq = new PromoController.PromoSaveRequest(
                null,
                "BUNDLE-MIX3-ALL-UNITS",
                "Mix & Match Beli 3 Rp 3.899.000",
                "BUNDLE",
                null,
                1,
                List.of(),
                LocalDateTime.of(2026, 1, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59),
                20,
                false,
                BigDecimal.ZERO,
                "MIX_MATCH",
                BigDecimal.valueOf(3),
                BigDecimal.ZERO,
                "BUNDLE_PRICE",
                BigDecimal.ZERO,
                BigDecimal.valueOf(3899000),
                null,
                null,
                null,
                null,
                true,
                null,
                null,
                null
        );
        ResponseEntity<?> validBundleRes = controller.save(validBundleReq);
        assertEquals(HttpStatus.OK, validBundleRes.getStatusCode());
        PromoEntity savedBundle = (PromoEntity) validBundleRes.getBody();
        assertNotNull(savedBundle);
        assertNull(savedBundle.getUnitId());
        assertEquals(1, savedBundle.getPartnerId());
        assertEquals("MIX_MATCH", savedBundle.getItemMatchMode());
        assertEquals(BigDecimal.valueOf(3), savedBundle.getTriggerQty());
        assertEquals("BUNDLE_PRICE", savedBundle.getDiscountType());
        assertEquals(BigDecimal.valueOf(3899000), savedBundle.getBundlePrice());
    }

    @Test
    @SuppressWarnings("unchecked")
    void saveRejectsBrandOutsidePromoUnitOrPartnerIntersection() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class), eq(201)))
                .thenReturn(List.of(new PromoController.BrandScopeRow(201, 2, null)));

        PromoController controller = new PromoController(repo, jdbc);
        PromoController.PromoSaveRequest wrongUnitReq = new PromoController.PromoSaveRequest(
                null,
                "PROMO-MISMATCH",
                "Promo Salah Unit",
                "ITEM_DISC",
                1,
                null,
                List.of(201),
                LocalDateTime.of(2026, 1, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59),
                100,
                false,
                BigDecimal.ZERO,
                "MIX_MATCH",
                BigDecimal.ONE,
                BigDecimal.ZERO,
                "RATE",
                BigDecimal.TEN,
                null,
                null,
                null,
                null,
                null,
                true,
                null,
                null,
                null
        );
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(wrongUnitReq).getStatusCode());

        when(jdbc.query(anyString(), any(RowMapper.class), eq(101)))
                .thenReturn(List.of(new PromoController.BrandScopeRow(101, 1, null)));
        PromoController.PromoSaveRequest wrongPartnerReq = new PromoController.PromoSaveRequest(
                null,
                "PROMO-PARTNER-MISMATCH",
                "Promo Brand Bukan Milik Partner",
                "ITEM_DISC",
                1,
                1,
                List.of(101),
                LocalDateTime.of(2026, 1, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59),
                100,
                false,
                BigDecimal.ZERO,
                "MIX_MATCH",
                BigDecimal.ONE,
                BigDecimal.ZERO,
                "RATE",
                BigDecimal.TEN,
                null,
                null,
                null,
                null,
                null,
                true,
                null,
                null,
                null
        );
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(wrongPartnerReq).getStatusCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void manageItemsSitesAndTiersBumpsSyncVersionAndComputesScheduleStatus() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(repo.existsById(1L)).thenReturn(true);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(10L);

        PromoEntity entity = new PromoEntity();
        entity.setPromoId(1L);
        entity.setPromoCode("P1");
        entity.setUnitId(1);
        entity.setStartAt(LocalDateTime.now().minusDays(2));
        entity.setEndAt(LocalDateTime.now().plusDays(5));
        when(repo.findById(1L)).thenReturn(Optional.of(entity));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1L))).thenReturn(List.of());
        when(jdbc.query(anyString(), any(RowMapper.class), eq("UNIT-FSH"), eq("UNIT-FSH"))).thenReturn(List.of(1));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1))).thenReturn(List.of(1));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(2))).thenReturn(List.of(1));

        PromoController controller = new PromoController(repo, jdbc);

        PromoController.PromoDetailDto details = controller.getDetails(1L);
        assertEquals("P1", details.promo().getPromoCode());
        assertEquals("NOT_RUNNING", details.scheduleStatus());

        org.springframework.web.server.ResponseStatusException unitRejected = org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> controller.addItem(1L, new PromoController.PromoItemRequest("UNIT", "UNIT-FSH", BigDecimal.ONE, "TRIGGER"))
        );
        assertEquals(HttpStatus.BAD_REQUEST, unitRejected.getStatusCode());

        PromoController.PromoItemDto addedItem = controller.addItem(
                1L,
                new PromoController.PromoItemRequest("PRODUCT", "PROD-001", BigDecimal.ONE, "TRIGGER")
        );
        assertEquals("PRODUCT", addedItem.targetType());
        assertEquals("PROD-001", addedItem.targetCode());

        List<Integer> updatedSites = controller.updateSites(1L, new PromoController.PromoSitesRequest(List.of(1, 2)));
        assertEquals(List.of(1, 2), updatedSites);

        PromoController.PromoTierDto addedTier = controller.addTier(
                1L,
                new PromoController.PromoTierRequest(BigDecimal.valueOf(2), "VIP", "RATE", BigDecimal.valueOf(15))
        );
        assertEquals("VIP", addedTier.customerTier());
        verify(repo, org.mockito.Mockito.atLeastOnce()).findById(1L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void partnerAndMultiBrandScopedPromoRestrictsTargetSkuAccordingly() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(15L);

        PromoEntity partnerPromo = new PromoEntity();
        partnerPromo.setPromoId(11L);
        partnerPromo.setPromoCode("PARTNER1-ONLY");
        partnerPromo.setUnitId(1);
        partnerPromo.setPartnerId(1);
        when(repo.findById(11L)).thenReturn(Optional.of(partnerPromo));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(11L))).thenReturn(List.of(102, 117));

        PromoController controller = new PromoController(repo, jdbc);

        when(jdbc.query(anyString(), any(RowMapper.class), eq("GEOX-SP-001")))
                .thenReturn(List.of(new PromoController.BrandScopeRow(101, 1, null)));
        assertThrows(ResponseStatusException.class, () ->
                controller.addItem(11L, new PromoController.PromoItemRequest("SKU", "GEOX-SP-001", BigDecimal.ONE, "TRIGGER"))
        );

        when(jdbc.query(anyString(), any(RowMapper.class), eq("OTHER-UNIT-SKU")))
                .thenReturn(List.of(new PromoController.BrandScopeRow(201, 2, 1)));
        assertThrows(ResponseStatusException.class, () ->
                controller.addItem(11L, new PromoController.PromoItemRequest("SKU", "OTHER-UNIT-SKU", BigDecimal.ONE, "TRIGGER"))
        );

        // Target REWARD diperbolehkan lintas brand/unit untuk skenario GWP/PWP
        when(jdbc.query(anyString(), any(RowMapper.class), eq("GIFT-CROSS-BRAND")))
                .thenReturn(List.of(new PromoController.BrandScopeRow(201, 2, null)));
        PromoController.PromoItemDto rewardItem = controller.addItem(
                11L,
                new PromoController.PromoItemRequest("SKU", "GIFT-CROSS-BRAND", BigDecimal.ONE, "REWARD")
        );
        assertEquals("REWARD", rewardItem.itemRole());

        // Target PRODUCT di luar Unit/Partner promo ditolak (400)
        when(jdbc.query(anyString(), any(RowMapper.class), eq("PROD-OUT-OF-SCOPE")))
                .thenReturn(List.of(new PromoController.BrandScopeRow(201, 2, 2)));
        assertThrows(ResponseStatusException.class, () ->
                controller.addItem(11L, new PromoController.PromoItemRequest("PRODUCT", "PROD-OUT-OF-SCOPE", BigDecimal.ONE, "TRIGGER"))
        );

        when(jdbc.query(anyString(), any(RowMapper.class), eq("CLK-SP-001")))
                .thenReturn(List.of(new PromoController.BrandScopeRow(102, 1, 1)));
        PromoController.PromoItemDto okItem = controller.addItem(
                11L,
                new PromoController.PromoItemRequest("SKU", "CLK-SP-001", BigDecimal.ONE, "TRIGGER")
        );
        assertEquals("CLK-SP-001", okItem.targetCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void partnerAndUnitScopeRestrictsFindAllAndGetDetails() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("partner_user", "N/A", List.of())
        );
        try {
            when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
            when(jdbc.query(
                    org.mockito.ArgumentMatchers.contains("u.partner_id"),
                    any(RowMapper.class),
                    any(Object[].class)
            )).thenReturn(List.of(new PromoController.UserScopeHeader(70L, "PARTNER", 7)));
            when(jdbc.query(
                    org.mockito.ArgumentMatchers.contains("FROM user_unit"),
                    any(RowMapper.class),
                    any(Object[].class)
            )).thenReturn(List.of(2));

            PromoController controller = new PromoController(repo, jdbc);
            controller.findAll(null, null, null, null, null, null, null);
            verify(jdbc).query(
                    org.mockito.ArgumentMatchers.contains("AND p.partner_id = ?"),
                    any(RowMapper.class),
                    eq(new Object[]{7, 2})
            );

            PromoEntity otherPartnerPromo = new PromoEntity();
            otherPartnerPromo.setPromoId(99L);
            otherPartnerPromo.setPartnerId(8);
            otherPartnerPromo.setUnitId(2);
            when(repo.findById(99L)).thenReturn(Optional.of(otherPartnerPromo));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> controller.getDetails(99L));
            assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void workflowRequestApproveReturnRejectAndCostSharing() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(repo.save(any(PromoEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(1L);

        PromoController controller = new PromoController(repo, jdbc);
        controller.setMinLeadDays(3);

        // 1. H-n lead time rejected when not urgent
        PromoController.PromoSaveRequest tooSoonReq = new PromoController.PromoSaveRequest(
                null, "SOON-1", "Promo Terlalu Cepat", "ITEM_DISC", 1, null, List.of(),
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(10),
                100, false, BigDecimal.ZERO, "MIX_MATCH", BigDecimal.ONE, BigDecimal.ZERO,
                "RATE", BigDecimal.TEN, null, null, null, null, null, null, true,
                "COMPANY", null, null, null, null,
                false, null, "CHEAPEST", null, null, null, null,
                "EXCLUSIVE", null, false, null,
                null, null, null, null, null
        );
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(tooSoonReq).getStatusCode());

        // 2. Urgent bypass without reason rejected; with reason succeeds
        PromoController.PromoSaveRequest urgentNoReason = new PromoController.PromoSaveRequest(
                null, "URG-1", "Promo Urgent", "ITEM_DISC", 1, null, List.of(),
                LocalDateTime.now(), LocalDateTime.now().plusDays(5),
                100, false, BigDecimal.ZERO, "MIX_MATCH", BigDecimal.ONE, BigDecimal.ZERO,
                "RATE", BigDecimal.TEN, null, null, null, null, null, null, true,
                "BANK", null, null, null, "BCA Agreement #01",
                false, null, "CHEAPEST", null, null, null, null,
                "EXCLUSIVE", null, true, "   ",
                null, null, null, null, null
        );
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(urgentNoReason).getStatusCode());

        // 3. SHARED cost sharing must sum to 100
        PromoController.PromoSaveRequest badShared = new PromoController.PromoSaveRequest(
                null, "SHR-BAD", "Bad Shared", "ITEM_DISC", 1, null, List.of(),
                LocalDateTime.now().plusDays(5), LocalDateTime.now().plusDays(10),
                100, false, BigDecimal.ZERO, "MIX_MATCH", BigDecimal.ONE, BigDecimal.ZERO,
                "RATE", BigDecimal.TEN, null, null, null, null, null, null, true,
                "SHARED", new BigDecimal("40.00"), new BigDecimal("40.00"), BigDecimal.ZERO, null,
                false, null, "CHEAPEST", null, null, null, null,
                "EXCLUSIVE", null, false, null,
                null, null, null, null, null
        );
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(badShared).getStatusCode());

        // 4. Separation of Duties & MANAGER-UNIT vs MANAGER RBAC on Approve/Return
        PromoEntity promo = new PromoEntity();
        promo.setPromoId(50L);
        promo.setPromoCode("WF-50");
        promo.setPromoName("Workflow 50");
        promo.setPromoType("ITEM_DISC");
        promo.setUnitId(1);
        promo.setApprovalStatus("REQUESTED");
        promo.setRequestedBy(10L);
        promo.setEndAt(LocalDateTime.now().plusDays(10));
        when(repo.findById(50L)).thenReturn(Optional.of(promo));

        try {
            // Same user (requestedBy == 10) cannot approve
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken("req_user", "N/A", List.of())
            );
            when(jdbc.query(org.mockito.ArgumentMatchers.contains("u.partner_id"), any(RowMapper.class), any(Object[].class)))
                    .thenReturn(List.of(new PromoController.UserScopeHeader(10L, "MANAGER-UNIT", null)));
            when(jdbc.query(org.mockito.ArgumentMatchers.contains("FROM user_unit"), any(RowMapper.class), any(Object[].class)))
                    .thenReturn(List.of(1));
            assertEquals(HttpStatus.FORBIDDEN, controller.approve(50L, null).getStatusCode());

            // Different user with MANAGER-UNIT for unit 1 can return (requires note) and approve
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken("mgr_unit1", "N/A", List.of())
            );
            when(jdbc.query(org.mockito.ArgumentMatchers.contains("u.partner_id"), any(RowMapper.class), any(Object[].class)))
                    .thenReturn(List.of(new PromoController.UserScopeHeader(20L, "MANAGER-UNIT", null)));
            assertEquals(HttpStatus.BAD_REQUEST, controller.returnPromo(50L, new PromoController.PromoApprovalActionRequest("")).getStatusCode());
            assertEquals(HttpStatus.OK, controller.approve(50L, new PromoController.PromoApprovalActionRequest("OK")).getStatusCode());
            assertEquals("APPROVED", promo.getApprovalStatus());

            // Locked promo cannot be mutated or deleted
            assertThrows(ResponseStatusException.class, () -> controller.delete(50L));

            // Schedule status: RUNNING only when APPROVED and isActive == true, otherwise NOT_RUNNING
            LocalDateTime yesterday = LocalDateTime.now().minusDays(1);
            LocalDateTime tomorrow = LocalDateTime.now().plusDays(1);
            assertEquals("RUNNING", PromoController.computeScheduleStatus(yesterday, tomorrow, "APPROVED", true));
            assertEquals("NOT_RUNNING", PromoController.computeScheduleStatus(yesterday, tomorrow, "APPROVED", false));
            assertEquals("NOT_RUNNING", PromoController.computeScheduleStatus(yesterday, tomorrow, "DRAFT", true));
            assertEquals("NOT_RUNNING", PromoController.computeScheduleStatus(yesterday, tomorrow, "REQUESTED", true));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
