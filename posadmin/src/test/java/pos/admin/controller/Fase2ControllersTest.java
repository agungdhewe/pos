package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

class Fase2ControllersTest {

    @Test
    @SuppressWarnings("unchecked")
    void branchPriceFindAllReturnsMappedRows() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of());
        BranchPriceController controller = new BranchPriceController(jdbc);
        assertEquals(0, controller.findAll(1, null).size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void reportSummaryAndCsvExportWork() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
        when(jdbc.query(anyString(), any(RowMapper.class))).thenReturn(List.of());

        ReportController controller = new ReportController(jdbc);
        ReportController.ReportSummaryDto summary = controller.summary(null, null);
        assertEquals(0, summary.bySite().size());

        ResponseEntity<byte[]> csv = controller.exportSalesCsv(null, null);
        String body = new String(csv.getBody() != null ? csv.getBody() : new byte[0], StandardCharsets.UTF_8);
        assertTrue(body.startsWith("tx_number,site_code,terminal_code"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void auditLogFindAllReturnsMappedRows() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of());
        AuditLogController controller = new AuditLogController(jdbc);
        assertEquals(0, controller.findAll(1, "VOID").size());
    }
}
