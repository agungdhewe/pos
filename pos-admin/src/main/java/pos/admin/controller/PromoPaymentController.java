package pos.admin.controller;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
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
import pos.admin.service.AuditLogService;

@RestController
@RequestMapping("/api/admin/promopayments")
@PreAuthorize("hasAnyRole('ADMIN', 'MARKETING', 'MANAGER')")
public class PromoPaymentController {

    private static final Pattern BIN_PATTERN = Pattern.compile("^[0-9]{4,8}$");
    private static final Set<String> LOCKED_STATUSES = Set.of("REQUESTED", "APPROVED", "REJECTED");

    private static final String BASE_LIST_SQL = """
            SELECT
                pp.promopayment_id,
                pp.promopayment_code,
                pp.promopayment_name,
                pp.paymentmethod_id,
                pm.paymentmethod_code,
                pm.paymentmethod_name,
                pp.is_always,
                pp.start_date,
                pp.end_date,
                pp.valid_days,
                pp.valid_time_from,
                pp.valid_time_to,
                pp.allow_split_payment,
                pp.discount_type,
                pp.discount_value,
                pp.max_discount_amount,
                pp.min_payment_amount,
                pp.max_item_discount_pct,
                pp.cost_bearer,
                pp.company_share_pct,
                pp.partner_share_pct,
                pp.bank_share_pct,
                pp.funding_bank_note,
                pp.approval_status,
                pp.created_by,
                pp.requested_by,
                req_u.username AS requested_by_name,
                pp.requested_at,
                pp.approved_by,
                app_u.username AS approved_by_name,
                pp.approved_at,
                pp.approval_note,
                pp.sync_version,
                pp.is_active,
                COALESCE(eb.bin_count, 0) AS exclude_bin_count,
                COALESCE(br.brand_count, 0) AS brand_count,
                COALESCE(st.site_count, 0) AS site_count
            FROM promopayment pp
            JOIN paymentmethod pm ON pm.paymentmethod_id = pp.paymentmethod_id
            LEFT JOIN "user" req_u ON req_u.user_id = pp.requested_by
            LEFT JOIN "user" app_u ON app_u.user_id = pp.approved_by
            LEFT JOIN (SELECT promopayment_id, COUNT(*) AS bin_count FROM promopayment_exclude_bin GROUP BY promopayment_id) eb
                ON eb.promopayment_id = pp.promopayment_id
            LEFT JOIN (SELECT promopayment_id, COUNT(*) AS brand_count FROM promopayment_brand GROUP BY promopayment_id) br
                ON br.promopayment_id = pp.promopayment_id
            LEFT JOIN (SELECT promopayment_id, COUNT(*) AS site_count FROM promopayment_site GROUP BY promopayment_id) st
                ON st.promopayment_id = pp.promopayment_id
            WHERE 1=1
            """;

    private final JdbcTemplate jdbcTemplate;
    private final AuditLogService auditLogService;

    public PromoPaymentController(JdbcTemplate jdbcTemplate, AuditLogService auditLogService) {
        this.jdbcTemplate = jdbcTemplate;
        this.auditLogService = auditLogService;
    }

    @GetMapping
    public List<PromoPaymentRowDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Short paymentmethodId,
            @RequestParam(required = false) Boolean isAlways,
            @RequestParam(required = false) String scheduleStatus,
            @RequestParam(required = false) String approvalStatus,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, paymentmethodId, isAlways, scheduleStatus, approvalStatus, isActive, params);
        return queryRows(BASE_LIST_SQL + filterSql + " ORDER BY pp.promopayment_id DESC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<PromoPaymentRowDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Short paymentmethodId,
            @RequestParam(required = false) Boolean isAlways,
            @RequestParam(required = false) String scheduleStatus,
            @RequestParam(required = false) String approvalStatus,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, paymentmethodId, isAlways, scheduleStatus, approvalStatus, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM promopayment pp WHERE 1=1" + filterSql,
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

        List<PromoPaymentRowDto> rows = queryRows(
                BASE_LIST_SQL + filterSql + " ORDER BY pp.promopayment_id DESC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{id}/details")
    public PromoPaymentDetailDto getDetails(@PathVariable Long id) {
        List<PromoPaymentRowDto> rows = queryRows(BASE_LIST_SQL + " AND pp.promopayment_id = ?", new Object[]{id});
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo payment tidak ditemukan.");
        }
        PromoPaymentRowDto header = rows.getFirst();

        List<String> excludeBins = jdbcTemplate.query(
                "SELECT bin_number FROM promopayment_exclude_bin WHERE promopayment_id = ? ORDER BY bin_number ASC",
                (rs, r) -> rs.getString("bin_number"),
                id
        );

        List<PromoPaymentBrandDto> brands = jdbcTemplate.query(
                """
                SELECT
                    pb.promopayment_brand_id,
                    pb.brand_id,
                    b.brand_code,
                    b.brand_name,
                    pb.cost_bearer,
                    pb.company_share_pct,
                    pb.partner_share_pct,
                    pb.bank_share_pct
                FROM promopayment_brand pb
                JOIN brand b ON b.brand_id = pb.brand_id
                WHERE pb.promopayment_id = ?
                ORDER BY b.brand_code ASC
                """,
                (rs, r) -> new PromoPaymentBrandDto(
                        rs.getLong("promopayment_brand_id"),
                        rs.getInt("brand_id"),
                        rs.getString("brand_code"),
                        rs.getString("brand_name"),
                        rs.getString("cost_bearer"),
                        rs.getBigDecimal("company_share_pct"),
                        rs.getBigDecimal("partner_share_pct"),
                        rs.getBigDecimal("bank_share_pct")
                ),
                id
        );

        List<PromoPaymentSiteDto> sites = jdbcTemplate.query(
                """
                SELECT ps.site_id, s.site_code, s.site_name
                FROM promopayment_site ps
                JOIN site s ON s.site_id = ps.site_id
                WHERE ps.promopayment_id = ?
                ORDER BY s.site_code ASC
                """,
                (rs, r) -> new PromoPaymentSiteDto(
                        rs.getInt("site_id"),
                        rs.getString("site_code"),
                        rs.getString("site_name")
                ),
                id
        );

        return new PromoPaymentDetailDto(header, excludeBins, brands, sites);
    }

    @GetMapping("/available-bins")
    public List<AvailableBinDto> getAvailableBins(@RequestParam Short paymentmethodId) {
        Map<String, List<String>> binsetNamesByBin = new HashMap<>();
        jdbcTemplate.query(
                """
                SELECT DISTINCT b.bin_number, bs.binset_name
                FROM paymentmethod_binset pmb
                JOIN binset bs ON bs.binset_id = pmb.binset_id
                JOIN bin b ON b.binset_id = bs.binset_id
                WHERE pmb.paymentmethod_id = ?
                ORDER BY b.bin_number ASC, bs.binset_name ASC
                """,
                rs -> {
                    binsetNamesByBin.computeIfAbsent(rs.getString("bin_number"), k -> new ArrayList<>())
                            .add(rs.getString("binset_name"));
                },
                paymentmethodId
        );
        return binsetNamesByBin.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> new AvailableBinDto(e.getKey(), e.getValue()))
                .toList();
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING')")
    @Transactional
    public ResponseEntity<?> save(@RequestBody PromoPaymentSaveRequest req, Authentication authentication) {
        String code = req.promopaymentCode() != null ? req.promopaymentCode().trim().toUpperCase() : "";
        String name = req.promopaymentName() != null ? req.promopaymentName().trim() : "";
        if (code.isEmpty() || code.length() > 30) {
            return ResponseEntity.badRequest().body("Kode promo payment wajib diisi (maksimal 30 karakter).");
        }
        if (name.isEmpty() || name.length() > 100) {
            return ResponseEntity.badRequest().body("Nama promo payment wajib diisi (maksimal 100 karakter).");
        }
        if (req.paymentmethodId() == null) {
            return ResponseEntity.badRequest().body("Metode pembayaran wajib dipilih.");
        }

        boolean isAlways = Boolean.TRUE.equals(req.isAlways());
        LocalDate startDate = isAlways ? null : req.startDate();
        LocalDate endDate = isAlways ? null : req.endDate();
        if (!isAlways) {
            if (startDate == null || endDate == null) {
                return ResponseEntity.badRequest().body("Tanggal mulai dan tanggal selesai wajib diisi jika bukan promo Always.");
            }
            if (endDate.isBefore(startDate)) {
                return ResponseEntity.badRequest().body("Tanggal selesai tidak boleh sebelum tanggal mulai.");
            }
        }

        LocalTime timeFrom = req.validTimeFrom();
        LocalTime timeTo = req.validTimeTo();
        if ((timeFrom == null) != (timeTo == null)) {
            return ResponseEntity.badRequest().body("Jam mulai dan jam selesai harus diisi berpasangan.");
        }
        if (timeFrom != null && !timeTo.isAfter(timeFrom)) {
            return ResponseEntity.badRequest().body("Jam selesai harus lebih besar dari jam mulai (tidak boleh lintas hari).");
        }

        String validDays = (req.validDays() != null && !req.validDays().isBlank()) ? req.validDays().trim().toUpperCase() : null;
        String discountType = (req.discountType() != null && !req.discountType().isBlank())
                ? req.discountType().trim().toUpperCase()
                : "RATE";
        if (!"RATE".equals(discountType) && !"VALUE".equals(discountType)) {
            return ResponseEntity.badRequest().body("Tipe diskon harus RATE atau VALUE.");
        }
        BigDecimal discountValue = req.discountValue() != null ? req.discountValue() : BigDecimal.ZERO;
        if (discountValue.compareTo(BigDecimal.ZERO) < 0) {
            return ResponseEntity.badRequest().body("Nilai diskon tidak boleh negatif.");
        }
        if ("RATE".equals(discountType) && discountValue.compareTo(new BigDecimal("100")) > 0) {
            return ResponseEntity.badRequest().body("Persentase diskon RATE maksimal 100%.");
        }

        BigDecimal minPaymentAmount = req.minPaymentAmount() != null ? req.minPaymentAmount() : BigDecimal.ZERO;
        if (minPaymentAmount.compareTo(BigDecimal.ZERO) < 0) {
            return ResponseEntity.badRequest().body("Minimal pembayaran tidak boleh negatif.");
        }
        if (req.maxItemDiscountPct() != null
                && (req.maxItemDiscountPct().compareTo(BigDecimal.ZERO) < 0
                || req.maxItemDiscountPct().compareTo(new BigDecimal("100")) > 0)) {
            return ResponseEntity.badRequest().body("Batas diskon promoitem harus antara 0% sampai 100%.");
        }

        String costValidationError = validateCostSharing(
                req.costBearer(), req.companySharePct(), req.partnerSharePct(), req.bankSharePct()
        );
        if (costValidationError != null) {
            return ResponseEntity.badRequest().body(costValidationError);
        }

        List<PromoPaymentBrandSaveItem> brands = req.brands() != null ? req.brands() : List.of();
        Set<Integer> seenBrandIds = new HashSet<>();
        for (PromoPaymentBrandSaveItem b : brands) {
            if (b.brandId() == null) {
                return ResponseEntity.badRequest().body("Brand wajib dipilih pada setiap baris scope brand.");
            }
            if (!seenBrandIds.add(b.brandId())) {
                return ResponseEntity.badRequest().body("Brand #" + b.brandId() + " duplikat pada scope brand.");
            }
            String bErr = validateCostSharing(b.costBearer(), b.companySharePct(), b.partnerSharePct(), b.bankSharePct());
            if (bErr != null) {
                return ResponseEntity.badRequest().body("Sharing cost Brand #" + b.brandId() + ": " + bErr);
            }
        }

        List<String> excludeBins = req.excludeBins() != null
                ? req.excludeBins().stream()
                        .filter(Objects::nonNull)
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .distinct()
                        .toList()
                : List.of();
        if (!excludeBins.isEmpty()) {
            Set<String> registeredBins = new HashSet<>(jdbcTemplate.query(
                    """
                    SELECT DISTINCT b.bin_number
                    FROM paymentmethod_binset pmb
                    JOIN bin b ON b.binset_id = pmb.binset_id
                    WHERE pmb.paymentmethod_id = ?
                    """,
                    (rs, r) -> rs.getString("bin_number"),
                    req.paymentmethodId()
            ));
            for (String bin : excludeBins) {
                if (!BIN_PATTERN.matcher(bin).matches()) {
                    return ResponseEntity.badRequest().body("Exclude BIN '" + bin + "' tidak valid (harus 4–8 digit angka).");
                }
                if (!registeredBins.contains(bin)) {
                    return ResponseEntity.badRequest()
                            .body("Exclude BIN '" + bin + "' tidak terdaftar pada BIN Set milik metode pembayaran ini.");
                }
            }
        }

        boolean isActive = req.isActive() == null || req.isActive();
        Long currentUserId = resolveCurrentUserId(authentication);
        Long id = req.promopaymentId();

        if (id != null) {
            List<Map<String, Object>> existingRows = jdbcTemplate.queryForList(
                    "SELECT promopayment_id, approval_status FROM promopayment WHERE promopayment_id = ?",
                    id
            );
            if (existingRows.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo payment tidak ditemukan.");
            }
            String currentStatus = String.valueOf(existingRows.getFirst().get("approval_status"));
            if (LOCKED_STATUSES.contains(currentStatus)) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body("Promo berstatus " + currentStatus + " tidak dapat diubah.");
            }
        }

        // Advisory lock per paymentmethod_id untuk mencegah race condition multi-instance
        jdbcTemplate.queryForObject("SELECT pg_advisory_xact_lock(?)", Object.class, req.paymentmethodId().longValue());

        if (isActive) {
            String overlapError = checkScheduleConflict(
                    id, req.paymentmethodId(), isAlways, startDate, endDate, validDays, timeFrom, timeTo
            );
            if (overlapError != null) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(overlapError);
            }
        }

        String costBearer = normalizeCostBearer(req.costBearer());
        BigDecimal compPct = defaultPct(req.companySharePct(), "COMPANY".equals(costBearer) ? new BigDecimal("100.00") : BigDecimal.ZERO);
        BigDecimal partPct = defaultPct(req.partnerSharePct(), "PARTNER".equals(costBearer) ? new BigDecimal("100.00") : BigDecimal.ZERO);
        BigDecimal bankPct = defaultPct(req.bankSharePct(), "BANK".equals(costBearer) ? new BigDecimal("100.00") : BigDecimal.ZERO);

        try {
            if (id != null) {
                jdbcTemplate.update(
                        """
                        UPDATE promopayment
                        SET promopayment_code     = ?,
                            promopayment_name     = ?,
                            paymentmethod_id      = ?,
                            is_always             = ?,
                            start_date            = ?,
                            end_date              = ?,
                            valid_days            = ?,
                            valid_time_from       = ?,
                            valid_time_to         = ?,
                            allow_split_payment   = ?,
                            discount_type         = ?,
                            discount_value        = ?,
                            max_discount_amount   = ?,
                            min_payment_amount    = ?,
                            max_item_discount_pct = ?,
                            cost_bearer           = ?,
                            company_share_pct     = ?,
                            partner_share_pct     = ?,
                            bank_share_pct        = ?,
                            funding_bank_note     = ?,
                            is_active             = ?,
                            updated_at            = CURRENT_TIMESTAMP
                        WHERE promopayment_id = ?
                        """,
                        code, name, req.paymentmethodId(), isAlways,
                        startDate != null ? Date.valueOf(startDate) : null,
                        endDate != null ? Date.valueOf(endDate) : null,
                        validDays,
                        timeFrom != null ? Time.valueOf(timeFrom) : null,
                        timeTo != null ? Time.valueOf(timeTo) : null,
                        Boolean.TRUE.equals(req.allowSplitPayment()),
                        discountType, discountValue, req.maxDiscountAmount(), minPaymentAmount, req.maxItemDiscountPct(),
                        costBearer, compPct, partPct, bankPct,
                        req.fundingBankNote() != null && !req.fundingBankNote().isBlank() ? req.fundingBankNote().trim() : null,
                        isActive,
                        id
                );
            } else {
                Long nextId = jdbcTemplate.queryForObject("SELECT nextval('promopayment_id_seq')", Long.class);
                id = nextId != null ? nextId : 1L;
                jdbcTemplate.update(
                        """
                        INSERT INTO promopayment (
                            promopayment_id, promopayment_code, promopayment_name, paymentmethod_id,
                            is_always, start_date, end_date, valid_days, valid_time_from, valid_time_to,
                            allow_split_payment, discount_type, discount_value, max_discount_amount,
                            min_payment_amount, max_item_discount_pct, cost_bearer, company_share_pct,
                            partner_share_pct, bank_share_pct, funding_bank_note, approval_status,
                            created_by, sync_version, is_active, created_at, updated_at
                        ) VALUES (
                            ?, ?, ?, ?,
                            ?, ?, ?, ?, ?, ?,
                            ?, ?, ?, ?,
                            ?, ?, ?, ?,
                            ?, ?, ?, 'DRAFT',
                            ?, 1, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                        )
                        """,
                        id, code, name, req.paymentmethodId(),
                        isAlways,
                        startDate != null ? Date.valueOf(startDate) : null,
                        endDate != null ? Date.valueOf(endDate) : null,
                        validDays,
                        timeFrom != null ? Time.valueOf(timeFrom) : null,
                        timeTo != null ? Time.valueOf(timeTo) : null,
                        Boolean.TRUE.equals(req.allowSplitPayment()),
                        discountType, discountValue, req.maxDiscountAmount(), minPaymentAmount, req.maxItemDiscountPct(),
                        costBearer, compPct, partPct, bankPct,
                        req.fundingBankNote() != null && !req.fundingBankNote().isBlank() ? req.fundingBankNote().trim() : null,
                        currentUserId, isActive
                );
            }

            jdbcTemplate.update("DELETE FROM promopayment_exclude_bin WHERE promopayment_id = ?", id);
            for (String bin : excludeBins) {
                jdbcTemplate.update(
                        "INSERT INTO promopayment_exclude_bin (promopayment_id, bin_number) VALUES (?, ?)",
                        id, bin
                );
            }

            jdbcTemplate.update("DELETE FROM promopayment_brand WHERE promopayment_id = ?", id);
            for (PromoPaymentBrandSaveItem b : brands) {
                Long nextBrandRowId = jdbcTemplate.queryForObject("SELECT nextval('promopayment_brand_id_seq')", Long.class);
                long pbId = nextBrandRowId != null ? nextBrandRowId : 1L;
                String bBearer = normalizeCostBearer(b.costBearer());
                jdbcTemplate.update(
                        """
                        INSERT INTO promopayment_brand (
                            promopayment_brand_id, promopayment_id, brand_id, cost_bearer,
                            company_share_pct, partner_share_pct, bank_share_pct
                        ) VALUES (?, ?, ?, ?, ?, ?, ?)
                        """,
                        pbId, id, b.brandId(), bBearer,
                        defaultPct(b.companySharePct(), BigDecimal.ZERO),
                        defaultPct(b.partnerSharePct(), BigDecimal.ZERO),
                        defaultPct(b.bankSharePct(), BigDecimal.ZERO)
                );
            }

            List<Integer> siteIds = req.siteIds() != null
                    ? req.siteIds().stream().filter(Objects::nonNull).distinct().toList()
                    : List.of();
            jdbcTemplate.update("DELETE FROM promopayment_site WHERE promopayment_id = ?", id);
            for (Integer siteId : siteIds) {
                jdbcTemplate.update(
                        "INSERT INTO promopayment_site (promopayment_id, site_id) VALUES (?, ?)",
                        id, siteId
                );
            }

            return ResponseEntity.ok(Map.of("ok", true, "promopaymentId", id, "promopaymentCode", code));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode promo payment sudah digunakan atau referensi data tidak valid.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING')")
    @Transactional
    public ResponseEntity<String> delete(@PathVariable Long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT approval_status FROM promopayment WHERE promopayment_id = ?",
                id
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo payment tidak ditemukan.");
        }
        String status = String.valueOf(rows.getFirst().get("approval_status"));
        if (!"DRAFT".equals(status) && !"RETURNED".equals(status)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Hanya Promo Payment berstatus DRAFT atau RETURNED yang dapat dihapus.");
        }
        try {
            jdbcTemplate.update("DELETE FROM promopayment WHERE promopayment_id = ?", id);
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Promo Payment tidak dapat dihapus karena sudah direferensikan oleh transaksi.");
        }
    }

    @PostMapping("/{id}/request")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING')")
    @Transactional
    public ResponseEntity<?> submitRequest(@PathVariable Long id, Authentication authentication) {
        Map<String, Object> pp = loadPromoHeaderForWorkflow(id);
        String status = String.valueOf(pp.get("approval_status"));
        if (!"DRAFT".equals(status) && !"RETURNED".equals(status)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Hanya promo berstatus DRAFT atau RETURNED yang dapat diajukan.");
        }
        Long userId = resolveCurrentUserId(authentication);
        jdbcTemplate.update(
                """
                UPDATE promopayment
                SET approval_status = 'REQUESTED',
                    requested_by    = ?,
                    requested_at    = CURRENT_TIMESTAMP,
                    updated_at      = CURRENT_TIMESTAMP
                WHERE promopayment_id = ?
                """,
                userId, id
        );
        auditLogService.recordWebAudit(
                userId,
                "PROMOPAYMENT_REQUEST",
                "promopayment",
                String.valueOf(id),
                "Pengajuan approval " + pp.get("promopayment_code")
        );
        return ResponseEntity.ok(Map.of("ok", true, "approvalStatus", "REQUESTED"));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Transactional
    public ResponseEntity<?> approve(@PathVariable Long id, Authentication authentication) {
        Map<String, Object> pp = loadPromoHeaderForWorkflow(id);
        if (!"REQUESTED".equals(String.valueOf(pp.get("approval_status")))) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Hanya promo berstatus REQUESTED yang dapat disetujui.");
        }
        Long approverId = resolveCurrentUserId(authentication);
        Long requestedBy = pp.get("requested_by") != null ? ((Number) pp.get("requested_by")).longValue() : null;
        if (requestedBy != null && requestedBy.equals(approverId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Pembuat/pengaju promo tidak diperbolehkan menyetujui pengajuannya sendiri.");
        }

        short pmId = ((Number) pp.get("paymentmethod_id")).shortValue();
        jdbcTemplate.queryForObject("SELECT pg_advisory_xact_lock(?)", Object.class, (long) pmId);
        if (Boolean.TRUE.equals(pp.get("is_active"))) {
            Date sDate = (Date) pp.get("start_date");
            Date eDate = (Date) pp.get("end_date");
            Time tFrom = (Time) pp.get("valid_time_from");
            Time tTo = (Time) pp.get("valid_time_to");
            String overlapErr = checkScheduleConflict(
                    id,
                    pmId,
                    Boolean.TRUE.equals(pp.get("is_always")),
                    sDate != null ? sDate.toLocalDate() : null,
                    eDate != null ? eDate.toLocalDate() : null,
                    pp.get("valid_days") != null ? String.valueOf(pp.get("valid_days")) : null,
                    tFrom != null ? tFrom.toLocalTime() : null,
                    tTo != null ? tTo.toLocalTime() : null
            );
            if (overlapErr != null) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(overlapErr);
            }
        }

        Long nextSync = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM promopayment", Long.class);
        long syncVersion = nextSync != null ? nextSync : 1L;

        jdbcTemplate.update(
                """
                UPDATE promopayment
                SET approval_status = 'APPROVED',
                    approved_by     = ?,
                    approved_at     = CURRENT_TIMESTAMP,
                    approval_note   = NULL,
                    sync_version    = ?,
                    updated_at      = CURRENT_TIMESTAMP
                WHERE promopayment_id = ?
                """,
                approverId, syncVersion, id
        );
        auditLogService.recordWebAudit(
                approverId,
                "PROMOPAYMENT_APPROVE",
                "promopayment",
                String.valueOf(id),
                "Approve " + pp.get("promopayment_code")
        );
        return ResponseEntity.ok(Map.of("ok", true, "approvalStatus", "APPROVED"));
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Transactional
    public ResponseEntity<?> returnPromo(
            @PathVariable Long id,
            @RequestBody(required = false) ApprovalNoteRequest req,
            Authentication authentication
    ) {
        return decideReturnOrReject(id, "RETURNED", "PROMOPAYMENT_RETURN", req, authentication);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Transactional
    public ResponseEntity<?> rejectPromo(
            @PathVariable Long id,
            @RequestBody(required = false) ApprovalNoteRequest req,
            Authentication authentication
    ) {
        return decideReturnOrReject(id, "REJECTED", "PROMOPAYMENT_REJECT", req, authentication);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Transactional
    public ResponseEntity<?> deactivate(@PathVariable Long id, Authentication authentication) {
        Map<String, Object> pp = loadPromoHeaderForWorkflow(id);
        Long nextSync = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM promopayment", Long.class);
        long syncVersion = nextSync != null ? nextSync : 1L;
        jdbcTemplate.update(
                "UPDATE promopayment SET is_active = FALSE, sync_version = ?, updated_at = CURRENT_TIMESTAMP WHERE promopayment_id = ?",
                syncVersion, id
        );
        Long userId = resolveCurrentUserId(authentication);
        auditLogService.recordWebAudit(
                userId,
                "PROMOPAYMENT_DEACTIVATE",
                "promopayment",
                String.valueOf(id),
                "Nonaktifkan " + pp.get("promopayment_code")
        );
        return ResponseEntity.ok(Map.of("ok", true, "isActive", false));
    }

    @PostMapping("/{id}/clone")
    @PreAuthorize("hasAnyRole('ADMIN', 'MARKETING')")
    @Transactional
    public ResponseEntity<?> clonePromo(@PathVariable Long id, Authentication authentication) {
        Map<String, Object> src = loadPromoHeaderForWorkflow(id);
        Long userId = resolveCurrentUserId(authentication);
        Long nextId = jdbcTemplate.queryForObject("SELECT nextval('promopayment_id_seq')", Long.class);
        long newId = nextId != null ? nextId : 1L;

        String baseCode = String.valueOf(src.get("promopayment_code"));
        String suffix = "_C" + newId;
        String newCode = baseCode.length() + suffix.length() > 30
                ? baseCode.substring(0, 30 - suffix.length()) + suffix
                : baseCode + suffix;

        jdbcTemplate.update(
                """
                INSERT INTO promopayment (
                    promopayment_id, promopayment_code, promopayment_name, paymentmethod_id,
                    is_always, start_date, end_date, valid_days, valid_time_from, valid_time_to,
                    allow_split_payment, discount_type, discount_value, max_discount_amount,
                    min_payment_amount, max_item_discount_pct, cost_bearer, company_share_pct,
                    partner_share_pct, bank_share_pct, funding_bank_note, approval_status,
                    created_by, sync_version, is_active, created_at, updated_at
                )
                SELECT
                    ?, ?, promopayment_name || ' (Copy)', paymentmethod_id,
                    is_always, start_date, end_date, valid_days, valid_time_from, valid_time_to,
                    allow_split_payment, discount_type, discount_value, max_discount_amount,
                    min_payment_amount, max_item_discount_pct, cost_bearer, company_share_pct,
                    partner_share_pct, bank_share_pct, funding_bank_note, 'DRAFT',
                    ?, 1, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                FROM promopayment
                WHERE promopayment_id = ?
                """,
                newId, newCode, userId, id
        );

        jdbcTemplate.update(
                "INSERT INTO promopayment_exclude_bin (promopayment_id, bin_number) SELECT ?, bin_number FROM promopayment_exclude_bin WHERE promopayment_id = ?",
                newId, id
        );
        List<Map<String, Object>> srcBrands = jdbcTemplate.queryForList(
                "SELECT brand_id, cost_bearer, company_share_pct, partner_share_pct, bank_share_pct FROM promopayment_brand WHERE promopayment_id = ?",
                id
        );
        for (Map<String, Object> sb : srcBrands) {
            Long nextBrandId = jdbcTemplate.queryForObject("SELECT nextval('promopayment_brand_id_seq')", Long.class);
            long pbId = nextBrandId != null ? nextBrandId : 1L;
            jdbcTemplate.update(
                    """
                    INSERT INTO promopayment_brand (
                        promopayment_brand_id, promopayment_id, brand_id, cost_bearer,
                        company_share_pct, partner_share_pct, bank_share_pct
                    ) VALUES (?, ?, ?, ?, ?, ?, ?)
                    """,
                    pbId, newId, sb.get("brand_id"), sb.get("cost_bearer"),
                    sb.get("company_share_pct"), sb.get("partner_share_pct"), sb.get("bank_share_pct")
            );
        }
        jdbcTemplate.update(
                "INSERT INTO promopayment_site (promopayment_id, site_id) SELECT ?, site_id FROM promopayment_site WHERE promopayment_id = ?",
                newId, id
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("ok", true, "promopaymentId", newId, "promopaymentCode", newCode));
    }

    private ResponseEntity<?> decideReturnOrReject(
            Long id,
            String targetStatus,
            String auditAction,
            ApprovalNoteRequest req,
            Authentication authentication
    ) {
        Map<String, Object> pp = loadPromoHeaderForWorkflow(id);
        if (!"REQUESTED".equals(String.valueOf(pp.get("approval_status")))) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Hanya promo berstatus REQUESTED yang dapat diproses.");
        }
        String note = req != null && req.approvalNote() != null ? req.approvalNote().trim() : "";
        if (note.isEmpty() || note.length() > 255) {
            return ResponseEntity.badRequest().body("Catatan alasan (approvalNote) wajib diisi (maksimal 255 karakter).");
        }
        Long approverId = resolveCurrentUserId(authentication);
        Long requestedBy = pp.get("requested_by") != null ? ((Number) pp.get("requested_by")).longValue() : null;
        if (requestedBy != null && requestedBy.equals(approverId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Pembuat/pengaju promo tidak diperbolehkan memproses pengajuannya sendiri.");
        }

        jdbcTemplate.update(
                """
                UPDATE promopayment
                SET approval_status = ?,
                    approved_by     = ?,
                    approved_at     = CURRENT_TIMESTAMP,
                    approval_note   = ?,
                    updated_at      = CURRENT_TIMESTAMP
                WHERE promopayment_id = ?
                """,
                targetStatus, approverId, note, id
        );
        auditLogService.recordWebAudit(
                approverId,
                auditAction,
                "promopayment",
                String.valueOf(id),
                targetStatus + " " + pp.get("promopayment_code") + ": " + note
        );
        return ResponseEntity.ok(Map.of("ok", true, "approvalStatus", targetStatus));
    }

    private Map<String, Object> loadPromoHeaderForWorkflow(Long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM promopayment WHERE promopayment_id = ?",
                id
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo payment tidak ditemukan.");
        }
        return rows.getFirst();
    }

    private String checkScheduleConflict(
            Long selfId,
            Short paymentmethodId,
            boolean isAlways,
            LocalDate startDate,
            LocalDate endDate,
            String validDays,
            LocalTime timeFrom,
            LocalTime timeTo
    ) {
        if (isAlways) {
            List<Object> params = new ArrayList<>();
            params.add(paymentmethodId);
            StringBuilder sql = new StringBuilder("""
                    SELECT promopayment_id, promopayment_code
                    FROM promopayment
                    WHERE paymentmethod_id = ?
                      AND is_always = TRUE
                      AND is_active = TRUE
                      AND approval_status <> 'REJECTED'
                    """);
            if (selfId != null) {
                sql.append(" AND promopayment_id <> ?");
                params.add(selfId);
            }
            sql.append(" LIMIT 1");
            List<Map<String, Object>> existingAlways = jdbcTemplate.queryForList(sql.toString(), params.toArray());
            if (!existingAlways.isEmpty()) {
                return "Sudah ada promo Always aktif pada metode pembayaran ini ("
                        + existingAlways.getFirst().get("promopayment_code") + ").";
            }
            return null;
        }

        List<Object> params = new ArrayList<>();
        params.add(paymentmethodId);
        params.add(Date.valueOf(endDate));
        params.add(Date.valueOf(startDate));
        StringBuilder sql = new StringBuilder("""
                SELECT promopayment_id, promopayment_code, start_date, end_date, valid_days, valid_time_from, valid_time_to
                FROM promopayment
                WHERE paymentmethod_id = ?
                  AND is_always = FALSE
                  AND is_active = TRUE
                  AND approval_status <> 'REJECTED'
                  AND start_date <= ?
                  AND end_date >= ?
                """);
        if (selfId != null) {
            sql.append(" AND promopayment_id <> ?");
            params.add(selfId);
        }
        List<Map<String, Object>> candidates = jdbcTemplate.queryForList(sql.toString(), params.toArray());

        Set<String> reqDays = parseDaysSet(validDays);
        for (Map<String, Object> cand : candidates) {
            String candDaysRaw = cand.get("valid_days") != null ? String.valueOf(cand.get("valid_days")) : null;
            Set<String> candDays = parseDaysSet(candDaysRaw);
            boolean daysOverlap = reqDays.isEmpty() || candDays.isEmpty()
                    || reqDays.stream().anyMatch(candDays::contains);
            if (!daysOverlap) continue;

            Time cFromTs = (Time) cand.get("valid_time_from");
            Time cToTs = (Time) cand.get("valid_time_to");
            LocalTime cFrom = cFromTs != null ? cFromTs.toLocalTime() : null;
            LocalTime cTo = cToTs != null ? cToTs.toLocalTime() : null;

            boolean timeOverlap = (timeFrom == null || cFrom == null)
                    || (timeFrom.isBefore(cTo) && cFrom.isBefore(timeTo));
            if (timeOverlap) {
                return "Jadwal promo bentrok dengan promo override aktif lain ("
                        + cand.get("promopayment_code") + ") pada metode pembayaran yang sama.";
            }
        }
        return null;
    }

    private static Set<String> parseDaysSet(String validDays) {
        if (validDays == null || validDays.isBlank()) return Set.of();
        Set<String> set = new LinkedHashSet<>();
        Arrays.stream(validDays.split(","))
                .map(String::trim)
                .map(String::toUpperCase)
                .filter(s -> !s.isEmpty())
                .forEach(set::add);
        return set;
    }

    private static String normalizeCostBearer(String raw) {
        return raw != null && !raw.isBlank() ? raw.trim().toUpperCase() : "COMPANY";
    }

    private static BigDecimal defaultPct(BigDecimal val, BigDecimal fallback) {
        return val != null ? val : fallback;
    }

    private static String validateCostSharing(
            String rawBearer,
            BigDecimal companyPct,
            BigDecimal partnerPct,
            BigDecimal bankPct
    ) {
        String bearer = normalizeCostBearer(rawBearer);
        if (!Set.of("COMPANY", "PARTNER", "BANK", "SHARED").contains(bearer)) {
            return "Cost bearer harus COMPANY, PARTNER, BANK, atau SHARED.";
        }
        BigDecimal c = defaultPct(companyPct, "COMPANY".equals(bearer) ? new BigDecimal("100.00") : BigDecimal.ZERO);
        BigDecimal p = defaultPct(partnerPct, "PARTNER".equals(bearer) ? new BigDecimal("100.00") : BigDecimal.ZERO);
        BigDecimal b = defaultPct(bankPct, "BANK".equals(bearer) ? new BigDecimal("100.00") : BigDecimal.ZERO);

        BigDecimal hundred = new BigDecimal("100");
        if (c.compareTo(BigDecimal.ZERO) < 0 || c.compareTo(hundred) > 0
                || p.compareTo(BigDecimal.ZERO) < 0 || p.compareTo(hundred) > 0
                || b.compareTo(BigDecimal.ZERO) < 0 || b.compareTo(hundred) > 0) {
            return "Persentase sharing cost harus antara 0 sampai 100.";
        }
        if (c.add(p).add(b).compareTo(hundred) != 0) {
            return "Total persentase sharing cost (Company + Partner + Bank) wajib tepat 100%.";
        }
        if ("COMPANY".equals(bearer) && c.compareTo(hundred) != 0) {
            return "Cost bearer COMPANY mewajibkan porsi Company 100%.";
        }
        if ("PARTNER".equals(bearer) && p.compareTo(hundred) != 0) {
            return "Cost bearer PARTNER mewajibkan porsi Partner 100%.";
        }
        if ("BANK".equals(bearer) && b.compareTo(hundred) != 0) {
            return "Cost bearer BANK mewajibkan porsi Bank 100%.";
        }
        if ("SHARED".equals(bearer)) {
            int nonZeroCount = (c.compareTo(BigDecimal.ZERO) > 0 ? 1 : 0)
                    + (p.compareTo(BigDecimal.ZERO) > 0 ? 1 : 0)
                    + (b.compareTo(BigDecimal.ZERO) > 0 ? 1 : 0);
            if (nonZeroCount < 2) {
                return "Cost bearer SHARED mewajibkan minimal 2 pihak bernilai lebih dari 0%.";
            }
        }
        return null;
    }

    private String buildFilterSql(
            String q,
            Short paymentmethodId,
            Boolean isAlways,
            String scheduleStatus,
            String approvalStatus,
            Boolean isActive,
            List<Object> params
    ) {
        StringBuilder sql = new StringBuilder();
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            sql.append(" AND (LOWER(pp.promopayment_code) LIKE LOWER(?) OR LOWER(pp.promopayment_name) LIKE LOWER(?))");
            params.add(kw);
            params.add(kw);
        }
        if (paymentmethodId != null) {
            sql.append(" AND pp.paymentmethod_id = ?");
            params.add(paymentmethodId);
        }
        if (isAlways != null) {
            sql.append(" AND pp.is_always = ?");
            params.add(isAlways);
        }
        if (approvalStatus != null && !approvalStatus.isBlank()) {
            sql.append(" AND pp.approval_status = ?");
            params.add(approvalStatus.trim().toUpperCase());
        }
        if (isActive != null) {
            sql.append(" AND pp.is_active = ?");
            params.add(isActive);
        }
        if (scheduleStatus != null && !scheduleStatus.isBlank()) {
            String st = scheduleStatus.trim().toUpperCase();
            switch (st) {
                case "ALWAYS" -> sql.append(" AND pp.is_always = TRUE AND pp.approval_status = 'APPROVED' AND pp.is_active = TRUE");
                case "RUNNING" -> sql.append(" AND pp.is_always = FALSE AND CURRENT_DATE BETWEEN pp.start_date AND pp.end_date AND pp.approval_status = 'APPROVED' AND pp.is_active = TRUE");
                case "PENDING" -> sql.append(" AND pp.is_always = FALSE AND pp.start_date > CURRENT_DATE");
                case "FINISH" -> sql.append(" AND pp.is_always = FALSE AND pp.end_date < CURRENT_DATE");
                case "NOT_RUNNING" -> sql.append(" AND (pp.is_always = TRUE OR CURRENT_DATE BETWEEN pp.start_date AND pp.end_date) AND (pp.approval_status <> 'APPROVED' OR pp.is_active = FALSE)");
                default -> {}
            }
        }
        return sql.toString();
    }

    private List<PromoPaymentRowDto> queryRows(String sql, Object[] args) {
        LocalDate today = LocalDate.now();
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            boolean isAlways = rs.getBoolean("is_always");
            Date sDate = rs.getDate("start_date");
            Date eDate = rs.getDate("end_date");
            LocalDate startDate = sDate != null ? sDate.toLocalDate() : null;
            LocalDate endDate = eDate != null ? eDate.toLocalDate() : null;
            Time tFrom = rs.getTime("valid_time_from");
            Time tTo = rs.getTime("valid_time_to");
            String approvalStatus = rs.getString("approval_status");
            boolean isActive = rs.getBoolean("is_active");
            String scheduleStatus = computeScheduleStatus(isAlways, startDate, endDate, approvalStatus, isActive, today);

            Timestamp reqAtTs = rs.getTimestamp("requested_at");
            Timestamp appAtTs = rs.getTimestamp("approved_at");
            return new PromoPaymentRowDto(
                    rs.getLong("promopayment_id"),
                    rs.getString("promopayment_code"),
                    rs.getString("promopayment_name"),
                    rs.getShort("paymentmethod_id"),
                    rs.getString("paymentmethod_code"),
                    rs.getString("paymentmethod_name"),
                    isAlways,
                    startDate,
                    endDate,
                    rs.getString("valid_days"),
                    tFrom != null ? tFrom.toLocalTime() : null,
                    tTo != null ? tTo.toLocalTime() : null,
                    rs.getBoolean("allow_split_payment"),
                    rs.getString("discount_type"),
                    rs.getBigDecimal("discount_value"),
                    rs.getBigDecimal("max_discount_amount"),
                    rs.getBigDecimal("min_payment_amount"),
                    rs.getBigDecimal("max_item_discount_pct"),
                    rs.getString("cost_bearer"),
                    rs.getBigDecimal("company_share_pct"),
                    rs.getBigDecimal("partner_share_pct"),
                    rs.getBigDecimal("bank_share_pct"),
                    rs.getString("funding_bank_note"),
                    approvalStatus,
                    scheduleStatus,
                    rs.getObject("created_by") != null ? rs.getLong("created_by") : null,
                    rs.getObject("requested_by") != null ? rs.getLong("requested_by") : null,
                    rs.getString("requested_by_name"),
                    reqAtTs != null ? reqAtTs.toLocalDateTime() : null,
                    rs.getObject("approved_by") != null ? rs.getLong("approved_by") : null,
                    rs.getString("approved_by_name"),
                    appAtTs != null ? appAtTs.toLocalDateTime() : null,
                    rs.getString("approval_note"),
                    rs.getLong("sync_version"),
                    isActive,
                    rs.getLong("exclude_bin_count"),
                    rs.getLong("brand_count"),
                    rs.getLong("site_count")
            );
        }, args);
    }

    static String computeScheduleStatus(
            boolean isAlways,
            LocalDate startDate,
            LocalDate endDate,
            String approvalStatus,
            boolean isActive,
            LocalDate today
    ) {
        boolean approvedAndActive = "APPROVED".equalsIgnoreCase(approvalStatus) && isActive;
        if (isAlways) {
            return approvedAndActive ? "ALWAYS" : "NOT_RUNNING";
        }
        if (endDate != null && endDate.isBefore(today)) {
            return "FINISH";
        }
        if (startDate != null && startDate.isAfter(today)) {
            return "PENDING";
        }
        return approvedAndActive ? "RUNNING" : "NOT_RUNNING";
    }

    private Long resolveCurrentUserId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesi tidak valid.");
        }
        List<Long> ids = jdbcTemplate.query(
                "SELECT user_id FROM \"user\" WHERE LOWER(username) = LOWER(?)",
                (rs, r) -> rs.getLong("user_id"),
                authentication.getName()
        );
        if (ids.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Pengguna tidak ditemukan.");
        }
        return ids.getFirst();
    }

    public record PromoPaymentRowDto(
            Long promopaymentId,
            String promopaymentCode,
            String promopaymentName,
            Short paymentmethodId,
            String paymentmethodCode,
            String paymentmethodName,
            boolean isAlways,
            LocalDate startDate,
            LocalDate endDate,
            String validDays,
            LocalTime validTimeFrom,
            LocalTime validTimeTo,
            boolean allowSplitPayment,
            String discountType,
            BigDecimal discountValue,
            BigDecimal maxDiscountAmount,
            BigDecimal minPaymentAmount,
            BigDecimal maxItemDiscountPct,
            String costBearer,
            BigDecimal companySharePct,
            BigDecimal partnerSharePct,
            BigDecimal bankSharePct,
            String fundingBankNote,
            String approvalStatus,
            String scheduleStatus,
            Long createdBy,
            Long requestedBy,
            String requestedByName,
            LocalDateTime requestedAt,
            Long approvedBy,
            String approvedByName,
            LocalDateTime approvedAt,
            String approvalNote,
            Long syncVersion,
            boolean isActive,
            long excludeBinCount,
            long brandCount,
            long siteCount
    ) {}

    public record PromoPaymentBrandDto(
            Long promopaymentBrandId,
            Integer brandId,
            String brandCode,
            String brandName,
            String costBearer,
            BigDecimal companySharePct,
            BigDecimal partnerSharePct,
            BigDecimal bankSharePct
    ) {}

    public record PromoPaymentSiteDto(Integer siteId, String siteCode, String siteName) {}

    public record PromoPaymentDetailDto(
            PromoPaymentRowDto header,
            List<String> excludeBins,
            List<PromoPaymentBrandDto> brands,
            List<PromoPaymentSiteDto> sites
    ) {}

    public record AvailableBinDto(String binNumber, List<String> binsetNames) {}

    public record PromoPaymentBrandSaveItem(
            Integer brandId,
            String costBearer,
            BigDecimal companySharePct,
            BigDecimal partnerSharePct,
            BigDecimal bankSharePct
    ) {}

    public record PromoPaymentSaveRequest(
            Long promopaymentId,
            String promopaymentCode,
            String promopaymentName,
            Short paymentmethodId,
            Boolean isAlways,
            LocalDate startDate,
            LocalDate endDate,
            String validDays,
            LocalTime validTimeFrom,
            LocalTime validTimeTo,
            Boolean allowSplitPayment,
            String discountType,
            BigDecimal discountValue,
            BigDecimal maxDiscountAmount,
            BigDecimal minPaymentAmount,
            BigDecimal maxItemDiscountPct,
            String costBearer,
            BigDecimal companySharePct,
            BigDecimal partnerSharePct,
            BigDecimal bankSharePct,
            String fundingBankNote,
            Boolean isActive,
            List<String> excludeBins,
            List<PromoPaymentBrandSaveItem> brands,
            List<Integer> siteIds
    ) {}

    public record ApprovalNoteRequest(String approvalNote) {}
}
