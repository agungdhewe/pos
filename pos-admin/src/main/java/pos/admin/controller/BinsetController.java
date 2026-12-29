package pos.admin.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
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
@RequestMapping("/api/admin/binsets")
public class BinsetController {

    private static final Pattern BIN_NUMBER_PATTERN = Pattern.compile("^[0-9]{4,8}$");

    private static final String BASE_HEADER_SQL = """
            SELECT
                bs.binset_id,
                bs.binset_name,
                bs.is_active
            FROM binset bs
            WHERE 1=1
            """;

    private final JdbcTemplate jdbcTemplate;

    public BinsetController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<BinsetRowDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, isActive, params);
        List<BinsetHeaderRow> headers = queryHeaders(
                BASE_HEADER_SQL + filterSql + " ORDER BY bs.binset_id ASC",
                params.toArray()
        );
        return attachBins(headers);
    }

    @GetMapping(params = "page")
    public PageResponse<BinsetRowDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM binset bs WHERE 1=1" + filterSql,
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

        List<BinsetHeaderRow> headers = queryHeaders(
                BASE_HEADER_SQL + filterSql + " ORDER BY bs.binset_id ASC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(attachBins(headers), safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{id}")
    public BinsetRowDto findById(@PathVariable Short id) {
        List<BinsetHeaderRow> headers = queryHeaders(
                BASE_HEADER_SQL + " AND bs.binset_id = ?",
                new Object[]{id}
        );
        if (headers.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Binset tidak ditemukan");
        }
        BinsetHeaderRow h = headers.getFirst();
        List<String> bins = jdbcTemplate.query(
                "SELECT bin_number FROM bin WHERE binset_id = ? ORDER BY bin_number ASC",
                (rs, rowNum) -> rs.getString("bin_number"),
                id
        );
        Map<String, List<BinSetRef>> refsByBin = loadBinCrossRefs();
        List<BinCrossRefDto> binDetails = toBinDetails(id, bins, refsByBin);
        return new BinsetRowDto(h.binsetId(), h.binsetName(), h.isActive(), bins.size(), bins, binDetails);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> save(@RequestBody BinsetSaveRequest req) {
        String name = req.binsetName() != null ? req.binsetName().trim() : "";
        if (name.isEmpty()) {
            return ResponseEntity.badRequest().body("Nama binset wajib diisi.");
        }
        if (name.length() > 60) {
            return ResponseEntity.badRequest().body("Nama binset maksimal 60 karakter.");
        }

        List<String> rawBins = req.bins() != null ? req.bins() : List.of();
        Set<String> uniqueBins = new LinkedHashSet<>();
        for (String rawBin : rawBins) {
            if (rawBin == null || rawBin.isBlank()) {
                continue;
            }
            String cleanBin = rawBin.trim();
            if (!BIN_NUMBER_PATTERN.matcher(cleanBin).matches()) {
                return ResponseEntity.badRequest()
                        .body("Kode BIN '" + cleanBin + "' tidak valid. Kode BIN harus berupa 4 sampai 8 digit angka.");
            }
            if (!uniqueBins.add(cleanBin)) {
                return ResponseEntity.badRequest()
                        .body("Kode BIN '" + cleanBin + "' duplikat di dalam binset ini.");
            }
        }
        if (uniqueBins.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body("Minimal 1 kode BIN (4 sampai 8 digit angka) wajib ditambahkan pada binset.");
        }

        boolean active = req.isActive() == null || req.isActive();

        try {
            Short id = req.binsetId();
            if (id != null) {
                int updated = jdbcTemplate.update("""
                        UPDATE binset
                        SET binset_name = ?,
                            is_active   = ?
                        WHERE binset_id = ?
                        """, name, active, id);
                if (updated == 0) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Binset ID tidak ditemukan");
                }
            } else {
                Short nextId = jdbcTemplate.queryForObject(
                        "SELECT GREATEST(nextval('binset_id_seq')::smallint, COALESCE((SELECT (MAX(binset_id) + 1)::smallint FROM binset), 1::smallint))",
                        Short.class
                );
                id = nextId != null ? nextId : (short) 1;
                jdbcTemplate.update("""
                        INSERT INTO binset (binset_id, binset_name, is_active)
                        VALUES (?, ?, ?)
                        """, id, name, active);
            }

            jdbcTemplate.update("DELETE FROM bin WHERE binset_id = ?", id);
            List<String> sortedBins = uniqueBins.stream().sorted().toList();
            for (String binNumber : sortedBins) {
                jdbcTemplate.update(
                        "INSERT INTO bin (binset_id, bin_number) VALUES (?, ?)",
                        id, binNumber
                );
            }

            Map<String, List<BinSetRef>> refsByBin = loadBinCrossRefs();
            return ResponseEntity.ok(new BinsetRowDto(id, name, active, sortedBins.size(), sortedBins, toBinDetails(id, sortedBins, refsByBin)));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Nama binset sudah digunakan.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<String> delete(@PathVariable Short id) {
        Long pmRefCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM paymentmethod_binset WHERE binset_id = ?",
                Long.class,
                id
        );
        if (pmRefCount != null && pmRefCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("BIN Set tidak dapat dihapus karena masih terpasang pada " + pmRefCount + " Metode Pembayaran.");
        }

        List<Map<String, Object>> excludeConflicts = jdbcTemplate.queryForList("""
                SELECT DISTINCT peb.bin_number, pp.promopayment_code
                FROM bin b
                JOIN promopayment_exclude_bin peb ON peb.bin_number = b.bin_number
                JOIN promopayment pp ON pp.promopayment_id = peb.promopayment_id
                WHERE b.binset_id = ?
                  AND pp.is_active = TRUE
                  AND pp.approval_status <> 'REJECTED'
                LIMIT 1
                """, id);
        if (!excludeConflicts.isEmpty()) {
            Map<String, Object> c = excludeConflicts.getFirst();
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("BIN Set tidak dapat dihapus karena BIN " + c.get("bin_number")
                            + " masih dirujuk oleh Promo Payment aktif (" + c.get("promopayment_code") + ").");
        }

        try {
            int deleted = jdbcTemplate.update("DELETE FROM binset WHERE binset_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Binset tidak ditemukan");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Binset tidak dapat dihapus karena masih direferensikan oleh data lain. Silakan nonaktifkan binset.");
        }
    }

    private String buildFilterSql(String q, Boolean isActive, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            sql.append("""
                     AND (
                        LOWER(bs.binset_name) LIKE LOWER(?)
                        OR EXISTS (
                            SELECT 1 FROM bin b
                            WHERE b.binset_id = bs.binset_id
                              AND b.bin_number LIKE ?
                        )
                     )
                    """);
            params.add(kw);
            params.add(kw);
        }
        if (isActive != null) {
            sql.append(" AND bs.is_active = ?");
            params.add(isActive);
        }
        return sql.toString();
    }

    private List<BinsetHeaderRow> queryHeaders(String sql, Object[] args) {
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new BinsetHeaderRow(
                        rs.getShort("binset_id"),
                        rs.getString("binset_name"),
                        rs.getBoolean("is_active")
                ),
                args
        );
    }

    private List<BinsetRowDto> attachBins(List<BinsetHeaderRow> headers) {
        if (headers.isEmpty()) {
            return List.of();
        }
        Map<Short, List<String>> binsBySet = new HashMap<>();
        List<BinItemRow> allBins = jdbcTemplate.query(
                "SELECT binset_id, bin_number FROM bin ORDER BY binset_id ASC, bin_number ASC",
                (rs, rowNum) -> new BinItemRow(rs.getShort("binset_id"), rs.getString("bin_number"))
        );
        for (BinItemRow item : allBins) {
            binsBySet.computeIfAbsent(item.binsetId(), k -> new ArrayList<>()).add(item.binNumber());
        }
        Map<String, List<BinSetRef>> refsByBin = loadBinCrossRefs();
        return headers.stream()
                .map(h -> {
                    List<String> bins = binsBySet.getOrDefault(h.binsetId(), List.of());
                    return new BinsetRowDto(
                            h.binsetId(),
                            h.binsetName(),
                            h.isActive(),
                            bins.size(),
                            bins,
                            toBinDetails(h.binsetId(), bins, refsByBin)
                    );
                })
                .toList();
    }

    private Map<String, List<BinSetRef>> loadBinCrossRefs() {
        Map<String, List<BinSetRef>> map = new HashMap<>();
        jdbcTemplate.query(
                """
                SELECT b.bin_number, bs.binset_id, bs.binset_name
                FROM bin b
                JOIN binset bs ON bs.binset_id = b.binset_id
                ORDER BY bs.binset_id ASC
                """,
                rs -> {
                    map.computeIfAbsent(rs.getString("bin_number"), k -> new ArrayList<>())
                            .add(new BinSetRef(rs.getShort("binset_id"), rs.getString("binset_name")));
                }
        );
        return map;
    }

    private static List<BinCrossRefDto> toBinDetails(
            Short currentBinsetId,
            List<String> bins,
            Map<String, List<BinSetRef>> refsByBin
    ) {
        return bins.stream()
                .map(binNum -> {
                    List<BinSetRef> refs = refsByBin.getOrDefault(binNum, List.of());
                    int count = Math.max(1, refs.size());
                    List<String> others = refs.stream()
                            .filter(r -> !r.binsetId().equals(currentBinsetId))
                            .map(BinSetRef::binsetName)
                            .toList();
                    return new BinCrossRefDto(binNum, count, others);
                })
                .toList();
    }

    public record BinSetRef(Short binsetId, String binsetName) {}

    public record BinCrossRefDto(String binNumber, int binsetCount, List<String> otherBinsetNames) {}

    public record BinsetHeaderRow(Short binsetId, String binsetName, boolean isActive) {}

    public record BinItemRow(Short binsetId, String binNumber) {}

    public record BinsetRowDto(
            Short binsetId,
            String binsetName,
            boolean isActive,
            long totalBins,
            List<String> bins,
            List<BinCrossRefDto> binDetails
    ) {}

    public record BinsetSaveRequest(
            Short binsetId,
            String binsetName,
            Boolean isActive,
            List<String> bins
    ) {}
}
