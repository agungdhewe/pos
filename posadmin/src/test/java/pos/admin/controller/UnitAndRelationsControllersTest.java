package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.entity.SkuEntity;
import pos.admin.entity.UserEntity;
import pos.admin.repository.SkuBarcodeRepository;
import pos.admin.repository.SkuRepository;
import pos.admin.repository.UserRepository;

class UnitAndRelationsControllersTest {

    @Test
    void unitControllerValidatesNameLengthAndSaves() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(4);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(5L);

        UnitController controller = new UnitController(jdbc);

        String tooLong = "U".repeat(91);
        ResponseEntity<?> bad = controller.save(new UnitController.UnitRequest(null, "UNIT-X", tooLong, null, true));
        assertEquals(HttpStatus.BAD_REQUEST, bad.getStatusCode());

        ResponseEntity<?> ok = controller.save(new UnitController.UnitRequest(null, "UNIT-NEW", "Metro Home & Living", "Unit rumah tangga", true));
        assertEquals(HttpStatus.OK, ok.getStatusCode());
    }

    @Test
    void brandControllerRequiresUnitId() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        BrandController controller = new BrandController(jdbc);

        ResponseEntity<?> bad = controller.save(new BrandController.BrandRequest(null, "NIKE", "Nike", null, true));
        assertEquals(HttpStatus.BAD_REQUEST, bad.getStatusCode());

        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(103);
        ResponseEntity<?> ok = controller.save(new BrandController.BrandRequest(null, "NIKE", "Nike", 1, true));
        assertEquals(HttpStatus.OK, ok.getStatusCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void userControllerFiltersAutoIncrementsAndReturnsDetail() {
        UserRepository repo = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(encoder.encode("secret")).thenReturn("$2a$10$hashed");
        when(encoder.encode("123456")).thenReturn("$2a$10$pinhashed");
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(10L, 2L);
        when(repo.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        UserController controller = new UserController(repo, encoder, jdbc);

        // 1. New user auto-increments userId (null passed in) & saves multiple units
        ResponseEntity<?> res = controller.save(new UserController.UserSaveRequest(
                null, "mgr01", "Manager Multi Unit", (short) 2, "secret", "123456", true, List.of(1, 2)
        ));
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(10L, ((UserEntity) res.getBody()).getUserId());
        verify(jdbc).update("INSERT INTO user_unit (user_id, unit_id) VALUES (?, ?)", 10L, 1);
        verify(jdbc).update("INSERT INTO user_unit (user_id, unit_id) VALUES (?, ?)", 10L, 2);

        // 2. Arbitrary/non-existent userId on save is rejected (user_id cannot be manually forged)
        when(repo.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class, () -> controller.save(new UserController.UserSaveRequest(
                999L, "forged", "Forged User", (short) 3, null, null, true, List.of()
        )));

        // 3. Filtering by username, fullName, roleId, isActive
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
        assertEquals(0, controller.findAll("admin", "Admin", (short) 1, true).size());

        // 4. Detail endpoint includes lastLoginAt and managed units
        LocalDateTime loginTime = LocalDateTime.of(2026, 12, 18, 8, 45, 0);
        UserController.UserRowDto mockRow = new UserController.UserRowDto(
                1L, "admin", "Administrator", (short) 1, "ADMIN", "Administrator",
                true, false, loginTime, loginTime.minusDays(10), loginTime, 3L, true, List.of(), List.of()
        );
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1L)))
                .thenReturn(List.of(mockRow))
                .thenReturn(List.of(new UserController.UserUnitDto(1, "UNIT-FSH", "Metro Fashion & Footwear", true)));
        when(jdbc.queryForObject(anyString(), eq(Long.class), eq(1L))).thenReturn(2L, 15L);

        UserController.UserDetailDto detail = controller.findById(1L);
        assertEquals(loginTime, detail.lastLoginAt());
        assertEquals(1, detail.units().size());
        assertEquals(15L, detail.totalSalesTx());
    }

    @Test
    void skuControllerValidatesBrandAndDiscountRules() {
        SkuRepository skuRepo = mock(SkuRepository.class);
        SkuBarcodeRepository bcRepo = mock(SkuBarcodeRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        SkuController controller = new SkuController(skuRepo, bcRepo, jdbc);

        SkuEntity missingBrand = new SkuEntity();
        missingBrand.setSkuCode("SKU-1");
        missingBrand.setSkuName("Produk 1");
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(missingBrand).getStatusCode());

        SkuEntity invalidRate = new SkuEntity();
        invalidRate.setSkuCode("SKU-1");
        invalidRate.setSkuName("Produk 1");
        invalidRate.setBrandId(101);
        invalidRate.setDisctype("RATE");
        invalidRate.setDiscvalue(BigDecimal.valueOf(120));
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(invalidRate).getStatusCode());

        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(1010L, 25L);
        when(skuRepo.save(any(SkuEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SkuEntity validSku = new SkuEntity();
        validSku.setSkuCode("SKU-OK");
        validSku.setSkuName("Produk Valid");
        validSku.setBrandId(101);
        validSku.setSellprice(BigDecimal.valueOf(500000));
        validSku.setDisctype("NONE");
        validSku.setDiscvalue(BigDecimal.valueOf(50)); // should auto-reset to 0 for NONE
        ResponseEntity<?> ok = controller.save(validSku);
        assertEquals(HttpStatus.OK, ok.getStatusCode());
        assertEquals(BigDecimal.ZERO, ((SkuEntity) ok.getBody()).getDiscvalue());
    }
}
