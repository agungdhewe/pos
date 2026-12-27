package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.entity.SiteEntity;
import pos.admin.entity.SkuEntity;
import pos.admin.entity.UserEntity;
import pos.admin.repository.SiteRepository;
import pos.admin.repository.SkuBarcodeRepository;
import pos.admin.repository.SkuRepository;
import pos.admin.repository.UserRepository;

class UnitAndRelationsControllersTest {

    @Test
    @SuppressWarnings("unchecked")
    void unitControllerValidatesNameLengthSavesAndReturnsDetailWithSites() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(4);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(5L);

        UnitController controller = new UnitController(jdbc);

        String tooLong = "U".repeat(91);
        ResponseEntity<?> bad = controller.save(new UnitController.UnitRequest(null, "UNIT-X", tooLong, null, true));
        assertEquals(HttpStatus.BAD_REQUEST, bad.getStatusCode());

        ResponseEntity<?> ok = controller.save(new UnitController.UnitRequest(null, "UNIT-NEW", "Metro Home & Living", "Unit rumah tangga", true));
        assertEquals(HttpStatus.OK, ok.getStatusCode());

        // Not found -> 404
        when(jdbc.query(anyString(), any(RowMapper.class), eq(999))).thenReturn(List.of());
        assertThrows(ResponseStatusException.class, () -> controller.findById(999));

        // Found -> returns unit detail + related sites & brands
        LocalDateTime now = LocalDateTime.of(2026, 12, 18, 15, 0, 0);
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1)))
                .thenReturn(List.of(new UnitController.UnitHeaderRow(
                        1, "UNIT-FSH", "Metro Fashion & Footwear", "Unit fashion utama", true, now, 3L, 2L, 3L, 3L, 5L
                )))
                .thenReturn(List.of(
                        new UnitController.UnitBrandDto(101, "GEOX", "GEOX", true, 6L),
                        new UnitController.UnitBrandDto(102, "CLARKS", "Clarks Originals", true, 2L)
                ))
                .thenReturn(List.of(
                        new UnitController.UnitRelatedSiteDto(1, "JKT01", "Metro Pondok Indah", true, 2L, true, List.of("GEOX", "CLARKS")),
                        new UnitController.UnitRelatedSiteDto(2, "JKT02", "Metro Gandaria City", true, 1L, false, List.of("GEOX"))
                ));

        UnitController.UnitDetailDto detail = controller.findById(1);
        assertEquals("UNIT-FSH", detail.unitCode());
        assertEquals(2, detail.sites().size());
        assertEquals("JKT01", detail.sites().getFirst().siteCode());
        assertEquals(2, detail.brands().size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void brandControllerFiltersValidatesAndReturnsSiteAvailabilityDetail() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        BrandController controller = new BrandController(jdbc);

        // 1. Requires unitId and validates code/name length & consignment-partner rules
        ResponseEntity<?> bad = controller.save(new BrandController.BrandRequest(null, "NIKE", "Nike", null, false, null, true));
        assertEquals(HttpStatus.BAD_REQUEST, bad.getStatusCode());

        ResponseEntity<?> longCode = controller.save(new BrandController.BrandRequest(null, "B".repeat(31), "Brand Panjang", 1, false, null, true));
        assertEquals(HttpStatus.BAD_REQUEST, longCode.getStatusCode());

        // Consignment == true requires partnerId
        ResponseEntity<?> consignmentNoPartner = controller.save(new BrandController.BrandRequest(null, "CLARKS", "Clarks", 1, true, null, true));
        assertEquals(HttpStatus.BAD_REQUEST, consignmentNoPartner.getStatusCode());

        // Consignment == false forbids partnerId
        ResponseEntity<?> regularWithPartner = controller.save(new BrandController.BrandRequest(null, "GEOX", "GEOX", 1, false, 1, true));
        assertEquals(HttpStatus.BAD_REQUEST, regularWithPartner.getStatusCode());

        // 2. Auto-increments brandId on create (regular & consignment)
        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(103, 104);
        ResponseEntity<?> ok = controller.save(new BrandController.BrandRequest(null, "NIKE", "Nike", 1, false, null, true));
        assertEquals(HttpStatus.OK, ok.getStatusCode());
        assertEquals(103, ((BrandController.BrandDto) ok.getBody()).brandId());

        ResponseEntity<?> okConsignment = controller.save(new BrandController.BrandRequest(null, "FURLA", "Furla", 1, true, 1, true));
        assertEquals(HttpStatus.OK, okConsignment.getStatusCode());
        assertEquals(true, ((BrandController.BrandDto) okConsignment.getBody()).isConsignment());
        assertEquals(1, ((BrandController.BrandDto) okConsignment.getBody()).partnerId());

        // 3. Rejects non-existent brandId on edit (cannot forge arbitrary brandId)
        when(jdbc.query(anyString(), any(RowMapper.class), eq(999))).thenReturn(List.of());
        assertThrows(ResponseStatusException.class, () ->
                controller.save(new BrandController.BrandRequest(999, "FORGED", "Forged Brand", 1, false, null, true))
        );

        // 4. Rejects changing unitId when brand is still referenced by promo in previous unit
        when(jdbc.query(anyString(), any(RowMapper.class), eq(101))).thenReturn(List.of(1));
        when(jdbc.queryForObject(anyString(), eq(Long.class), eq(101), eq(2))).thenReturn(1L);
        ResponseEntity<?> conflictUnitChange = controller.save(
                new BrandController.BrandRequest(101, "GEOX", "GEOX", 2, false, null, true)
        );
        assertEquals(HttpStatus.CONFLICT, conflictUnitChange.getStatusCode());

        // 5. Filtering by q, code, name, unitId, isConsignment, partnerId, and isActive (unpaged & paged)
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
        assertEquals(0, controller.findAll("geo", "GEOX", "Geox", 1, true, 1, true).size());

        BrandController.BrandDto sampleBrand = new BrandController.BrandDto(
                102, "CLARKS", "Clarks Originals", 1, "UNIT-FSH", "Metro Fashion & Footwear", true, 1, "PT Mitra Mode Nusantara", true, 35L, 9L
        );
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(60L);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of(sampleBrand));
        BrandController.BrandPageDto pageDto = controller.findPaged(null, null, null, null, null, null, null, 0, 15);
        assertEquals(0, pageDto.page());
        assertEquals(15, pageDto.size());
        assertEquals(60L, pageDto.totalElements());
        assertEquals(4, pageDto.totalPages());
        assertEquals(1, pageDto.content().size());

        // 6. Detail endpoint returns sites where brand exists (both via all_unit_brands and explicit site_brand)
        when(jdbc.query(anyString(), any(RowMapper.class), eq(101)))
                .thenReturn(List.of(new BrandController.BrandHeaderRow(
                        101, "GEOX", "GEOX", 1, "UNIT-FSH", "Metro Fashion & Footwear", true, false, null, null, true, 6L, 6L, 4L
                )));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(101), eq(1), eq(1)))
                .thenReturn(List.of(
                        new BrandController.BrandSiteDto(1, "JKT01", "Metro Pondok Indah", true, 2L, true),
                        new BrandController.BrandSiteDto(2, "JKT02", "Metro Gandaria City", true, 1L, false),
                        new BrandController.BrandSiteDto(3, "BDG01", "Metro Trans Studio Bandung", true, 1L, false)
                ));

        BrandController.BrandDetailDto detail = controller.findById(101);
        assertEquals("GEOX", detail.brandCode());
        assertEquals(3L, detail.totalSites());
        assertEquals(3, detail.sites().size());
        assertEquals(true, detail.sites().get(0).allUnitBrands());
        assertEquals(false, detail.sites().get(1).allUnitBrands());
    }

    @Test
    @SuppressWarnings("unchecked")
    void userControllerFiltersAutoIncrementsAndReturnsDetail() {
        UserRepository repo = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(encoder.encode("secret")).thenReturn("$2a$10$hashed");
        when(encoder.encode("123456")).thenReturn("$2a$10$pinhashed");
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(10L, 2L);
        when(repo.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        UserController controller = new UserController(repo, encoder, jdbc);

        // 1. Invalid email format rejected
        ResponseEntity<?> badEmail = controller.save(new UserController.UserSaveRequest(
                null, "mgr01", "Manager Multi Unit", "bukan-email", (short) 2, null, "secret", "123456", true, List.of(1), List.of(1)
        ));
        assertEquals(HttpStatus.BAD_REQUEST, badEmail.getStatusCode());

        // 1b. Partner role validation: Role PARTNER requires partnerId; non-PARTNER forbids partnerId
        when(jdbc.query(anyString(), any(RowMapper.class), eq((short) 4))).thenReturn(List.of("PARTNER"));
        when(jdbc.query(anyString(), any(RowMapper.class), eq((short) 2))).thenReturn(List.of("SUPERVISOR"));

        ResponseEntity<?> partnerMissingId = controller.save(new UserController.UserSaveRequest(
                null, "partner01", "PIC Partner", "pic@partner.co.id", (short) 4, null, "secret", null, true, List.of(1), List.of(1)
        ));
        assertEquals(HttpStatus.BAD_REQUEST, partnerMissingId.getStatusCode());

        ResponseEntity<?> nonPartnerWithId = controller.save(new UserController.UserSaveRequest(
                null, "spv_wrong", "SPV Salah Partner", "spv@metro.com", (short) 2, 1, "secret", "123456", true, List.of(1), List.of(1)
        ));
        assertEquals(HttpStatus.BAD_REQUEST, nonPartnerWithId.getStatusCode());

        // 1c. Site-unit alignment validation: when unitIds is non-empty, all siteIds must belong to selected units in site_unit
        when(jdbc.query(
                eq("SELECT DISTINCT site_id FROM site_unit WHERE unit_id IN (?) AND site_id IN (?)"),
                any(RowMapper.class),
                eq(1), eq(99)
        )).thenReturn(List.of());
        ResponseEntity<?> siteOutsideUnit = controller.save(new UserController.UserSaveRequest(
                null, "mgr_bad_site", "Manager Bad Site", "mgr_bad@metro.com", (short) 2, null, "secret", "123456", true, List.of(1), List.of(99)
        ));
        assertEquals(HttpStatus.BAD_REQUEST, siteOutsideUnit.getStatusCode());

        // Valid Partner user succeeds (site 1 belongs to unit 1)
        when(jdbc.query(
                eq("SELECT DISTINCT site_id FROM site_unit WHERE unit_id IN (?) AND site_id IN (?)"),
                any(RowMapper.class),
                eq(1), eq(1)
        )).thenReturn(List.of(1));
        ResponseEntity<?> validPartnerUser = controller.save(new UserController.UserSaveRequest(
                null, "partner_mode", "PIC Mitra Mode", "pic@mitramode.co.id", (short) 4, 1, "secret", null, true, List.of(1), List.of(1)
        ));
        assertEquals(HttpStatus.OK, validPartnerUser.getStatusCode());
        assertEquals(1, ((UserEntity) validPartnerUser.getBody()).getPartnerId());

        // 1d. MANAGER role automatically clears unitIds (manages all units)
        when(jdbc.query(anyString(), any(RowMapper.class), eq((short) 5))).thenReturn(List.of("MANAGER"));
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(12L, 4L);
        ResponseEntity<?> mgrRes = controller.save(new UserController.UserSaveRequest(
                null, "mgr_all_unit", "Manager All Unit", "mgr@metro.com", (short) 5, null, "secret", null, true, List.of(1, 2), List.of(1)
        ));
        assertEquals(HttpStatus.OK, mgrRes.getStatusCode());
        verify(jdbc).update("DELETE FROM user_unit WHERE user_id = ?", 12L);
        verify(jdbc, never()).update(eq("INSERT INTO user_unit (user_id, unit_id) VALUES (?, ?)"), eq(12L), anyInt());
        verify(jdbc).update("INSERT INTO user_site (user_id, site_id) VALUES (?, ?)", 12L, 1);

        // 2. New user auto-increments userId (null passed in), saves email, multiple units & multiple sites
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(11L, 3L);
        when(jdbc.query(
                eq("SELECT DISTINCT site_id FROM site_unit WHERE unit_id IN (?,?) AND site_id IN (?,?,?)"),
                any(RowMapper.class),
                eq(1), eq(2), eq(1), eq(2), eq(4)
        )).thenReturn(List.of(1, 2, 4));
        ResponseEntity<?> res = controller.save(new UserController.UserSaveRequest(
                null, "mgr01", "Manager Multi Unit & Site", "mgr01@metroindonesia.com", (short) 2, null, "secret", "123456", true, List.of(1, 2), List.of(1, 2, 4)
        ));
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(11L, ((UserEntity) res.getBody()).getUserId());
        assertEquals("mgr01@metroindonesia.com", ((UserEntity) res.getBody()).getEmail());
        verify(jdbc).update("INSERT INTO user_unit (user_id, unit_id) VALUES (?, ?)", 11L, 1);
        verify(jdbc).update("INSERT INTO user_unit (user_id, unit_id) VALUES (?, ?)", 11L, 2);
        verify(jdbc).update("INSERT INTO user_site (user_id, site_id) VALUES (?, ?)", 11L, 1);
        verify(jdbc).update("INSERT INTO user_site (user_id, site_id) VALUES (?, ?)", 11L, 2);
        verify(jdbc).update("INSERT INTO user_site (user_id, site_id) VALUES (?, ?)", 11L, 4);

        // 3. Arbitrary/non-existent userId on save is rejected (user_id cannot be manually forged)
        when(repo.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class, () -> controller.save(new UserController.UserSaveRequest(
                999L, "forged", "Forged User", null, (short) 3, null, null, null, true, List.of(), List.of()
        )));

        // 4. Filtering by username, fullName, email, roleId, partnerId, unitId, siteId, isActive
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
        assertEquals(0, controller.findAll("admin", "Admin", "admin@metro", (short) 1, 1, 1, 2, true).size());

        // 5. Detail endpoint includes email, partner, lastLoginAt, managed units & managed sites
        LocalDateTime loginTime = LocalDateTime.of(2026, 12, 18, 8, 45, 0);
        UserController.UserRowDto mockRow = new UserController.UserRowDto(
                1L, "admin", "Administrator", "admin@metroindonesia.com", (short) 1, "ADMIN", "Administrator",
                null, null,
                true, false, loginTime, loginTime.minusDays(10), loginTime, 3L, true,
                List.of(), List.of(), List.of(), List.of()
        );
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1L)))
                .thenReturn(List.of(mockRow))
                .thenReturn(List.of(new UserController.UserUnitDto(1, "UNIT-FSH", "Metro Fashion & Footwear", true)))
                .thenReturn(List.of(
                        new UserController.UserSiteDto(1, "JKT01", "Metro Pondok Indah", true),
                        new UserController.UserSiteDto(2, "JKT02", "Metro Gandaria City", true)
                ));
        when(jdbc.queryForObject(anyString(), eq(Long.class), eq(1L))).thenReturn(2L, 15L);

        UserController.UserDetailDto detail = controller.findById(1L);
        assertEquals("admin@metroindonesia.com", detail.email());
        assertEquals(loginTime, detail.lastLoginAt());
        assertEquals(1, detail.units().size());
        assertEquals(2, detail.sites().size());
        assertEquals(15L, detail.totalSalesTx());
    }

    @Test
    @SuppressWarnings("unchecked")
    void salespersonControllerValidatesAutoIncrementsAndFilters() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(5L, 8L);

        SalespersonController controller = new SalespersonController(jdbc);

        assertEquals(0, controller.findAll("SPG", 1, 1, 1, true).size());

        ResponseEntity<?> missingSite = controller.save(new SalespersonController.SalespersonSaveRequest(
                null, "SPG-05", "Rudi Hartono", null, null, true
        ));
        assertEquals(HttpStatus.BAD_REQUEST, missingSite.getStatusCode());

        // Optional partnerId: works with null (internal SPG) and non-null (partner SPG)
        ResponseEntity<?> created = controller.save(new SalespersonController.SalespersonSaveRequest(
                null, "SPG-05", "Rudi Hartono", 1, 1, true
        ));
        assertEquals(HttpStatus.OK, created.getStatusCode());
        SalespersonController.SalespersonSavedDto savedDto = (SalespersonController.SalespersonSavedDto) created.getBody();
        assertEquals(8L, savedDto.salespersonId());
        assertEquals(1, savedDto.partnerId());
    }

    @Test
    void skuControllerValidatesBrandAndDiscountRules() {
        SkuRepository skuRepo = mock(SkuRepository.class);
        SkuBarcodeRepository bcRepo = mock(SkuBarcodeRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        SkuController controller = new SkuController(skuRepo, bcRepo, jdbc);

        SkuEntity missingBrand = new SkuEntity();
        missingBrand.setSkuCode("SKU-1");
        missingBrand.setSkuName("Produk 1");
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(missingBrand).getStatusCode());

        SkuEntity invalidRate = new SkuEntity();
        invalidRate.setSkuCode("SKU-1");
        invalidRate.setSkuName("Produk 1");
        invalidRate.setBrandId(101);
        invalidRate.setDisctype("RATE");
        invalidRate.setDiscvalue(BigDecimal.valueOf(120));
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(invalidRate).getStatusCode());

        // Consignment == true requires partnerId
        SkuEntity consignmentWithoutPartner = new SkuEntity();
        consignmentWithoutPartner.setSkuCode("SKU-CON-1");
        consignmentWithoutPartner.setSkuName("Produk Konsinyasi Tanpa Partner");
        consignmentWithoutPartner.setBrandId(102);
        consignmentWithoutPartner.setIsConsignment(true);
        consignmentWithoutPartner.setPartnerId(null);
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(consignmentWithoutPartner).getStatusCode());

        // Consignment == false forbids partnerId
        SkuEntity regularWithPartner = new SkuEntity();
        regularWithPartner.setSkuCode("SKU-REG-1");
        regularWithPartner.setSkuName("Produk Reguler Isi Partner");
        regularWithPartner.setBrandId(101);
        regularWithPartner.setIsConsignment(false);
        regularWithPartner.setPartnerId(1);
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(regularWithPartner).getStatusCode());

        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(1010L, 25L, 1011L, 26L);
        when(skuRepo.save(any(SkuEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SkuEntity validSku = new SkuEntity();
        validSku.setSkuCode("SKU-OK");
        validSku.setSkuName("Produk Valid");
        validSku.setBrandId(101);
        validSku.setIsConsignment(false);
        validSku.setPartnerId(null);
        validSku.setSellprice(BigDecimal.valueOf(500000));
        validSku.setDisctype("NONE");
        validSku.setDiscvalue(BigDecimal.valueOf(50)); // should auto-reset to 0 for NONE
        ResponseEntity<?> ok = controller.save(validSku);
        assertEquals(HttpStatus.OK, ok.getStatusCode());
        assertEquals(BigDecimal.ZERO, ((SkuEntity) ok.getBody()).getDiscvalue());

        SkuEntity validConsignmentSku = new SkuEntity();
        validConsignmentSku.setSkuCode("SKU-CON-OK");
        validConsignmentSku.setSkuName("Produk Konsinyasi Valid");
        validConsignmentSku.setBrandId(102);
        validConsignmentSku.setIsConsignment(true);
        validConsignmentSku.setPartnerId(1);
        ResponseEntity<?> okCons = controller.save(validConsignmentSku);
        assertEquals(HttpStatus.OK, okCons.getStatusCode());
        assertEquals(1, ((SkuEntity) okCons.getBody()).getPartnerId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void siteControllerValidatesMultiUnitAndOptionalMultiBrandRules() {
        SiteRepository siteRepo = mock(SiteRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        SiteController controller = new SiteController(siteRepo, jdbc);

        // 0. Must choose sitetypeId and sitegradeId, and validate email format if provided
        ResponseEntity<?> missingTypeOrGrade = controller.save(new SiteController.SiteSaveRequest(
                null, "JKT05", "Metro Plaza Senayan", null, null, null, null, null, (short) 1, true, List.of(1), List.of()
        ));
        assertEquals(HttpStatus.BAD_REQUEST, missingTypeOrGrade.getStatusCode());

        ResponseEntity<?> invalidSiteEmail = controller.save(new SiteController.SiteSaveRequest(
                null, "JKT05", "Metro Plaza Senayan", "METRO PS", "Jl. Asia Afrika", "021-5725353", "invalid-email",
                (short) 1, (short) 1, true, List.of(1), List.of()
        ));
        assertEquals(HttpStatus.BAD_REQUEST, invalidSiteEmail.getStatusCode());

        // 1. Must choose at least 1 unit
        ResponseEntity<?> noUnits = controller.save(new SiteController.SiteSaveRequest(
                null, "JKT05", "Metro Plaza Senayan", null, null, null, null, (short) 1, (short) 1, true, List.of(), List.of()
        ));
        assertEquals(HttpStatus.BAD_REQUEST, noUnits.getStatusCode());

        // 2. Rejects brand that does not belong to any selected unit (Brand 201 is in Unit 2, but only Unit 1 selected)
        when(jdbc.query(anyString(), any(RowMapper.class), eq(201))).thenReturn(List.of(2));
        ResponseEntity<?> invalidBrand = controller.save(new SiteController.SiteSaveRequest(
                null, "JKT05", "Metro Plaza Senayan", null, null, null, null, (short) 1, (short) 1, true, List.of(1), List.of(201)
        ));
        assertEquals(HttpStatus.BAD_REQUEST, invalidBrand.getStatusCode());

        // 3. Multi-unit with empty brandIds => includes all brands in selected units (0 rows inserted into site_brand)
        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(5);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(2L);
        when(siteRepo.save(any(SiteEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> allBrandsSaved = controller.save(new SiteController.SiteSaveRequest(
                null, "JKT05", "Metro Plaza Senayan",
                "METRO Department Store - Plaza Senayan", "Plaza Senayan Lt. 1-3, Jakarta Pusat", "021-5725353", "ps@metroindonesia.com",
                (short) 1, (short) 2, true, List.of(1, 2), List.of()
        ));
        assertEquals(HttpStatus.OK, allBrandsSaved.getStatusCode());
        SiteEntity savedSite = (SiteEntity) allBrandsSaved.getBody();
        assertEquals(5, savedSite.getSiteId());
        assertEquals("METRO Department Store - Plaza Senayan", savedSite.getSiteTitle());
        assertEquals("Plaza Senayan Lt. 1-3, Jakarta Pusat", savedSite.getSiteAddress());
        assertEquals("021-5725353", savedSite.getSitePhone());
        assertEquals("ps@metroindonesia.com", savedSite.getSiteEmail());
        assertEquals((short) 1, savedSite.getSitetypeId());
        assertEquals((short) 2, savedSite.getSitegradeId());
        verify(jdbc).update("INSERT INTO site_unit (site_id, unit_id) VALUES (?, ?)", 5, 1);
        verify(jdbc).update("INSERT INTO site_unit (site_id, unit_id) VALUES (?, ?)", 5, 2);

        // 4. Multi-unit with explicit valid brands => inserts into site_brand
        when(siteRepo.findById(5)).thenReturn(Optional.of(savedSite));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(101))).thenReturn(List.of(1));
        ResponseEntity<?> explicitBrandsSaved = controller.save(new SiteController.SiteSaveRequest(
                5, "JKT05", "Metro Plaza Senayan",
                "METRO Department Store - Plaza Senayan", "Plaza Senayan Lt. 1-3", "021-5725353", "ps@metroindonesia.com",
                (short) 2, (short) 1, true, List.of(1, 2), List.of(101, 201)
        ));
        assertEquals(HttpStatus.OK, explicitBrandsSaved.getStatusCode());
        verify(jdbc).update("INSERT INTO site_brand (site_id, brand_id) VALUES (?, ?)", 5, 101);
        verify(jdbc).update("INSERT INTO site_brand (site_id, brand_id) VALUES (?, ?)", 5, 201);
    }

    @Test
    @SuppressWarnings("unchecked")
    void sitetypeAndSitegradeControllersValidateSaveAndReturnDetails() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Short.class))).thenReturn((short) 5, (short) 4);

        SitetypeController typeCtrl = new SitetypeController(jdbc);
        assertEquals(HttpStatus.BAD_REQUEST, typeCtrl.save(new SitetypeController.SitetypeRequest(null, "")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, typeCtrl.save(new SitetypeController.SitetypeRequest(null, "T".repeat(31))).getStatusCode());

        ResponseEntity<?> createdType = typeCtrl.save(new SitetypeController.SitetypeRequest(null, "Pop-up Store"));
        assertEquals(HttpStatus.OK, createdType.getStatusCode());
        assertEquals((short) 5, ((SitetypeController.SitetypeDto) createdType.getBody()).sitetypeId());

        when(jdbc.query(anyString(), any(RowMapper.class), eq((short) 1)))
                .thenReturn(List.of(new SitetypeController.SitetypeDto((short) 1, "Main Store", 2L)))
                .thenReturn(List.of(new SitetypeController.RelatedSiteDto(1, "JKT01", "Metro Pondok Indah", (short) 1, "A", 2L, true)))
                .thenReturn(List.of(new SitegradeController.SitegradeDto((short) 1, "A", 1L)))
                .thenReturn(List.of(new SitegradeController.RelatedSiteDto(1, "JKT01", "Metro Pondok Indah", (short) 1, "Main Store", 2L, true)));
        SitetypeController.SitetypeDetailDto typeDetail = typeCtrl.findById((short) 1);
        assertEquals("Main Store", typeDetail.sitetypeName());
        assertEquals(1, typeDetail.sites().size());

        SitegradeController gradeCtrl = new SitegradeController(jdbc);
        assertEquals(HttpStatus.BAD_REQUEST, gradeCtrl.save(new SitegradeController.SitegradeRequest(null, "   ")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, gradeCtrl.save(new SitegradeController.SitegradeRequest(null, "G".repeat(31))).getStatusCode());

        ResponseEntity<?> createdGrade = gradeCtrl.save(new SitegradeController.SitegradeRequest(null, "D"));
        assertEquals(HttpStatus.OK, createdGrade.getStatusCode());
        assertEquals((short) 4, ((SitegradeController.SitegradeDto) createdGrade.getBody()).sitegradeId());

        SitegradeController.SitegradeDetailDto gradeDetail = gradeCtrl.findById((short) 1);
        assertEquals("A", gradeDetail.sitegradeName());
        assertEquals(1, gradeDetail.sites().size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void crudControllersSupportServerSidePagination() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(6L);
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(15L);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());

        UnitController unitCtrl = new UnitController(jdbc);
        pos.admin.dto.PageResponse<UnitController.UnitDto> unitPage = unitCtrl.findPaged(99, 5); // clamps page 99 -> 1 (last page of 2)
        assertEquals(6L, unitPage.totalElements());
        assertEquals(2, unitPage.totalPages());
        assertEquals(1, unitPage.page());

        SiteController siteCtrl = new SiteController(mock(SiteRepository.class), jdbc);
        pos.admin.dto.PageResponse<SiteController.SiteRowDto> sitePage = siteCtrl.findPaged(null, null, null, null, null, null, 0, 10);
        assertEquals(15L, sitePage.totalElements());
        assertEquals(2, sitePage.totalPages());
        assertEquals(0, sitePage.page());

        SitetypeController sitetypeCtrl = new SitetypeController(jdbc);
        pos.admin.dto.PageResponse<SitetypeController.SitetypeDto> sitetypePage = sitetypeCtrl.findPaged(null, 0, 10);
        assertEquals(15L, sitetypePage.totalElements());

        SitegradeController sitegradeCtrl = new SitegradeController(jdbc);
        pos.admin.dto.PageResponse<SitegradeController.SitegradeDto> sitegradePage = sitegradeCtrl.findPaged(null, 0, 10);
        assertEquals(15L, sitegradePage.totalElements());

        UserController userCtrl = new UserController(mock(UserRepository.class), mock(PasswordEncoder.class), jdbc);
        pos.admin.dto.PageResponse<UserController.UserRowDto> userPage = userCtrl.findPaged(null, null, null, null, null, null, null, null, 0, 10);
        assertEquals(15L, userPage.totalElements());
        assertEquals(2, userPage.totalPages());

        SalespersonController spCtrl = new SalespersonController(jdbc);
        pos.admin.dto.PageResponse<SalespersonController.SalespersonRowDto> spPage = spCtrl.findPaged(null, null, null, null, null, 0, 10);
        assertEquals(15L, spPage.totalElements());
        assertEquals(2, spPage.totalPages());

        TerminalController termCtrl = new TerminalController(mock(pos.admin.repository.TerminalRepository.class), jdbc);
        pos.admin.dto.PageResponse<TerminalController.TerminalRowDto> termPage = termCtrl.findPaged(null, null, 0, 10);
        assertEquals(15L, termPage.totalElements());
        assertEquals(2, termPage.totalPages());

        PromoController promoCtrl = new PromoController(mock(pos.admin.repository.PromoRepository.class), jdbc);
        pos.admin.dto.PageResponse<PromoController.PromoRowDto> promoPage = promoCtrl.findPaged(null, null, null, null, null, null, null, 0, 10);
        assertEquals(15L, promoPage.totalElements());
        assertEquals(2, promoPage.totalPages());

        PartnerController partnerCtrl = new PartnerController(jdbc);
        pos.admin.dto.PageResponse<PartnerController.PartnerDto> partnerPage = partnerCtrl.findPaged(null, null, 0, 10);
        assertEquals(15L, partnerPage.totalElements());
        assertEquals(2, partnerPage.totalPages());
    }

    @Test
    @SuppressWarnings("unchecked")
    void partnerControllerValidatesAutoIncrementsAndReturnsDetail() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        PartnerController controller = new PartnerController(jdbc);

        assertEquals(HttpStatus.BAD_REQUEST, controller.save(new PartnerController.PartnerRequest(null, "  ", true)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.save(new PartnerController.PartnerRequest(null, "P".repeat(256), true)).getStatusCode());

        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(7);
        ResponseEntity<?> created = controller.save(new PartnerController.PartnerRequest(null, "PT Mitra Konsinyasi Baru", true));
        assertEquals(HttpStatus.OK, created.getStatusCode());
        assertEquals(7, ((PartnerController.PartnerDto) created.getBody()).partnerId());

        when(jdbc.queryForObject(anyString(), eq(Long.class), eq(1))).thenReturn(135L);
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1)))
                .thenReturn(List.of(new PartnerController.PartnerDto(1, "PT Mitra Mode Nusantara", true, 4L, 140L, 1L, 2L, 1L)))
                .thenReturn(List.of(new PartnerController.PartnerBrandDto(102, "CLARKS", "Clarks Originals", "UNIT-FSH", "Metro Fashion", 35L, true)))
                .thenReturn(List.of(new PartnerController.PartnerUserDto(11L, "partner_mode", "PIC Mitra Mode", "pic@mitramode.co.id", "PARTNER", true)))
                .thenReturn(List.of(new PartnerController.PartnerSalespersonDto(2L, "SPG-02", "Dewi Lestari", "JKT02", "Gandaria City", true)));

        PartnerController.PartnerDetailDto detail = controller.findById(1);
        assertEquals("PT Mitra Mode Nusantara", detail.partnerName());
        assertEquals(135L, detail.activeSkus());
        assertEquals(1, detail.brands().size());
        assertEquals(1, detail.users().size());
        assertEquals(1, detail.salespersons().size());

        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of(new PartnerController.PartnerOptionDto(1, "PT Mitra Mode Nusantara", true)));
        assertEquals(1, controller.findOptions("mitra", true).size());
    }
}
