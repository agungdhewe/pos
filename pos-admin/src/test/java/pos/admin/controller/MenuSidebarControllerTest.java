package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.authentication.TestingAuthenticationToken;
import pos.admin.service.AuditLogService;

class MenuSidebarControllerTest {

    @Test
    @SuppressWarnings("unchecked")
    void updateMenuProtectsMandatoryAdminMenuAndValidatesIcon() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuditLogService auditLogService = mock(AuditLogService.class);

        when(jdbc.queryForList(anyString(), eq((short) 1))).thenReturn(List.of(Map.of(
                "menu_id", (short) 1,
                "menu_key", "dashboard",
                "is_admin_mandatory", true
        )));
        when(jdbc.query(eq("SELECT role_id FROM role WHERE UPPER(role_code) = 'ADMIN' ORDER BY role_id ASC"), any(RowMapper.class)))
                .thenReturn(List.of((short) 1));
        when(jdbc.query(eq("SELECT user_id FROM \"user\" WHERE LOWER(username) = LOWER(?)"), any(RowMapper.class), eq("admin")))
                .thenReturn(List.of(1L));

        MenuSidebarController controller = new MenuSidebarController(jdbc, auditLogService);
        var auth = new TestingAuthenticationToken("admin", "pw", "ROLE_ADMIN");

        ResponseEntity<?> badIcon = controller.updateMenu(
                (short) 1,
                new MenuSidebarController.MenuUpdateRequest("Dashboard", "invalid-icon", null, (short) 10, true, List.of((short) 1)),
                auth
        );
        assertEquals(HttpStatus.BAD_REQUEST, badIcon.getStatusCode());

        ResponseEntity<?> deactivateMandatory = controller.updateMenu(
                (short) 1,
                new MenuSidebarController.MenuUpdateRequest("Dashboard", "bi-speedometer2", null, (short) 10, false, List.of((short) 1)),
                auth
        );
        assertEquals(HttpStatus.BAD_REQUEST, deactivateMandatory.getStatusCode());

        ResponseEntity<?> removeAdminAccess = controller.updateMenu(
                (short) 1,
                new MenuSidebarController.MenuUpdateRequest("Dashboard", "bi-speedometer2", null, (short) 10, true, List.of((short) 2)),
                auth
        );
        assertEquals(HttpStatus.BAD_REQUEST, removeAdminAccess.getStatusCode());

        ResponseEntity<?> ok = controller.updateMenu(
                (short) 1,
                new MenuSidebarController.MenuUpdateRequest("Dashboard", "bi-speedometer2", null, (short) 10, true, List.of((short) 1, (short) 2)),
                auth
        );
        assertEquals(HttpStatus.OK, ok.getStatusCode());
        verify(auditLogService).recordWebAudit(eq(1L), eq("MENU_ITEM_UPDATED"), eq("menu_item"), eq("1"), anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void deleteGroupRejectsWhenMenusStillAssigned() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuditLogService auditLogService = mock(AuditLogService.class);

        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM menu_item WHERE group_id = ?"), eq(Long.class), eq((short) 2)))
                .thenReturn(3L);
        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM menu_item WHERE group_id = ?"), eq(Long.class), eq((short) 9)))
                .thenReturn(0L);
        when(jdbc.update(eq("DELETE FROM menu_group WHERE group_id = ?"), eq((short) 9))).thenReturn(1);
        when(jdbc.query(eq("SELECT user_id FROM \"user\" WHERE LOWER(username) = LOWER(?)"), any(RowMapper.class), eq("admin")))
                .thenReturn(List.of(1L));

        MenuSidebarController controller = new MenuSidebarController(jdbc, auditLogService);
        var auth = new TestingAuthenticationToken("admin", "pw", "ROLE_ADMIN");

        ResponseEntity<?> conflict = controller.deleteGroup((short) 2, auth);
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());

        ResponseEntity<?> deleted = controller.deleteGroup((short) 9, auth);
        assertEquals(HttpStatus.NO_CONTENT, deleted.getStatusCode());
        verify(auditLogService).recordWebAudit(eq(1L), eq("MENU_GROUP_DELETED"), eq("menu_group"), eq("9"), anyString());
    }
}
