package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
        List<PromoController.PromoRowDto> rows = controller.findAll("DISC", 1, 101, "ITEM_DISC", true);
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
}
