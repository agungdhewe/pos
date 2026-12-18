export const endpoints = {
    dashboard: { title: 'Dashboard', url: '/api/admin/dashboard' },
    sales: { title: 'Sales (Transaksi)', url: '/api/admin/sales', cols: ['txNumber', 'siteCode', 'terminalCode', 'cashierName', 'txDate', 'txstatusCode', 'netAmount'] },
    units: { title: 'Unit Bisnis', url: '/api/admin/units', cols: ['unitId', 'unitCode', 'unitName', 'description', 'totalBrands', 'totalSites', 'totalUsers', 'isActive'] },
    brands: { title: 'Brand', url: '/api/admin/brands', cols: ['brandId', 'brandCode', 'brandName', 'unitLabel', 'totalSites', 'totalSkus', 'isActive'] },
    skus: { title: 'Master SKU', url: '/api/admin/skus', cols: ['skuId', 'skuCode', 'skuName', 'productCode', 'brandLabel', 'unitLabel', 'sellprice', 'skuStatus', 'syncVersion'] },
    sites: { title: 'Cabang (Site)', url: '/api/admin/sites', cols: ['siteId', 'siteCode', 'siteName', 'managedUnits', 'siteBrandsSummary', 'terminalCount', 'isActive'] },
    terminals: { title: 'Terminal', url: '/api/admin/terminals', cols: ['terminalId', 'terminalCode', 'siteId', 'terminalName', 'online', 'lastSyncAt', 'isActive'] },
    users: { title: 'Pengguna', url: '/api/admin/users', cols: ['userId', 'username', 'fullName', 'email', 'roleLabel', 'managedUnits', 'managedSites', 'lastLoginAt', 'isActive'] },
    salespersons: { title: 'Salesperson (SPG)', url: '/api/admin/salespersons', cols: ['salespersonId', 'salespersonCode', 'salespersonName', 'siteLabel', 'managedUnits', 'totalTxCount', 'totalSalesAmount', 'isActive'] },
    roles: { title: 'Role', url: '/api/admin/roles', cols: ['roleId', 'roleCode', 'roleName'] },
    promos: { title: 'Promo', url: '/api/admin/promos', cols: ['promoId', 'promoCode', 'promoName', 'promoUnitBrand', 'promoType', 'promoBenefit', 'promoPeriod', 'promoScope', 'priority', 'isActive'] },
    branchPrices: { title: 'Harga Khusus Cabang', url: '/api/admin/branch-prices', cols: ['siteCode', 'skuCode', 'skuName', 'sellprice', 'disctype', 'discvalue', 'effectiveFrom', 'effectiveTo'] },
    reports: { title: 'Laporan Penjualan & Shift', url: '/api/admin/reports/summary' },
    auditLogs: { title: 'Audit Log', url: '/api/admin/audit-logs', cols: ['auditId', 'siteCode', 'terminalCode', 'username', 'action', 'entityName', 'entityId', 'reason', 'createdAt'] }
};

export const PAGINATED_LABELS = {
    units: 'Unit',
    brands: 'Brand',
    skus: 'SKU',
    sites: 'Cabang',
    terminals: 'Terminal',
    users: 'Pengguna',
    salespersons: 'Salesperson',
    roles: 'Role',
    promos: 'Promo',
    branchPrices: 'Harga Cabang',
    sales: 'Transaksi',
    auditLogs: 'Audit Log'
};

export const EDITABLE_TABS = ['units', 'brands', 'skus', 'sites', 'terminals', 'users', 'salespersons', 'promos'];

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
    skus: 'skuFilterBar',
    terminals: 'terminalFilterBar',
    sales: 'salesFilterBar',
    promos: 'promoFilterBar',
    users: 'userFilterBar',
    salespersons: 'salespersonFilterBar',
    sites: 'siteFilterBar',
    brands: 'brandFilterBar'
};
