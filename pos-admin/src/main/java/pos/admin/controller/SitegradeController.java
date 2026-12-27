package pos.admin.controller;

import java.util.ArrayList;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.dto.PageResponse;

@RestController
@RequestMapping("/api/admin/sitegrades")
public class SitegradeController {

    private static final String BASE_SELECT_SQL = """
            SELECT
                sg.sitegrade_id,
                sg.sitegrade_name,
                COALESCE(sc.site_count, 0) AS total_sites
            FROM sitegrade sg
            LEFT JOIN (
                SELECT sitegrade_id, COUNT(*) AS site_count
                FROM site
                GROUP BY sitegrade_id
            ) sc ON sc.sitegrade_id = sg.sitegrade_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public SitegradeController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<SitegradeDto> findAll(@RequestParam(required = false) String q) {
        List<Object> params = new ArrayList<>();
        String where = buildWhereClause(q, params);
        return queryRows(BASE_SELECT_SQL + where + " ORDER BY sg.sitegrade_id ASC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<SitegradeDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String where = buildWhereClause(q, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sitegrade sg" + where,
                Long.class,
                filterParams.toArray()
        );
        long totalElements = countRes != null ? countRes : 0L;
        int totalPages = PageResponse.calcTotalPages(totalElements, safeSize);
        int safePage = PageResponse.clampPage(page, totalPages);
        long offset = (long) safePage * safeSize;

        List<Object> dataParams = new ArrayList<>(filterParams);
        dataParams.add(safeSize);
        dataParams.add(offset);

        List<SitegradeDto> rows = queryRows(
                BASE_SELECT_SQL + where + " ORDER BY sg.sitegrade_id ASC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{id}")
    public SitegradeDetailDto findById(@PathVariable Short id) {
        List<SitegradeDto> headers = queryRows(
                BASE_SELECT_SQL + " WHERE sg.sitegrade_id = ?",
                new Object[]{id}
        );
        if (headers.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Grade site tidak ditemukan");
        }
        SitegradeDto h = headers.getFirst();

        List<RelatedSiteDto> sites = jdbcTemplate.query("""
                SELECT
                    s.site_id,
                    s.site_code,
                    s.site_name,
                    s.sitetype_id,
                    st.sitetype_name,
                    COALESCE(tc.term_count, 0) AS terminal_count,
                    s.is_active
                FROM site s
                JOIN sitetype st ON st.sitetype_id = s.sitetype_id
                LEFT JOIN (
                    SELECT site_id, COUNT(*) AS term_count
                    FROM terminal
                    GROUP BY site_id
                ) tc ON tc.site_id = s.site_id
                WHERE s.sitegrade_id = ?
                ORDER BY s.site_id ASC
                """,
                (rs, rowNum) -> new RelatedSiteDto(
                        rs.getInt("site_id"),
                        rs.getString("site_code"),
                        rs.getString("site_name"),
                        rs.getShort("sitetype_id"),
                        rs.getString("sitetype_name"),
                        rs.getLong("terminal_count"),
                        rs.getBoolean("is_active")
                ),
                id
        );

        return new SitegradeDetailDto(h.sitegradeId(), h.sitegradeName(), sites.size(), sites);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> save(@RequestBody SitegradeRequest req) {
        String name = req.sitegradeName() != null ? req.sitegradeName().trim() : "";
        if (name.isEmpty()) {
            return ResponseEntity.badRequest().body("Nama grade site wajib diisi.");
        }
        if (name.length() > 30) {
            return ResponseEntity.badRequest().body("Nama grade site maksimal 30 karakter.");
        }

        try {
            Short id = req.sitegradeId();
            if (id != null) {
                int updated = jdbcTemplate.update(
                        "UPDATE sitegrade SET sitegrade_name = ? WHERE sitegrade_id = ?",
                        name, id
                );
                if (updated == 0) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sitegrade ID tidak ditemukan");
                }
            } else {
                Short nextId = jdbcTemplate.queryForObject(
                        "SELECT GREATEST(nextval('sitegrade_id_seq')::smallint, COALESCE((SELECT (MAX(sitegrade_id) + 1)::smallint FROM sitegrade), 1::smallint))",
                        Short.class
                );
                id = nextId != null ? nextId : (short) 1;
                jdbcTemplate.update(
                        "INSERT INTO sitegrade (sitegrade_id, sitegrade_name) VALUES (?, ?)",
                        id, name
                );
            }
            return ResponseEntity.ok(new SitegradeDto(id, name, 0L));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Nama grade site sudah digunakan.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Short id) {
        try {
            int deleted = jdbcTemplate.update("DELETE FROM sitegrade WHERE sitegrade_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Grade site tidak ditemukan");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Grade site tidak dapat dihapus karena masih digunakan oleh data Site.");
        }
    }

    private String buildWhereClause(String q, List<Object> params) {
        if (q == null || q.isBlank()) {
            return "";
        }
        params.add("%" + q.trim() + "%");
        return " WHERE LOWER(sg.sitegrade_name) LIKE LOWER(?)";
    }

    private List<SitegradeDto> queryRows(String sql, Object[] args) {
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new SitegradeDto(
                        rs.getShort("sitegrade_id"),
                        rs.getString("sitegrade_name"),
                        rs.getLong("total_sites")
                ),
                args
        );
    }

    public record SitegradeDto(Short sitegradeId, String sitegradeName, long totalSites) {}

    public record RelatedSiteDto(
            Integer siteId,
            String siteCode,
            String siteName,
            Short sitetypeId,
            String sitetypeName,
            long terminalCount,
            boolean isActive
    ) {}

    public record SitegradeDetailDto(
            Short sitegradeId,
            String sitegradeName,
            long totalSites,
            List<RelatedSiteDto> sites
    ) {}

    public record SitegradeRequest(Short sitegradeId, String sitegradeName) {}
}
