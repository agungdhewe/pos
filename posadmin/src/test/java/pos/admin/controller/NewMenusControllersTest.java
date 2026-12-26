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
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.dto.PageResponse;

class NewMenusControllersTest {

    @Test
    @SuppressWarnings("unchecked")
    void customerControllerValidatesGenderSavesFiltersAndReturnsDetail() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        CustomerController controller = new CustomerController(jdbc);

        // 1. Missing code/name rejected
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new CustomerController.CustomerSaveRequest(null, "", "Budi", "M", null, null, true)
        ).getStatusCode());

        // 2. Invalid gender rejected (only M or F allowed)
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new CustomerController.CustomerSaveRequest(null, "CUST-10", "Budi", "X", null, null, true)
        ).getStatusCode());

        // 3. Invalid email rejected
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new CustomerController.CustomerSaveRequest(null, "CUST-10", "Budi", "M", "08123", "invalid-email", true)
        ).getStatusCode());

        // 4. Valid M & F customer saved with auto-increment
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(7L, 8L);
        ResponseEntity<?> okMale = controller.save(new CustomerController.CustomerSaveRequest(
                null, "CUST-007", "Rudi Hartono", "m", "0812000111", "rudi@example.com", true
        ));
        assertEquals(HttpStatus.OK, okMale.getStatusCode());
        CustomerController.CustomerRowDto maleDto = (CustomerController.CustomerRowDto) okMale.getBody();
        assertEquals(7L, maleDto.customerId());
        assertEquals("M", maleDto.gender());

        ResponseEntity<?> okFemale = controller.save(new CustomerController.CustomerSaveRequest(
                null, "CUST-008", "Rina Permata", "F", "0812000222", "rina@example.com", true
        ));
        assertEquals(HttpStatus.OK, okFemale.getStatusCode());
        assertEquals("F", ((CustomerController.CustomerRowDto) okFemale.getBody()).gender());

        // 5. Detail & Pagination
        when(jdbc.query(anyString(), any(RowMapper.class), eq(2L)))
                .thenReturn(List.of(new CustomerController.CustomerRowDto(
                        2L, "CUST-001", "Budi Santoso", "M", "081234567890", "budi@example.com", true, 2L, BigDecimal.valueOf(4908100)
                )))
                .thenReturn(List.of(new CustomerController.CustomerTxDto(
                        10001L, "JKT01-T01-20261217-0001", "JKT01", "T01", "2026-12-17T11:15:00", "PAID", BigDecimal.valueOf(2299000)
                )));

        CustomerController.CustomerDetailDto detail = controller.findById(2L);
        assertEquals("M", detail.gender());
        assertEquals(1, detail.recentTransactions().size());

        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(6L);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
        PageResponse<CustomerController.CustomerRowDto> page = controller.findPaged("budi", "M", true, 0, 15);
        assertEquals(6L, page.totalElements());
    }

    @Test
    @SuppressWarnings("unchecked")
    void paymentMethodControllerValidatesSavesAndReturnsDetail() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        PaymentMethodController controller = new PaymentMethodController(jdbc);

        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new PaymentMethodController.PaymentMethodSaveRequest(null, "", "EDC BRI", true)
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new PaymentMethodController.PaymentMethodSaveRequest(null, "P".repeat(21), "EDC BRI", true)
        ).getStatusCode());

        when(jdbc.queryForObject(anyString(), eq(Short.class))).thenReturn((short) 6);
        ResponseEntity<?> created = controller.save(new PaymentMethodController.PaymentMethodSaveRequest(
                null, "edc_bri", "Kartu Debit/Kredit BRI", true
        ));
        assertEquals(HttpStatus.OK, created.getStatusCode());
        PaymentMethodController.PaymentMethodRowDto saved = (PaymentMethodController.PaymentMethodRowDto) created.getBody();
        assertEquals((short) 6, saved.paymentmethodId());
        assertEquals("EDC_BRI", saved.paymentmethodCode());

        when(jdbc.query(anyString(), any(RowMapper.class), eq((short) 2)))
                .thenReturn(List.of(new PaymentMethodController.PaymentMethodRowDto(
                        (short) 2, "EDC_BCA", "Kartu Debit/Kredit BCA", true, 9L, 4L, BigDecimal.valueOf(22853700)
                )))
                .thenReturn(List.of(new PaymentMethodController.RelatedDeviceDto(
                        1, "EDC-JKT01-01", "EDC BCA Kasir 1 JKT01", 1, "JKT01", "Metro Pondok Indah Mall", true
                )));

        PaymentMethodController.PaymentMethodDetailDto detail = controller.findById((short) 2);
        assertEquals("EDC_BCA", detail.paymentmethodCode());
        assertEquals(1, detail.devices().size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void deviceControllerValidatesSavesFiltersAndReturnsDetail() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        DeviceController controller = new DeviceController(jdbc);

        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new DeviceController.DeviceSaveRequest(null, "EDC-01", "EDC 1", null, (short) 2, true)
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new DeviceController.DeviceSaveRequest(null, "EDC-01", "EDC 1", 1, null, true)
        ).getStatusCode());

        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(17);
        ResponseEntity<?> created = controller.save(new DeviceController.DeviceSaveRequest(
                null, "EDC-JKT01-03", "EDC BRI Kasir 1 JKT01", 1, (short) 2, true
        ));
        assertEquals(HttpStatus.OK, created.getStatusCode());
        assertEquals(17, ((DeviceController.DeviceSavedDto) created.getBody()).deviceId());

        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
        assertThrows(ResponseStatusException.class, () -> controller.findById(999));

        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(16L);
        PageResponse<DeviceController.DeviceRowDto> page = controller.findPaged("EDC", 1, (short) 2, true, 0, 10);
        assertEquals(16L, page.totalElements());
        assertEquals(2, page.totalPages());
    }

    @Test
    @SuppressWarnings("unchecked")
    void shiftControllerFiltersPaginatesAndReturnsDetail() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ShiftController controller = new ShiftController(jdbc);

        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(6L);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
        PageResponse<ShiftController.ShiftRowDto> page = controller.findPaged("kasir", 1, (short) 1, "OPEN", null, null, 0, 15);
        assertEquals(6L, page.totalElements());

        ShiftController.ShiftRowDto sampleShift = new ShiftController.ShiftRowDto(
                1L, 1, "JKT01", "Metro Pondok Indah Mall", (short) 1, "T01", "Kasir Utama 1",
                3L, "kasir01", "Kasir Pondok Indah",
                "2026-12-26T09:00:00", "2026-12-26T17:00:00",
                BigDecimal.valueOf(500000), BigDecimal.valueOf(2799000),
                1L, BigDecimal.valueOf(2299000), BigDecimal.valueOf(2299000),
                BigDecimal.valueOf(2799000), BigDecimal.ZERO, "CLOSED"
        );
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1L)))
                .thenReturn(List.of(sampleShift))
                .thenReturn(List.of(new ShiftController.ShiftPaymentSummaryDto("CASH", "Tunai", 1L, BigDecimal.valueOf(2299000))))
                .thenReturn(List.of(new ShiftController.ShiftTxDto(10001L, "JKT01-T01-20261217-0001", "2026-12-17T11:15:00", "Budi Santoso", "PAID", BigDecimal.valueOf(2299000))));

        ShiftController.ShiftDetailDto detail = controller.findById(1L);
        assertEquals("CLOSED", detail.shiftStatus());
        assertEquals(BigDecimal.ZERO, detail.variance());
        assertEquals(1, detail.paymentBreakdown().size());
        assertEquals(1, detail.transactions().size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void binsetControllerValidatesBinDigitsUniquenessSavesAndReturnsDetail() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        BinsetController controller = new BinsetController(jdbc);

        // 1. Blank name or > 60 chars rejected
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new BinsetController.BinsetSaveRequest(null, "  ", true, List.of("455633"))
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new BinsetController.BinsetSaveRequest(null, "B".repeat(61), true, List.of("455633"))
        ).getStatusCode());

        // 2. Empty BIN list rejected
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new BinsetController.BinsetSaveRequest(null, "BCA Visa", true, List.of())
        ).getStatusCode());

        // 3. Invalid BIN (< 4 digits, > 8 digits, or non-digit) rejected
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new BinsetController.BinsetSaveRequest(null, "BCA Visa", true, List.of("123"))
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new BinsetController.BinsetSaveRequest(null, "BCA Visa", true, List.of("123456789"))
        ).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new BinsetController.BinsetSaveRequest(null, "BCA Visa", true, List.of("4556AB"))
        ).getStatusCode());

        // 4. Duplicate BIN within the same binset rejected
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(
                new BinsetController.BinsetSaveRequest(null, "BCA Visa", true, List.of("455633", "455633"))
        ).getStatusCode());

        // 5. Valid 4-8 digit BINs saved with auto-increment
        when(jdbc.queryForObject(anyString(), eq(Short.class))).thenReturn((short) 7);
        ResponseEntity<?> created = controller.save(new BinsetController.BinsetSaveRequest(
                null, "CIMB Niaga Credit Card", true, List.of("5421", "45563301", "414931")
        ));
        assertEquals(HttpStatus.OK, created.getStatusCode());
        BinsetController.BinsetRowDto saved = (BinsetController.BinsetRowDto) created.getBody();
        assertEquals((short) 7, saved.binsetId());
        assertEquals(3L, saved.totalBins());
        assertEquals(List.of("414931", "45563301", "5421"), saved.bins());
        verify(jdbc).update("INSERT INTO bin (binset_id, bin_number) VALUES (?, ?)", (short) 7, "414931");
        verify(jdbc).update("INSERT INTO bin (binset_id, bin_number) VALUES (?, ?)", (short) 7, "45563301");
        verify(jdbc).update("INSERT INTO bin (binset_id, bin_number) VALUES (?, ?)", (short) 7, "5421");

        // 6. Detail & Pagination
        when(jdbc.query(anyString(), any(RowMapper.class), eq((short) 1)))
                .thenReturn(List.of(new BinsetController.BinsetHeaderRow((short) 1, "BCA Credit Card", true)))
                .thenReturn(List.of("455633", "542168"));
        BinsetController.BinsetRowDto detail = controller.findById((short) 1);
        assertEquals("BCA Credit Card", detail.binsetName());
        assertEquals(2L, detail.totalBins());

        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(6L);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of(new BinsetController.BinsetHeaderRow((short) 1, "BCA Credit Card", true)));
        when(jdbc.query(anyString(), any(RowMapper.class)))
                .thenReturn(List.of(new BinsetController.BinItemRow((short) 1, "455633")));
        PageResponse<BinsetController.BinsetRowDto> page = controller.findPaged("4556", true, 0, 15);
        assertEquals(6L, page.totalElements());
        assertEquals(1, page.content().size());
        assertEquals(List.of("455633"), page.content().getFirst().bins());
    }
}
