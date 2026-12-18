const endpoints = {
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

let currentTab = 'skus';
let currentRows = [];

const PAGINATED_LABELS = {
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

const tabPageState = {
    units: { page: 0, size: 15 },
    brands: { page: 0, size: 15 },
    skus: { page: 0, size: 25 },
    sites: { page: 0, size: 15 },
    terminals: { page: 0, size: 15 },
    users: { page: 0, size: 15 },
    salespersons: { page: 0, size: 15 },
    roles: { page: 0, size: 15 },
    promos: { page: 0, size: 15 },
    branchPrices: { page: 0, size: 15 },
    sales: { page: 0, size: 15 },
    auditLogs: { page: 0, size: 15 }
};

function resetTabPage(tab) {
    if (tabPageState[tab]) {
        tabPageState[tab].page = 0;
    }
}

function escapeHtml(str) {
    return String(str ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function showNotice(message, variant = 'danger', title = null) {
    const container = document.getElementById('appToastContainer');
    if (!container) return;

    const metaMap = {
        danger: { icon: 'bi-exclamation-octagon-fill text-danger', defaultTitle: 'Terjadi Kesalahan', border: 'border-danger' },
        warning: { icon: 'bi-exclamation-triangle-fill text-warning', defaultTitle: 'Perhatian', border: 'border-warning' },
        success: { icon: 'bi-check-circle-fill text-success', defaultTitle: 'Berhasil', border: 'border-success' },
        info: { icon: 'bi-info-circle-fill text-info', defaultTitle: 'Informasi', border: 'border-info' }
    };
    const cfg = metaMap[variant] || metaMap.danger;
    const delay = (variant === 'success' || variant === 'info') ? 3500 : 6000;

    const toastEl = document.createElement('div');
    toastEl.className = `toast border-start border-4 ${cfg.border} bg-body shadow`;
    toastEl.setAttribute('role', 'alert');
    toastEl.setAttribute('aria-live', 'assertive');
    toastEl.setAttribute('aria-atomic', 'true');
    toastEl.innerHTML = `
        <div class="toast-header bg-body-tertiary">
            <i class="bi ${cfg.icon} me-2"></i>
            <strong class="me-auto">${escapeHtml(title || cfg.defaultTitle)}</strong>
            <button type="button" class="btn-close" data-bs-dismiss="toast" aria-label="Tutup"></button>
        </div>
        <div class="toast-body small">${escapeHtml(message)}</div>
    `;
    container.appendChild(toastEl);
    const toast = new bootstrap.Toast(toastEl, { delay });
    toastEl.addEventListener('hidden.bs.toast', () => toastEl.remove());
    toast.show();
}

function showConfirmDialog({
    title = 'Konfirmasi Penghapusan',
    itemLabel = '',
    message = 'Apakah Anda yakin ingin menghapus data berikut?',
    subNote = 'Tindakan penghapusan ini tidak dapat dibatalkan.',
    confirmText = 'Ya, Hapus'
} = {}) {
    return new Promise(resolve => {
        const modalEl = document.getElementById('appConfirmModal');
        const titleEl = document.getElementById('appConfirmTitle');
        const bodyEl = document.getElementById('appConfirmBody');
        const okBtn = document.getElementById('appConfirmOkBtn');

        titleEl.innerHTML = `<i class="bi bi-exclamation-triangle-fill text-danger"></i><span>${escapeHtml(title)}</span>`;
        bodyEl.innerHTML = `
            <p class="mb-2 small">${escapeHtml(message)}</p>
            ${itemLabel ? `<div class="bg-body-tertiary border rounded-3 px-3 py-2 mb-2 fw-semibold small text-break">${escapeHtml(itemLabel)}</div>` : ''}
            ${subNote ? `<div class="text-body-secondary small">${escapeHtml(subNote)}</div>` : ''}
        `;
        okBtn.innerHTML = `<i class="bi bi-trash me-1"></i>${escapeHtml(confirmText)}`;

        const hadOpenModal = Boolean(document.querySelector('.modal.show'));
        let settled = false;

        const onOk = () => {
            settled = true;
            bootstrap.Modal.getOrCreateInstance(modalEl).hide();
        };

        const onShown = () => {
            const backdrops = document.querySelectorAll('.modal-backdrop');
            if (hadOpenModal && backdrops.length > 1) {
                backdrops[backdrops.length - 1].classList.add('confirm-backdrop');
            }
            okBtn.focus();
        };

        const onHidden = () => {
            okBtn.removeEventListener('click', onOk);
            modalEl.removeEventListener('shown.bs.modal', onShown);
            modalEl.removeEventListener('hidden.bs.modal', onHidden);
            if (document.querySelector('.modal.show')) {
                document.body.classList.add('modal-open');
            }
            resolve(settled);
        };

        okBtn.addEventListener('click', onOk);
        modalEl.addEventListener('shown.bs.modal', onShown);
        modalEl.addEventListener('hidden.bs.modal', onHidden);
        bootstrap.Modal.getOrCreateInstance(modalEl).show();
    });
}

let allUnitsCache = [];
let allBrandsCache = [];
let allSitesCache = [];
let allRolesCache = [];

function formatNumberComma(val) {
    return Number(val ?? 0).toLocaleString('en-US', { maximumFractionDigits: 0 });
}

function formatCell(col, val, row) {
    if (col === 'isActive') {
        return val
            ? '<span class="badge text-bg-success">Aktif</span>'
            : '<span class="badge text-bg-secondary">Nonaktif</span>';
    }
    if (col === 'online') {
        return val
            ? '<span class="badge text-bg-success"><i class="bi bi-circle-fill me-1" style="font-size:0.5rem;"></i>Online</span>'
            : '<span class="badge text-bg-secondary"><i class="bi bi-circle-fill me-1" style="font-size:0.5rem;"></i>Offline</span>';
    }
    if (col === 'lastSyncAt') {
        if (!row?.isActive || !val) return '-';
        const diffMin = Math.max(0, Math.floor((Date.now() - new Date(val).getTime()) / 60000));
        let text;
        if (diffMin < 1) text = 'Baru saja';
        else if (diffMin < 60) text = `${diffMin} menit yang lalu`;
        else if (diffMin < 1440) text = `${Math.floor(diffMin / 60)} jam yang lalu`;
        else text = `${Math.floor(diffMin / 1440)} hari yang lalu`;

        const color = diffMin < 15 ? 'success' : (diffMin <= 60 ? 'warning' : 'danger');
        return `<span class="badge text-bg-${color}">${text}</span>`;
    }
    if (col === 'sellprice') {
        return formatNumberComma(val);
    }
    if (col === 'todaySalesAmount' || col === 'netAmount' || col === 'totalSalesAmount') {
        return `<span class="fw-semibold">Rp ${Number(val ?? 0).toLocaleString('id-ID')}</span>`;
    }
    if (col === 'txDate') {
        return val ? `<span class="small">${val.replace('T', ' ').slice(0, 19)}</span>` : '-';
    }
    if (col === 'txstatusCode') {
        const color = val === 'PAID' ? 'success' : (val === 'VOID' ? 'danger' : 'warning');
        return `<span class="badge text-bg-${color}">${val}</span>`;
    }
    if (col === 'todaySalesQty' || col === 'todayTxCount' || col === 'totalTxCount') {
        return Number(val ?? 0).toLocaleString('id-ID');
    }
    if (col === 'email') {
        return val ? `<span class="small">${val}</span>` : '<span class="text-body-secondary small">-</span>';
    }
    if (col === 'siteLabel' && row) {
        return `<span class="fw-medium" title="${row.siteName || ''}">${row.siteCode || row.siteId}</span> <span class="text-body-secondary small">${row.siteName ? '— ' + row.siteName : ''}</span>`;
    }
    if (col === 'promoType') {
        const colorMap = { ITEM_DISC: 'primary', TX_DISC: 'info', BUY_X_GET_Y: 'warning', BUNDLE: 'dark' };
        return `<span class="badge text-bg-${colorMap[val] || 'secondary'}">${val ?? '-'}</span>`;
    }
    if (col === 'promoBenefit' && row) {
        if (row.discountType === 'RATE') {
            const cap = row.maxDiscountAmount != null ? ` <span class="text-body-secondary small">(maks Rp ${formatNumberComma(row.maxDiscountAmount)})</span>` : '';
            return `<span class="fw-semibold">${Number(row.discountValue ?? 0)}%</span>${cap}`;
        }
        if (row.discountType === 'VALUE') {
            return `<span class="fw-semibold">Rp ${formatNumberComma(row.discountValue)}</span>`;
        }
        if (row.discountType === 'FREE_ITEM') {
            return `<span class="fw-semibold">Gratis ${Number(row.discountValue ?? 1)} item</span>`;
        }
        return '<span class="text-body-secondary">-</span>';
    }
    if (col === 'promoPeriod' && row) {
        const s = row.startAt ? row.startAt.replace('T', ' ').slice(0, 16) : '-';
        const e = row.endAt ? row.endAt.replace('T', ' ').slice(0, 16) : '-';
        return `<div class="small text-nowrap">${s}<br><span class="text-body-secondary">s/d ${e}</span></div>`;
    }
    if (col === 'promoScope' && row) {
        const itemBadge = `<span class="badge text-bg-light border text-dark me-1"><i class="bi bi-box-seam me-1"></i>${row.itemCount ?? 0} Item</span>`;
        const siteLabel = (row.siteCount ?? 0) > 0 ? `${row.siteCount} Cabang` : 'Semua Cabang';
        const siteBadge = `<span class="badge text-bg-light border text-dark me-1"><i class="bi bi-shop me-1"></i>${siteLabel}</span>`;
        const tierBadge = (row.tierCount ?? 0) > 0 ? `<span class="badge text-bg-light border text-dark"><i class="bi bi-layers me-1"></i>${row.tierCount} Tier</span>` : '';
        return `<div class="text-nowrap">${itemBadge}${siteBadge}${tierBadge}</div>`;
    }
    if (col === 'priority' && row && row.promoCode !== undefined) {
        const combo = row.isCombinable ? ' <span class="badge text-bg-info ms-1" title="Dapat digabung promo lain">Combo</span>' : '';
        return `${val ?? 100}${combo}`;
    }
    if (col === 'unitLabel' && row) {
        if (!row.unitCode && !row.unitId) return '<span class="text-body-secondary">-</span>';
        return `<span class="badge text-bg-light border text-dark" title="${row.unitName || ''}">${row.unitCode || ('Unit ' + row.unitId)}</span>`;
    }
    if (col === 'brandLabel' && row) {
        if (!row.brandCode && !row.brandId) return '<span class="text-body-secondary">-</span>';
        return `<span class="fw-medium" title="${row.brandName || ''}">${row.brandCode || ('Brand ' + row.brandId)}</span>`;
    }
    if (col === 'skuStatus' && row) {
        return row.skuIsdisabled
            ? '<span class="badge text-bg-secondary">Nonaktif</span>'
            : '<span class="badge text-bg-success">Aktif</span>';
    }
    if (col === 'roleLabel' && row) {
        const color = row.roleCode === 'ADMIN' ? 'danger' : (row.roleCode === 'SUPERVISOR' ? 'primary' : 'secondary');
        return `<span class="badge text-bg-${color}">${row.roleCode || row.roleId}</span>`;
    }
    if (col === 'managedUnits' && row) {
        const list = row.units || [];
        if (!list.length) return '<span class="text-body-secondary small">Belum diatur</span>';
        const maxShow = 3;
        const shown = list.slice(0, maxShow)
            .map(u => `<span class="badge text-bg-light border text-dark me-1" title="${u.unitName}">${u.unitCode}</span>`)
            .join('');
        const extra = list.length > maxShow
            ? `<span class="badge text-bg-secondary" title="${list.slice(maxShow).map(u => u.unitCode + ' - ' + u.unitName).join(', ')}">+${list.length - maxShow} lainnya</span>`
            : '';
        return `<div class="text-nowrap">${shown}${extra}</div>`;
    }
    if (col === 'managedSites' && row) {
        const list = row.sites || [];
        if (!list.length) return '<span class="text-body-secondary small">Belum diatur</span>';
        const maxShow = 3;
        const shown = list.slice(0, maxShow)
            .map(s => `<span class="badge text-bg-info-subtle text-info-emphasis border me-1" title="${s.siteName}">${s.siteCode}</span>`)
            .join('');
        const extra = list.length > maxShow
            ? `<span class="badge text-bg-secondary" title="${list.slice(maxShow).map(s => s.siteCode + ' - ' + s.siteName).join(', ')}">+${list.length - maxShow} lainnya</span>`
            : '';
        return `<div class="text-nowrap">${shown}${extra}</div>`;
    }
    if (col === 'siteBrandsSummary' && row) {
        const effective = row.effectiveBrands || [];
        if (row.allUnitBrands) {
            return `<span class="badge text-bg-success-subtle text-success-emphasis border" title="${effective.map(b => b.brandCode).join(', ') || 'Semua Brand Unit'}"><i class="bi bi-check2-all me-1"></i>Semua Brand Unit (${effective.length})</span>`;
        }
        const explicit = row.explicitBrands || [];
        const maxShow = 3;
        const shown = explicit.slice(0, maxShow)
            .map(b => `<span class="badge text-bg-primary-subtle text-primary-emphasis border me-1" title="${b.brandName} (${b.unitCode})">${b.brandCode}</span>`)
            .join('');
        const extra = explicit.length > maxShow
            ? `<span class="badge text-bg-secondary" title="${explicit.slice(maxShow).map(b => b.brandCode).join(', ')}">+${explicit.length - maxShow} lainnya</span>`
            : '';
        return `<div class="text-nowrap">${shown}${extra}</div>`;
    }
    if (col === 'lastLoginAt') {
        if (!val) return '<span class="text-body-secondary small">Belum pernah login</span>';
        const info = formatRelativeLogin(val);
        return `<div class="small text-nowrap">${info.exact}<div>${info.badge}</div></div>`;
    }
    if (col === 'promoUnitBrand' && row) {
        const uBadge = `<span class="badge text-bg-light border text-dark" title="${row.unitName || ''}"><i class="bi bi-diagram-3 me-1"></i>${row.unitCode || row.unitId}</span>`;
        const bBadge = row.brandId
            ? `<div class="small mt-1"><span class="badge text-bg-primary-subtle text-primary-emphasis border">Brand: ${row.brandCode || row.brandId}</span></div>`
            : `<div class="small mt-1"><span class="badge text-bg-success-subtle text-success-emphasis border">Semua Barang Unit</span></div>`;
        return `<div>${uBadge}${bBadge}</div>`;
    }
    return val ?? '-';
}

function formatRelativeLogin(val) {
    if (!val) return { exact: 'Belum pernah login', badge: '<span class="badge text-bg-secondary">Belum pernah</span>' };
    const exact = val.replace('T', ' ').slice(0, 19);
    const diffMin = Math.max(0, Math.floor((Date.now() - new Date(val).getTime()) / 60000));
    let rel;
    if (diffMin < 1) rel = 'Baru saja';
    else if (diffMin < 60) rel = `${diffMin} menit lalu`;
    else if (diffMin < 1440) rel = `${Math.floor(diffMin / 60)} jam lalu`;
    else rel = `${Math.floor(diffMin / 1440)} hari lalu`;
    const color = diffMin < 60 ? 'success' : (diffMin < 1440 ? 'info' : 'secondary');
    return { exact, badge: `<span class="badge text-bg-${color}">${rel}</span>` };
}

function refreshSkuBrandFilterDropdown() {
    const select = document.getElementById('brandFilter');
    if (!select) return;
    const unitVal = document.getElementById('skuUnitFilter')?.value || '';
    const current = select.value;
    const filtered = allBrandsCache.filter(b => !unitVal || String(b.unitId) === String(unitVal));
    select.innerHTML = '<option value="">Semua Brand</option>' +
        filtered.map(b => `<option value="${b.brandId}">${b.brandCode} - ${b.brandName}</option>`).join('');
    if (filtered.some(b => String(b.brandId) === String(current))) {
        select.value = current;
    } else {
        select.value = '';
    }
}

function refreshSiteBrandFilterDropdown() {
    const select = document.getElementById('siteBrandFilter');
    if (!select) return;
    const unitVal = document.getElementById('siteUnitFilter')?.value || '';
    const current = select.value;
    const filtered = allBrandsCache.filter(b => !unitVal || String(b.unitId) === String(unitVal));
    select.innerHTML = '<option value="">Semua Brand</option>' +
        filtered.map(b => `<option value="${b.brandId}">${b.brandCode} - ${b.brandName}</option>`).join('');
    select.value = filtered.some(b => String(b.brandId) === String(current)) ? current : '';
}

function refreshSpSiteFilterDropdown() {
    const select = document.getElementById('spSiteFilter');
    if (!select) return;
    const unitVal = document.getElementById('spUnitFilter')?.value || '';
    const current = select.value;
    const filtered = allSitesCache.filter(s => !unitVal || (s.unitIds || []).includes(Number(unitVal)));
    select.innerHTML = '<option value="">Semua Cabang (Site)</option>' +
        filtered.map(s => `<option value="${s.siteId}">${s.siteCode} - ${s.siteName}</option>`).join('');
    select.value = filtered.some(s => String(s.siteId) === String(current)) ? current : '';
}

async function loadUnits() {
    try {
        const res = await fetch('/api/admin/units');
        if (!res.ok) return;
        allUnitsCache = await res.json();
        const opts = '<option value="">Semua Unit</option>' +
            allUnitsCache.map(u => `<option value="${u.unitId}">${u.unitCode} - ${u.unitName}</option>`).join('');
        ['skuUnitFilter', 'promoUnitFilter', 'spUnitFilter', 'siteUnitFilter', 'brandFilterUnit'].forEach(id => {
            const el = document.getElementById(id);
            if (el) {
                const cur = el.value;
                el.innerHTML = opts;
                el.value = cur;
            }
        });
    } catch (_) {}
}

async function loadRoles() {
    try {
        const res = await fetch('/api/admin/roles');
        if (!res.ok) return;
        allRolesCache = await res.json();
        const roleFilterEl = document.getElementById('userFilterRole');
        if (roleFilterEl) {
            const cur = roleFilterEl.value;
            roleFilterEl.innerHTML = '<option value="">Semua Role</option>' +
                allRolesCache.map(r => `<option value="${r.roleId}">${r.roleCode} - ${r.roleName}</option>`).join('');
            roleFilterEl.value = cur;
        }
    } catch (_) {}
}

async function loadBrands() {
    try {
        const res = await fetch('/api/admin/brands');
        if (!res.ok) return;
        allBrandsCache = await res.json();
        refreshSkuBrandFilterDropdown();
        refreshSiteBrandFilterDropdown();
    } catch (_) {}
}

async function loadSites() {
    try {
        const res = await fetch('/api/admin/sites');
        if (!res.ok) return;
        const sites = await res.json();
        allSitesCache = sites;
        const optionsHtml = '<option value="">Semua Site</option>' +
            sites.map(s => `<option value="${s.siteId}">${s.siteCode} - ${s.siteName}</option>`).join('');
        const select = document.getElementById('siteFilter');
        const current = select.value;
        select.innerHTML = optionsHtml;
        select.value = current;
        const salesSelect = document.getElementById('salesSiteFilter');
        if (salesSelect) {
            const sc = salesSelect.value;
            salesSelect.innerHTML = optionsHtml;
            salesSelect.value = sc;
        }
        const userSiteSelect = document.getElementById('userFilterSite');
        if (userSiteSelect) {
            const usc = userSiteSelect.value;
            userSiteSelect.innerHTML = '<option value="">Semua Cabang (Site)</option>' +
                sites.map(s => `<option value="${s.siteId}">${s.siteCode} - ${s.siteName}</option>`).join('');
            userSiteSelect.value = usc;
        }
        refreshSpSiteFilterDropdown();
    } catch (_) {}
}

async function loadSalesTerminals(siteId = '') {
    try {
        const url = siteId ? `/api/admin/terminals?siteId=${encodeURIComponent(siteId)}` : '/api/admin/terminals';
        const res = await fetch(url);
        if (!res.ok) return;
        const terminals = await res.json();
        const select = document.getElementById('salesTerminalFilter');
        if (select) {
            select.innerHTML = '<option value="">Semua Terminal</option>' +
                terminals.map(t => `<option value="${t.terminalId}">${t.terminalCode} - ${t.terminalName}</option>`).join('');
        }
    } catch (_) {}
}

async function showSalesDetail(tx) {
    document.getElementById('skuDetailTitle').textContent = `Detail Transaksi — ${tx.txNumber}`;
    const body = document.getElementById('skuDetailBody');
    body.innerHTML = '<div class="text-center text-muted py-3">Memuat detail...</div>';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { items: [], payments: [] };
    try {
        const res = await fetch(`/api/admin/sales/${tx.txId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const itemRows = detail.items.length
        ? detail.items.map(i => `<tr>
            <td><code>${i.skuCode}</code></td>
            <td>${i.skuName}</td>
            <td>${i.qty}</td>
            <td>Rp ${Number(i.sellprice).toLocaleString('id-ID')}</td>
            <td>Rp ${Number(i.promoDiscount).toLocaleString('id-ID')}</td>
            <td class="fw-semibold">Rp ${Number(i.subtotal).toLocaleString('id-ID')}</td>
          </tr>`).join('')
        : '<tr><td colspan="6" class="text-center text-muted">Tidak ada item.</td></tr>';

    const payRows = detail.payments.length
        ? detail.payments.map(p => `<tr>
            <td>${p.paymentMethodName}</td>
            <td class="fw-semibold">Rp ${Number(p.amount).toLocaleString('id-ID')}</td>
            <td>${p.referenceNo ?? '-'}</td>
            <td class="small">${p.paidAt ? p.paidAt.replace('T', ' ').slice(0, 19) : '-'}</td>
          </tr>`).join('')
        : '<tr><td colspan="4" class="text-center text-muted">Tidak ada pembayaran.</td></tr>';

    body.innerHTML = `
        <div class="row g-2 mb-3 small">
            <div class="col-md-4"><strong>Site / Terminal:</strong> ${tx.siteCode} / ${tx.terminalCode}</div>
            <div class="col-md-4"><strong>Kasir:</strong> ${tx.cashierName}</div>
            <div class="col-md-4"><strong>Status:</strong> ${formatCell('txstatusCode', tx.txstatusCode)}</div>
            <div class="col-md-4"><strong>Tanggal:</strong> ${tx.txDate ? tx.txDate.replace('T', ' ').slice(0, 19) : '-'}</div>
            <div class="col-md-4"><strong>Gross:</strong> Rp ${Number(tx.grossAmount).toLocaleString('id-ID')}</div>
            <div class="col-md-4"><strong>Net:</strong> <span class="fw-bold text-success">Rp ${Number(tx.netAmount).toLocaleString('id-ID')}</span></div>
        </div>
        <h6 class="fw-semibold mb-2">Daftar Item</h6>
        <table class="table table-sm table-bordered align-middle mb-4">
            <thead><tr><th>SKU</th><th>Nama</th><th>Qty</th><th>Harga</th><th>Diskon</th><th>Subtotal</th></tr></thead>
            <tbody>${itemRows}</tbody>
        </table>
        <h6 class="fw-semibold mb-2">Pembayaran</h6>
        <table class="table table-sm table-bordered align-middle mb-0">
            <thead><tr><th>Metode</th><th>Jumlah</th><th>Ref No</th><th>Waktu</th></tr></thead>
            <tbody>${payRows}</tbody>
        </table>
    `;
}

function showTerminalDetail(t) {
    document.getElementById('skuDetailTitle').textContent = `Detail Terminal — ${t.terminalCode}`;
    document.getElementById('skuDetailBody').innerHTML = `
        <div class="bg-body-tertiary rounded-3 p-3 mb-4">
            <div class="row g-3 small">
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Terminal ID</div>
                    <div class="fw-semibold">${t.terminalId}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Kode</div>
                    <div class="fw-semibold"><code>${t.terminalCode}</code></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Site ID</div>
                    <div class="fw-semibold">${t.siteId}</div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Nama</div>
                    <div class="fw-semibold">${t.terminalName}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Koneksi</div>
                    <div class="mt-1">${formatCell('online', t.online)}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Status</div>
                    <div class="mt-1">${formatCell('isActive', t.isActive)}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Terakhir Sinkronisasi</div>
                    <div class="fw-semibold">${t.lastSyncAt ? t.lastSyncAt.replace('T', ' ').slice(0, 19) : '-'}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Versi POS</div>
                    <div class="fw-semibold">${t.posVersion ?? '-'}</div>
                </div>
            </div>
        </div>
        <h6 class="fw-semibold mb-2">Ringkasan Penjualan Hari Ini</h6>
        <div class="row g-3">
            <div class="col-md-4">
                <div class="card border-0 bg-body-tertiary p-3">
                    <div class="small text-body-secondary">Total Transaksi</div>
                    <div class="fs-4 fw-bold">${Number(t.todayTxCount ?? 0).toLocaleString('id-ID')}</div>
                </div>
            </div>
            <div class="col-md-4">
                <div class="card border-0 bg-body-tertiary p-3">
                    <div class="small text-body-secondary">Total Qty</div>
                    <div class="fs-4 fw-bold">${Number(t.todaySalesQty ?? 0).toLocaleString('id-ID')}</div>
                </div>
            </div>
            <div class="col-md-4">
                <div class="card border-0 bg-body-tertiary p-3">
                    <div class="small text-body-secondary">Total Sales</div>
                    <div class="fs-5 fw-bold text-success">Rp ${Number(t.todaySalesAmount ?? 0).toLocaleString('id-ID')}</div>
                </div>
            </div>
        </div>
    `;
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();
}

async function showSkuDetail(sku) {
    document.getElementById('skuDetailTitle').textContent = `${sku.skuCode || ''} — ${sku.skuName || ''}`;
    const body = document.getElementById('skuDetailBody');
    body.innerHTML = '<div class="text-center text-muted py-3">Memuat detail...</div>';
    const modal = bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal'));
    modal.show();

    let barcodes = [];
    try {
        const res = await fetch(`/api/admin/skus/${sku.skuId}/barcodes`);
        if (res.ok) barcodes = await res.json();
    } catch (_) {}

    const colSpan = isAdmin ? 5 : 4;
    const barcodeRows = barcodes.length
        ? barcodes.map(b => `<tr>
            <td><code>${b.barcode}</code></td>
            <td>${b.isPrimary ? '<span class="badge text-bg-primary">Primary</span>' : '<span class="badge text-bg-secondary">Alt</span>'}</td>
            <td>${b.isActive ? '<span class="badge text-bg-success">Aktif</span>' : '<span class="badge text-bg-secondary">Nonaktif</span>'}</td>
            <td>${b.syncVersion}</td>
            ${isAdmin ? `<td class="text-end"><button type="button" class="btn btn-outline-danger btn-sm del-sku-bc-btn" data-bc-id="${b.barcodeId}" data-bc-code="${escapeHtml(b.barcode)}">Hapus</button></td>` : ''}
          </tr>`).join('')
        : `<tr><td colspan="${colSpan}" class="text-center text-muted">Belum ada barcode.</td></tr>`;

    body.innerHTML = `
        <div class="bg-body-tertiary rounded-3 p-3 mb-4">
            <div class="row g-3 small">
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">SKU ID / Code</div>
                    <div class="fw-semibold">${sku.skuId} — <code>${sku.skuCode ?? '-'}</code></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Unit Bisnis</div>
                    <div class="fw-semibold">${sku.unitCode ? `${sku.unitCode} — ${sku.unitName}` : '-'}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Brand</div>
                    <div class="fw-semibold">${sku.brandCode ? `${sku.brandCode} — ${sku.brandName}` : (sku.brandId ?? '-')}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Product / Kategori</div>
                    <div class="fw-semibold">${sku.productCode || '-'} (${sku.orictg || '-'})</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Variance</div>
                    <div class="fw-semibold">${sku.varianceCode || '-'}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Option</div>
                    <div class="fw-semibold">${sku.skuoptCode || '-'}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Harga Jual</div>
                    <div class="fw-semibold">Rp ${formatNumberComma(sku.sellprice)}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Diskon</div>
                    <div class="fw-semibold">${sku.disctype} (${sku.discvalue})</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Taxable / Status</div>
                    <div class="fw-semibold">${sku.isTaxable ? 'Taxable' : 'Non-Tax'} • ${sku.skuIsdisabled ? '<span class="text-secondary">Nonaktif</span>' : '<span class="text-success">Aktif</span>'}</div>
                </div>
            </div>
        </div>
        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Daftar Barcode</h6>
        </div>
        ${isAdmin ? `
        <form id="addSkuBarcodeForm" class="row g-2 align-items-center mb-3">
            <div class="col-sm-6">
                <input type="text" class="form-control form-control-sm" id="newSkuBarcodeVal" placeholder="Scan atau ketik barcode baru..." required>
            </div>
            <div class="col-sm-3">
                <div class="form-check">
                    <input class="form-check-input" type="checkbox" id="newSkuBarcodePrimary">
                    <label class="form-check-label small" for="newSkuBarcodePrimary">Set Primary</label>
                </div>
            </div>
            <div class="col-sm-3">
                <button type="submit" class="btn btn-success btn-sm w-100">+ Tambah Barcode</button>
            </div>
        </form>` : ''}
        <table class="table table-sm table-bordered align-middle mb-0">
            <thead><tr><th>Barcode</th><th>Tipe</th><th>Status</th><th>Sync Version</th>${isAdmin ? '<th class="text-end">Aksi</th>' : ''}</tr></thead>
            <tbody>${barcodeRows}</tbody>
        </table>
    `;

    if (isAdmin) {
        document.getElementById('addSkuBarcodeForm').addEventListener('submit', async ev => {
            ev.preventDefault();
            const bc = document.getElementById('newSkuBarcodeVal').value.trim();
            const isPrimary = document.getElementById('newSkuBarcodePrimary').checked;
            const res = await fetch(`/api/admin/skus/${sku.skuId}/barcodes`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ barcode: bc, isPrimary })
            });
            if (!res.ok) {
                showNotice(`Gagal menambah barcode: ${await res.text()}`, 'danger');
                return;
            }
            showNotice('Barcode berhasil ditambahkan.', 'success');
            showSkuDetail(sku);
        });
        body.querySelectorAll('.del-sku-bc-btn').forEach(btn => {
            btn.addEventListener('click', async () => {
                const confirmed = await showConfirmDialog({
                    title: 'Konfirmasi Hapus Barcode',
                    message: 'Apakah Anda yakin ingin menghapus barcode berikut dari SKU ini?',
                    itemLabel: `Barcode: ${btn.dataset.bcCode || btn.dataset.bcId} (SKU: ${sku.skuCode || sku.skuId})`
                });
                if (!confirmed) return;
                const res = await fetch(`/api/admin/skus/${sku.skuId}/barcodes/${btn.dataset.bcId}`, { method: 'DELETE' });
                if (!res.ok) {
                    showNotice(`Gagal menghapus barcode: HTTP ${res.status}`, 'danger');
                    return;
                }
                showNotice('Barcode berhasil dihapus.', 'success');
                showSkuDetail(sku);
            });
        });
    }
}

async function showUserDetail(userRow) {
    document.getElementById('skuDetailTitle').textContent = `Detail Pengguna — ${userRow.username}`;
    const body = document.getElementById('skuDetailBody');
    body.innerHTML = '<div class="text-center text-muted py-3">Memuat detail pengguna...</div>';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let u = userRow;
    try {
        const res = await fetch(`/api/admin/users/${userRow.userId}`);
        if (res.ok) u = await res.json();
    } catch (_) {}

    const loginInfo = formatRelativeLogin(u.lastLoginAt);
    const fmtTs = ts => ts ? ts.replace('T', ' ').slice(0, 19) : '-';
    const units = u.units || [];
    const unitRowsHtml = units.length
        ? units.map(un => `
            <tr>
                <td>${un.unitId}</td>
                <td><code>${un.unitCode}</code></td>
                <td>${un.unitName}</td>
                <td>${formatCell('isActive', un.isActive)}</td>
            </tr>`).join('')
        : '<tr><td colspan="4" class="text-center text-muted py-3">Belum ada unit bisnis yang ditugaskan ke pengguna ini.</td></tr>';

    const sites = u.sites || [];
    const siteRowsHtml = sites.length
        ? sites.map(st => `
            <tr>
                <td>${st.siteId}</td>
                <td><code>${st.siteCode}</code></td>
                <td>${st.siteName}</td>
                <td>${formatCell('isActive', st.isActive)}</td>
            </tr>`).join('')
        : '<tr><td colspan="4" class="text-center text-muted py-3">Belum ada cabang (site) yang ditugaskan ke pengguna ini.</td></tr>';

    body.innerHTML = `
        <div class="bg-body-tertiary rounded-3 p-3 mb-4">
            <div class="row g-3 small">
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">User ID / Username</div>
                    <div class="fw-semibold">#${u.userId} — <code>${u.username}</code></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Nama Lengkap</div>
                    <div class="fw-semibold">${u.fullName}</div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Email</div>
                    <div class="fw-semibold">${u.email ? `<a href="mailto:${u.email}" class="text-decoration-none">${u.email}</a>` : '<span class="text-body-secondary">Belum diatur</span>'}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Role</div>
                    <div class="mt-1">${formatCell('roleLabel', null, u)} <span class="text-body-secondary ms-1">(${u.roleName || ''})</span></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Status Akun</div>
                    <div class="mt-1">${formatCell('isActive', u.isActive)}</div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Login Terakhir</div>
                    <div class="fw-semibold">${loginInfo.exact} <span class="ms-1">${loginInfo.badge}</span></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Kredensial Akses</div>
                    <div class="mt-1">
                        <span class="badge ${u.hasPassword ? 'text-bg-success' : 'text-bg-secondary'} me-1">Web Password: ${u.hasPassword ? 'Ada' : 'Belum'}</span>
                        <span class="badge ${u.hasPin ? 'text-bg-success' : 'text-bg-secondary'}">PIN POS: ${u.hasPin ? 'Ada' : 'Belum'}</span>
                    </div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Dibuat / Diperbarui</div>
                    <div class="fw-semibold">${fmtTs(u.createdAt)}<br><span class="text-body-secondary">Update: ${fmtTs(u.updatedAt)}</span></div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Aktivitas Kasir & Sync</div>
                    <div class="fw-semibold">${Number(u.totalShifts ?? 0).toLocaleString('id-ID')} Shift • ${Number(u.totalSalesTx ?? 0).toLocaleString('id-ID')} Transaksi <span class="text-body-secondary">(v${u.syncVersion ?? 1})</span></div>
                </div>
            </div>
        </div>
        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Unit Bisnis yang Dikelola (<code>user_unit</code>)</h6>
            <span class="badge text-bg-primary">${units.length} Unit</span>
        </div>
        <div class="table-responsive mb-4" style="max-height: 180px; overflow-y: auto;">
            <table class="table table-sm table-bordered align-middle mb-0">
                <thead class="table-light"><tr><th>Unit ID</th><th>Kode Unit</th><th>Nama Unit</th><th>Status Unit</th></tr></thead>
                <tbody>${unitRowsHtml}</tbody>
            </table>
        </div>
        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Cabang / Site yang Dikelola (<code>user_site</code>)</h6>
            <span class="badge text-bg-info">${sites.length} Cabang</span>
        </div>
        <div class="table-responsive" style="max-height: 180px; overflow-y: auto;">
            <table class="table table-sm table-bordered align-middle mb-0">
                <thead class="table-light"><tr><th>Site ID</th><th>Kode Cabang</th><th>Nama Cabang</th><th>Status Cabang</th></tr></thead>
                <tbody>${siteRowsHtml}</tbody>
            </table>
        </div>
    `;
}

function showSalespersonDetail(sp) {
    document.getElementById('skuDetailTitle').textContent = `Detail Salesperson — ${sp.salespersonCode}`;
    const fmtTs = ts => ts ? ts.replace('T', ' ').slice(0, 19) : '-';
    const unitBadges = (sp.units || []).length
        ? sp.units.map(u => `<span class="badge text-bg-light border text-dark me-1">${u.unitCode} — ${u.unitName}</span>`).join('')
        : '-';
    document.getElementById('skuDetailBody').innerHTML = `
        <div class="bg-body-tertiary rounded-3 p-3 mb-4">
            <div class="row g-3 small">
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Salesperson ID</div>
                    <div class="fw-semibold">#${sp.salespersonId}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Kode Salesperson</div>
                    <div class="fw-semibold"><code>${sp.salespersonCode}</code></div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Nama Lengkap</div>
                    <div class="fw-semibold">${sp.salespersonName}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Cabang (Site)</div>
                    <div class="fw-semibold">${sp.siteCode ? `${sp.siteCode} — ${sp.siteName}` : sp.siteId}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Unit Cabang</div>
                    <div class="mt-1">${unitBadges}</div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Status & Sync</div>
                    <div class="mt-1">${formatCell('isActive', sp.isActive)} <span class="text-body-secondary ms-1">(v${sp.syncVersion ?? 1} • ${fmtTs(sp.updatedAt)})</span></div>
                </div>
            </div>
        </div>
        <h6 class="fw-semibold mb-2">Performa Penjualan (PAID)</h6>
        <div class="row g-3">
            <div class="col-md-6">
                <div class="card border-0 bg-body-tertiary p-3">
                    <div class="small text-body-secondary">Total Transaksi Dilayani</div>
                    <div class="fs-4 fw-bold">${Number(sp.totalTxCount ?? 0).toLocaleString('id-ID')}</div>
                </div>
            </div>
            <div class="col-md-6">
                <div class="card border-0 bg-body-tertiary p-3">
                    <div class="small text-body-secondary">Total Nilai Penjualan</div>
                    <div class="fs-4 fw-bold text-success">Rp ${Number(sp.totalSalesAmount ?? 0).toLocaleString('id-ID')}</div>
                </div>
            </div>
        </div>
    `;
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();
}

function showSiteDetail(site) {
    document.getElementById('skuDetailTitle').textContent = `Detail Cabang (Site) — ${site.siteCode}`;
    const fmtTs = ts => ts ? ts.replace('T', ' ').slice(0, 19) : '-';
    const units = site.units || [];
    const effectiveBrands = site.effectiveBrands || [];

    const unitRows = units.length
        ? units.map(u => `<tr><td>${u.unitId}</td><td><code>${u.unitCode}</code></td><td>${u.unitName}</td><td>${formatCell('isActive', u.isActive)}</td></tr>`).join('')
        : '<tr><td colspan="4" class="text-center text-muted py-2">Belum ada unit.</td></tr>';

    const brandRows = effectiveBrands.length
        ? effectiveBrands.map(b => `<tr><td>${b.brandId}</td><td><code>${b.brandCode}</code></td><td>${b.brandName}</td><td><span class="badge text-bg-light border text-dark">${b.unitCode}</span></td><td>${formatCell('isActive', b.isActive)}</td></tr>`).join('')
        : '<tr><td colspan="5" class="text-center text-muted py-2">Belum ada brand aktif pada unit terpilih.</td></tr>';

    document.getElementById('skuDetailBody').innerHTML = `
        <div class="bg-body-tertiary rounded-3 p-3 mb-4">
            <div class="row g-3 small">
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Site ID / Kode</div>
                    <div class="fw-semibold">#${site.siteId} — <code>${site.siteCode}</code></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Nama Cabang</div>
                    <div class="fw-semibold">${site.siteName}</div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Status & Terminal</div>
                    <div class="mt-1">${formatCell('isActive', site.isActive)} <span class="ms-2 fw-semibold">${site.terminalCount ?? 0} Terminal</span></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Jumlah Unit Bisnis</div>
                    <div class="fw-semibold">${units.length} Unit</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Mode Cakupan Brand</div>
                    <div class="mt-1">${site.allUnitBrands
                        ? '<span class="badge text-bg-success"><i class="bi bi-check2-all me-1"></i>Otomatis Semua Brand Unit</span>'
                        : `<span class="badge text-bg-primary">Pilihan Brand Spesifik (${(site.brandIds || []).length})</span>`}</div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Update Terakhir & Sync</div>
                    <div class="fw-semibold">${fmtTs(site.updatedAt)} <span class="text-body-secondary">(v${site.syncVersion ?? 1})</span></div>
                </div>
            </div>
        </div>

        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Unit Bisnis pada Cabang Ini (<code>site_unit</code>)</h6>
            <span class="badge text-bg-secondary">${units.length} Unit</span>
        </div>
        <div class="table-responsive mb-4" style="max-height: 170px; overflow-y: auto;">
            <table class="table table-sm table-bordered align-middle mb-0">
                <thead class="table-light"><tr><th>ID</th><th>Kode Unit</th><th>Nama Unit</th><th>Status</th></tr></thead>
                <tbody>${unitRows}</tbody>
            </table>
        </div>

        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Daftar Brand Berlaku Efektif (${site.allUnitBrands ? 'Semua Brand dari Unit Terpilih' : 'Brand Spesifik Terpilih'})</h6>
            <span class="badge text-bg-primary">${effectiveBrands.length} Brand</span>
        </div>
        <div class="table-responsive" style="max-height: 200px; overflow-y: auto;">
            <table class="table table-sm table-bordered align-middle mb-0">
                <thead class="table-light"><tr><th>ID</th><th>Kode Brand</th><th>Nama Brand</th><th>Unit</th><th>Status</th></tr></thead>
                <tbody>${brandRows}</tbody>
            </table>
        </div>
    `;
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();
}

async function showUnitDetail(unitRow) {
    document.getElementById('skuDetailTitle').textContent = `Detail Unit Bisnis — ${unitRow.unitCode}`;
    const body = document.getElementById('skuDetailBody');
    body.innerHTML = '<div class="text-center text-muted py-3">Memuat detail unit...</div>';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let u = { ...unitRow, sites: [], brands: [], totalPromos: 0 };
    try {
        const res = await fetch(`/api/admin/units/${unitRow.unitId}`);
        if (res.ok) u = await res.json();
    } catch (_) {}

    const fmtTs = ts => ts ? ts.replace('T', ' ').slice(0, 19) : '-';
    const sites = u.sites || [];
    const brands = u.brands || [];

    const siteRowsHtml = sites.length
        ? sites.map(st => {
            const bList = st.unitBrandsInSite || [];
            const brandScopeHtml = st.allUnitBrands
                ? `<span class="badge text-bg-success-subtle text-success-emphasis border" title="${bList.join(', ') || 'Semua Brand Unit'}"><i class="bi bi-check2-all me-1"></i>Semua Brand Unit (${bList.length})</span>`
                : (bList.length
                    ? bList.map(code => `<span class="badge text-bg-primary-subtle text-primary-emphasis border me-1">${code}</span>`).join('')
                    : '<span class="text-body-secondary small">Belum ada brand dipilih</span>');
            return `
                <tr>
                    <td>#${st.siteId}</td>
                    <td><code>${st.siteCode}</code></td>
                    <td class="fw-medium">${st.siteName}</td>
                    <td>${brandScopeHtml}</td>
                    <td class="text-center">${Number(st.terminalCount ?? 0).toLocaleString('id-ID')}</td>
                    <td>${formatCell('isActive', st.isActive)}</td>
                </tr>`;
        }).join('')
        : '<tr><td colspan="6" class="text-center text-muted py-3">Belum ada cabang (site) yang direlasikan dengan unit bisnis ini.</td></tr>';

    const brandRowsHtml = brands.length
        ? brands.map(b => `
            <tr>
                <td>#${b.brandId}</td>
                <td><code>${b.brandCode}</code></td>
                <td>${b.brandName}</td>
                <td class="text-end">${Number(b.totalSkus ?? 0).toLocaleString('id-ID')}</td>
                <td>${formatCell('isActive', b.isActive)}</td>
            </tr>`).join('')
        : '<tr><td colspan="5" class="text-center text-muted py-2">Belum ada brand di bawah unit ini.</td></tr>';

    body.innerHTML = `
        <div class="bg-body-tertiary rounded-3 p-3 mb-3">
            <div class="row g-3 small">
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Unit ID / Kode Unit</div>
                    <div class="fw-semibold">#${u.unitId} — <code>${u.unitCode}</code></div>
                </div>
                <div class="col-6 col-md-5">
                    <div class="text-body-secondary">Nama Unit Bisnis</div>
                    <div class="fw-semibold">${u.unitName}</div>
                </div>
                <div class="col-12 col-md-3">
                    <div class="text-body-secondary">Status Unit</div>
                    <div class="mt-1">${formatCell('isActive', u.isActive)}</div>
                </div>
                <div class="col-12 col-md-8">
                    <div class="text-body-secondary">Deskripsi</div>
                    <div class="fw-semibold">${u.description || '<span class="text-body-secondary fw-normal">-</span>'}</div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Update Terakhir & Sync</div>
                    <div class="fw-semibold">${fmtTs(u.updatedAt)} <span class="text-body-secondary">(v${u.syncVersion ?? 1})</span></div>
                </div>
            </div>
        </div>

        <div class="row g-2 mb-4">
            <div class="col-6 col-md-3">
                <div class="border rounded-3 p-2 px-3 bg-body h-100">
                    <div class="small text-body-secondary"><i class="bi bi-shop me-1"></i>Cabang Terkait</div>
                    <div class="fs-5 fw-bold text-info-emphasis">${Number(u.totalSites ?? sites.length).toLocaleString('id-ID')}</div>
                </div>
            </div>
            <div class="col-6 col-md-3">
                <div class="border rounded-3 p-2 px-3 bg-body h-100">
                    <div class="small text-body-secondary"><i class="bi bi-award me-1"></i>Brand Unit</div>
                    <div class="fs-5 fw-bold text-primary-emphasis">${Number(u.totalBrands ?? brands.length).toLocaleString('id-ID')}</div>
                </div>
            </div>
            <div class="col-6 col-md-3">
                <div class="border rounded-3 p-2 px-3 bg-body h-100">
                    <div class="small text-body-secondary"><i class="bi bi-people me-1"></i>Pengguna</div>
                    <div class="fs-5 fw-bold">${Number(u.totalUsers ?? 0).toLocaleString('id-ID')}</div>
                </div>
            </div>
            <div class="col-6 col-md-3">
                <div class="border rounded-3 p-2 px-3 bg-body h-100">
                    <div class="small text-body-secondary"><i class="bi bi-tags me-1"></i>Promo Unit</div>
                    <div class="fs-5 fw-bold">${Number(u.totalPromos ?? 0).toLocaleString('id-ID')}</div>
                </div>
            </div>
        </div>

        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Cabang / Site yang Direlasikan dengan Unit Ini (<code>site_unit</code>)</h6>
            <span class="badge text-bg-info">${sites.length} Cabang</span>
        </div>
        <div class="table-responsive mb-4" style="max-height: 210px; overflow-y: auto;">
            <table class="table table-sm table-bordered align-middle mb-0">
                <thead class="table-light">
                    <tr>
                        <th>ID</th>
                        <th>Kode Cabang</th>
                        <th>Nama Cabang</th>
                        <th>Cakupan Brand Unit</th>
                        <th class="text-center">Terminal</th>
                        <th>Status</th>
                    </tr>
                </thead>
                <tbody>${siteRowsHtml}</tbody>
            </table>
        </div>

        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Brand di Bawah Unit Ini</h6>
            <span class="badge text-bg-primary">${brands.length} Brand</span>
        </div>
        <div class="table-responsive" style="max-height: 170px; overflow-y: auto;">
            <table class="table table-sm table-bordered align-middle mb-0">
                <thead class="table-light">
                    <tr>
                        <th>ID</th>
                        <th>Kode Brand</th>
                        <th>Nama Brand</th>
                        <th class="text-end">Total SKU</th>
                        <th>Status</th>
                    </tr>
                </thead>
                <tbody>${brandRowsHtml}</tbody>
            </table>
        </div>
    `;
}

async function showBrandDetail(brandRow) {
    document.getElementById('skuDetailTitle').textContent = `Detail Brand — ${brandRow.brandCode}`;
    const body = document.getElementById('skuDetailBody');
    body.innerHTML = '<div class="text-center text-muted py-3">Memuat detail brand...</div>';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let b = { ...brandRow, sites: [], activeSkus: brandRow.totalSkus ?? 0, totalPromos: 0 };
    try {
        const res = await fetch(`/api/admin/brands/${brandRow.brandId}`);
        if (res.ok) b = await res.json();
    } catch (_) {}

    const sites = b.sites || [];
    const siteRowsHtml = sites.length
        ? sites.map(st => {
            const relationBadge = st.allUnitBrands
                ? '<span class="badge text-bg-success-subtle text-success-emphasis border"><i class="bi bi-check2-all me-1"></i>Otomatis (Semua Brand Unit)</span>'
                : '<span class="badge text-bg-primary-subtle text-primary-emphasis border"><i class="bi bi-funnel me-1"></i>Pilihan Spesifik (site_brand)</span>';
            return `
                <tr>
                    <td>#${st.siteId}</td>
                    <td><code>${st.siteCode}</code></td>
                    <td class="fw-medium">${st.siteName}</td>
                    <td>${relationBadge}</td>
                    <td class="text-center">${Number(st.terminalCount ?? 0).toLocaleString('id-ID')}</td>
                    <td>${formatCell('isActive', st.isActive)}</td>
                </tr>`;
        }).join('')
        : '<tr><td colspan="6" class="text-center text-muted py-3">Brand ini belum tersedia di cabang (site) mana pun.</td></tr>';

    body.innerHTML = `
        <div class="bg-body-tertiary rounded-3 p-3 mb-3">
            <div class="row g-3 small">
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Brand ID / Kode Brand</div>
                    <div class="fw-semibold">#${b.brandId} — <code>${b.brandCode}</code></div>
                </div>
                <div class="col-6 col-md-5">
                    <div class="text-body-secondary">Nama Brand</div>
                    <div class="fw-semibold">${b.brandName}</div>
                </div>
                <div class="col-12 col-md-3">
                    <div class="text-body-secondary">Status Brand</div>
                    <div class="mt-1">${formatCell('isActive', b.isActive)}</div>
                </div>
                <div class="col-12">
                    <div class="text-body-secondary">Unit Bisnis Induk (1 Brand &rarr; 1 Unit)</div>
                    <div class="fw-semibold mt-1">
                        <span class="badge text-bg-light border text-dark me-1"><i class="bi bi-diagram-3 me-1"></i>${b.unitCode || ('Unit #' + b.unitId)}</span>
                        ${b.unitName || ''}
                        ${b.unitIsActive === false ? '<span class="badge text-bg-secondary ms-1">Unit Nonaktif</span>' : ''}
                    </div>
                </div>
            </div>
        </div>

        <div class="row g-2 mb-4">
            <div class="col-12 col-md-4">
                <div class="border rounded-3 p-2 px-3 bg-body h-100">
                    <div class="small text-body-secondary"><i class="bi bi-shop me-1"></i>Tersedia di Cabang</div>
                    <div class="fs-5 fw-bold text-info-emphasis">${Number(b.totalSites ?? sites.length).toLocaleString('id-ID')} <span class="fs-6 fw-normal text-body-secondary">Cabang</span></div>
                </div>
            </div>
            <div class="col-6 col-md-4">
                <div class="border rounded-3 p-2 px-3 bg-body h-100">
                    <div class="small text-body-secondary"><i class="bi bi-box-seam me-1"></i>Total SKU Produk</div>
                    <div class="fs-5 fw-bold text-primary-emphasis">${Number(b.totalSkus ?? 0).toLocaleString('id-ID')} <span class="small fw-normal text-body-secondary">(${Number(b.activeSkus ?? 0).toLocaleString('id-ID')} aktif)</span></div>
                </div>
            </div>
            <div class="col-6 col-md-4">
                <div class="border rounded-3 p-2 px-3 bg-body h-100">
                    <div class="small text-body-secondary"><i class="bi bi-tags me-1"></i>Promo Berlaku</div>
                    <div class="fs-5 fw-bold">${Number(b.totalPromos ?? 0).toLocaleString('id-ID')}</div>
                </div>
            </div>
        </div>

        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Daftar Cabang / Site Tempat Brand Ini Tersedia</h6>
            <span class="badge text-bg-info">${sites.length} Cabang</span>
        </div>
        <div class="table-responsive" style="max-height: 240px; overflow-y: auto;">
            <table class="table table-sm table-bordered align-middle mb-0">
                <thead class="table-light">
                    <tr>
                        <th>ID</th>
                        <th>Kode Cabang</th>
                        <th>Nama Cabang</th>
                        <th>Sumber Cakupan</th>
                        <th class="text-center">Terminal</th>
                        <th>Status</th>
                    </tr>
                </thead>
                <tbody>${siteRowsHtml}</tbody>
            </table>
        </div>
    `;
}

async function loadTab(tab) {
    currentTab = tab;
    document.querySelectorAll('#adminTabs .nav-link').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.tab === tab);
    });
    const filterBar = document.getElementById('skuFilterBar');
    filterBar.classList.toggle('d-none', tab !== 'skus');
    document.getElementById('terminalFilterBar').classList.toggle('d-none', tab !== 'terminals');
    document.getElementById('salesFilterBar').classList.toggle('d-none', tab !== 'sales');
    const promoFilterBar = document.getElementById('promoFilterBar');
    if (promoFilterBar) promoFilterBar.classList.toggle('d-none', tab !== 'promos');
    const userFilterBar = document.getElementById('userFilterBar');
    if (userFilterBar) userFilterBar.classList.toggle('d-none', tab !== 'users');
    const spFilterBar = document.getElementById('salespersonFilterBar');
    if (spFilterBar) spFilterBar.classList.toggle('d-none', tab !== 'salespersons');
    const siteFilterBarEl = document.getElementById('siteFilterBar');
    if (siteFilterBarEl) siteFilterBarEl.classList.toggle('d-none', tab !== 'sites');
    const brandFilterBarEl = document.getElementById('brandFilterBar');
    if (brandFilterBarEl) brandFilterBarEl.classList.toggle('d-none', tab !== 'brands');
    const editable = canEditTab(tab);
    document.getElementById('addBtn').classList.toggle('d-none', !editable);

    const cfg = endpoints[tab];
    document.getElementById('tabTitle').textContent = cfg.title;
    const content = document.getElementById('content');
    content.innerHTML = '<div class="p-4 text-center text-muted">Memuat data...</div>';

    let url = cfg.url;
    const params = new URLSearchParams();
    if (tab === 'brands') {
        const code = document.getElementById('brandFilterCode')?.value.trim() || '';
        const name = document.getElementById('brandFilterName')?.value.trim() || '';
        const unitId = document.getElementById('brandFilterUnit')?.value || '';
        const isActive = document.getElementById('brandFilterActive')?.value ?? '';
        if (code) params.set('code', code);
        if (name) params.set('name', name);
        if (unitId) params.set('unitId', unitId);
        if (isActive !== '') params.set('isActive', isActive);
    } else if (tab === 'skus') {
        const q = document.getElementById('skuSearch').value.trim();
        const unitId = document.getElementById('skuUnitFilter')?.value || '';
        const brandId = document.getElementById('brandFilter').value;
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (brandId) params.set('brandId', brandId);
    } else if (tab === 'sales') {
        const txNumber = document.getElementById('salesTxNumber').value.trim();
        const siteId = document.getElementById('salesSiteFilter').value;
        const terminalId = document.getElementById('salesTerminalFilter').value;
        const dates = salesRangePicker ? salesRangePicker.selectedDates : [];
        const fmtDate = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
        const dateFrom = dates[0] ? fmtDate(dates[0]) : '';
        const dateTo = dates[1] ? fmtDate(dates[1]) : dateFrom;
        const txstatusId = document.getElementById('salesStatusFilter').value;
        if (txNumber) params.set('txNumber', txNumber);
        if (siteId) params.set('siteId', siteId);
        if (terminalId) params.set('terminalId', terminalId);
        if (dateFrom) params.set('dateFrom', dateFrom);
        if (dateTo) params.set('dateTo', dateTo);
        if (txstatusId) params.set('txstatusId', txstatusId);
    } else if (tab === 'terminals') {
        const siteId = document.getElementById('siteFilter').value;
        const isActive = document.getElementById('terminalActiveFilter').value;
        if (siteId) params.set('siteId', siteId);
        if (isActive !== '') params.set('isActive', isActive);
    } else if (tab === 'sites') {
        const q = document.getElementById('siteSearchInput')?.value.trim() || '';
        const unitId = document.getElementById('siteUnitFilter')?.value || '';
        const brandId = document.getElementById('siteBrandFilter')?.value || '';
        const isActive = document.getElementById('siteActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (brandId) params.set('brandId', brandId);
        if (isActive !== '') params.set('isActive', isActive);
    } else if (tab === 'promos') {
        const q = document.getElementById('promoSearch')?.value.trim() || '';
        const unitId = document.getElementById('promoUnitFilter')?.value || '';
        const promoType = document.getElementById('promoTypeFilter')?.value || '';
        const isActive = document.getElementById('promoActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (promoType) params.set('promoType', promoType);
        if (isActive !== '') params.set('isActive', isActive);
    } else if (tab === 'users') {
        const username = document.getElementById('userFilterUsername')?.value.trim() || '';
        const fullName = document.getElementById('userFilterFullName')?.value.trim() || '';
        const roleId = document.getElementById('userFilterRole')?.value || '';
        const siteId = document.getElementById('userFilterSite')?.value || '';
        const isActive = document.getElementById('userFilterActive')?.value ?? '';
        if (username) params.set('username', username);
        if (fullName) params.set('fullName', fullName);
        if (roleId) params.set('roleId', roleId);
        if (siteId) params.set('siteId', siteId);
        if (isActive !== '') params.set('isActive', isActive);
    } else if (tab === 'salespersons') {
        const q = document.getElementById('spSearch')?.value.trim() || '';
        const unitId = document.getElementById('spUnitFilter')?.value || '';
        const siteId = document.getElementById('spSiteFilter')?.value || '';
        const isActive = document.getElementById('spActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (siteId) params.set('siteId', siteId);
        if (isActive !== '') params.set('isActive', isActive);
    }
    if (PAGINATED_LABELS[tab]) {
        const st = tabPageState[tab];
        params.set('page', String(st.page));
        params.set('size', String(st.size));
    }
    if (params.toString()) {
        url += (url.includes('?') ? '&' : '?') + params.toString();
    }

    try {
        const res = await fetch(url);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        if (tab === 'dashboard') {
            const d = await res.json();
            const cards = [
                { label: 'Unit Bisnis', val: d.totalUnits ?? 0, tab: 'units', color: 'dark', icon: 'bi-diagram-3' },
                { label: 'Brand', val: d.totalBrands ?? 0, tab: 'brands', color: 'danger', icon: 'bi-award' },
                { label: 'Master SKU', val: d.totalSkus, tab: 'skus', color: 'primary', icon: 'bi-box-seam' },
                { label: 'Cabang (Site)', val: d.totalSites, tab: 'sites', color: 'success', icon: 'bi-shop' },
                { label: 'Terminal', val: d.totalTerminals, tab: 'terminals', color: 'info', icon: 'bi-pc-display' },
                { label: 'Pengguna', val: d.totalUsers, tab: 'users', color: 'warning', icon: 'bi-people' },
                { label: 'Salesperson', val: d.totalSalespersons ?? 0, tab: 'salespersons', color: 'primary', icon: 'bi-person-badge' },
                { label: 'Promo', val: d.totalPromos, tab: 'promos', color: 'secondary', icon: 'bi-tags' }
            ];
            content.innerHTML = `
                <div class="p-3 p-lg-4">
                    <div class="row g-3 mb-4">
                        <div class="col-md-6">
                            <div class="card border-0 shadow-sm h-100 bg-body-tertiary">
                                <div class="card-body d-flex align-items-center justify-content-between">
                                    <div>
                                        <div class="text-body-secondary small fw-medium">Penjualan Hari Ini (Amount)</div>
                                        <div class="fs-2 fw-bold my-1">Rp ${Number(d.todaySalesAmount ?? 0).toLocaleString('id-ID')}</div>
                                        <div class="small text-body-secondary">
                                            Transaksi: <strong>${Number(d.todayTxCount ?? 0).toLocaleString('id-ID')}</strong>
                                            <span class="mx-2">|</span>
                                            Qty Terjual: <strong>${Number(d.todaySalesQty ?? 0).toLocaleString('id-ID')}</strong>
                                        </div>
                                    </div>
                                    <div class="rounded-3 p-3 bg-success-subtle text-success fs-3">
                                        <i class="bi bi-cash-stack"></i>
                                    </div>
                                </div>
                            </div>
                        </div>
                        <div class="col-md-6">
                            <div class="card border-0 shadow-sm h-100 bg-body-tertiary">
                                <div class="card-body d-flex align-items-center justify-content-between">
                                    <div>
                                        <div class="text-body-secondary small fw-medium">Status Terminal</div>
                                        <div class="fs-4 fw-bold my-1">
                                            <span class="text-success">${d.onlineTerminals ?? 0} Online</span>
                                            <span class="text-body-secondary mx-1">/</span>
                                            <span class="text-secondary">${d.offlineTerminals ?? 0} Offline</span>
                                        </div>
                                        <button class="btn btn-link btn-sm p-0 text-decoration-none dash-nav" data-tab="terminals">
                                            Lihat Terminal <i class="bi bi-arrow-right"></i>
                                        </button>
                                    </div>
                                    <div class="rounded-3 p-3 bg-info-subtle text-info fs-3">
                                        <i class="bi bi-pc-display"></i>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                    <div class="row g-3">${cards.map(c => `
                        <div class="col-sm-6 col-xl-4">
                            <div class="card border-0 shadow-sm h-100 bg-body-tertiary">
                                <div class="card-body d-flex align-items-center justify-content-between">
                                    <div>
                                        <div class="text-body-secondary small fw-medium">${c.label}</div>
                                        <div class="fs-2 fw-bold my-1">${c.val ?? 0}</div>
                                        <button class="btn btn-link btn-sm p-0 text-decoration-none dash-nav" data-tab="${c.tab}">
                                            Kelola ${c.label} <i class="bi bi-arrow-right"></i>
                                        </button>
                                    </div>
                                    <div class="rounded-3 p-3 bg-${c.color}-subtle text-${c.color} fs-3">
                                        <i class="bi ${c.icon}"></i>
                                    </div>
                                </div>
                            </div>
                        </div>`).join('')}
                    </div>
                </div>`;
            content.querySelectorAll('.dash-nav').forEach(b => {
                b.addEventListener('click', () => loadTab(b.dataset.tab));
            });
            return;
        }
        if (tab === 'reports') {
            const r = await res.json();
            const renderGroupTable = (title, items) => `
                <div class="col-md-4">
                    <div class="card border-0 shadow-sm h-100">
                        <div class="card-header bg-body fw-semibold">${title}</div>
                        <div class="table-responsive">
                            <table class="table table-sm mb-0">
                                <thead><tr><th>Nama</th><th class="text-end">Tx</th><th class="text-end">Total</th></tr></thead>
                                <tbody>
                                    ${(items || []).length ? items.map(i => `<tr><td>${i.label}</td><td class="text-end">${i.txCount}</td><td class="text-end">Rp ${formatNumberComma(i.totalAmount)}</td></tr>`).join('') : '<tr><td colspan="3" class="text-center text-muted">Belum ada data</td></tr>'}
                                </tbody>
                            </table>
                        </div>
                    </div>
                </div>`;
            const shiftRows = (r.shifts || []).map(s => `
                <tr>
                    <td>${s.shiftId}</td><td>${s.siteCode}</td><td>${s.terminalCode}</td><td>${s.cashierName}</td>
                    <td>${s.openedAt ? s.openedAt.slice(0, 19) : '-'}</td>
                    <td>${s.closedAt ? s.closedAt.slice(0, 19) : '-'}</td>
                    <td class="text-end">${s.txCount ?? 0}</td>
                    <td class="text-end">Rp ${formatNumberComma(s.totalSales)}</td>
                    <td class="text-end">Rp ${formatNumberComma(s.openingCash)}</td>
                    <td class="text-end">${s.closingCash != null ? 'Rp ' + formatNumberComma(s.closingCash) : '-'}</td>
                    <td class="text-end ${s.variance != null && s.variance !== 0 ? 'text-danger fw-semibold' : ''}">${s.variance != null ? 'Rp ' + formatNumberComma(s.variance) : '-'}</td>
                    <td><span class="badge ${s.shiftStatus === 'OPEN' ? 'text-bg-success' : 'text-bg-secondary'}">${s.shiftStatus}</span></td>
                </tr>`).join('');
            const currentParams = new URLSearchParams(url.split('?')[1] || '');
            const dfVal = currentParams.get('dateFrom') || '';
            const dtVal = currentParams.get('dateTo') || '';
            const rangeVal = dfVal && dtVal ? `${dfVal} to ${dtVal}` : (dfVal || '');
            const exportParams = new URLSearchParams();
            if (dfVal) exportParams.set('dateFrom', dfVal);
            if (dtVal) exportParams.set('dateTo', dtVal);
            const exportUrl = '/api/admin/reports/sales/export' + (exportParams.toString() ? `?${exportParams.toString()}` : '');

            content.innerHTML = `
                <div class="p-3 p-lg-4">
                    <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                        <div class="d-flex flex-wrap align-items-center gap-2">
                            <span class="small text-body-secondary">Periode:</span>
                            <div class="input-group input-group-sm" style="width: 230px;">
                                <span class="input-group-text"><i class="bi bi-calendar-range"></i></span>
                                <input type="text" class="form-control" id="reportDateRange" placeholder="Pilih rentang tanggal..." value="${rangeVal}" readonly>
                            </div>
                            <button class="btn btn-primary btn-sm" id="reportFilterBtn" type="button">Terapkan</button>
                            <button class="btn btn-outline-secondary btn-sm" id="reportResetBtn" type="button">Reset</button>
                        </div>
                        <a href="${exportUrl}" class="btn btn-outline-primary btn-sm"><i class="bi bi-download me-1"></i>Export Sales CSV</a>
                    </div>
                    <div class="row g-3 mb-4">
                        ${renderGroupTable('Penjualan per Cabang', r.bySite)}
                        ${renderGroupTable('Penjualan per Kasir', r.byCashier)}
                        ${renderGroupTable('Metode Pembayaran', r.byPaymentMethod)}
                    </div>
                    <h6 class="fw-semibold mb-2">Rekap Shift Kasir</h6>
                    <div class="table-responsive">
                        <table class="table table-sm table-bordered align-middle mb-0">
                            <thead><tr><th>ID</th><th>Site</th><th>Terminal</th><th>Kasir</th><th>Buka</th><th>Tutup</th><th class="text-end">Tx</th><th class="text-end">Total Sales</th><th class="text-end">Modal Awal</th><th class="text-end">Kas Akhir</th><th class="text-end">Selisih Kas</th><th>Status</th></tr></thead>
                            <tbody>${shiftRows || '<tr><td colspan="12" class="text-center text-muted">Belum ada data shift</td></tr>'}</tbody>
                        </table>
                    </div>
                </div>`;
            const reportPicker = typeof flatpickr !== 'undefined'
                ? flatpickr('#reportDateRange', {
                    mode: 'range',
                    dateFormat: 'Y-m-d',
                    defaultDate: dfVal ? (dtVal ? [dfVal, dtVal] : [dfVal]) : []
                })
                : null;
            document.getElementById('reportFilterBtn').addEventListener('click', async () => {
                const dates = reportPicker ? reportPicker.selectedDates : [];
                const fmtDate = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
                const df = dates[0] ? fmtDate(dates[0]) : '';
                const dt = dates[1] ? fmtDate(dates[1]) : df;
                const p = new URLSearchParams();
                if (df) p.set('dateFrom', df);
                if (dt) p.set('dateTo', dt);
                endpoints.reports.url = '/api/admin/reports/summary' + (p.toString() ? `?${p.toString()}` : '');
                await loadTab('reports');
            });
            document.getElementById('reportResetBtn').addEventListener('click', async () => {
                endpoints.reports.url = '/api/admin/reports/summary';
                await loadTab('reports');
            });
            return;
        }
        const rawData = await res.json();
        let pageMeta = null;
        if (!Array.isArray(rawData) && rawData && Array.isArray(rawData.content)) {
            currentRows = rawData.content;
            pageMeta = rawData;
            if (tabPageState[tab]) {
                tabPageState[tab].page = rawData.page ?? 0;
                tabPageState[tab].size = rawData.size ?? tabPageState[tab].size;
            }
        } else {
            currentRows = rawData;
        }
        if (currentRows.length === 0) {
            content.innerHTML = '<div class="p-4 text-center text-muted">Belum ada data.</div>';
            return;
        }
        const showActions = editable || ['units', 'brands', 'skus', 'sites', 'terminals', 'sales', 'promos', 'users', 'salespersons'].includes(tab);
        const headers = cfg.cols.map(c => `<th class="${c === 'sellprice' ? 'text-end' : ''}">${c}</th>`).join('') + (showActions ? '<th>Aksi</th>' : '');
        const body = currentRows.map((r, idx) => {
            const idMap = {
                units: r.unitId,
                brands: r.brandId,
                skus: r.skuId,
                sites: r.siteId,
                terminals: r.terminalId,
                users: r.userId,
                salespersons: r.salespersonId,
                promos: r.promoId
            };
            const idVal = idMap[tab];
            let actions = '';
            if (tab === 'units') {
                actions = `<td class="text-nowrap">
                    <button class="btn btn-outline-info btn-sm me-1 view-unit-btn" data-idx="${idx}" title="Lihat Detail Unit & Cabang Terkait"><i class="bi bi-eye me-1"></i>View</button>` +
                    (editable ? `
                    <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
                    <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
                    `</td>`;
            } else if (tab === 'brands') {
                actions = `<td class="text-nowrap">
                    <button class="btn btn-outline-info btn-sm me-1 view-brand-btn" data-idx="${idx}" title="Lihat Detail Brand & Daftar Cabang"><i class="bi bi-eye me-1"></i>View</button>` +
                    (editable ? `
                    <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
                    <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
                    `</td>`;
            } else if (tab === 'skus') {
                actions = `<td class="text-nowrap">
                    <button class="btn btn-outline-info btn-sm me-1 view-sku-btn" data-idx="${idx}" title="Lihat Detail & Barcode"><i class="bi bi-eye me-1"></i>View</button>` +
                    (editable ? `
                    <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
                    <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
                    `</td>`;
            } else if (tab === 'sites') {
                actions = `<td class="text-nowrap">
                    <button class="btn btn-outline-info btn-sm me-1 view-site-btn" data-idx="${idx}" title="Lihat Detail Cabang"><i class="bi bi-eye me-1"></i>View</button>` +
                    (editable ? `
                    <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
                    <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
                    `</td>`;
            } else if (tab === 'sales') {
                actions = `<td><button class="btn btn-outline-info btn-sm view-sales-btn" data-idx="${idx}" title="Lihat Detail"><i class="bi bi-eye me-1"></i>View</button></td>`;
            } else if (tab === 'terminals') {
                actions = `<td class="text-nowrap">
                    <button class="btn btn-outline-info btn-sm me-1 view-term-btn" data-idx="${idx}"><i class="bi bi-eye me-1"></i>View</button>` +
                    (editable ? `
                    <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
                    <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
                    `</td>`;
            } else if (tab === 'users') {
                actions = `<td class="text-nowrap">
                    <button class="btn btn-outline-info btn-sm me-1 view-user-btn" data-idx="${idx}" title="Lihat Detail Pengguna"><i class="bi bi-eye me-1"></i>View</button>` +
                    (editable ? `
                    <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
                    <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
                    `</td>`;
            } else if (tab === 'salespersons') {
                actions = `<td class="text-nowrap">
                    <button class="btn btn-outline-info btn-sm me-1 view-sp-btn" data-idx="${idx}" title="Lihat Detail Salesperson"><i class="bi bi-eye me-1"></i>View</button>` +
                    (editable ? `
                    <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
                    <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
                    `</td>`;
            } else if (tab === 'promos') {
                actions = `<td class="text-nowrap">
                    <button class="btn btn-outline-info btn-sm me-1 manage-promo-btn" data-idx="${idx}" title="Atur Item, Cabang & Tier Promo"><i class="bi bi-sliders me-1"></i>${editable ? 'Atur Item & Rules' : 'Detail Rules'}</button>` +
                    (editable ? `
                    <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
                    <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
                    `</td>`;
            } else if (editable) {
                actions = `<td class="text-nowrap">
                    <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
                    <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>
                   </td>`;
            }
            return `<tr>${cfg.cols.map(c => `<td class="${c === 'sellprice' ? 'text-end' : ''}">${formatCell(c, r[c], r)}</td>`).join('')}${actions}</tr>`;
        }).join('');
        const paginationHtml = (pageMeta && PAGINATED_LABELS[tab])
            ? buildPaginationFooterHtml(pageMeta, PAGINATED_LABELS[tab])
            : '';
        content.innerHTML = `<table class="table table-striped table-hover align-middle mb-0"><thead><tr>${headers}</tr></thead><tbody>${body}</tbody></table>${paginationHtml}`;

        if (pageMeta && PAGINATED_LABELS[tab] && tabPageState[tab]) {
            const activePage = tabPageState[tab].page;
            content.querySelectorAll('.table-page-btn').forEach(btn => {
                btn.addEventListener('click', () => {
                    const targetPage = Number(btn.dataset.page);
                    if (!Number.isNaN(targetPage) && targetPage >= 0 && targetPage < pageMeta.totalPages && targetPage !== activePage) {
                        tabPageState[tab].page = targetPage;
                        loadTab(tab);
                    }
                });
            });
            const sizeSel = document.getElementById('tablePageSizeSelect');
            if (sizeSel) {
                sizeSel.addEventListener('change', () => {
                    tabPageState[tab].size = Number(sizeSel.value) || 15;
                    tabPageState[tab].page = 0;
                    loadTab(tab);
                });
            }
        }

        if (tab === 'units') {
            content.querySelectorAll('.view-unit-btn').forEach(btn => {
                btn.addEventListener('click', () => showUnitDetail(currentRows[Number(btn.dataset.idx)]));
            });
        }
        if (tab === 'brands') {
            content.querySelectorAll('.view-brand-btn').forEach(btn => {
                btn.addEventListener('click', () => showBrandDetail(currentRows[Number(btn.dataset.idx)]));
            });
        }
        if (tab === 'skus') {
            content.querySelectorAll('.view-sku-btn').forEach(btn => {
                btn.addEventListener('click', () => showSkuDetail(currentRows[Number(btn.dataset.idx)]));
            });
        }
        if (tab === 'sites') {
            content.querySelectorAll('.view-site-btn').forEach(btn => {
                btn.addEventListener('click', () => showSiteDetail(currentRows[Number(btn.dataset.idx)]));
            });
        }
        if (tab === 'sales') {
            content.querySelectorAll('.view-sales-btn').forEach(btn => {
                btn.addEventListener('click', () => showSalesDetail(currentRows[Number(btn.dataset.idx)]));
            });
        }
        if (tab === 'terminals') {
            content.querySelectorAll('.view-term-btn').forEach(btn => {
                btn.addEventListener('click', () => showTerminalDetail(currentRows[Number(btn.dataset.idx)]));
            });
        }
        if (tab === 'users') {
            content.querySelectorAll('.view-user-btn').forEach(btn => {
                btn.addEventListener('click', () => showUserDetail(currentRows[Number(btn.dataset.idx)]));
            });
        }
        if (tab === 'salespersons') {
            content.querySelectorAll('.view-sp-btn').forEach(btn => {
                btn.addEventListener('click', () => showSalespersonDetail(currentRows[Number(btn.dataset.idx)]));
            });
        }
        if (tab === 'promos') {
            content.querySelectorAll('.manage-promo-btn').forEach(btn => {
                btn.addEventListener('click', () => showPromoRulesModal(currentRows[Number(btn.dataset.idx)].promoId));
            });
        }
        if (editable) {
            content.querySelectorAll('.edit-btn').forEach(btn => {
                btn.addEventListener('click', () => openCrudModal(tab, currentRows[Number(btn.dataset.idx)]));
            });
            content.querySelectorAll('.del-btn').forEach(btn => {
                btn.addEventListener('click', () => deleteRow(tab, btn.dataset.id, currentRows[Number(btn.dataset.idx)]));
            });
        }
    } catch (err) {
        content.innerHTML = `<div class="p-4 text-danger">Gagal memuat data: ${err.message}</div>`;
    }
}

document.querySelectorAll('#adminTabs .nav-link').forEach(btn => {
    btn.addEventListener('click', () => {
        loadTab(btn.dataset.tab);
        const sidebar = document.getElementById('sidebarMenu');
        const offcanvas = bootstrap.Offcanvas.getInstance(sidebar);
        if (offcanvas) offcanvas.hide();
    });
});

document.getElementById('refreshBtn').addEventListener('click', () => loadTab(currentTab));
document.getElementById('siteFilter').addEventListener('change', () => {
    resetTabPage('terminals');
    loadTab('terminals');
});
document.getElementById('terminalActiveFilter').addEventListener('change', () => {
    resetTabPage('terminals');
    loadTab('terminals');
});
const salesRangePicker = typeof flatpickr !== 'undefined'
    ? flatpickr('#salesDateRange', { mode: 'range', dateFormat: 'Y-m-d' })
    : null;

document.getElementById('salesSearchBtn').addEventListener('click', () => {
    resetTabPage('sales');
    loadTab('sales');
});
document.querySelectorAll('.sales-date-preset').forEach(btn => {
    btn.addEventListener('click', () => {
        const now = new Date();
        let from = new Date(now);
        if (btn.dataset.preset === '7d') {
            from.setDate(from.getDate() - 6);
        } else if (btn.dataset.preset === 'month') {
            from = new Date(now.getFullYear(), now.getMonth(), 1);
        }
        if (salesRangePicker) salesRangePicker.setDate([from, now], true);
        resetTabPage('sales');
        loadTab('sales');
    });
});
document.getElementById('salesSiteFilter').addEventListener('change', e => {
    loadSalesTerminals(e.target.value);
});
document.getElementById('salesTxNumber').addEventListener('keydown', e => {
    if (e.key === 'Enter') {
        resetTabPage('sales');
        loadTab('sales');
    }
});
document.getElementById('salesResetBtn').addEventListener('click', () => {
    document.getElementById('salesTxNumber').value = '';
    document.getElementById('salesSiteFilter').value = '';
    loadSalesTerminals('');
    if (salesRangePicker) salesRangePicker.clear();
    document.getElementById('salesStatusFilter').value = '';
    resetTabPage('sales');
    loadTab('sales');
});
function buildPaginationFooterHtml(meta, entityLabel) {
    const page = meta.page ?? 0;
    const size = meta.size ?? 25;
    const totalElements = meta.totalElements ?? 0;
    const totalPages = Math.max(meta.totalPages ?? 1, 1);
    const startItem = totalElements === 0 ? 0 : (page * size) + 1;
    const endItem = Math.min((page + 1) * size, totalElements);

    const pageItems = [];
    const pushPage = p => {
        pageItems.push(`<li class="page-item ${p === page ? 'active' : ''}">
            <button type="button" class="page-link table-page-btn" data-page="${p}">${p + 1}</button>
        </li>`);
    };
    const pushEllipsis = () => {
        pageItems.push('<li class="page-item disabled"><span class="page-link">&hellip;</span></li>');
    };

    if (totalPages <= 7) {
        for (let p = 0; p < totalPages; p++) pushPage(p);
    } else {
        pushPage(0);
        const startWin = Math.max(1, page - 2);
        const endWin = Math.min(totalPages - 2, page + 2);
        if (startWin > 1) pushEllipsis();
        for (let p = startWin; p <= endWin; p++) pushPage(p);
        if (endWin < totalPages - 2) pushEllipsis();
        pushPage(totalPages - 1);
    }

    const sizeOptions = [10, 15, 25, 50, 100]
        .map(s => `<option value="${s}" ${s === size ? 'selected' : ''}>${s} / hal</option>`)
        .join('');

    return `
        <div class="border-top px-3 py-2 d-flex flex-wrap justify-content-between align-items-center gap-2 bg-body">
            <div class="d-flex flex-wrap align-items-center gap-2 small text-body-secondary">
                <span>Menampilkan <strong class="text-body">${startItem.toLocaleString('id-ID')}&ndash;${endItem.toLocaleString('id-ID')}</strong> dari <strong class="text-body">${totalElements.toLocaleString('id-ID')}</strong> ${entityLabel} <span class="ms-1">(Hal. ${page + 1} / ${totalPages.toLocaleString('id-ID')})</span></span>
                <select id="tablePageSizeSelect" class="form-select form-select-sm w-auto" aria-label="Jumlah baris per halaman">
                    ${sizeOptions}
                </select>
            </div>
            <nav aria-label="Navigasi halaman ${entityLabel}">
                <ul class="pagination pagination-sm mb-0">
                    <li class="page-item ${page <= 0 ? 'disabled' : ''}">
                        <button type="button" class="page-link table-page-btn" data-page="0" title="Halaman Pertama">&laquo;</button>
                    </li>
                    <li class="page-item ${page <= 0 ? 'disabled' : ''}">
                        <button type="button" class="page-link table-page-btn" data-page="${page - 1}" title="Sebelumnya">&lsaquo;</button>
                    </li>
                    ${pageItems.join('')}
                    <li class="page-item ${page >= totalPages - 1 ? 'disabled' : ''}">
                        <button type="button" class="page-link table-page-btn" data-page="${page + 1}" title="Berikutnya">&rsaquo;</button>
                    </li>
                    <li class="page-item ${page >= totalPages - 1 ? 'disabled' : ''}">
                        <button type="button" class="page-link table-page-btn" data-page="${totalPages - 1}" title="Halaman Terakhir">&raquo;</button>
                    </li>
                </ul>
            </nav>
        </div>
    `;
}

document.getElementById('skuSearchBtn').addEventListener('click', () => {
    resetTabPage('skus');
    loadTab('skus');
});
const skuUnitFilterEl = document.getElementById('skuUnitFilter');
if (skuUnitFilterEl) {
    skuUnitFilterEl.addEventListener('change', () => {
        refreshSkuBrandFilterDropdown();
        resetTabPage('skus');
        loadTab('skus');
    });
}
document.getElementById('brandFilter').addEventListener('change', () => {
    resetTabPage('skus');
    loadTab('skus');
});
document.getElementById('skuSearch').addEventListener('keydown', e => {
    if (e.key === 'Enter') {
        resetTabPage('skus');
        loadTab('skus');
    }
});
document.getElementById('skuResetBtn').addEventListener('click', () => {
    document.getElementById('skuSearch').value = '';
    if (skuUnitFilterEl) skuUnitFilterEl.value = '';
    refreshSkuBrandFilterDropdown();
    document.getElementById('brandFilter').value = '';
    resetTabPage('skus');
    loadTab('skus');
});

const userSearchBtnEl = document.getElementById('userSearchBtn');
if (userSearchBtnEl) {
    userSearchBtnEl.addEventListener('click', () => {
        resetTabPage('users');
        loadTab('users');
    });
    document.getElementById('userFilterRole').addEventListener('change', () => {
        resetTabPage('users');
        loadTab('users');
    });
    const userFilterSiteEl = document.getElementById('userFilterSite');
    if (userFilterSiteEl) {
        userFilterSiteEl.addEventListener('change', () => {
            resetTabPage('users');
            loadTab('users');
        });
    }
    document.getElementById('userFilterActive').addEventListener('change', () => {
        resetTabPage('users');
        loadTab('users');
    });
    ['userFilterUsername', 'userFilterFullName'].forEach(id => {
        document.getElementById(id).addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('users');
                loadTab('users');
            }
        });
    });
    document.getElementById('userResetBtn').addEventListener('click', () => {
        document.getElementById('userFilterUsername').value = '';
        document.getElementById('userFilterFullName').value = '';
        document.getElementById('userFilterRole').value = '';
        if (userFilterSiteEl) userFilterSiteEl.value = '';
        document.getElementById('userFilterActive').value = '';
        resetTabPage('users');
        loadTab('users');
    });
}

const spSearchBtnEl = document.getElementById('spSearchBtn');
if (spSearchBtnEl) {
    spSearchBtnEl.addEventListener('click', () => {
        resetTabPage('salespersons');
        loadTab('salespersons');
    });
    document.getElementById('spUnitFilter').addEventListener('change', () => {
        refreshSpSiteFilterDropdown();
        resetTabPage('salespersons');
        loadTab('salespersons');
    });
    document.getElementById('spSiteFilter').addEventListener('change', () => {
        resetTabPage('salespersons');
        loadTab('salespersons');
    });
    document.getElementById('spActiveFilter').addEventListener('change', () => {
        resetTabPage('salespersons');
        loadTab('salespersons');
    });
    document.getElementById('spSearch').addEventListener('keydown', e => {
        if (e.key === 'Enter') {
            resetTabPage('salespersons');
            loadTab('salespersons');
        }
    });
    document.getElementById('spResetBtn').addEventListener('click', () => {
        document.getElementById('spSearch').value = '';
        document.getElementById('spUnitFilter').value = '';
        refreshSpSiteFilterDropdown();
        document.getElementById('spSiteFilter').value = '';
        document.getElementById('spActiveFilter').value = '';
        resetTabPage('salespersons');
        loadTab('salespersons');
    });
}

const siteSearchBtnEl = document.getElementById('siteSearchBtn');
if (siteSearchBtnEl) {
    siteSearchBtnEl.addEventListener('click', () => {
        resetTabPage('sites');
        loadTab('sites');
    });
    document.getElementById('siteUnitFilter').addEventListener('change', () => {
        refreshSiteBrandFilterDropdown();
        resetTabPage('sites');
        loadTab('sites');
    });
    document.getElementById('siteBrandFilter').addEventListener('change', () => {
        resetTabPage('sites');
        loadTab('sites');
    });
    document.getElementById('siteActiveFilter').addEventListener('change', () => {
        resetTabPage('sites');
        loadTab('sites');
    });
    document.getElementById('siteSearchInput').addEventListener('keydown', e => {
        if (e.key === 'Enter') {
            resetTabPage('sites');
            loadTab('sites');
        }
    });
    document.getElementById('siteResetBtn').addEventListener('click', () => {
        document.getElementById('siteSearchInput').value = '';
        document.getElementById('siteUnitFilter').value = '';
        refreshSiteBrandFilterDropdown();
        document.getElementById('siteBrandFilter').value = '';
        document.getElementById('siteActiveFilter').value = '';
        resetTabPage('sites');
        loadTab('sites');
    });
}

const brandSearchBtnEl = document.getElementById('brandSearchBtn');
if (brandSearchBtnEl) {
    brandSearchBtnEl.addEventListener('click', () => {
        resetTabPage('brands');
        loadTab('brands');
    });
    document.getElementById('brandFilterUnit').addEventListener('change', () => {
        resetTabPage('brands');
        loadTab('brands');
    });
    document.getElementById('brandFilterActive').addEventListener('change', () => {
        resetTabPage('brands');
        loadTab('brands');
    });
    ['brandFilterCode', 'brandFilterName'].forEach(id => {
        document.getElementById(id).addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('brands');
                loadTab('brands');
            }
        });
    });
    document.getElementById('brandResetBtn').addEventListener('click', () => {
        document.getElementById('brandFilterCode').value = '';
        document.getElementById('brandFilterName').value = '';
        document.getElementById('brandFilterUnit').value = '';
        document.getElementById('brandFilterActive').value = '';
        resetTabPage('brands');
        loadTab('brands');
    });
}

function applyTheme(theme) {
    document.documentElement.setAttribute('data-bs-theme', theme);
    localStorage.setItem('posadmin_theme', theme);
    const btn = document.getElementById('themeToggle');
    if (btn) btn.textContent = theme === 'dark' ? 'Light' : 'Dark';
}

applyTheme(localStorage.getItem('posadmin_theme') || 'light');
document.getElementById('themeToggle').addEventListener('click', () => {
    const next = document.documentElement.getAttribute('data-bs-theme') === 'dark' ? 'light' : 'dark';
    applyTheme(next);
});

loadMe().then(async () => {
    await Promise.all([loadUnits(), loadBrands(), loadSites(), loadRoles()]);
    loadSalesTerminals('');
    loadTab('dashboard');
});

let isAdmin = false;

async function loadMe() {
    try {
        const res = await fetch('/api/admin/me');
        if (res.ok) {
            const me = await res.json();
            isAdmin = Array.isArray(me.roles) && me.roles.includes('ROLE_ADMIN');
        }
    } catch (_) {}
}

const promoSearchBtnEl = document.getElementById('promoSearchBtn');
if (promoSearchBtnEl) {
    promoSearchBtnEl.addEventListener('click', () => {
        resetTabPage('promos');
        loadTab('promos');
    });
    const promoUnitFilterEl = document.getElementById('promoUnitFilter');
    if (promoUnitFilterEl) {
        promoUnitFilterEl.addEventListener('change', () => {
            resetTabPage('promos');
            loadTab('promos');
        });
    }
    document.getElementById('promoTypeFilter').addEventListener('change', () => {
        resetTabPage('promos');
        loadTab('promos');
    });
    document.getElementById('promoActiveFilter').addEventListener('change', () => {
        resetTabPage('promos');
        loadTab('promos');
    });
    document.getElementById('promoSearch').addEventListener('keydown', e => {
        if (e.key === 'Enter') {
            resetTabPage('promos');
            loadTab('promos');
        }
    });
    document.getElementById('promoResetBtn').addEventListener('click', () => {
        document.getElementById('promoSearch').value = '';
        if (promoUnitFilterEl) promoUnitFilterEl.value = '';
        document.getElementById('promoTypeFilter').value = '';
        document.getElementById('promoActiveFilter').value = '';
        resetTabPage('promos');
        loadTab('promos');
    });
}

function canEditTab(tab) {
    return isAdmin && ['units', 'brands', 'skus', 'sites', 'terminals', 'users', 'salespersons', 'promos'].includes(tab);
}

const DAY_LABELS = [
    { val: '1', label: 'Sen' },
    { val: '2', label: 'Sel' },
    { val: '3', label: 'Rab' },
    { val: '4', label: 'Kam' },
    { val: '5', label: 'Jum' },
    { val: '6', label: 'Sab' },
    { val: '7', label: 'Min' }
];

function formatValidDays(validDays) {
    if (!validDays) return 'Setiap Hari';
    const set = new Set(validDays.split(',').map(s => s.trim()).filter(Boolean));
    if (set.size === 0 || set.size === 7) return 'Setiap Hari';
    return DAY_LABELS.filter(d => set.has(d.val)).map(d => d.label).join(', ');
}

let editingCrudMode = false;

function buildUnitSelectOptions(selectedUnitId, includePlaceholder = false) {
    const base = includePlaceholder ? '<option value="">-- Pilih Unit --</option>' : '';
    return base + allUnitsCache.map(u =>
        `<option value="${u.unitId}" ${String(u.unitId) === String(selectedUnitId ?? '') ? 'selected' : ''}>${u.unitCode} — ${u.unitName}${u.isActive ? '' : ' (Nonaktif)'}</option>`
    ).join('');
}

async function openCrudModal(tab, row = null) {
    const isEdit = row !== null;
    editingCrudMode = isEdit;
    if (!allUnitsCache.length) await loadUnits();
    if (!allBrandsCache.length) await loadBrands();
    if (!allSitesCache.length) await loadSites();
    if (!allRolesCache.length) await loadRoles();

    const titleMap = {
        units: 'Unit Bisnis',
        brands: 'Brand',
        skus: 'Master SKU',
        sites: 'Cabang (Site)',
        terminals: 'Terminal',
        users: 'Pengguna',
        salespersons: 'Salesperson',
        promos: 'Promo'
    };
    document.getElementById('crudModalTitle').textContent = `${isEdit ? 'Edit' : 'Tambah'} ${titleMap[tab] || tab}`;
    const dialog = document.getElementById('crudModalDialog');
    if (dialog) dialog.classList.toggle('modal-lg', ['promos', 'skus', 'users', 'sites'].includes(tab));
    const body = document.getElementById('crudModalBody');

    if (tab === 'units') {
        body.innerHTML = `
            <div class="row g-2 mb-2">
                <div class="col-4"><label class="form-label small">Unit ID</label>
                    <input type="number" class="form-control form-control-sm" name="unitId" value="${row?.unitId ?? ''}" placeholder="Otomatis" ${isEdit ? 'readonly' : ''}></div>
                <div class="col-8"><label class="form-label small">Kode Unit</label>
                    <input type="text" class="form-control form-control-sm" name="unitCode" value="${row?.unitCode ?? ''}" maxlength="30" placeholder="Mis. UNIT-FSH" required></div>
            </div>
            <div class="mb-2"><label class="form-label small">Nama Unit (Maks. 90 karakter)</label>
                <input type="text" class="form-control form-control-sm" name="unitName" value="${row?.unitName ?? ''}" maxlength="90" required></div>
            <div class="mb-2"><label class="form-label small">Deskripsi</label>
                <input type="text" class="form-control form-control-sm" name="description" value="${row?.description ?? ''}" maxlength="255" placeholder="Deskripsi unit bisnis..."></div>
            <div class="form-check mt-2">
                <input class="form-check-input" type="checkbox" name="isActive" id="crudActive" ${row?.isActive !== false ? 'checked' : ''}>
                <label class="form-check-label small" for="crudActive">Aktif</label>
            </div>`;
    } else if (tab === 'brands') {
        body.innerHTML = `
            <div class="row g-2 mb-2">
                <div class="col-4">
                    <label class="form-label small">Brand ID</label>
                    ${isEdit
                        ? `<input type="text" class="form-control form-control-sm bg-body-secondary" value="#${row.brandId}" readonly tabindex="-1">
                           <input type="hidden" name="brandId" value="${row.brandId}">`
                        : `<input type="text" class="form-control form-control-sm bg-body-secondary text-body-secondary" value="Otomatis" disabled tabindex="-1">`}
                </div>
                <div class="col-8">
                    <label class="form-label small">Unit Bisnis (1 Brand &rarr; 1 Unit)</label>
                    <select class="form-select form-select-sm" name="unitId" required>
                        ${buildUnitSelectOptions(row?.unitId ?? allUnitsCache[0]?.unitId)}
                    </select>
                </div>
            </div>
            <div class="mb-2">
                <label class="form-label small">Kode Brand (Maks. 30 karakter)</label>
                <input type="text" class="form-control form-control-sm" name="brandCode" value="${row?.brandCode ?? ''}" maxlength="30" placeholder="Mis. ADIDAS" required>
            </div>
            <div class="mb-2">
                <label class="form-label small">Nama Brand (Maks. 100 karakter)</label>
                <input type="text" class="form-control form-control-sm" name="brandName" value="${row?.brandName ?? ''}" maxlength="100" placeholder="Mis. Adidas Originals" required>
            </div>
            <div class="form-check mt-3 pt-2 border-top">
                <input class="form-check-input" type="checkbox" name="isActive" id="crudActive" ${row?.isActive !== false ? 'checked' : ''}>
                <label class="form-check-label small" for="crudActive">Brand Aktif</label>
            </div>`;
    } else if (tab === 'sites') {
        const selectedSiteUnits = new Set((row?.unitIds || []).map(Number));
        const selectedSiteBrands = new Set((row?.brandIds || []).map(Number));

        body.innerHTML = `
            <div class="row g-2 mb-3">
                <div class="col-md-3">
                    <label class="form-label small">Site ID</label>
                    ${isEdit
                        ? `<input type="text" class="form-control form-control-sm bg-body-secondary" value="#${row.siteId}" readonly tabindex="-1">
                           <input type="hidden" name="siteId" value="${row.siteId}">`
                        : `<input type="text" class="form-control form-control-sm bg-body-secondary text-body-secondary" value="Otomatis" disabled tabindex="-1">`}
                </div>
                <div class="col-md-3"><label class="form-label small">Kode Cabang</label>
                    <input type="text" class="form-control form-control-sm" name="siteCode" value="${row?.siteCode ?? ''}" maxlength="20" placeholder="Mis. JKT03" required></div>
                <div class="col-md-6"><label class="form-label small">Nama Cabang (Site Name)</label>
                    <input type="text" class="form-control form-control-sm" name="siteName" value="${row?.siteName ?? ''}" maxlength="100" required></div>
            </div>

            <div class="border rounded-3 p-3 bg-body-tertiary mb-3">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                    <div>
                        <span class="small fw-semibold">1. Unit Bisnis pada Cabang Ini</span>
                        <span class="badge text-bg-primary ms-1" id="siteUnitCountBadge">0 / ${allUnitsCache.length} dipilih</span>
                    </div>
                    <div class="d-flex align-items-center gap-2">
                        <div class="form-check form-check-inline mb-0 me-1">
                            <input class="form-check-input" type="checkbox" id="siteUnitOnlyActive" checked>
                            <label class="form-check-label small" for="siteUnitOnlyActive">Hanya Aktif</label>
                        </div>
                        <button type="button" class="btn btn-outline-primary btn-sm py-0 px-2" id="siteUnitSelectFilteredBtn">Pilih Terfilter</button>
                        <button type="button" class="btn btn-outline-secondary btn-sm py-0 px-2" id="siteUnitClearBtn">Reset</button>
                    </div>
                </div>
                <input type="hidden" name="siteUnitIdsCsv" id="siteUnitIdsCsv" value="">
                <div class="d-flex flex-wrap gap-1 mb-2" id="siteSelectedUnitChips"></div>
                <div class="input-group input-group-sm mb-2">
                    <span class="input-group-text"><i class="bi bi-search"></i></span>
                    <input type="text" class="form-control" id="siteUnitSearchInput" placeholder="Cari kode atau nama unit...">
                </div>
                <div class="border rounded-2 bg-body p-2" id="siteUnitScrollList" style="max-height: 160px; overflow-y: auto;"></div>
            </div>

            <div class="border rounded-3 p-3 bg-body-tertiary mb-2">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                    <div>
                        <span class="small fw-semibold">2. Cakupan Brand pada Cabang Ini <span class="text-body-secondary fw-normal">(Opsional)</span></span>
                    </div>
                    <div class="d-flex align-items-center gap-2">
                        <button type="button" class="btn btn-outline-primary btn-sm py-0 px-2" id="siteBrandSelectFilteredBtn">Pilih Brand Terfilter</button>
                        <button type="button" class="btn btn-outline-success btn-sm py-0 px-2" id="siteBrandClearBtn">Kosongkan (Semua Brand Unit)</button>
                    </div>
                </div>
                <div id="siteBrandModeBanner" class="mb-2"></div>
                <input type="hidden" name="siteBrandIdsCsv" id="siteBrandIdsCsv" value="">
                <div class="d-flex flex-wrap gap-1 mb-2" id="siteSelectedBrandChips"></div>
                <div class="row g-2 mb-2">
                    <div class="col-sm-5">
                        <select class="form-select form-select-sm" id="siteBrandUnitSubFilter">
                            <option value="">Semua Unit Terpilih</option>
                        </select>
                    </div>
                    <div class="col-sm-7">
                        <div class="input-group input-group-sm">
                            <span class="input-group-text"><i class="bi bi-search"></i></span>
                            <input type="text" class="form-control" id="siteBrandSearchInput" placeholder="Cari kode atau nama brand...">
                        </div>
                    </div>
                </div>
                <div class="border rounded-2 bg-body p-2" id="siteBrandScrollList" style="max-height: 165px; overflow-y: auto;"></div>
            </div>

            <div class="form-check mt-3 pt-2 border-top">
                <input class="form-check-input" type="checkbox" name="isActive" id="crudActive" ${row?.isActive !== false ? 'checked' : ''}>
                <label class="form-check-label small" for="crudActive">Cabang Aktif</label>
            </div>`;

        const uSearch = document.getElementById('siteUnitSearchInput');
        const uOnlyActive = document.getElementById('siteUnitOnlyActive');
        const uListEl = document.getElementById('siteUnitScrollList');
        const uChipsEl = document.getElementById('siteSelectedUnitChips');
        const uBadgeEl = document.getElementById('siteUnitCountBadge');
        const uCsvEl = document.getElementById('siteUnitIdsCsv');

        const bSearch = document.getElementById('siteBrandSearchInput');
        const bUnitSub = document.getElementById('siteBrandUnitSubFilter');
        const bListEl = document.getElementById('siteBrandScrollList');
        const bChipsEl = document.getElementById('siteSelectedBrandChips');
        const bBannerEl = document.getElementById('siteBrandModeBanner');
        const bCsvEl = document.getElementById('siteBrandIdsCsv');

        const getFilteredUnits = () => {
            const kw = uSearch.value.trim().toLowerCase();
            const onlyAct = uOnlyActive.checked;
            return allUnitsCache.filter(u => {
                if (onlyAct && !u.isActive && !selectedSiteUnits.has(u.unitId)) return false;
                if (!kw) return true;
                return u.unitCode.toLowerCase().includes(kw)
                    || u.unitName.toLowerCase().includes(kw)
                    || (u.description || '').toLowerCase().includes(kw);
            });
        };

        const getAvailableBrandsForSelectedUnits = () =>
            allBrandsCache.filter(b => selectedSiteUnits.has(b.unitId));

        const getFilteredBrands = () => {
            const kw = bSearch.value.trim().toLowerCase();
            const subUid = bUnitSub.value;
            return getAvailableBrandsForSelectedUnits().filter(b => {
                if (subUid && String(b.unitId) !== String(subUid)) return false;
                if (!kw) return true;
                return b.brandCode.toLowerCase().includes(kw)
                    || b.brandName.toLowerCase().includes(kw)
                    || (b.unitCode || '').toLowerCase().includes(kw);
            });
        };

        const pruneOrphanBrands = () => {
            Array.from(selectedSiteBrands).forEach(bid => {
                const br = allBrandsCache.find(x => x.brandId === bid);
                if (!br || !selectedSiteUnits.has(br.unitId)) {
                    selectedSiteBrands.delete(bid);
                }
            });
        };

        const renderSiteBrandPicker = () => {
            pruneOrphanBrands();
            const availBrands = getAvailableBrandsForSelectedUnits();
            const sortedBIds = Array.from(selectedSiteBrands).sort((a, b) => a - b);
            bCsvEl.value = sortedBIds.join(',');

            const curSub = bUnitSub.value;
            const chosenUnits = allUnitsCache.filter(u => selectedSiteUnits.has(u.unitId));
            bUnitSub.innerHTML = '<option value="">Semua Unit Terpilih</option>' +
                chosenUnits.map(u => `<option value="${u.unitId}">${u.unitCode} — ${u.unitName}</option>`).join('');
            bUnitSub.value = chosenUnits.some(u => String(u.unitId) === String(curSub)) ? curSub : '';

            if (!selectedSiteUnits.size) {
                bBannerEl.innerHTML = '<div class="alert alert-warning py-1 px-2 small mb-0">Pilih minimal 1 Unit Bisnis terlebih dahulu di atas.</div>';
                bChipsEl.innerHTML = '';
                bListEl.innerHTML = '<div class="text-center text-muted small py-2">Belum ada Unit dipilih.</div>';
                return;
            }

            if (sortedBIds.length === 0) {
                bBannerEl.innerHTML = `<div class="alert alert-success py-1 px-2 small mb-0"><i class="bi bi-check2-all me-1"></i><strong>Mode Otomatis: Semua Brand pada Unit Terpilih (${availBrands.length} Brand)</strong> — Karena dikosongkan, seluruh brand di unit terpilih otomatis berlaku di cabang ini.</div>`;
                bChipsEl.innerHTML = '';
            } else {
                bBannerEl.innerHTML = `<div class="alert alert-primary py-1 px-2 small mb-0"><i class="bi bi-funnel me-1"></i><strong>Mode Brand Spesifik (${sortedBIds.length} dari ${availBrands.length} Brand dipilih)</strong> — Hanya brand yang dicentang yang berlaku di cabang ini.</div>`;
                bChipsEl.innerHTML = sortedBIds.map(bid => {
                    const br = allBrandsCache.find(x => x.brandId === bid);
                    const lbl = br ? `${br.brandCode}` : `Brand ${bid}`;
                    return `<span class="badge text-bg-primary-subtle text-primary-emphasis border d-inline-flex align-items-center gap-1">${lbl}<button type="button" class="btn-close remove-site-brand-chip" data-bid="${bid}" style="font-size:0.55rem;"></button></span>`;
                }).join('');
                bChipsEl.querySelectorAll('.remove-site-brand-chip').forEach(btn => {
                    btn.addEventListener('click', () => {
                        selectedSiteBrands.delete(Number(btn.dataset.bid));
                        renderSiteBrandPicker();
                    });
                });
            }

            const filteredBrands = getFilteredBrands();
            if (!filteredBrands.length) {
                bListEl.innerHTML = '<div class="text-center text-muted small py-2">Tidak ada brand pada filter unit/pencarian ini.</div>';
                return;
            }
            bListEl.innerHTML = filteredBrands.map(b => `
                <label class="d-flex align-items-center justify-content-between py-1 px-2 rounded small" style="cursor:pointer;">
                    <span class="d-flex align-items-center gap-2">
                        <input class="form-check-input mt-0 site-brand-item-chk" type="checkbox" value="${b.brandId}" ${selectedSiteBrands.has(b.brandId) ? 'checked' : ''}>
                        <span><strong>${b.brandCode}</strong> — ${b.brandName}</span>
                    </span>
                    <span class="badge text-bg-light border text-dark">${b.unitCode || ('Unit ' + b.unitId)}</span>
                </label>`).join('');

            bListEl.querySelectorAll('.site-brand-item-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const bid = Number(chk.value);
                    if (chk.checked) selectedSiteBrands.add(bid);
                    else selectedSiteBrands.delete(bid);
                    renderSiteBrandPicker();
                });
            });
        };

        const renderSiteUnitPicker = () => {
            const sortedUIds = Array.from(selectedSiteUnits).sort((a, b) => a - b);
            uCsvEl.value = sortedUIds.join(',');
            uBadgeEl.textContent = `${sortedUIds.length} / ${allUnitsCache.length} dipilih`;

            uChipsEl.innerHTML = sortedUIds.length
                ? sortedUIds.map(uid => {
                    const u = allUnitsCache.find(x => x.unitId === uid);
                    const lbl = u ? u.unitCode : `Unit ${uid}`;
                    return `<span class="badge text-bg-primary-subtle text-primary-emphasis border d-inline-flex align-items-center gap-1">${lbl}<button type="button" class="btn-close remove-site-unit-chip" data-uid="${uid}" style="font-size:0.55rem;"></button></span>`;
                }).join('')
                : '<span class="small text-danger">Wajib pilih minimal 1 Unit Bisnis.</span>';

            uChipsEl.querySelectorAll('.remove-site-unit-chip').forEach(btn => {
                btn.addEventListener('click', () => {
                    selectedSiteUnits.delete(Number(btn.dataset.uid));
                    renderSiteUnitPicker();
                });
            });

            const filtered = getFilteredUnits();
            uListEl.innerHTML = filtered.length
                ? filtered.map(u => `
                    <label class="d-flex align-items-center justify-content-between py-1 px-2 rounded small" style="cursor:pointer;">
                        <span class="d-flex align-items-center gap-2">
                            <input class="form-check-input mt-0 site-unit-item-chk" type="checkbox" value="${u.unitId}" ${selectedSiteUnits.has(u.unitId) ? 'checked' : ''}>
                            <span><strong>${u.unitCode}</strong> — ${u.unitName}</span>
                        </span>
                        ${u.isActive ? '<span class="badge text-bg-success-subtle text-success-emphasis">Aktif</span>' : '<span class="badge text-bg-secondary">Nonaktif</span>'}
                    </label>`).join('')
                : '<div class="text-center text-muted small py-2">Tidak ada unit yang cocok.</div>';

            uListEl.querySelectorAll('.site-unit-item-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const uid = Number(chk.value);
                    if (chk.checked) selectedSiteUnits.add(uid);
                    else selectedSiteUnits.delete(uid);
                    renderSiteUnitPicker();
                });
            });

            renderSiteBrandPicker();
        };

        uSearch.addEventListener('input', renderSiteUnitPicker);
        uOnlyActive.addEventListener('change', renderSiteUnitPicker);
        document.getElementById('siteUnitSelectFilteredBtn').addEventListener('click', () => {
            getFilteredUnits().forEach(u => selectedSiteUnits.add(u.unitId));
            renderSiteUnitPicker();
        });
        document.getElementById('siteUnitClearBtn').addEventListener('click', () => {
            selectedSiteUnits.clear();
            selectedSiteBrands.clear();
            renderSiteUnitPicker();
        });

        bSearch.addEventListener('input', renderSiteBrandPicker);
        bUnitSub.addEventListener('change', renderSiteBrandPicker);
        document.getElementById('siteBrandSelectFilteredBtn').addEventListener('click', () => {
            getFilteredBrands().forEach(b => selectedSiteBrands.add(b.brandId));
            renderSiteBrandPicker();
        });
        document.getElementById('siteBrandClearBtn').addEventListener('click', () => {
            selectedSiteBrands.clear();
            renderSiteBrandPicker();
        });

        renderSiteUnitPicker();
    } else if (tab === 'skus') {
        const initialBrand = allBrandsCache.find(b => b.brandId === row?.brandId) || allBrandsCache[0];
        const initialUnitId = row?.unitId ?? initialBrand?.unitId ?? allUnitsCache[0]?.unitId;
        const discTypeVal = row?.disctype || 'NONE';
        body.innerHTML = `
            <div class="row g-2 mb-2">
                <div class="col-md-3"><label class="form-label small">SKU ID</label>
                    <input type="number" class="form-control form-control-sm" name="skuId" value="${row?.skuId ?? ''}" placeholder="Otomatis" ${isEdit ? 'readonly' : ''}></div>
                <div class="col-md-4"><label class="form-label small">Unit Bisnis</label>
                    <select class="form-select form-select-sm" id="crudSkuUnitSelect">
                        ${buildUnitSelectOptions(initialUnitId)}
                    </select></div>
                <div class="col-md-5"><label class="form-label small">Brand</label>
                    <select class="form-select form-select-sm" name="brandId" id="crudSkuBrandSelect" required></select></div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-5"><label class="form-label small">SKU Code</label>
                    <input type="text" class="form-control form-control-sm" name="skuCode" value="${row?.skuCode ?? ''}" maxlength="90" required></div>
                <div class="col-md-7"><label class="form-label small">Nama Item SKU</label>
                    <input type="text" class="form-control form-control-sm" name="skuName" value="${row?.skuName ?? ''}" maxlength="255" required></div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-4"><label class="form-label small">Product Code / Article</label>
                    <input type="text" class="form-control form-control-sm" name="productCode" value="${row?.productCode ?? ''}" maxlength="30"></div>
                <div class="col-md-4"><label class="form-label small">Variance (Warna/Material)</label>
                    <input type="text" class="form-control form-control-sm" name="varianceCode" value="${row?.varianceCode ?? ''}" maxlength="30"></div>
                <div class="col-md-4"><label class="form-label small">Option (Ukuran/Size)</label>
                    <input type="text" class="form-control form-control-sm" name="skuoptCode" value="${row?.skuoptCode ?? ''}" maxlength="30"></div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-6"><label class="form-label small">Group (origro)</label>
                    <input type="text" class="form-control form-control-sm" name="origro" value="${row?.origro ?? ''}" placeholder="Mis. FOOTWEAR, BAGS"></div>
                <div class="col-md-6"><label class="form-label small">Kategori (orictg)</label>
                    <input type="text" class="form-control form-control-sm" name="orictg" value="${row?.orictg ?? ''}" placeholder="Mis. SEPATU, SANDAL, TAS"></div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-4"><label class="form-label small">Harga Jual Default (Rp)</label>
                    <input type="number" step="0.01" min="0" class="form-control form-control-sm" name="sellprice" value="${row?.sellprice ?? 0}" required></div>
                <div class="col-md-4"><label class="form-label small">Tipe Diskon</label>
                    <select class="form-select form-select-sm" name="disctype" id="crudSkuDisctype">
                        <option value="NONE" ${discTypeVal === 'NONE' ? 'selected' : ''}>NONE (Tidak Ada)</option>
                        <option value="RATE" ${discTypeVal === 'RATE' ? 'selected' : ''}>RATE (Persentase %)</option>
                        <option value="VALUE" ${discTypeVal === 'VALUE' ? 'selected' : ''}>VALUE (Nominal Rp)</option>
                    </select></div>
                <div class="col-md-4"><label class="form-label small">Nilai Diskon</label>
                    <input type="number" step="0.01" min="0" class="form-control form-control-sm" name="discvalue" id="crudSkuDiscvalue" value="${discTypeVal === 'NONE' ? 0 : (row?.discvalue ?? 0)}" ${discTypeVal === 'NONE' ? 'disabled' : ''}></div>
            </div>
            <div class="d-flex gap-4 mt-3 pt-2 border-top">
                <div class="form-check">
                    <input class="form-check-input" type="checkbox" name="isTaxable" id="crudSkuTaxable" ${row?.isTaxable !== false ? 'checked' : ''}>
                    <label class="form-check-label small" for="crudSkuTaxable">Dikenai Pajak (Taxable)</label>
                </div>
                <div class="form-check">
                    <input class="form-check-input" type="checkbox" name="isActive" id="crudActive" ${!row?.skuIsdisabled ? 'checked' : ''}>
                    <label class="form-check-label small" for="crudActive">SKU Aktif (Dapat ditransaksikan)</label>
                </div>
            </div>`;

        const uSel = document.getElementById('crudSkuUnitSelect');
        const bSel = document.getElementById('crudSkuBrandSelect');
        const syncSkuBrands = (preferredBrandId) => {
            const uid = Number(uSel.value);
            const list = allBrandsCache.filter(b => b.unitId === uid);
            bSel.innerHTML = list.length
                ? list.map(b => `<option value="${b.brandId}" ${b.brandId === preferredBrandId ? 'selected' : ''}>${b.brandCode} — ${b.brandName}</option>`).join('')
                : '<option value="">-- Belum ada Brand di Unit ini --</option>';
        };
        uSel.addEventListener('change', () => syncSkuBrands(null));
        syncSkuBrands(row?.brandId ?? initialBrand?.brandId);

        const dtSel = document.getElementById('crudSkuDisctype');
        const dvInp = document.getElementById('crudSkuDiscvalue');
        dtSel.addEventListener('change', () => {
            if (dtSel.value === 'NONE') {
                dvInp.value = '0';
                dvInp.disabled = true;
            } else {
                dvInp.disabled = false;
            }
        });
    } else if (tab === 'terminals') {
        const siteOpts = allSitesCache.map(s => {
            const uCodes = (s.units || []).map(u => u.unitCode).join(', ');
            return `<option value="${s.siteId}" ${s.siteId === row?.siteId ? 'selected' : ''}>${s.siteCode} — ${s.siteName}${uCodes ? ' (' + uCodes + ')' : ''}</option>`;
        }).join('');
        body.innerHTML = `
            <div class="mb-2"><label class="form-label small">Terminal ID</label>
                <input type="number" class="form-control form-control-sm" name="terminalId" value="${row?.terminalId ?? ''}" ${isEdit ? 'readonly' : 'required'}></div>
            <div class="mb-2"><label class="form-label small">Terminal Code</label>
                <input type="text" class="form-control form-control-sm" name="terminalCode" value="${row?.terminalCode ?? ''}" required></div>
            <div class="mb-2"><label class="form-label small">Cabang (Site)</label>
                <select class="form-select form-select-sm" name="siteId" required>${siteOpts}</select></div>
            <div class="mb-2"><label class="form-label small">Terminal Name</label>
                <input type="text" class="form-control form-control-sm" name="terminalName" value="${row?.terminalName ?? ''}" required></div>
            <div class="form-check mt-2">
                <input class="form-check-input" type="checkbox" name="isActive" id="crudActive" ${row?.isActive !== false ? 'checked' : ''}>
                <label class="form-check-label small" for="crudActive">Aktif</label>
            </div>`;
    } else if (tab === 'promos') {
        const selectedDays = new Set((row?.validDays || '').split(',').map(s => s.trim()).filter(Boolean));
        const dayChecks = DAY_LABELS.map(d => `
            <div class="form-check form-check-inline me-2">
                <input class="form-check-input promo-day-chk" type="checkbox" id="promoDay${d.val}" value="${d.val}" ${selectedDays.has(d.val) ? 'checked' : ''}>
                <label class="form-check-label small" for="promoDay${d.val}">${d.label}</label>
            </div>`).join('');
        const initialUnitId = row?.unitId ?? allUnitsCache[0]?.unitId;
        body.innerHTML = `
            <div class="row g-2 mb-2">
                <div class="col-md-3"><label class="form-label small">Promo ID</label>
                    <input type="number" class="form-control form-control-sm" name="promoId" value="${row?.promoId ?? ''}" placeholder="Otomatis" ${isEdit ? 'readonly' : ''}></div>
                <div class="col-md-4"><label class="form-label small">Kode Promo</label>
                    <input type="text" class="form-control form-control-sm" name="promoCode" value="${row?.promoCode ?? ''}" placeholder="Mis. DISC10-SEPATU" required></div>
                <div class="col-md-5"><label class="form-label small">Tipe Promo</label>
                    <select class="form-select form-select-sm" name="promoType">
                        <option value="ITEM_DISC" ${row?.promoType === 'ITEM_DISC' ? 'selected' : ''}>ITEM_DISC (Diskon Item)</option>
                        <option value="TX_DISC" ${row?.promoType === 'TX_DISC' ? 'selected' : ''}>TX_DISC (Diskon Transaksi)</option>
                        <option value="BUY_X_GET_Y" ${row?.promoType === 'BUY_X_GET_Y' ? 'selected' : ''}>BUY_X_GET_Y (Beli X Gratis/Diskon Y)</option>
                        <option value="BUNDLE" ${row?.promoType === 'BUNDLE' ? 'selected' : ''}>BUNDLE (Paket Bundling)</option>
                    </select></div>
            </div>
            <div class="mb-2"><label class="form-label small">Nama Promo</label>
                <input type="text" class="form-control form-control-sm" name="promoName" value="${row?.promoName ?? ''}" placeholder="Nama program promo..." required></div>
            <div class="row g-2 mb-2 p-2 rounded-3 bg-body-tertiary border">
                <div class="col-md-6">
                    <label class="form-label small fw-semibold mb-1">Unit Bisnis Promo</label>
                    <select class="form-select form-select-sm" name="unitId" id="crudPromoUnitSelect" required>
                        ${buildUnitSelectOptions(initialUnitId)}
                    </select>
                </div>
                <div class="col-md-6">
                    <label class="form-label small fw-semibold mb-1">Cakupan Brand di Unit Ini</label>
                    <select class="form-select form-select-sm" name="brandId" id="crudPromoBrandSelect"></select>
                </div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-6"><label class="form-label small">Mulai Berlaku</label>
                    <input type="datetime-local" class="form-control form-control-sm" name="startAt" value="${row?.startAt ? row.startAt.slice(0, 16) : '2026-01-01T00:00'}" required></div>
                <div class="col-md-6"><label class="form-label small">Selesai Berlaku</label>
                    <input type="datetime-local" class="form-control form-control-sm" name="endAt" value="${row?.endAt ? row.endAt.slice(0, 16) : '2026-12-31T23:59'}" required></div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-4"><label class="form-label small">Tipe Diskon</label>
                    <select class="form-select form-select-sm" name="discountType">
                        <option value="RATE" ${row?.discountType === 'RATE' ? 'selected' : ''}>RATE (%)</option>
                        <option value="VALUE" ${row?.discountType === 'VALUE' ? 'selected' : ''}>VALUE (Nominal Rp)</option>
                        <option value="FREE_ITEM" ${row?.discountType === 'FREE_ITEM' ? 'selected' : ''}>FREE_ITEM (Qty Gratis)</option>
                        <option value="NONE" ${row?.discountType === 'NONE' ? 'selected' : ''}>NONE</option>
                    </select></div>
                <div class="col-md-4"><label class="form-label small">Nilai Diskon</label>
                    <input type="number" step="0.01" class="form-control form-control-sm" name="discountValue" value="${row?.discountValue ?? 0}"></div>
                <div class="col-md-4"><label class="form-label small">Maks. Potongan / Cap (Rp)</label>
                    <input type="number" step="0.01" class="form-control form-control-sm" name="maxDiscountAmount" value="${row?.maxDiscountAmount ?? ''}" placeholder="Tanpa batas"></div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-4"><label class="form-label small">Min. Belanja Transaksi (Rp)</label>
                    <input type="number" step="0.01" class="form-control form-control-sm" name="minTxAmount" value="${row?.minTxAmount ?? 0}"></div>
                <div class="col-md-4"><label class="form-label small">Prioritas Eksekusi</label>
                    <input type="number" class="form-control form-control-sm" name="priority" value="${row?.priority ?? 100}"></div>
                <div class="col-md-4"><label class="form-label small">Jam Berlaku (Opsional)</label>
                    <div class="input-group input-group-sm">
                        <input type="time" class="form-control" name="validTimeFrom" value="${row?.validTimeFrom ? row.validTimeFrom.slice(0, 5) : ''}">
                        <span class="input-group-text">-</span>
                        <input type="time" class="form-control" name="validTimeTo" value="${row?.validTimeTo ? row.validTimeTo.slice(0, 5) : ''}">
                    </div>
                </div>
            </div>
            <div class="mb-2">
                <label class="form-label small d-block mb-1">Hari Berlaku <span class="text-body-secondary">(kosongkan jika berlaku setiap hari)</span></label>
                ${dayChecks}
            </div>
            <div class="d-flex flex-wrap gap-4 mt-3 pt-2 border-top">
                <div class="form-check">
                    <input class="form-check-input" type="checkbox" name="isCombinable" id="crudCombinable" ${row?.isCombinable ? 'checked' : ''}>
                    <label class="form-check-label small" for="crudCombinable">Dapat digabung dengan promo lain (Combinable)</label>
                </div>
                <div class="form-check">
                    <input class="form-check-input" type="checkbox" name="isActive" id="crudActive" ${row?.isActive !== false ? 'checked' : ''}>
                    <label class="form-check-label small" for="crudActive">Promo Aktif</label>
                </div>
                ${!isEdit ? `
                <div class="form-check">
                    <input class="form-check-input" type="checkbox" id="openRulesAfterSave" checked>
                    <label class="form-check-label small fw-medium text-primary" for="openRulesAfterSave">Lanjut atur Item & Cabang setelah simpan</label>
                </div>` : ''}
            </div>`;

        const uSel = document.getElementById('crudPromoUnitSelect');
        const bSel = document.getElementById('crudPromoBrandSelect');
        const syncPromoBrands = (preferredBrandId) => {
            const uid = Number(uSel.value);
            const list = allBrandsCache.filter(b => b.unitId === uid);
            bSel.innerHTML = `<option value="" ${!preferredBrandId ? 'selected' : ''}>Semua Barang / Semua Brand di Unit Ini</option>` +
                list.map(b => `<option value="${b.brandId}" ${b.brandId === preferredBrandId ? 'selected' : ''}>Khusus 1 Brand: ${b.brandCode} — ${b.brandName}</option>`).join('');
        };
        uSel.addEventListener('change', () => syncPromoBrands(null));
        syncPromoBrands(row?.brandId ?? null);
    } else if (tab === 'salespersons') {
        const initialSite = allSitesCache.find(s => s.siteId === row?.siteId) || allSitesCache[0];
        const initialUnitId = row?.unitIds?.[0] ?? initialSite?.unitIds?.[0] ?? allUnitsCache[0]?.unitId;
        body.innerHTML = `
            <div class="row g-2 mb-2">
                <div class="col-md-4">
                    <label class="form-label small">Salesperson ID</label>
                    ${isEdit
                        ? `<input type="text" class="form-control form-control-sm bg-body-secondary" value="#${row.salespersonId}" readonly tabindex="-1">
                           <input type="hidden" name="salespersonId" value="${row.salespersonId}">`
                        : `<input type="text" class="form-control form-control-sm bg-body-secondary text-body-secondary" value="Otomatis" disabled tabindex="-1">`}
                </div>
                <div class="col-md-8">
                    <label class="form-label small">Kode Salesperson</label>
                    <input type="text" class="form-control form-control-sm" name="salespersonCode" value="${row?.salespersonCode ?? ''}" maxlength="30" placeholder="Mis. SPG-05" required>
                </div>
            </div>
            <div class="mb-2">
                <label class="form-label small">Nama Lengkap Salesperson</label>
                <input type="text" class="form-control form-control-sm" name="salespersonName" value="${row?.salespersonName ?? ''}" maxlength="100" required>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-6">
                    <label class="form-label small">Filter Unit Bisnis</label>
                    <select class="form-select form-select-sm" id="crudSpUnitSelect">
                        <option value="">Semua Unit</option>
                        ${buildUnitSelectOptions(initialUnitId)}
                    </select>
                </div>
                <div class="col-md-6">
                    <label class="form-label small">Cabang (Site)</label>
                    <select class="form-select form-select-sm" name="siteId" id="crudSpSiteSelect" required></select>
                </div>
            </div>
            <div class="form-check mt-3 pt-2 border-top">
                <input class="form-check-input" type="checkbox" name="isActive" id="crudActive" ${row?.isActive !== false ? 'checked' : ''}>
                <label class="form-check-label small" for="crudActive">Salesperson Aktif</label>
            </div>`;

        const uSel = document.getElementById('crudSpUnitSelect');
        const sSel = document.getElementById('crudSpSiteSelect');
        const syncSpSites = (preferredSiteId) => {
            const uid = uSel.value ? Number(uSel.value) : null;
            const list = allSitesCache.filter(s => !uid || (s.unitIds || []).includes(uid));
            sSel.innerHTML = list.length
                ? list.map(s => `<option value="${s.siteId}" ${s.siteId === preferredSiteId ? 'selected' : ''}>${s.siteCode} — ${s.siteName}</option>`).join('')
                : '<option value="">-- Belum ada Cabang di Unit ini --</option>';
        };
        uSel.addEventListener('change', () => syncSpSites(null));
        syncSpSites(row?.siteId ?? initialSite?.siteId);
    } else {
        const selectedUnitSet = new Set((row?.unitIds || []).map(Number));
        const selectedSiteSet = new Set((row?.siteIds || []).map(Number));
        const roleOpts = (allRolesCache.length ? allRolesCache : [
            { roleId: 1, roleCode: 'ADMIN', roleName: 'Administrator' },
            { roleId: 2, roleCode: 'SUPERVISOR', roleName: 'Supervisor' },
            { roleId: 3, roleCode: 'CASHIER', roleName: 'Kasir' }
        ]).map(r => `<option value="${r.roleId}" ${Number(row?.roleId ?? 3) === r.roleId ? 'selected' : ''}>${r.roleCode} — ${r.roleName}</option>`).join('');

        const siteUnitFilterOpts = '<option value="">Semua Unit</option>' +
            allUnitsCache.map(u => `<option value="${u.unitId}">${u.unitCode} — ${u.unitName}</option>`).join('');

        body.innerHTML = `
            <div class="row g-2 mb-2">
                <div class="col-md-3">
                    <label class="form-label small">User ID</label>
                    ${isEdit
                        ? `<input type="text" class="form-control form-control-sm bg-body-secondary" value="#${row.userId}" readonly tabindex="-1">
                           <input type="hidden" name="userId" value="${row.userId}">`
                        : `<input type="text" class="form-control form-control-sm bg-body-secondary text-body-secondary" value="Otomatis" disabled tabindex="-1">`}
                </div>
                <div class="col-md-4"><label class="form-label small">Username</label>
                    <input type="text" class="form-control form-control-sm" name="username" value="${row?.username ?? ''}" maxlength="50" required></div>
                <div class="col-md-5"><label class="form-label small">Role</label>
                    <select class="form-select form-select-sm" name="roleId" required>${roleOpts}</select></div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-6"><label class="form-label small">Nama Lengkap</label>
                    <input type="text" class="form-control form-control-sm" name="fullName" value="${row?.fullName ?? ''}" maxlength="100" required></div>
                <div class="col-md-6"><label class="form-label small">Email</label>
                    <input type="email" class="form-control form-control-sm" name="email" value="${row?.email ?? ''}" maxlength="100" placeholder="nama@perusahaan.com"></div>
            </div>
            <div class="row g-2 mb-3">
                <div class="col-md-6"><label class="form-label small">Password Web Admin ${isEdit ? '(kosongkan jika tetap)' : ''}</label>
                    <input type="password" class="form-control form-control-sm" name="passwordHash" value="" placeholder="Password login posadmin"></div>
                <div class="col-md-6"><label class="form-label small">PIN Kasir/Supervisor ${isEdit ? '(kosongkan jika tetap)' : ''}</label>
                    <input type="password" class="form-control form-control-sm" name="pinHash" value="" placeholder="PIN otorisasi POS Desktop"></div>
            </div>

            <div class="border rounded-3 p-3 bg-body-tertiary mb-3">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                    <div>
                        <span class="small fw-semibold">1. Unit Bisnis yang Dikelola</span>
                        <span class="badge text-bg-primary ms-1" id="userUnitCountBadge">0 / ${allUnitsCache.length} dipilih</span>
                    </div>
                    <div class="d-flex align-items-center gap-2">
                        <div class="form-check form-check-inline mb-0 me-1">
                            <input class="form-check-input" type="checkbox" id="userUnitOnlyActive" checked>
                            <label class="form-check-label small" for="userUnitOnlyActive">Hanya Aktif</label>
                        </div>
                        <button type="button" class="btn btn-outline-primary btn-sm py-0 px-2" id="userUnitSelectFilteredBtn">Pilih Terfilter</button>
                        <button type="button" class="btn btn-outline-secondary btn-sm py-0 px-2" id="userUnitClearBtn">Reset</button>
                    </div>
                </div>
                <input type="hidden" name="selectedUnitIdsCsv" id="selectedUnitIdsCsv" value="">
                <div class="d-flex flex-wrap gap-1 mb-2" id="userSelectedUnitChips"></div>
                <div class="input-group input-group-sm mb-2">
                    <span class="input-group-text"><i class="bi bi-search"></i></span>
                    <input type="text" class="form-control" id="userUnitSearchInput" placeholder="Cari kode atau nama unit...">
                </div>
                <div class="border rounded-2 bg-body p-2" id="userUnitScrollList" style="max-height: 155px; overflow-y: auto;"></div>
            </div>

            <div class="border rounded-3 p-3 bg-body-tertiary mb-2">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                    <div>
                        <span class="small fw-semibold">2. Cabang / Site yang Dikelola</span>
                        <span class="badge text-bg-info ms-1" id="userSiteCountBadge">0 / ${allSitesCache.length} dipilih</span>
                    </div>
                    <div class="d-flex align-items-center gap-2">
                        <div class="form-check form-check-inline mb-0 me-1">
                            <input class="form-check-input" type="checkbox" id="userSiteOnlyActive" checked>
                            <label class="form-check-label small" for="userSiteOnlyActive">Hanya Aktif</label>
                        </div>
                        <button type="button" class="btn btn-outline-primary btn-sm py-0 px-2" id="userSiteSelectFilteredBtn">Pilih Terfilter</button>
                        <button type="button" class="btn btn-outline-secondary btn-sm py-0 px-2" id="userSiteClearBtn">Reset</button>
                    </div>
                </div>
                <input type="hidden" name="selectedSiteIdsCsv" id="selectedSiteIdsCsv" value="">
                <div class="d-flex flex-wrap gap-1 mb-2" id="userSelectedSiteChips"></div>
                <div class="row g-2 mb-2">
                    <div class="col-sm-5">
                        <select class="form-select form-select-sm" id="userSiteUnitSubFilter">${siteUnitFilterOpts}</select>
                    </div>
                    <div class="col-sm-7">
                        <div class="input-group input-group-sm">
                            <span class="input-group-text"><i class="bi bi-search"></i></span>
                            <input type="text" class="form-control" id="userSiteSearchInput" placeholder="Cari kode atau nama cabang...">
                        </div>
                    </div>
                </div>
                <div class="border rounded-2 bg-body p-2" id="userSiteScrollList" style="max-height: 165px; overflow-y: auto;"></div>
            </div>

            <div class="form-check mt-3 pt-2 border-top">
                <input class="form-check-input" type="checkbox" name="isActive" id="crudActive" ${row?.isActive !== false ? 'checked' : ''}>
                <label class="form-check-label small" for="crudActive">Pengguna Aktif</label>
            </div>`;

        const searchInp = document.getElementById('userUnitSearchInput');
        const onlyActiveChk = document.getElementById('userUnitOnlyActive');
        const listEl = document.getElementById('userUnitScrollList');
        const chipsEl = document.getElementById('userSelectedUnitChips');
        const badgeEl = document.getElementById('userUnitCountBadge');
        const hiddenCsvEl = document.getElementById('selectedUnitIdsCsv');

        const getFilteredUnits = () => {
            const kw = searchInp.value.trim().toLowerCase();
            const onlyActive = onlyActiveChk.checked;
            return allUnitsCache.filter(u => {
                if (onlyActive && !u.isActive && !selectedUnitSet.has(u.unitId)) return false;
                if (!kw) return true;
                return u.unitCode.toLowerCase().includes(kw)
                    || u.unitName.toLowerCase().includes(kw)
                    || (u.description || '').toLowerCase().includes(kw);
            });
        };

        const renderUnitPicker = () => {
            const sortedIds = Array.from(selectedUnitSet).sort((a, b) => a - b);
            hiddenCsvEl.value = sortedIds.join(',');
            badgeEl.textContent = `${sortedIds.length} / ${allUnitsCache.length} dipilih`;

            chipsEl.innerHTML = sortedIds.length
                ? sortedIds.map(uid => {
                    const u = allUnitsCache.find(x => x.unitId === uid);
                    const label = u ? `${u.unitCode}` : `Unit ${uid}`;
                    return `<span class="badge text-bg-primary-subtle text-primary-emphasis border d-inline-flex align-items-center gap-1">${label}<button type="button" class="btn-close remove-unit-chip" data-uid="${uid}" style="font-size:0.55rem;" aria-label="Hapus"></button></span>`;
                }).join('')
                : '<span class="small text-body-secondary">Belum ada unit dipilih.</span>';

            chipsEl.querySelectorAll('.remove-unit-chip').forEach(btn => {
                btn.addEventListener('click', () => {
                    selectedUnitSet.delete(Number(btn.dataset.uid));
                    renderUnitPicker();
                });
            });

            const filtered = getFilteredUnits();
            if (!filtered.length) {
                listEl.innerHTML = '<div class="text-center text-muted small py-2">Tidak ada unit yang cocok dengan pencarian.</div>';
                return;
            }
            listEl.innerHTML = filtered.map(u => `
                <label class="d-flex align-items-center justify-content-between py-1 px-2 rounded hover-bg small" style="cursor:pointer;">
                    <span class="d-flex align-items-center gap-2">
                        <input class="form-check-input mt-0 user-unit-item-chk" type="checkbox" value="${u.unitId}" ${selectedUnitSet.has(u.unitId) ? 'checked' : ''}>
                        <span><strong>${u.unitCode}</strong> — ${u.unitName}</span>
                    </span>
                    ${u.isActive ? '<span class="badge text-bg-success-subtle text-success-emphasis">Aktif</span>' : '<span class="badge text-bg-secondary">Nonaktif</span>'}
                </label>`).join('');

            listEl.querySelectorAll('.user-unit-item-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const uid = Number(chk.value);
                    if (chk.checked) selectedUnitSet.add(uid);
                    else selectedUnitSet.delete(uid);
                    renderUnitPicker();
                });
            });
        };

        searchInp.addEventListener('input', renderUnitPicker);
        onlyActiveChk.addEventListener('change', renderUnitPicker);
        document.getElementById('userUnitSelectFilteredBtn').addEventListener('click', () => {
            getFilteredUnits().forEach(u => selectedUnitSet.add(u.unitId));
            renderUnitPicker();
        });
        document.getElementById('userUnitClearBtn').addEventListener('click', () => {
            selectedUnitSet.clear();
            renderUnitPicker();
        });
        renderUnitPicker();

        // Multi-Site Picker
        const siteSearchInp = document.getElementById('userSiteSearchInput');
        const siteUnitSubSel = document.getElementById('userSiteUnitSubFilter');
        const siteOnlyActiveChk = document.getElementById('userSiteOnlyActive');
        const siteListEl = document.getElementById('userSiteScrollList');
        const siteChipsEl = document.getElementById('userSelectedSiteChips');
        const siteBadgeEl = document.getElementById('userSiteCountBadge');
        const hiddenSiteCsvEl = document.getElementById('selectedSiteIdsCsv');

        const getFilteredSites = () => {
            const kw = siteSearchInp.value.trim().toLowerCase();
            const subUid = siteUnitSubSel.value ? Number(siteUnitSubSel.value) : null;
            const onlyAct = siteOnlyActiveChk.checked;
            return allSitesCache.filter(s => {
                if (onlyAct && !s.isActive && !selectedSiteSet.has(s.siteId)) return false;
                if (subUid && !(s.unitIds || []).includes(subUid)) return false;
                if (!kw) return true;
                return s.siteCode.toLowerCase().includes(kw)
                    || s.siteName.toLowerCase().includes(kw);
            });
        };

        const renderUserSitePicker = () => {
            const sortedSiteIds = Array.from(selectedSiteSet).sort((a, b) => a - b);
            hiddenSiteCsvEl.value = sortedSiteIds.join(',');
            siteBadgeEl.textContent = `${sortedSiteIds.length} / ${allSitesCache.length} dipilih`;

            siteChipsEl.innerHTML = sortedSiteIds.length
                ? sortedSiteIds.map(sid => {
                    const s = allSitesCache.find(x => x.siteId === sid);
                    const label = s ? s.siteCode : `Site ${sid}`;
                    return `<span class="badge text-bg-info-subtle text-info-emphasis border d-inline-flex align-items-center gap-1">${label}<button type="button" class="btn-close remove-user-site-chip" data-sid="${sid}" style="font-size:0.55rem;" aria-label="Hapus"></button></span>`;
                }).join('')
                : '<span class="small text-body-secondary">Belum ada cabang dipilih.</span>';

            siteChipsEl.querySelectorAll('.remove-user-site-chip').forEach(btn => {
                btn.addEventListener('click', () => {
                    selectedSiteSet.delete(Number(btn.dataset.sid));
                    renderUserSitePicker();
                });
            });

            const filteredSites = getFilteredSites();
            if (!filteredSites.length) {
                siteListEl.innerHTML = '<div class="text-center text-muted small py-2">Tidak ada cabang yang cocok dengan filter/pencarian.</div>';
                return;
            }
            siteListEl.innerHTML = filteredSites.map(s => {
                const uCodes = (s.units || []).map(u => u.unitCode).join(', ');
                return `
                    <label class="d-flex align-items-center justify-content-between py-1 px-2 rounded hover-bg small" style="cursor:pointer;">
                        <span class="d-flex align-items-center gap-2">
                            <input class="form-check-input mt-0 user-site-item-chk" type="checkbox" value="${s.siteId}" ${selectedSiteSet.has(s.siteId) ? 'checked' : ''}>
                            <span><strong>${s.siteCode}</strong> — ${s.siteName}${uCodes ? ` <span class="text-body-secondary">(${uCodes})</span>` : ''}</span>
                        </span>
                        ${s.isActive ? '<span class="badge text-bg-success-subtle text-success-emphasis">Aktif</span>' : '<span class="badge text-bg-secondary">Nonaktif</span>'}
                    </label>`;
            }).join('');

            siteListEl.querySelectorAll('.user-site-item-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const sid = Number(chk.value);
                    if (chk.checked) selectedSiteSet.add(sid);
                    else selectedSiteSet.delete(sid);
                    renderUserSitePicker();
                });
            });
        };

        siteSearchInp.addEventListener('input', renderUserSitePicker);
        siteUnitSubSel.addEventListener('change', renderUserSitePicker);
        siteOnlyActiveChk.addEventListener('change', renderUserSitePicker);
        document.getElementById('userSiteSelectFilteredBtn').addEventListener('click', () => {
            getFilteredSites().forEach(s => selectedSiteSet.add(s.siteId));
            renderUserSitePicker();
        });
        document.getElementById('userSiteClearBtn').addEventListener('click', () => {
            selectedSiteSet.clear();
            renderUserSitePicker();
        });
        renderUserSitePicker();
    }
    bootstrap.Modal.getOrCreateInstance(document.getElementById('crudModal')).show();
}

document.getElementById('addBtn').addEventListener('click', () => openCrudModal(currentTab, null));

document.getElementById('crudForm').addEventListener('submit', async e => {
    e.preventDefault();
    const formData = new FormData(e.target);
    const payload = {};
    formData.forEach((v, k) => { payload[k] = v; });
    const activeChk = e.target.querySelector('[name="isActive"]');
    payload.isActive = activeChk ? activeChk.checked : true;

    if (currentTab === 'units') {
        payload.unitId = payload.unitId ? Number(payload.unitId) : null;
    } else if (currentTab === 'brands') {
        payload.brandId = editingCrudMode && payload.brandId ? Number(payload.brandId) : null;
        payload.unitId = Number(payload.unitId);
    } else if (currentTab === 'sites') {
        payload.siteId = editingCrudMode && payload.siteId ? Number(payload.siteId) : null;
        const uCsv = payload.siteUnitIdsCsv || '';
        const bCsv = payload.siteBrandIdsCsv || '';
        delete payload.siteUnitIdsCsv;
        delete payload.siteBrandIdsCsv;
        payload.unitIds = uCsv ? uCsv.split(',').filter(Boolean).map(Number) : [];
        payload.brandIds = bCsv ? bCsv.split(',').filter(Boolean).map(Number) : [];
        if (payload.unitIds.length === 0) {
            showNotice('Minimal 1 Unit Bisnis wajib dipilih untuk Cabang (Site).', 'warning');
            return;
        }
    } else if (currentTab === 'skus') {
        payload.skuId = payload.skuId ? Number(payload.skuId) : null;
        payload.brandId = Number(payload.brandId);
        payload.sellprice = Number(payload.sellprice || 0);
        payload.disctype = payload.disctype || 'NONE';
        payload.discvalue = payload.disctype === 'NONE' ? 0 : Number(document.getElementById('crudSkuDiscvalue')?.value || 0);
        payload.isTaxable = Boolean(e.target.querySelector('[name="isTaxable"]')?.checked);
        payload.skuIsdisabled = !payload.isActive;
        delete payload.isActive;
    } else if (currentTab === 'terminals') {
        payload.terminalId = Number(payload.terminalId);
        payload.siteId = Number(payload.siteId);
    } else if (currentTab === 'promos') {
        payload.promoId = payload.promoId ? Number(payload.promoId) : null;
        payload.unitId = Number(payload.unitId);
        payload.brandId = payload.brandId ? Number(payload.brandId) : null;
        payload.discountValue = Number(payload.discountValue || 0);
        payload.minTxAmount = Number(payload.minTxAmount || 0);
        payload.priority = Number(payload.priority || 100);
        payload.maxDiscountAmount = payload.maxDiscountAmount !== '' ? Number(payload.maxDiscountAmount) : null;
        payload.isCombinable = Boolean(e.target.querySelector('[name="isCombinable"]')?.checked);
        if (payload.startAt && payload.startAt.length === 16) payload.startAt += ':00';
        if (payload.endAt && payload.endAt.length === 16) payload.endAt += ':00';
        payload.validTimeFrom = payload.validTimeFrom ? (payload.validTimeFrom.length === 5 ? payload.validTimeFrom + ':00' : payload.validTimeFrom) : null;
        payload.validTimeTo = payload.validTimeTo ? (payload.validTimeTo.length === 5 ? payload.validTimeTo + ':00' : payload.validTimeTo) : null;
        const days = Array.from(e.target.querySelectorAll('.promo-day-chk:checked')).map(c => c.value);
        payload.validDays = days.length > 0 && days.length < 7 ? days.join(',') : null;
    } else if (currentTab === 'salespersons') {
        payload.salespersonId = editingCrudMode && payload.salespersonId ? Number(payload.salespersonId) : null;
        payload.siteId = Number(payload.siteId);
    } else {
        payload.userId = editingCrudMode && payload.userId ? Number(payload.userId) : null;
        payload.roleId = Number(payload.roleId);
        payload.email = payload.email && payload.email.trim() ? payload.email.trim() : null;
        if (!payload.passwordHash) delete payload.passwordHash;
        if (!payload.pinHash) delete payload.pinHash;
        const csv = payload.selectedUnitIdsCsv || '';
        const siteCsv = payload.selectedSiteIdsCsv || '';
        delete payload.selectedUnitIdsCsv;
        delete payload.selectedSiteIdsCsv;
        payload.unitIds = csv ? csv.split(',').filter(Boolean).map(Number) : [];
        payload.siteIds = siteCsv ? siteCsv.split(',').filter(Boolean).map(Number) : [];
    }

    const openRulesNext = currentTab === 'promos' && !editingCrudMode && Boolean(document.getElementById('openRulesAfterSave')?.checked);
    const baseUrl = endpoints[currentTab].url.split('?')[0];
    const res = await fetch(baseUrl, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const msg = await res.text();
        showNotice(`Gagal menyimpan: ${msg || ('HTTP ' + res.status)}`, 'danger');
        return;
    }
    let saved = null;
    try { saved = await res.json(); } catch (_) {}
    bootstrap.Modal.getOrCreateInstance(document.getElementById('crudModal')).hide();
    showNotice('Data berhasil disimpan.', 'success');
    if (['units', 'brands', 'sites'].includes(currentTab)) {
        await Promise.all([loadUnits(), loadBrands(), loadSites()]);
    }
    await loadTab(currentTab);
    if (openRulesNext && saved?.promoId) {
        showPromoRulesModal(saved.promoId);
    }
});

function describeRowForDelete(tab, row, id) {
    if (!row) return `${endpoints[tab]?.title || tab} (#${id})`;
    switch (tab) {
        case 'units': return `Unit Bisnis: ${row.unitCode} — ${row.unitName} (#${row.unitId})`;
        case 'brands': return `Brand: ${row.brandCode} — ${row.brandName} (#${row.brandId})`;
        case 'skus': return `Master SKU: ${row.skuCode || '-'} — ${row.skuName || '-'} (#${row.skuId})`;
        case 'sites': return `Cabang (Site): ${row.siteCode} — ${row.siteName} (#${row.siteId})`;
        case 'terminals': return `Terminal: ${row.terminalCode} — ${row.terminalName} (#${row.terminalId})`;
        case 'users': return `Pengguna: ${row.username} — ${row.fullName} (#${row.userId})`;
        case 'salespersons': return `Salesperson: ${row.salespersonCode} — ${row.salespersonName} (#${row.salespersonId})`;
        case 'promos': return `Promo: ${row.promoCode} — ${row.promoName} (#${row.promoId})`;
        case 'roles': return `Role: ${row.roleCode} — ${row.roleName} (#${row.roleId})`;
        default: return `${endpoints[tab]?.title || tab} (#${id})`;
    }
}

async function deleteRow(tab, id, row = null) {
    const confirmed = await showConfirmDialog({
        title: `Konfirmasi Hapus ${endpoints[tab]?.title || 'Data'}`,
        message: 'Apakah Anda yakin ingin menghapus data berikut?',
        itemLabel: describeRowForDelete(tab, row, id)
    });
    if (!confirmed) return;

    const baseUrl = endpoints[tab].url.split('?')[0];
    const res = await fetch(`${baseUrl}/${id}`, { method: 'DELETE' });
    if (res.status === 409) {
        showNotice(await res.text(), 'warning', 'Tidak Dapat Menghapus');
        return;
    }
    if (!res.ok) {
        const msg = await res.text();
        showNotice(`Gagal menghapus: ${msg || ('HTTP ' + res.status)}`, 'danger');
        return;
    }
    showNotice('Data berhasil dihapus.', 'success');
    if (['units', 'brands', 'sites'].includes(tab)) {
        await Promise.all([loadUnits(), loadBrands(), loadSites()]);
    }
    loadTab(tab);
}

let cachedPromoTargetOptions = null;

async function getPromoTargetOptions() {
    if (cachedPromoTargetOptions) return cachedPromoTargetOptions;
    const res = await fetch('/api/admin/promos/target-options');
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    cachedPromoTargetOptions = await res.json();
    return cachedPromoTargetOptions;
}

async function showPromoRulesModal(promoId, activeSubTab = 'items') {
    const modalEl = document.getElementById('promoRulesModal');
    const titleEl = document.getElementById('promoRulesTitle');
    const bodyEl = document.getElementById('promoRulesBody');
    titleEl.textContent = 'Atur Item, Cabang & Tier Promo';
    bodyEl.innerHTML = '<div class="text-center text-muted py-4">Memuat detail aturan promo...</div>';
    bootstrap.Modal.getOrCreateInstance(modalEl).show();

    try {
        cachedPromoTargetOptions = null;
        const [detailRes, options] = await Promise.all([
            fetch(`/api/admin/promos/${promoId}/details`),
            getPromoTargetOptions()
        ]);
        if (!detailRes.ok) throw new Error(`HTTP ${detailRes.status}`);
        const detail = await detailRes.json();
        const p = detail.promo;
        titleEl.textContent = `Atur Promo — ${p.promoCode} (${p.promoName})`;

        const typeHints = {
            ITEM_DISC: 'Tambahkan SKU, Brand, atau Kategori yang mendapatkan potongan harga item (Peran: TRIGGER).',
            TX_DISC: 'Promo diskon transaksi berdasarkan minimum belanja. Tambahkan item TRIGGER hanya jika ingin membatasi produk tertentu.',
            BUY_X_GET_Y: 'Tambahkan item syarat beli sebagai TRIGGER (mis. Min Qty 2) dan item hadiah/diskon sebagai REWARD (mis. Min Qty 1).',
            BUNDLE: 'Tambahkan seluruh item komponen paket bundling dengan peran TRIGGER beserta Min Qty masing-masing.'
        };

        const timeWindow = (p.validTimeFrom || p.validTimeTo)
            ? `${(p.validTimeFrom || '00:00').slice(0, 5)} - ${(p.validTimeTo || '23:59').slice(0, 5)}`
            : 'Sepanjang Hari';

        const selectedSiteIds = new Set((detail.sites || []).map(s => s.siteId));

        const itemRowsHtml = (detail.items || []).length
            ? detail.items.map(it => `
                <tr>
                    <td><span class="badge text-bg-secondary">${it.targetType}</span></td>
                    <td><code>${it.targetCode}</code></td>
                    <td>${it.targetLabel}</td>
                    <td><span class="badge ${it.itemRole === 'REWARD' ? 'text-bg-warning' : 'text-bg-primary'}">${it.itemRole}</span></td>
                    <td class="text-end">${Number(it.minQty).toLocaleString('id-ID')}</td>
                    ${isAdmin ? `<td class="text-end"><button type="button" class="btn btn-outline-danger btn-sm del-promo-item-btn" data-item-id="${it.promoItemId}" data-item-label="${escapeHtml(it.targetType + ': ' + it.targetCode + ' (' + it.itemRole + ')')}">Hapus</button></td>` : ''}
                </tr>`).join('')
            : `<tr><td colspan="${isAdmin ? 6 : 5}" class="text-center text-muted py-3">Belum ada target item promo.</td></tr>`;

        const promoUnitObj = (options.units || []).find(u => u.unitId === p.unitId);
        const promoBrandObj = p.brandId ? (options.brands || []).find(b => b.brandId === p.brandId) : null;
        const scopeSummaryText = promoBrandObj
            ? `${promoUnitObj ? promoUnitObj.unitCode : ('Unit ' + p.unitId)} • Khusus Brand ${promoBrandObj.brandCode}`
            : `${promoUnitObj ? promoUnitObj.unitCode : ('Unit ' + p.unitId)} • Semua Barang di Unit`;

        const unitSites = (options.sites || []).filter(s =>
            (s.unitIds || []).includes(p.unitId)
            && (!p.brandId || !(s.explicitBrandIds || []).length || s.explicitBrandIds.includes(p.brandId))
        );
        const siteChecksHtml = unitSites.length
            ? unitSites.map(s => `
            <div class="col-md-6">
                <label class="border rounded-3 p-2 d-flex align-items-center gap-2 w-100" style="cursor:pointer;">
                    <input class="form-check-input mt-0 promo-site-chk" type="checkbox" value="${s.siteId}" ${selectedSiteIds.has(s.siteId) ? 'checked' : ''} ${isAdmin ? '' : 'disabled'}>
                    <span><strong>${s.siteCode}</strong> — ${s.siteName}</span>
                </label>
            </div>`).join('')
            : '<div class="col-12 text-muted small">Belum ada cabang aktif pada Unit ini.</div>';

        const tierRowsHtml = (detail.tiers || []).length
            ? detail.tiers.map(tr => `
                <tr>
                    <td class="text-end">${Number(tr.minQty).toLocaleString('id-ID')}</td>
                    <td><span class="badge text-bg-info">${tr.customerTier}</span></td>
                    <td>${tr.discountType}</td>
                    <td class="text-end fw-semibold">${tr.discountType === 'RATE' ? Number(tr.discountValue) + '%' : 'Rp ' + formatNumberComma(tr.discountValue)}</td>
                    ${isAdmin ? `<td class="text-end"><button type="button" class="btn btn-outline-danger btn-sm del-promo-tier-btn" data-tier-id="${tr.promoTierId}" data-tier-label="${escapeHtml('Min Qty ' + Number(tr.minQty) + ' • Tier ' + tr.customerTier + ' (' + tr.discountType + ' ' + tr.discountValue + ')')}">Hapus</button></td>` : ''}
                </tr>`).join('')
            : `<tr><td colspan="${isAdmin ? 5 : 4}" class="text-center text-muted py-3">Belum ada aturan tier / member khusus.</td></tr>`;

        bodyEl.innerHTML = `
            <div class="bg-body-tertiary rounded-3 p-3 mb-3">
                <div class="row g-3 small">
                    <div class="col-6 col-md-3">
                        <div class="text-body-secondary">Cakupan Unit / Brand</div>
                        <div class="fw-semibold mt-1">${scopeSummaryText}</div>
                    </div>
                    <div class="col-6 col-md-3">
                        <div class="text-body-secondary">Tipe & Benefit</div>
                        <div class="fw-semibold mt-1">${formatCell('promoType', p.promoType, p)} ${formatCell('promoBenefit', null, p)}</div>
                    </div>
                    <div class="col-6 col-md-2">
                        <div class="text-body-secondary">Min. Transaksi</div>
                        <div class="fw-semibold">Rp ${formatNumberComma(p.minTxAmount)}</div>
                    </div>
                    <div class="col-6 col-md-2">
                        <div class="text-body-secondary">Periode</div>
                        <div class="fw-semibold">${p.startAt ? p.startAt.replace('T', ' ').slice(0, 10) : '-'} s/d ${p.endAt ? p.endAt.replace('T', ' ').slice(0, 10) : '-'}</div>
                    </div>
                    <div class="col-12 col-md-2">
                        <div class="text-body-secondary">Hari & Jam</div>
                        <div class="fw-semibold">${formatValidDays(p.validDays)} (${timeWindow})</div>
                    </div>
                </div>
            </div>

            <ul class="nav nav-tabs mb-3" role="tablist">
                <li class="nav-item" role="presentation">
                    <button class="nav-link ${activeSubTab === 'items' ? 'active' : ''}" data-bs-toggle="tab" data-bs-target="#promoItemsPane" type="button">
                        <i class="bi bi-box-seam me-1"></i>Item Promo <span class="badge text-bg-secondary ms-1">${detail.items.length}</span>
                    </button>
                </li>
                <li class="nav-item" role="presentation">
                    <button class="nav-link ${activeSubTab === 'sites' ? 'active' : ''}" data-bs-toggle="tab" data-bs-target="#promoSitesPane" type="button">
                        <i class="bi bi-shop me-1"></i>Scope Cabang <span class="badge text-bg-secondary ms-1">${detail.sites.length ? detail.sites.length + ' Cabang' : 'Semua'}</span>
                    </button>
                </li>
                <li class="nav-item" role="presentation">
                    <button class="nav-link ${activeSubTab === 'tiers' ? 'active' : ''}" data-bs-toggle="tab" data-bs-target="#promoTiersPane" type="button">
                        <i class="bi bi-layers me-1"></i>Harga Bertingkat / Member <span class="badge text-bg-secondary ms-1">${detail.tiers.length}</span>
                    </button>
                </li>
            </ul>

            <div class="tab-content">
                <div class="tab-pane fade ${activeSubTab === 'items' ? 'show active' : ''}" id="promoItemsPane">
                    <div class="alert alert-info py-2 px-3 small mb-3">
                        <i class="bi bi-info-circle me-1"></i>${typeHints[p.promoType] || ''}
                    </div>
                    ${isAdmin ? `
                    <form id="addPromoItemForm" class="card border bg-body-tertiary p-3 mb-3">
                        <div class="row g-2 align-items-end">
                            <div class="col-md-2">
                                <label class="form-label small mb-1">Tipe Target</label>
                                <select class="form-select form-select-sm" id="promoTargetType">
                                    ${!p.brandId ? '<option value="UNIT">UNIT (Semua Barang Unit)</option>' : ''}
                                    <option value="SKU" selected>SKU (Produk)</option>
                                    <option value="CATEGORY">CATEGORY (Kategori)</option>
                                    <option value="BRAND">BRAND (Merek)</option>
                                </select>
                            </div>
                            <div class="col-md-5">
                                <label class="form-label small mb-1">Pilih Produk / Kategori / Brand</label>
                                <input type="text" class="form-control form-control-sm mb-1" id="promoSkuQuickSearch" placeholder="Ketik untuk filter daftar SKU...">
                                <select class="form-select form-select-sm" id="promoTargetCodeSelect" required></select>
                            </div>
                            <div class="col-md-2">
                                <label class="form-label small mb-1">Peran Item</label>
                                <select class="form-select form-select-sm" id="promoItemRole">
                                    <option value="TRIGGER">TRIGGER (Syarat)</option>
                                    <option value="REWARD" ${p.promoType === 'BUY_X_GET_Y' ? 'selected' : ''}>REWARD (Hadiah)</option>
                                </select>
                            </div>
                            <div class="col-md-1">
                                <label class="form-label small mb-1">Min Qty</label>
                                <input type="number" step="0.001" min="0.001" class="form-control form-control-sm" id="promoItemMinQty" value="1" required>
                            </div>
                            <div class="col-md-2">
                                <button type="submit" class="btn btn-success btn-sm w-100">+ Tambah Item</button>
                            </div>
                        </div>
                    </form>` : ''}
                    <div class="table-responsive">
                        <table class="table table-sm table-bordered align-middle mb-0">
                            <thead>
                                <tr>
                                    <th>Tipe</th>
                                    <th>Kode Target</th>
                                    <th>Nama / Deskripsi</th>
                                    <th>Peran</th>
                                    <th class="text-end">Min Qty</th>
                                    ${isAdmin ? '<th class="text-end">Aksi</th>' : ''}
                                </tr>
                            </thead>
                            <tbody>${itemRowsHtml}</tbody>
                        </table>
                    </div>
                </div>

                <div class="tab-pane fade ${activeSubTab === 'sites' ? 'show active' : ''}" id="promoSitesPane">
                    <div class="alert alert-secondary py-2 px-3 small mb-3">
                        Pilih cabang tempat promo ini berlaku. <strong>Jika tidak ada cabang yang dicentang</strong>, maka promo berlaku secara <strong>Nasional (Semua Cabang)</strong>.
                    </div>
                    <div class="row g-2 mb-3">${siteChecksHtml}</div>
                    ${isAdmin ? `
                    <div class="d-flex gap-2">
                        <button type="button" class="btn btn-primary btn-sm" id="savePromoSitesBtn">Simpan Scope Cabang</button>
                        <button type="button" class="btn btn-outline-secondary btn-sm" id="clearPromoSitesBtn">Berlaku Semua Cabang (Reset)</button>
                    </div>` : ''}
                </div>

                <div class="tab-pane fade ${activeSubTab === 'tiers' ? 'show active' : ''}" id="promoTiersPane">
                    <div class="alert alert-secondary py-2 px-3 small mb-3">
                        Opsional: atur diskon bertingkat berdasarkan jumlah pembelian minimum atau tier pelanggan (mis. beli &ge; 2 untuk VIP diskon 15%).
                    </div>
                    ${isAdmin ? `
                    <form id="addPromoTierForm" class="card border bg-body-tertiary p-3 mb-3">
                        <div class="row g-2 align-items-end">
                            <div class="col-md-2">
                                <label class="form-label small mb-1">Min Qty</label>
                                <input type="number" step="0.001" min="0.001" class="form-control form-control-sm" id="tierMinQty" value="1" required>
                            </div>
                            <div class="col-md-3">
                                <label class="form-label small mb-1">Tier Pelanggan</label>
                                <select class="form-select form-select-sm" id="tierCustomer">
                                    <option value="ALL">ALL (Semua)</option>
                                    <option value="REGULAR">REGULAR</option>
                                    <option value="MEMBER">MEMBER</option>
                                    <option value="VIP">VIP</option>
                                </select>
                            </div>
                            <div class="col-md-3">
                                <label class="form-label small mb-1">Tipe Diskon</label>
                                <select class="form-select form-select-sm" id="tierDiscType">
                                    <option value="RATE">RATE (%)</option>
                                    <option value="VALUE">VALUE (Nominal Rp)</option>
                                </select>
                            </div>
                            <div class="col-md-2">
                                <label class="form-label small mb-1">Nilai Diskon</label>
                                <input type="number" step="0.01" min="0" class="form-control form-control-sm" id="tierDiscValue" value="10" required>
                            </div>
                            <div class="col-md-2">
                                <button type="submit" class="btn btn-success btn-sm w-100">+ Tambah Tier</button>
                            </div>
                        </div>
                    </form>` : ''}
                    <div class="table-responsive">
                        <table class="table table-sm table-bordered align-middle mb-0">
                            <thead>
                                <tr>
                                    <th class="text-end">Min Qty</th>
                                    <th>Tier Pelanggan</th>
                                    <th>Tipe Diskon</th>
                                    <th class="text-end">Nilai Diskon</th>
                                    ${isAdmin ? '<th class="text-end">Aksi</th>' : ''}
                                </tr>
                            </thead>
                            <tbody>${tierRowsHtml}</tbody>
                        </table>
                    </div>
                </div>
            </div>
        `;

        if (isAdmin) {
            const typeSelect = document.getElementById('promoTargetType');
            const codeSelect = document.getElementById('promoTargetCodeSelect');
            const skuSearch = document.getElementById('promoSkuQuickSearch');

            const scopedSkus = (options.skus || []).filter(s =>
                s.unitId === p.unitId && (!p.brandId || s.brandId === p.brandId)
            );
            const scopedBrands = (options.brands || []).filter(b =>
                b.unitId === p.unitId && (!p.brandId || b.brandId === p.brandId)
            );
            const scopedCategories = Array.from(new Set(scopedSkus.map(s => s.category).filter(Boolean))).sort();

            const populateTargetOptions = () => {
                const t = typeSelect.value;
                skuSearch.classList.toggle('d-none', t !== 'SKU');
                if (t === 'UNIT') {
                    codeSelect.innerHTML = promoUnitObj
                        ? `<option value="${promoUnitObj.unitCode}">${promoUnitObj.unitCode} — Semua Barang di ${promoUnitObj.unitName}</option>`
                        : `<option value="${p.unitId}">Unit ${p.unitId}</option>`;
                } else if (t === 'SKU') {
                    const kw = skuSearch.value.trim().toLowerCase();
                    const filtered = scopedSkus.filter(s =>
                        !kw || s.skuCode.toLowerCase().includes(kw) || (s.skuName || '').toLowerCase().includes(kw)
                    );
                    codeSelect.innerHTML = filtered.length
                        ? filtered.map(s => `<option value="${s.skuCode}">${s.skuCode} — ${s.skuName} (${s.brandCode || '-'} • ${s.category || '-'} • Rp ${formatNumberComma(s.sellprice)})</option>`).join('')
                        : '<option value="">Tidak ada SKU cocok pada cakupan Unit/Brand promo ini</option>';
                } else if (t === 'BRAND') {
                    codeSelect.innerHTML = scopedBrands.length
                        ? scopedBrands.map(b => `<option value="${b.brandCode}">${b.brandCode} — ${b.brandName} (ID: ${b.brandId})</option>`).join('')
                        : '<option value="">Tidak ada Brand pada Unit ini</option>';
                } else {
                    const cats = scopedCategories.length ? scopedCategories : (options.categories || []);
                    codeSelect.innerHTML = cats.map(c => `<option value="${c}">${c}</option>`).join('');
                }
            };

            typeSelect.addEventListener('change', populateTargetOptions);
            skuSearch.addEventListener('input', populateTargetOptions);
            populateTargetOptions();

            document.getElementById('addPromoItemForm').addEventListener('submit', async ev => {
                ev.preventDefault();
                if (!codeSelect.value) return;
                const res = await fetch(`/api/admin/promos/${promoId}/items`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        targetType: typeSelect.value,
                        targetCode: codeSelect.value,
                        itemRole: document.getElementById('promoItemRole').value,
                        minQty: Number(document.getElementById('promoItemMinQty').value || 1)
                    })
                });
                if (!res.ok) {
                    showNotice(`Gagal menambah item: ${await res.text()}`, 'danger');
                    return;
                }
                showNotice('Item promo berhasil ditambahkan.', 'success');
                await showPromoRulesModal(promoId, 'items');
                if (currentTab === 'promos') loadTab('promos');
            });

            bodyEl.querySelectorAll('.del-promo-item-btn').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const confirmed = await showConfirmDialog({
                        title: 'Konfirmasi Hapus Item Promo',
                        message: 'Apakah Anda yakin ingin menghapus target item promo berikut?',
                        itemLabel: btn.dataset.itemLabel || `Item #${btn.dataset.itemId}`
                    });
                    if (!confirmed) return;
                    const res = await fetch(`/api/admin/promos/${promoId}/items/${btn.dataset.itemId}`, { method: 'DELETE' });
                    if (!res.ok) {
                        showNotice(`Gagal menghapus item: HTTP ${res.status}`, 'danger');
                        return;
                    }
                    showNotice('Item promo berhasil dihapus.', 'success');
                    await showPromoRulesModal(promoId, 'items');
                    if (currentTab === 'promos') loadTab('promos');
                });
            });

            const saveSites = async siteIds => {
                const res = await fetch(`/api/admin/promos/${promoId}/sites`, {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ siteIds })
                });
                if (!res.ok) {
                    showNotice(`Gagal menyimpan cabang: ${await res.text() || ('HTTP ' + res.status)}`, 'danger');
                    return;
                }
                showNotice('Cakupan cabang promo berhasil disimpan.', 'success');
                await showPromoRulesModal(promoId, 'sites');
                if (currentTab === 'promos') loadTab('promos');
            };

            document.getElementById('savePromoSitesBtn').addEventListener('click', () => {
                const ids = Array.from(bodyEl.querySelectorAll('.promo-site-chk:checked')).map(c => Number(c.value));
                saveSites(ids);
            });
            document.getElementById('clearPromoSitesBtn').addEventListener('click', () => saveSites([]));

            document.getElementById('addPromoTierForm').addEventListener('submit', async ev => {
                ev.preventDefault();
                const res = await fetch(`/api/admin/promos/${promoId}/tiers`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        minQty: Number(document.getElementById('tierMinQty').value || 1),
                        customerTier: document.getElementById('tierCustomer').value,
                        discountType: document.getElementById('tierDiscType').value,
                        discountValue: Number(document.getElementById('tierDiscValue').value || 0)
                    })
                });
                if (!res.ok) {
                    showNotice(`Gagal menambah tier: ${await res.text()}`, 'danger');
                    return;
                }
                showNotice('Aturan tier promo berhasil ditambahkan.', 'success');
                await showPromoRulesModal(promoId, 'tiers');
                if (currentTab === 'promos') loadTab('promos');
            });

            bodyEl.querySelectorAll('.del-promo-tier-btn').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const confirmed = await showConfirmDialog({
                        title: 'Konfirmasi Hapus Tier Promo',
                        message: 'Apakah Anda yakin ingin menghapus aturan tier promo berikut?',
                        itemLabel: btn.dataset.tierLabel || `Tier #${btn.dataset.tierId}`
                    });
                    if (!confirmed) return;
                    const res = await fetch(`/api/admin/promos/${promoId}/tiers/${btn.dataset.tierId}`, { method: 'DELETE' });
                    if (!res.ok) {
                        showNotice(`Gagal menghapus tier: HTTP ${res.status}`, 'danger');
                        return;
                    }
                    showNotice('Aturan tier promo berhasil dihapus.', 'success');
                    await showPromoRulesModal(promoId, 'tiers');
                    if (currentTab === 'promos') loadTab('promos');
                });
            });
        }
    } catch (err) {
        bodyEl.innerHTML = `<div class="text-danger py-3">Gagal memuat aturan promo: ${err.message}</div>`;
    }
}
