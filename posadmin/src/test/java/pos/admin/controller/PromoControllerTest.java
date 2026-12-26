package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import org.springframework.web.server.ResponseStatusException;
import pos.admin.entity.PromoEntity;
import pos.admin.repository.PromoRepository;

class PromoControllerTest {

    @Test
    @SuppressWarnings("unchecked")
    void findAllFiltersAndReturnsRows() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());

        PromoController controller = new PromoController(repo, jdbc);
        List<PromoController.PromoRowDto> rows = controller.findAll("DISC", 1, 101, 1, "ITEM_DISC", true);
        assertEquals(0, rows.size());
    }

    @Test
    void saveAutoGeneratesIdAndSyncVersionForUnitWidePromo() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(5L, 12L);
        when(repo.save(any(PromoEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        PromoController controller = new PromoController(repo, jdbc);
        PromoEntity promo = new PromoEntity();
        promo.setPromoCode("PROMO-UNIT");
        promo.setPromoName("Promo Semua Barang Unit 1");
        promo.setPromoType("ITEM_DISC");
        promo.setUnitId(1);
        promo.setBrandId(null);
        promo.setStartAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        promo.setEndAt(LocalDateTime.of(2026, 12, 31, 23, 59));

        ResponseEntity<?> res = controller.save(promo);
        assertEquals(HttpStatus.OK, res.getStatusCode());
        PromoEntity saved = (PromoEntity) res.getBody();
        assertNotNull(saved);
        assertEquals(5L, saved.getPromoId());
        assertEquals(12L, saved.getSyncVersion());
        assertEquals(1, saved.getUnitId());

        // Also supports null unitId (Semua Unit / Lintas Unit)
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(6L, 13L);
        PromoEntity allUnitsPromo = new PromoEntity();
        allUnitsPromo.setPromoCode("PROMO-ALL-UNITS");
        allUnitsPromo.setPromoName("Promo Lintas Semua Unit");
        allUnitsPromo.setPromoType("TX_DISC");
        allUnitsPromo.setUnitId(null);
        allUnitsPromo.setPartnerId(1);
        allUnitsPromo.setBrandId(null);
        allUnitsPromo.setStartAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        allUnitsPromo.setEndAt(LocalDateTime.of(2026, 12, 31, 23, 59));

        ResponseEntity<?> allUnitsRes = controller.save(allUnitsPromo);
        assertEquals(HttpStatus.OK, allUnitsRes.getStatusCode());
        PromoEntity savedAllUnits = (PromoEntity) allUnitsRes.getBody();
        assertNotNull(savedAllUnits);
        assertEquals(null, savedAllUnits.getUnitId());
        assertEquals(1, savedAllUnits.getPartnerId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void saveRejectsBrandOutsidePromoUnit() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class), eq(201))).thenReturn(List.of(2));

        PromoController controller = new PromoController(repo, jdbc);
        PromoEntity promo = new PromoEntity();
        promo.setPromoCode("PROMO-MISMATCH");
        promo.setPromoName("Promo Salah Unit");
        promo.setPromoType("ITEM_DISC");
        promo.setUnitId(1);
        promo.setBrandId(201); // Brand 201 belongs to Unit 2
        promo.setStartAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        promo.setEndAt(LocalDateTime.of(2026, 12, 31, 23, 59));

        ResponseEntity<?> res = controller.save(promo);
        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());

        // Brand in same Unit (1) but not belonging to selected Partner (1) -> rejected 400
        when(jdbc.query(anyString(), any(RowMapper.class), eq(101)))
                .thenReturn(List.of(1))
                .thenReturn(java.util.Collections.singletonList(null));
        PromoEntity nonIntersectingBrand = new PromoEntity();
        nonIntersectingBrand.setPromoCode("PROMO-PARTNER-MISMATCH");
        nonIntersectingBrand.setPromoName("Promo Brand Bukan Milik Partner");
        nonIntersectingBrand.setPromoType("ITEM_DISC");
        nonIntersectingBrand.setUnitId(1);
        nonIntersectingBrand.setPartnerId(1);
        nonIntersectingBrand.setBrandId(101); // GEOX is regular (partner_id = null), outside (unit=1, partner=1) intersection
        nonIntersectingBrand.setStartAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        nonIntersectingBrand.setEndAt(LocalDateTime.of(2026, 12, 31, 23, 59));
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(nonIntersectingBrand).getStatusCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void manageItemsSitesAndTiersBumpsSyncVersion() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(repo.existsById(1L)).thenReturn(true);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(10L);

        PromoEntity entity = new PromoEntity();
        entity.setPromoId(1L);
        entity.setPromoCode("P1");
        entity.setUnitId(1);
        entity.setBrandId(null);
        when(repo.findById(1L)).thenReturn(Optional.of(entity));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1L))).thenReturn(List.of());
        when(jdbc.query(anyString(), any(RowMapper.class), eq("UNIT-FSH"), eq("UNIT-FSH"))).thenReturn(List.of(1));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1))).thenReturn(List.of(1));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(2))).thenReturn(List.of(1));

        PromoController controller = new PromoController(repo, jdbc);

        PromoController.PromoDetailDto details = controller.getDetails(1L);
        assertEquals("P1", details.promo().getPromoCode());

        PromoController.PromoItemDto addedItem = controller.addItem(
                1L,
                new PromoController.PromoItemRequest("UNIT", "UNIT-FSH", BigDecimal.ONE, "TRIGGER")
        );
        assertEquals("UNIT", addedItem.targetType());
        assertEquals("UNIT-FSH", addedItem.targetCode());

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
    void partnerScopedPromoRestrictsTargetSkuToThatPartnerOnly() {
        PromoRepository repo = mock(PromoRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(15L);

        PromoEntity partnerPromo = new PromoEntity();
        partnerPromo.setPromoId(11L);
        partnerPromo.setPromoCode("PARTNER1-ONLY");
        partnerPromo.setUnitId(1);
        partnerPromo.setBrandId(null);
        partnerPromo.setPartnerId(1);
        when(repo.findById(11L)).thenReturn(Optional.of(partnerPromo));

        PromoController controller = new PromoController(repo, jdbc);

        when(jdbc.query(anyString(), any(RowMapper.class), eq("GEOX-SP-001")))
                .thenReturn(List.of(new PromoController.BrandScopeRow(101, 1, null)));
        assertThrows(ResponseStatusException.class, () ->
                controller.addItem(11L, new PromoController.PromoItemRequest("SKU", "GEOX-SP-001", BigDecimal.ONE, "TRIGGER"))
        );

        when(jdbc.query(anyString(), any(RowMapper.class), eq("OTHER-PARTNER-SKU")))
                .thenReturn(List.of(new PromoController.BrandScopeRow(405, 1, 2)));
        assertThrows(ResponseStatusException.class, () ->
                controller.addItem(11L, new PromoController.PromoItemRequest("SKU", "OTHER-PARTNER-SKU", BigDecimal.ONE, "TRIGGER"))
        );

        when(jdbc.query(anyString(), any(RowMapper.class), eq("CLK-SP-001")))
                .thenReturn(List.of(new PromoController.BrandScopeRow(102, 1, 1)));
        PromoController.PromoItemDto okItem = controller.addItem(
                11L,
                new PromoController.PromoItemRequest("SKU", "CLK-SP-001", BigDecimal.ONE, "TRIGGER")
        );
        assertEquals("CLK-SP-001", okItem.targetCode());
    }
}
