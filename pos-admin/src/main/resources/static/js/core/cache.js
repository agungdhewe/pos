import { populateBrandSelectEl, populatePartnerSelectEl } from './format.js';
import { state } from './state.js';

export function refreshSkuBrandFilterDropdown() {
    const select = document.getElementById('brandFilter');
    if (!select) return;
    const unitVal = document.getElementById('skuUnitFilter')?.value || '';
    const partnerVal = document.getElementById('skuPartnerFilter')?.value || '';
    const allowedUnitSet = Array.isArray(state.allowedUnitIds) && state.allowedUnitIds.length > 0
        ? new Set(state.allowedUnitIds.map(Number))
        : null;
    const effectivePartnerVal = partnerVal
        || (state.userRoleCode === 'PARTNER' && state.userPartnerId != null ? String(state.userPartnerId) : '');
    const filtered = state.allBrandsCache.filter(b =>
        (!unitVal ? (!allowedUnitSet || allowedUnitSet.has(Number(b.unitId))) : String(b.unitId) === String(unitVal))
        && (!effectivePartnerVal || String(b.partnerId) === String(effectivePartnerVal))
    );
    const current = filtered.some(b => String(b.brandId) === String(select.value)) ? select.value : '';
    populateBrandSelectEl(select, current, 'Semua Brand', {
        brandsList: filtered,
        isFilterBar: true
    });
}

export function refreshSiteBrandFilterDropdown() {
    const select = document.getElementById('siteBrandFilter');
    if (!select) return;
    const unitVal = document.getElementById('siteUnitFilter')?.value || '';
    const current = select.value;
    const filtered = state.allBrandsCache.filter(b => !unitVal || String(b.unitId) === String(unitVal));
    select.innerHTML = '<option value="">Semua Brand</option>' +
        filtered.map(b => `<option value="${b.brandId}">${b.brandCode} - ${b.brandName}</option>`).join('');
    select.value = filtered.some(b => String(b.brandId) === String(current)) ? current : '';
}

export function refreshPromoBrandFilterDropdown() {
    const select = document.getElementById('promoBrandFilter');
    if (!select) return;
    const unitVal = document.getElementById('promoUnitFilter')?.value || '';
    const partnerVal = document.getElementById('promoPartnerFilter')?.value || '';
    const allowedUnitSet = Array.isArray(state.allowedUnitIds) && state.allowedUnitIds.length > 0
        ? new Set(state.allowedUnitIds.map(Number))
        : null;
    const effectivePartnerVal = partnerVal
        || (state.userRoleCode === 'PARTNER' && state.userPartnerId != null ? String(state.userPartnerId) : '');
    const filtered = state.allBrandsCache.filter(b =>
        (!unitVal ? (!allowedUnitSet || allowedUnitSet.has(Number(b.unitId))) : String(b.unitId) === String(unitVal))
        && (!effectivePartnerVal || String(b.partnerId) === String(effectivePartnerVal))
    );
    const current = filtered.some(b => String(b.brandId) === String(select.value)) ? select.value : '';
    populateBrandSelectEl(select, current, 'Semua Brand', {
        brandsList: filtered,
        isFilterBar: true
    });
}

export function refreshSpSiteFilterDropdown() {
    const select = document.getElementById('spSiteFilter');
    if (!select) return;
    const unitVal = document.getElementById('spUnitFilter')?.value || '';
    const current = select.value;
    const allowedSiteSet = Array.isArray(state.allowedSiteIds) && state.allowedSiteIds.length > 0
        ? new Set(state.allowedSiteIds.map(Number))
        : null;
    const allowedUnitSet = Array.isArray(state.allowedUnitIds) && state.allowedUnitIds.length > 0
        ? new Set(state.allowedUnitIds.map(Number))
        : null;
    const filtered = state.allSitesCache.filter(s =>
        (!allowedSiteSet || allowedSiteSet.has(Number(s.siteId)))
        && (!unitVal
            ? (!allowedUnitSet || (s.unitIds || []).some(uid => allowedUnitSet.has(Number(uid))))
            : (s.unitIds || []).includes(Number(unitVal)))
    );
    select.innerHTML = '<option value="">Semua Site</option>' +
        filtered.map(s => `<option value="${s.siteId}">${s.siteCode} - ${s.siteName}</option>`).join('');
    select.value = filtered.some(s => String(s.siteId) === String(current)) ? current : '';
}

async function ensureMeLoaded() {
    if (Array.isArray(state.allowedSiteIds) && Array.isArray(state.allowedUnitIds)) return;
    try {
        const meRes = await fetch('/api/admin/me');
        if (meRes.ok) {
            const meData = await meRes.json();
            state.allowedSiteIds = Array.isArray(meData.allowedSiteIds) ? meData.allowedSiteIds : [];
            state.allowedUnitIds = Array.isArray(meData.allowedUnitIds) ? meData.allowedUnitIds : [];
            state.userPartnerId = meData.partnerId ?? null;
            state.userRoleCode = String(meData.roleCode || '').toUpperCase();
            state.allowedMenus = Array.isArray(meData.allowedMenus) ? meData.allowedMenus : null;
            state.allowViewItemCost = Boolean(meData.allowViewItemCost);
        }
    } catch (_) {}
}

export function syncUnitFilterDropdowns() {
    const units = state.allUnitsCache || [];
    const opts = '<option value="">Semua Unit</option>' +
        units.map(u => `<option value="${u.unitId}">${u.unitCode} - ${u.unitName}</option>`).join('');
    ['siteUnitFilter'].forEach(id => {
        const el = document.getElementById(id);
        if (el) {
            const cur = el.value;
            el.innerHTML = opts;
            el.value = cur;
        }
    });
    const allowedUnitSet = Array.isArray(state.allowedUnitIds) && state.allowedUnitIds.length > 0
        ? new Set(state.allowedUnitIds.map(Number))
        : null;
    const allowedUnits = allowedUnitSet
        ? units.filter(u => allowedUnitSet.has(Number(u.unitId)))
        : units;
    const allowedUnitOpts = '<option value="">Semua Unit</option>' +
        allowedUnits.map(u => `<option value="${u.unitId}">${u.unitCode} - ${u.unitName}</option>`).join('');
    ['brandFilterUnit', 'promoUnitFilter', 'spUnitFilter', 'skuUnitFilter'].forEach(id => {
        const el = document.getElementById(id);
        if (el) {
            const cur = el.value;
            el.innerHTML = allowedUnitOpts;
            el.value = allowedUnits.some(u => String(u.unitId) === String(cur)) ? cur : '';
        }
    });
    refreshSkuBrandFilterDropdown();
    refreshPromoBrandFilterDropdown();
    refreshSpSiteFilterDropdown();
}

export async function loadUnits() {
    try {
        await ensureMeLoaded();
        const res = await fetch('/api/admin/units');
        if (!res.ok) return;
        state.allUnitsCache = await res.json();
        syncUnitFilterDropdowns();
    } catch (_) {}
}

export function syncPartnerFilterDropdowns() {
    const isPartnerLocked = state.userPartnerId != null && (state.userRoleCode === 'PARTNER' || !state.userRoleCode);
    ['brandFilterPartner', 'skuPartnerFilter', 'promoPartnerFilter', 'spPartnerFilter', 'userFilterPartner'].forEach(id => {
        const el = document.getElementById(id);
        if (el) {
            if ((id === 'brandFilterPartner' || id === 'promoPartnerFilter' || id === 'spPartnerFilter' || id === 'skuPartnerFilter') && isPartnerLocked) {
                el.disabled = true;
                populatePartnerSelectEl(el, String(state.userPartnerId), 'Semua Partner', { isFilterBar: true });
            } else {
                const cur = state.allPartnersCache.some(p => String(p.partnerId) === String(el.value)) ? el.value : '';
                populatePartnerSelectEl(el, cur, 'Semua Partner', { isFilterBar: true });
            }
        }
    });
    refreshSkuBrandFilterDropdown();
    refreshPromoBrandFilterDropdown();
    const skuConsEl = document.getElementById('skuConsignmentFilter');
    if (skuConsEl && isPartnerLocked) {
        skuConsEl.value = 'true';
        skuConsEl.disabled = true;
    }
}

export async function loadPartners() {
    try {
        await ensureMeLoaded();
        const res = await fetch('/api/admin/partners/options');
        if (!res.ok) return;
        state.allPartnersCache = await res.json();
        syncPartnerFilterDropdowns();
    } catch (_) {}
}

export function syncRoleFilterDropdowns() {
    const roleFilterEl = document.getElementById('userFilterRole');
    if (roleFilterEl) {
        const cur = roleFilterEl.value;
        roleFilterEl.innerHTML = '<option value="">Semua Role</option>' +
            state.allRolesCache.map(r => `<option value="${r.roleId}">${r.roleCode} - ${r.roleName}</option>`).join('');
        roleFilterEl.value = cur;
    }
}

export async function loadRoles() {
    try {
        const res = await fetch('/api/admin/roles');
        if (!res.ok) return;
        state.allRolesCache = await res.json();
        syncRoleFilterDropdowns();
    } catch (_) {}
}

export function syncBrandFilterDropdowns() {
    refreshSkuBrandFilterDropdown();
    refreshSiteBrandFilterDropdown();
    refreshPromoBrandFilterDropdown();
}

export async function loadBrands() {
    try {
        const res = await fetch('/api/admin/brands');
        if (!res.ok) return;
        state.allBrandsCache = await res.json();
        syncBrandFilterDropdowns();
    } catch (_) {}
}

export function syncSitetypeFilterDropdowns() {
    const filterEl = document.getElementById('siteTypeFilter');
    if (filterEl) {
        const cur = filterEl.value;
        filterEl.replaceChildren(
            new Option('Semua Tipe', ''),
            ...state.allSitetypesCache.map(st => new Option(st.sitetypeName, String(st.sitetypeId)))
        );
        filterEl.value = state.allSitetypesCache.some(st => String(st.sitetypeId) === String(cur)) ? cur : '';
    }
}

export async function loadSitetypes() {
    try {
        const res = await fetch('/api/admin/sitetypes');
        if (!res.ok) return;
        state.allSitetypesCache = await res.json();
        syncSitetypeFilterDropdowns();
    } catch (_) {}
}

export function syncSitegradeFilterDropdowns() {
    const filterEl = document.getElementById('siteGradeFilter');
    if (filterEl) {
        const cur = filterEl.value;
        filterEl.replaceChildren(
            new Option('Semua Grade', ''),
            ...state.allSitegradesCache.map(sg => new Option(`Grade ${sg.sitegradeName}`, String(sg.sitegradeId)))
        );
        filterEl.value = state.allSitegradesCache.some(sg => String(sg.sitegradeId) === String(cur)) ? cur : '';
    }
}

export async function loadSitegrades() {
    try {
        const res = await fetch('/api/admin/sitegrades');
        if (!res.ok) return;
        state.allSitegradesCache = await res.json();
        syncSitegradeFilterDropdowns();
    } catch (_) {}
}

export function syncSiteFilterDropdowns() {
    const sites = state.allSitesCache || [];
    const optionsHtml = '<option value="">Semua Site</option>' +
        sites.map(s => `<option value="${s.siteId}">${s.siteCode} - ${s.siteName}</option>`).join('');
    const select = document.getElementById('siteFilter');
    if (select) {
        const current = select.value;
        select.innerHTML = optionsHtml;
        select.value = current;
    }
    const salesSelect = document.getElementById('salesSiteFilter');
    const shiftSelect = document.getElementById('shiftSiteFilter');
    const deviceSiteSelect = document.getElementById('deviceSiteFilter');
    if (salesSelect || shiftSelect || deviceSiteSelect) {
        const allowedSet = Array.isArray(state.allowedSiteIds) && state.allowedSiteIds.length > 0
            ? new Set(state.allowedSiteIds.map(Number))
            : null;
        const allowedSites = allowedSet ? sites.filter(s => allowedSet.has(Number(s.siteId))) : sites;
        if (salesSelect) {
            const salesOptionsHtml = '<option value="">Semua Site</option>' +
                allowedSites.map(s => `<option value="${s.siteId}">${s.siteCode} - ${s.siteName}</option>`).join('');
            const sc = salesSelect.value;
            salesSelect.innerHTML = salesOptionsHtml;
            salesSelect.value = sc;
        }
        if (shiftSelect) {
            const shc = shiftSelect.value;
            shiftSelect.replaceChildren(
                new Option('Semua Site', ''),
                ...allowedSites.map(s => new Option(`${s.siteCode} - ${s.siteName}`, String(s.siteId)))
            );
            shiftSelect.value = allowedSites.some(s => String(s.siteId) === String(shc)) ? shc : '';
        }
        if (deviceSiteSelect) {
            const dc = deviceSiteSelect.value;
            deviceSiteSelect.replaceChildren(
                new Option('Semua Site', ''),
                ...allowedSites.map(s => new Option(`${s.siteCode} - ${s.siteName}`, String(s.siteId)))
            );
            deviceSiteSelect.value = allowedSites.some(s => String(s.siteId) === String(dc)) ? dc : '';
        }
    }
    const userSiteSelect = document.getElementById('userFilterSite');
    if (userSiteSelect) {
        const usc = userSiteSelect.value;
        userSiteSelect.innerHTML = '<option value="">Semua Site</option>' +
            sites.map(s => `<option value="${s.siteId}">${s.siteCode} - ${s.siteName}</option>`).join('');
        userSiteSelect.value = usc;
    }
    refreshSpSiteFilterDropdown();
}

export async function loadSites() {
    try {
        await ensureMeLoaded();
        const res = await fetch('/api/admin/sites');
        if (!res.ok) return;
        state.allSitesCache = await res.json();
        syncSiteFilterDropdowns();
    } catch (_) {}
}

export function syncPaymentMethodFilterDropdowns() {
    const pmFilterEl = document.getElementById('ppPmFilter');
    if (pmFilterEl) {
        const cur = pmFilterEl.value;
        pmFilterEl.replaceChildren(
            new Option('Semua Metode Pembayaran', ''),
            ...state.allPaymentMethodsCache.map(pm => new Option(`${pm.paymentmethodCode} - ${pm.paymentmethodName}`, String(pm.paymentmethodId)))
        );
        pmFilterEl.value = state.allPaymentMethodsCache.some(pm => String(pm.paymentmethodId) === String(cur)) ? cur : '';
    }
}

export async function loadPaymentMethods() {
    try {
        const res = await fetch('/api/admin/payment-methods');
        if (!res.ok) return;
        state.allPaymentMethodsCache = await res.json();
        syncPaymentMethodFilterDropdowns();
    } catch (_) {}
}

export function syncFilterBarDropdowns() {
    syncUnitFilterDropdowns();
    syncPartnerFilterDropdowns();
    syncBrandFilterDropdowns();
    syncRoleFilterDropdowns();
    syncSitetypeFilterDropdowns();
    syncSitegradeFilterDropdowns();
    syncSiteFilterDropdowns();
    syncPaymentMethodFilterDropdowns();
}

export async function loadSalesTerminals(siteId = '') {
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

export async function loadShiftTerminals(siteId = '') {
    try {
        const url = siteId ? `/api/admin/terminals?siteId=${encodeURIComponent(siteId)}` : '/api/admin/terminals';
        const res = await fetch(url);
        if (!res.ok) return;
        const terminals = await res.json();
        const select = document.getElementById('shiftTerminalFilter');
        if (select) {
            select.replaceChildren(
                new Option('Semua Terminal', ''),
                ...terminals.map(t => new Option(`${t.terminalCode} - ${t.terminalName}`, String(t.terminalId)))
            );
        }
    } catch (_) {}
}

export async function loadMe() {
    try {
        const res = await fetch('/api/admin/me');
        if (res.ok) {
            const me = await res.json();
            const pendingRemember = sessionStorage.getItem('posadmin_pending_remember');
            if (pendingRemember !== null) {
                sessionStorage.removeItem('posadmin_pending_remember');
                if (pendingRemember === '1' && me.username) {
                    localStorage.setItem('posadmin_remembered_user', me.username);
                } else {
                    localStorage.removeItem('posadmin_remembered_user');
                }
            }
            state.isAdmin = Array.isArray(me.roles) && me.roles.includes('ROLE_ADMIN');
            state.allowedSiteIds = Array.isArray(me.allowedSiteIds) ? me.allowedSiteIds : [];
            state.allowedUnitIds = Array.isArray(me.allowedUnitIds) ? me.allowedUnitIds : [];
            state.userPartnerId = me.partnerId ?? null;
            state.userRoleCode = String(me.roleCode || '').toUpperCase();
            state.allowedMenus = Array.isArray(me.allowedMenus) ? me.allowedMenus : null;
            state.menuGroups = Array.isArray(me.menuGroups) ? me.menuGroups : [];
            state.allowViewItemCost = Boolean(me.allowViewItemCost);
            const userNameEl = document.getElementById('navbarUserName');
            const userBadgeEl = document.getElementById('navbarUserBadge');
            if (userNameEl) {
                userNameEl.textContent = me.fullName || me.username || '';
            }
            if (userBadgeEl) {
                const isPartner = String(me.roleCode || '').toUpperCase() === 'PARTNER';
                const badgeText = isPartner && me.partnerName
                    ? me.partnerName
                    : (me.roleName || me.roleCode || '');
                userBadgeEl.textContent = badgeText;
                userBadgeEl.classList.toggle('d-none', !badgeText);
            }
            const copyEl = document.getElementById('footerCopyright');
            if (copyEl && me.footerCopyright) {
                copyEl.innerHTML = me.footerCopyright;
            }
            const buildEl = document.getElementById('footerBuildTime');
            if (buildEl && me.buildTime) {
                buildEl.textContent = `Build: ${me.buildTime}`;
            }
        }
    } catch (_) {}
}
