export const endpoints = {
    dashboard: { title: 'Dashboard', url: '/api/admin/dashboard' },
    sales: { title: 'Sales (Transaksi)', url: '/api/admin/sales', cols: ['txNumber', 'siteCode', 'terminalCode', 'cashierName', 'txDate', 'txstatusCode', 'netAmount'] },
    shift: { title: 'Shift Kasir', url: '/api/admin/shifts', cols: ['shiftId', 'siteCode', 'terminalCode', 'cashierName', 'openedAt', 'closedAt', 'openingCash', 'totalSales', 'closingCash', 'variance', 'shiftStatus'] },
    unit: { title: 'Unit Bisnis', url: '/api/admin/units', cols: ['unitId', 'unitCode', 'unitName', 'description', 'totalBrands', 'totalSites', 'totalUsers', 'isActive'] },
    partner: { title: 'Partner (Konsinyasi)', url: '/api/admin/partners', cols: ['partnerId', 'partnerName', 'totalBrands', 'totalSkus', 'totalPromos', 'totalSalespersons', 'totalUsers', 'isActive'] },
    brand: { title: 'Brand', url: '/api/admin/brands', cols: ['brandId', 'brandCode', 'brandName', 'unitLabel', 'consignmentPartnerLabel', 'totalSites', 'totalSkus', 'isActive'] },
    group: { title: 'Group Produk', url: '/api/admin/groups', cols: ['groId', 'groName', 'groDescr', 'totalCategories', 'totalSkus'] },
    category: { title: 'Category Produk', url: '/api/admin/categories', cols: ['ctgId', 'ctgCode', 'ctgName', 'groName', 'ctgDescr', 'totalSkus', 'isActive'] },
    season: { title: 'Season Koleksi', url: '/api/admin/seasons', cols: ['seaId', 'seaCode', 'seaName', 'seaYear', 'seagroup', 'totalSkus', 'isActive'] },
    sku: { title: 'Master SKU', url: '/api/admin/skus', cols: ['skuId', 'skuCode', 'skuName', 'productCode', 'brandLabel', 'unitLabel', 'sellprice', 'skuStatus', 'syncVersion'] },
    site: { title: 'Site', url: '/api/admin/sites', cols: ['siteId', 'siteCode', 'siteName', 'sitetypeLabel', 'sitegradeLabel', 'managedUnits', 'siteBrandsSummary', 'terminalCount', 'isActive'] },
    sitetype: { title: 'Site Type', url: '/api/admin/sitetypes', cols: ['sitetypeId', 'sitetypeName', 'totalSites'] },
    sitegrade: { title: 'Site Grade', url: '/api/admin/sitegrades', cols: ['sitegradeId', 'sitegradeName', 'totalSites'] },
    terminal: { title: 'Terminal', url: '/api/admin/terminals', cols: ['terminalId', 'terminalCode', 'siteId', 'terminalName', 'online', 'lastSyncAt', 'isActive'] },
    paymentmethod: { title: 'Payment Method', url: '/api/admin/payment-methods', cols: ['paymentmethodId', 'paymentmethodCode', 'paymentmethodName', 'totalDevices', 'totalTxCount', 'totalPaymentAmount', 'isActive'] },
    binset: { title: 'BIN Set (Kartu Kredit/Debit)', url: '/api/admin/binsets', cols: ['binsetId', 'binsetName', 'binsSummary', 'totalBins', 'isActive'] },
    device: { title: 'Device', url: '/api/admin/devices', cols: ['deviceId', 'deviceCode', 'deviceName', 'siteLabel', 'paymentMethodLabel', 'totalTxCount', 'totalPaymentAmount', 'isActive'] },
    user: { title: 'User', url: '/api/admin/users', cols: ['userId', 'userInfo', 'userRolePartner', 'userAuthority', 'userStatusLogin'] },
    salesperson: { title: 'Sales Person (SPG)', url: '/api/admin/salespersons', cols: ['salespersonId', 'salespersonCode', 'salespersonName', 'siteLabel', 'partnerLabel', 'managedUnits', 'totalTxCount', 'totalSalesAmount', 'isActive'] },
    customer: { title: 'Customer', url: '/api/admin/customers', cols: ['customerId', 'customerCode', 'customerName', 'gender', 'phone', 'email', 'totalTxCount', 'totalSalesAmount', 'isActive'] },
    role: { title: 'Role', url: '/api/admin/roles', cols: ['roleId', 'roleCode', 'roleName', 'allowWebLogin', 'allowViewItemCost', 'roleMenusSummary'] },
    menusidebar: { title: 'Menu Sidebar', url: '/api/admin/menus' },
    promoitem: { title: 'Promo Item', url: '/api/admin/promoitems', cols: ['rowNumber', 'promoInfo', 'promoTypeScope', 'promoBenefit', 'promoSchedulePeriod', 'priority', 'isActive'] },
    sitePrice: { title: 'Harga per Site', url: '/api/admin/branch-prices', cols: ['siteCode', 'skuCode', 'skuName', 'sellprice', 'disctype', 'discvalue', 'effectiveFrom', 'effectiveTo'] },
    report: { title: 'Laporan Penjualan & Shift', url: '/api/admin/reports/summary' },
    auditLog: { title: 'Audit Log', url: '/api/admin/audit-logs', cols: ['auditId', 'siteCode', 'terminalCode', 'username', 'action', 'entityName', 'entityId', 'reason', 'createdAt'] },
    profile: { title: 'My Profile', url: '/api/admin/profile' }
};

export const PAGINATED_LABELS = {
    unit: 'Unit',
    partner: 'Partner',
    brand: 'Brand',
    group: 'Group',
    category: 'Category',
    season: 'Season',
    sku: 'SKU',
    site: 'Site',
    sitetype: 'Site Type',
    sitegrade: 'Site Grade',
    terminal: 'Terminal',
    paymentmethod: 'Payment Method',
    binset: 'BIN Set',
    device: 'Device',
    user: 'Pengguna',
    salesperson: 'Salesperson',
    customer: 'Customer',
    role: 'Role',
    promoitem: 'Promo Item',
    sitePrice: 'Harga per Site',
    sales: 'Transaksi',
    shift: 'Shift',
    auditLog: 'Audit Log'
};

export const EDITABLE_TABS = ['unit', 'partner', 'brand', 'group', 'category', 'season', 'sku', 'site', 'sitetype', 'sitegrade', 'terminal', 'paymentmethod', 'binset', 'device', 'user', 'salesperson', 'customer', 'promoitem'];

export const DAY_LABELS = [
    { val: '1', label: 'Sen' },
    { val: '2', label: 'Sel' },
    { val: '3', label: 'Rab' },
    { val: '4', label: 'Kam' },
    { val: '5', label: 'Jum' },
    { val: '6', label: 'Sab' },
    { val: '7', label: 'Min' }
];

export const FILTER_BAR_IDS = {
    partner: 'partnerFilterBar',
    sku: 'skuFilterBar',
    terminal: 'terminalFilterBar',
    paymentmethod: 'paymentmethodFilterBar',
    binset: 'binsetFilterBar',
    device: 'deviceFilterBar',
    sales: 'salesFilterBar',
    shift: 'shiftFilterBar',
    promoitem: 'promoFilterBar',
    user: 'userFilterBar',
    salesperson: 'salespersonFilterBar',
    customer: 'customerFilterBar',
    site: 'siteFilterBar',
    sitetype: 'sitetypeFilterBar',
    sitegrade: 'sitegradeFilterBar',
    brand: 'brandFilterBar',
    group: 'groupFilterBar',
    category: 'categoryFilterBar',
    season: 'seasonFilterBar'
};
