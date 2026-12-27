package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

class GroupCategorySeasonControllersTest {

    @Test
    @SuppressWarnings("unchecked")
    void groupControllerValidatesCreateUpdateAndDeleteConflict() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        GroupController controller = new GroupController(jdbc);

        assertEquals(HttpStatus.BAD_REQUEST, controller.save(new GroupController.GroupSaveRequest(null, "  ", null)).getStatusCode());

        when(jdbc.queryForObject(anyString(), eq(Long.class), eq("APPAREL"))).thenReturn(0L);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(10L);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of(new GroupController.GroupDto(10, "APPAREL", "Pakaian", 0L, 0L)));

        ResponseEntity<?> created = controller.save(new GroupController.GroupSaveRequest(null, "APPAREL", "Pakaian"));
        assertEquals(HttpStatus.OK, created.getStatusCode());
        verify(jdbc).update("INSERT INTO gro (gro_id, gro_name, gro_descr) VALUES (?, ?, ?)", 10, "APPAREL", "Pakaian");

        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM gro WHERE gro_id = ?"), eq(Long.class), eq(10))).thenReturn(1L);
        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM ctg WHERE gro_id = ?"), eq(Long.class), eq(10))).thenReturn(2L);
        assertEquals(HttpStatus.CONFLICT, controller.delete(10).getStatusCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void categoryControllerRequiresGroupAndValidatesDuplicates() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        CategoryController controller = new CategoryController(jdbc);

        assertEquals(HttpStatus.BAD_REQUEST, controller.save(new CategoryController.CategorySaveRequest(
                null, "SEPATU", "Sepatu", null, null, true
        )).getStatusCode());

        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM gro WHERE gro_id = ?"), eq(Long.class), eq(1))).thenReturn(1L);
        when(jdbc.queryForObject(anyString(), eq(Long.class), eq("SEPATU"), eq("Sepatu"))).thenReturn(0L);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(5L);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of(new CategoryController.CategoryDto(5, "SEPATU", "Sepatu", null, 1, "FOOTWEAR", true, 0L)));

        ResponseEntity<?> res = controller.save(new CategoryController.CategorySaveRequest(
                null, " sepatu ", "Sepatu", "", 1, true
        ));
        assertEquals(HttpStatus.OK, res.getStatusCode());
        verify(jdbc).update(
                "INSERT INTO ctg (ctg_id, ctg_code, ctg_name, ctg_descr, gro_id, is_active) VALUES (?, ?, ?, ?, ?, ?)",
                5, "SEPATU", "Sepatu", null, 1, true
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void seasonControllerEnforces3DigitIdAndCodeConsistency() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        SeasonController controller = new SeasonController(jdbc);

        // Invalid seagroup
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(new SeasonController.SeasonSaveRequest(
                null, null, "Summer 25", (short) 2025, "XX", true, false
        )).getStatusCode());

        // Mismatched sea_id (expected 251 for 2025 + SS)
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(new SeasonController.SeasonSaveRequest(
                (short) 252, "SS25", "Spring Summer 2025", (short) 2025, "SS", true, false
        )).getStatusCode());

        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM sea WHERE sea_id = ?"), eq(Long.class), eq((short) 251))).thenReturn(0L);
        when(jdbc.queryForObject(anyString(), eq(Long.class), eq("SS25"), eq("Spring Summer 2025"))).thenReturn(0L);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of(new SeasonController.SeasonDto((short) 251, "SS25", "Spring Summer 2025", (short) 2025, "SS", true, 0L)));

        ResponseEntity<?> res = controller.save(new SeasonController.SeasonSaveRequest(
                null, null, "Spring Summer 2025", (short) 2025, "SS", true, false
        ));
        assertEquals(HttpStatus.OK, res.getStatusCode());
        verify(jdbc).update(
                "INSERT INTO sea (sea_id, sea_code, sea_name, sea_year, seagroup, is_active) VALUES (?, ?, ?, ?, ?, ?)",
                (short) 251, "SS25", "Spring Summer 2025", (short) 2025, "SS", true
        );
    }
}
