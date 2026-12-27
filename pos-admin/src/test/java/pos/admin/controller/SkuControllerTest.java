package pos.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pos.admin.repository.SkuBarcodeRepository;
import pos.admin.repository.SkuRepository;

@WebMvcTest(SkuController.class)
class SkuControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SkuRepository skuRepository;

    @MockitoBean
    private SkuBarcodeRepository skuBarcodeRepository;

    @MockitoBean
    private JdbcTemplate jdbcTemplate;

    @Test
    @WithMockUser(roles = "ADMIN")
    @SuppressWarnings("unchecked")
    void findAllReturnsPaginatedSkusWithBrandAndUnit() throws Exception {
        SkuController.SkuRowDto row = new SkuController.SkuRowDto(
                1001L, false, "SKU-001", "Clarks Wallabee Maple Suede 42",
                "WALLABEE", "MAPLE", "42",
                102, "CLARKS", "Clarks Originals",
                1, "UNIT-FSH", "Metro Fashion & Footwear",
                true, 1, "PT Mitra Mode Nusantara",
                "FOOTWEAR", "SEPATU", 10, 101, (short) 1,
                new BigDecimal("2899000.00"), "NONE", BigDecimal.ZERO, true, 1L
        );

        when(jdbcTemplate.queryForObject(anyString(), any(Class.class), any(Object[].class)))
                .thenReturn(2128L);
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of(row));
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.contains("SELECT partner_id FROM"),
                any(RowMapper.class),
                any(Object[].class)
        )).thenReturn(List.of());
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.contains("FROM user_unit"),
                any(RowMapper.class),
                any(Object[].class)
        )).thenReturn(List.of());

        mockMvc.perform(get("/api/admin/skus").param("page", "0").param("size", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(25))
                .andExpect(jsonPath("$.totalElements").value(2128))
                .andExpect(jsonPath("$.totalPages").value(86))
                .andExpect(jsonPath("$.content[0].skuId").value(1001))
                .andExpect(jsonPath("$.content[0].skuCode").value("SKU-001"))
                .andExpect(jsonPath("$.content[0].brandCode").value("CLARKS"))
                .andExpect(jsonPath("$.content[0].unitCode").value("UNIT-FSH"))
                .andExpect(jsonPath("$.content[0].isConsignment").value(true))
                .andExpect(jsonPath("$.content[0].partnerId").value(1))
                .andExpect(jsonPath("$.content[0].partnerName").value("PT Mitra Mode Nusantara"));
    }
}
