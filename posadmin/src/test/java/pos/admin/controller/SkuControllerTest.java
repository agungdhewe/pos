package pos.admin.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import pos.admin.entity.SkuEntity;
import pos.admin.repository.SkuRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SkuController.class)
class SkuControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SkuRepository skuRepository;

    @Test
    @WithMockUser(roles = "ADMIN")
    void findAllReturnsSkus() throws Exception {
        SkuEntity sku = new SkuEntity();
        sku.setSkuId(1001L);
        sku.setSkuCode("SKU-001");
        sku.setSkuName("Kopi Susu");
        sku.setSellprice(new BigDecimal("18000.00"));

        when(skuRepository.findAll()).thenReturn(List.of(sku));

        mockMvc.perform(get("/api/admin/skus"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].skuId").value(1001))
                .andExpect(jsonPath("$[0].skuCode").value("SKU-001"));
    }
}
