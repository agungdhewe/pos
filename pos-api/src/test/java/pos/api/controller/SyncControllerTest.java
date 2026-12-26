package pos.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import pos.api.dto.SkuSyncItem;
import pos.api.dto.SkuSyncResponse;
import pos.api.service.SyncService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SyncController.class)
class SyncControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SyncService syncService;

    @Test
    void syncSkuReturnsDeltaItems() throws Exception {
        var item = new SkuSyncItem(
                1001L, false, "SKU-001", "Kopi Susu", "P01", "V01", "OPT01",
                1, true, 1, new BigDecimal("18000.00"), "NONE", BigDecimal.ZERO, true, 5L
        );
        when(syncService.getDeltaSkus(1, 0L, 500))
                .thenReturn(new SkuSyncResponse(List.of(item), 5L, false));

        mockMvc.perform(get("/api/v1/sync/sku")
                        .param("siteId", "1")
                        .param("sinceVersion", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].skuId").value(1001))
                .andExpect(jsonPath("$.items[0].isConsignment").value(true))
                .andExpect(jsonPath("$.items[0].partnerId").value(1))
                .andExpect(jsonPath("$.maxVersion").value(5))
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void syncShiftReturns201WhenCreatedAnd200WhenIdempotent() throws Exception {
        String payload = """
                {
                  "shiftId": 10001,
                  "siteId": 1,
                  "terminalId": 1,
                  "cashierId": 10,
                  "openedAt": "2026-12-18T08:00:00+07:00",
                  "openingCash": 500000.00,
                  "shiftStatus": "OPEN"
                }
                """;

        when(syncService.syncShift(any())).thenReturn(true).thenReturn(false);

        mockMvc.perform(post("/api/v1/sync/shifts")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/sync/shifts")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isOk());
    }

    @Test
    void syncTransactionReturns201WhenCreatedAnd200WhenIdempotent() throws Exception {
        String payload = """
                {
                  "txId": 900001,
                  "txNumber": "TX-001",
                  "siteId": 1,
                  "channelId": 1,
                  "terminalId": 1,
                  "shiftId": 10001,
                  "cashierId": 10,
                  "txstatusId": 1,
                  "txDate": "2026-12-18T09:00:00+07:00",
                  "grossAmount": 18000.00,
                  "discountAmount": 0.00,
                  "taxAmount": 0.00,
                  "netAmount": 18000.00,
                  "posVersion": "0.1.0",
                  "items": [
                    {
                      "txItemId": 9000011,
                      "skuId": 1001,
                      "skuCode": "SKU-001",
                      "skuName": "Kopi Susu",
                      "partnerId": 1,
                      "qty": 1.000,
                      "orisellprice": 18000.00,
                      "oridisctype": "NONE",
                      "oridiscvalue": 0.00,
                      "sellprice": 18000.00,
                      "disctype": "NONE",
                      "discvalue": 0.00,
                      "promoDiscount": 0.00,
                      "isTaxable": true,
                      "taxAmount": 0.00,
                      "subtotal": 18000.00
                    }
                  ],
                  "payments": [
                    {
                      "txPaymentId": 9000012,
                      "paymentmethodId": 1,
                      "amount": 18000.00,
                      "paidAt": "2026-12-18T09:00:05+07:00"
                    }
                  ]
                }
                """;

        when(syncService.syncTransaction(any())).thenReturn(true).thenReturn(false);

        mockMvc.perform(post("/api/v1/sync/transactions")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/sync/transactions")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isOk());
    }
}
