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
@RequestMapping("/api/admin/sitetypes")
public class SitetypeController {

    private static final String BASE_SELECT_SQL = """
            SELECT
                st.sitetype_id,
                st.sitetype_name,
                COALESCE(sc.site_count, 0) AS total_sites
            FROM sitetype st
            LEFT JOIN (
                SELECT sitetype_id, COUNT(*) AS site_count
                FROM site
                GROUP BY sitetype_id
            ) sc ON sc.sitetype_id = st.sitetype_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public SitetypeController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<SitetypeDto> findAll(@RequestParam(required = false) String q) {
        List<Object> params = new ArrayList<>();
        String where = buildWhereClause(q, params);
        return queryRows(BASE_SELECT_SQL + where + " ORDER BY st.sitetype_id ASC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<SitetypeDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String where = buildWhereClause(q, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sitetype st" + where,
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

        List<SitetypeDto> rows = queryRows(
                BASE_SELECT_SQL + where + " ORDER BY st.sitetype_id ASC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{id}")
    public SitetypeDetailDto findById(@PathVariable Short id) {
        List<SitetypeDto> headers = queryRows(
                BASE_SELECT_SQL + " WHERE st.sitetype_id = ?",
                new Object[]{id}
        );
        if (headers.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tipe site tidak ditemukan");
        }
        SitetypeDto h = headers.getFirst();

        List<RelatedSiteDto> sites = jdbcTemplate.query("""
                SELECT
                    s.site_id,
                    s.site_code,
                    s.site_name,
                    s.sitegrade_id,
                    sg.sitegrade_name,
                    COALESCE(tc.term_count, 0) AS terminal_count,
                    s.is_active
                FROM site s
                JOIN sitegrade sg ON sg.sitegrade_id = s.sitegrade_id
                LEFT JOIN (
                    SELECT site_id, COUNT(*) AS term_count
                    FROM terminal
                    GROUP BY site_id
                ) tc ON tc.site_id = s.site_id
                WHERE s.sitetype_id = ?
                ORDER BY s.site_id ASC
                """,
                (rs, rowNum) -> new RelatedSiteDto(
                        rs.getInt("site_id"),
                        rs.getString("site_code"),
                        rs.getString("site_name"),
                        rs.getShort("sitegrade_id"),
                        rs.getString("sitegrade_name"),
                        rs.getLong("terminal_count"),
                        rs.getBoolean("is_active")
                ),
                id
        );

        return new SitetypeDetailDto(h.sitetypeId(), h.sitetypeName(), sites.size(), sites);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> save(@RequestBody SitetypeRequest req) {
        String name = req.sitetypeName() != null ? req.sitetypeName().trim() : "";
        if (name.isEmpty()) {
            return ResponseEntity.badRequest().body("Nama tipe site wajib diisi.");
        }
        if (name.length() > 30) {
            return ResponseEntity.badRequest().body("Nama tipe site maksimal 30 karakter.");
        }

        try {
            Short id = req.sitetypeId();
            if (id != null) {
                int updated = jdbcTemplate.update(
                        "UPDATE sitetype SET sitetype_name = ? WHERE sitetype_id = ?",
                        name, id
                );
                if (updated == 0) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sitetype ID tidak ditemukan");
                }
            } else {
                Short nextId = jdbcTemplate.queryForObject(
                        "SELECT GREATEST(nextval('sitetype_id_seq')::smallint, COALESCE((SELECT (MAX(sitetype_id) + 1)::smallint FROM sitetype), 1::smallint))",
                        Short.class
                );
                id = nextId != null ? nextId : (short) 1;
                jdbcTemplate.update(
                        "INSERT INTO sitetype (sitetype_id, sitetype_name) VALUES (?, ?)",
                        id, name
                );
            }
            return ResponseEntity.ok(new SitetypeDto(id, name, 0L));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Nama tipe site sudah digunakan.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Short id) {
        try {
            int deleted = jdbcTemplate.update("DELETE FROM sitetype WHERE sitetype_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tipe site tidak ditemukan");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Tipe site tidak dapat dihapus karena masih digunakan oleh data Site.");
        }
    }

    private String buildWhereClause(String q, List<Object> params) {
        if (q == null || q.isBlank()) {
            return "";
        }
        params.add("%" + q.trim() + "%");
        return " WHERE LOWER(st.sitetype_name) LIKE LOWER(?)";
    }

    private List<SitetypeDto> queryRows(String sql, Object[] args) {
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new SitetypeDto(
                        rs.getShort("sitetype_id"),
                        rs.getString("sitetype_name"),
                        rs.getLong("total_sites")
                ),
                args
        );
    }

    public record SitetypeDto(Short sitetypeId, String sitetypeName, long totalSites) {}

    public record RelatedSiteDto(
            Integer siteId,
            String siteCode,
            String siteName,
            Short sitegradeId,
            String sitegradeName,
            long terminalCount,
            boolean isActive
    ) {}

    public record SitetypeDetailDto(
            Short sitetypeId,
            String sitetypeName,
            long totalSites,
            List<RelatedSiteDto> sites
    ) {}

    public record SitetypeRequest(Short sitetypeId, String sitetypeName) {}
}
