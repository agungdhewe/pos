import { DAY_LABELS } from './config.js';
import { state } from './state.js';
import { enhanceSearchableBrandSelect, enhanceSearchablePartnerSelect } from './ui.js';

export function escapeHtml(str) {
    return String(str ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

export function formatNumberComma(val) {
    return Number(val ?? 0).toLocaleString('en-US', { maximumFractionDigits: 0 });
}

export function formatRelativeLogin(val) {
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

export function formatValidDays(validDays) {
    if (!validDays) return 'Setiap Hari';
    const set = new Set(validDays.split(',').map(s => s.trim()).filter(Boolean));
    if (set.size === 0 || set.size === 7) return 'Setiap Hari';
    return DAY_LABELS.filter(d => set.has(d.val)).map(d => d.label).join(', ');
}

export function buildUnitSelectOptions(selectedUnitId, includePlaceholder = false, placeholderLabel = '-- Pilih Unit --') {
    const base = includePlaceholder
        ? `<option value="" ${!selectedUnitId ? 'selected' : ''}>${escapeHtml(placeholderLabel)}</option>`
        : '';
    return base + state.allUnitsCache.map(u =>
        `<option value="${u.unitId}" ${String(u.unitId) === String(selectedUnitId ?? '') ? 'selected' : ''}>${u.unitCode} — ${u.unitName}${u.isActive ? '' : ' (Nonaktif)'}</option>`
    ).join('');
}

export function populatePartnerSelectEl(selectEl, selectedPartnerId, placeholderText = '-- Pilih Partner --', options = {}) {
    if (!selectEl) return;
    const sortedPartners = [...state.allPartnersCache].sort((a, b) =>
        String(a.partnerName || '').localeCompare(String(b.partnerName || ''), 'id', { sensitivity: 'base' })
        || (Number(a.partnerId) - Number(b.partnerId))
    );
    const frag = document.createDocumentFragment();
    if (placeholderText !== null) {
        frag.appendChild(new Option(placeholderText, '', false, !selectedPartnerId));
    }
    sortedPartners.forEach(p => {
        const label = `${p.partnerName}${p.isActive ? '' : ' (Nonaktif)'} (#${p.partnerId})`;
        frag.appendChild(new Option(label, String(p.partnerId), false, String(p.partnerId) === String(selectedPartnerId ?? '')));
    });
    selectEl.replaceChildren(frag);
    selectEl.value = selectedPartnerId != null && selectedPartnerId !== '' ? String(selectedPartnerId) : '';

    enhanceSearchablePartnerSelect(selectEl, {
        getPartners: () => sortedPartners,
        placeholderText: placeholderText ?? '-- Pilih Partner --',
        isFilterBar: Boolean(options.isFilterBar)
    });
}

export function populateBrandSelectEl(selectEl, selectedBrandId, placeholderText = '-- Pilih Brand --', options = {}) {
    if (!selectEl) return;
    const sourceList = options.brandsList ?? state.allBrandsCache;
    const sortedBrands = [...sourceList].sort((a, b) =>
        String(a.brandCode || '').localeCompare(String(b.brandCode || ''), 'id', { sensitivity: 'base' })
        || String(a.brandName || '').localeCompare(String(b.brandName || ''), 'id', { sensitivity: 'base' })
        || (Number(a.brandId) - Number(b.brandId))
    );
    const frag = document.createDocumentFragment();
    if (placeholderText !== null) {
        frag.appendChild(new Option(placeholderText, '', false, !selectedBrandId));
    }
    sortedBrands.forEach(b => {
        const label = `${b.brandCode} — ${b.brandName}${b.isActive ? '' : ' (Nonaktif)'} (#${b.brandId})`;
        frag.appendChild(new Option(label, String(b.brandId), false, String(b.brandId) === String(selectedBrandId ?? '')));
    });
    selectEl.replaceChildren(frag);
    const validSelected = sortedBrands.some(b => String(b.brandId) === String(selectedBrandId ?? ''))
        ? String(selectedBrandId)
        : '';
    selectEl.value = validSelected;

    enhanceSearchableBrandSelect(selectEl, {
        getBrands: () => sortedBrands,
        placeholderText: placeholderText ?? '-- Pilih Brand --',
        isFilterBar: Boolean(options.isFilterBar)
    });
}

export function formatCell(col, val, row) {
    if (col === 'isActive') {
        return val
            ? '<span class="badge text-bg-success">Aktif</span>'
            : '<span class="badge text-bg-secondary">Nonaktif</span>';
    }
    if (col === 'allowWebLogin' || col === 'allowViewItemCost') {
        return val
            ? '<span class="badge text-bg-success">Ya</span>'
            : '<span class="badge text-bg-secondary">Tidak</span>';
    }
    if (col === 'roleMenusSummary' && row) {
        const count = Array.isArray(row.menuKeys) ? row.menuKeys.length : 0;
        return `<span class="badge bg-info-subtle text-info-emphasis border border-info-subtle">${count} Menu</span>`;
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
    if (col === 'todaySalesAmount' || col === 'netAmount' || col === 'totalSalesAmount' || col === 'totalPaymentAmount') {
        return `<span class="fw-semibold">Rp ${Number(val ?? 0).toLocaleString('id-ID')}</span>`;
    }
    if (col === 'openingCash' || col === 'totalSales' || col === 'closingCash') {
        return val != null
            ? `<span class="fw-semibold">Rp ${Number(val).toLocaleString('id-ID')}</span>`
            : '<span class="text-body-secondary small">-</span>';
    }
    if (col === 'variance') {
        if (val == null) return '<span class="text-body-secondary small">-</span>';
        const num = Number(val);
        if (num === 0) {
            return '<span class="badge bg-success-subtle text-success-emphasis border border-success-subtle">Rp 0</span>';
        }
        if (num < 0) {
            return `<span class="fw-semibold text-danger">-Rp ${Math.abs(num).toLocaleString('id-ID')}</span>`;
        }
        return `<span class="fw-semibold text-primary">+Rp ${num.toLocaleString('id-ID')}</span>`;
    }
    if (col === 'txDate' || col === 'openedAt' || col === 'closedAt') {
        return val ? `<span class="small text-nowrap">${escapeHtml(val.replace('T', ' ').slice(0, 19))}</span>` : '<span class="text-body-secondary small">-</span>';
    }
    if (col === 'shiftStatus') {
        const st = String(val || '').toUpperCase();
        return st === 'OPEN'
            ? '<span class="badge text-bg-success"><i class="bi bi-unlock-fill me-1"></i>OPEN</span>'
            : '<span class="badge text-bg-secondary"><i class="bi bi-lock-fill me-1"></i>CLOSED</span>';
    }
    if (col === 'gender') {
        const g = String(val || '').toUpperCase();
        if (g === 'M') {
            return '<span class="badge bg-primary-subtle text-primary-emphasis border border-primary-subtle">M</span>';
        }
        if (g === 'F') {
            return '<span class="badge bg-danger-subtle text-danger-emphasis border border-danger-subtle">F</span>';
        }
        return '<span class="text-body-secondary small">-</span>';
    }
    if (col === 'paymentMethodLabel' && row) {
        return `<span class="badge text-bg-light border text-dark" title="${escapeHtml(row.paymentmethodName || '')}">${escapeHtml(row.paymentmethodCode || row.paymentmethodId)}</span> <span class="text-body-secondary small">${escapeHtml(row.paymentmethodName || '')}</span>`;
    }
    if (col === 'binsSummary' && row) {
        const list = Array.isArray(row.bins) ? row.bins : [];
        if (!list.length) return '<span class="text-body-secondary small">-</span>';
        const maxShow = 5;
        const shown = list.slice(0, maxShow)
            .map(b => `<span class="badge bg-light text-dark border font-monospace me-1">${escapeHtml(b)}</span>`)
            .join('');
        const extra = list.length > maxShow
            ? `<span class="badge text-bg-secondary" title="${escapeHtml(list.slice(maxShow).join(', '))}">+${list.length - maxShow} lainnya</span>`
            : '';
        return `<div class="text-nowrap">${shown}${extra}</div>`;
    }
    if (col === 'txstatusCode') {
        const color = val === 'PAID' ? 'success' : (val === 'VOID' ? 'danger' : 'warning');
        return `<span class="badge text-bg-${color}">${val}</span>`;
    }
    if (col === 'todaySalesQty' || col === 'todayTxCount' || col === 'totalTxCount' || col === 'totalDevices' || col === 'totalBins') {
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
        if (row.discountType === 'BUNDLE_PRICE' || (row.promoType === 'BUNDLE' && row.bundlePrice != null && Number(row.bundlePrice) > 0)) {
            return `<span class="fw-semibold text-primary-emphasis">Paket Rp ${formatNumberComma(row.bundlePrice)}</span>`;
        }
        if (row.discountType === 'SPECIAL_PRICE') {
            return `<span class="fw-semibold text-info-emphasis">Tebus Rp ${formatNumberComma(row.discountValue)}</span>`;
        }
        if (row.discountType === 'RATE') {
            const d2 = Number(row.discountValue2 ?? 0) > 0 ? ` + ${Number(row.discountValue2)}%` : '';
            const cap = row.maxDiscountAmount != null ? ` <span class="text-body-secondary small">(maks Rp ${formatNumberComma(row.maxDiscountAmount)})</span>` : '';
            return `<span class="fw-semibold">${Number(row.discountValue ?? 0)}%${d2}</span>${cap}`;
        }
        if (row.discountType === 'VALUE') {
            return `<span class="fw-semibold">Rp ${formatNumberComma(row.discountValue)}</span>`;
        }
        if (row.discountType === 'FREE_ITEM') {
            return `<span class="fw-semibold">Gratis ${Number(row.discountValue ?? 1)} item</span>`;
        }
        return '<span class="text-body-secondary">-</span>';
    }
    if (col === 'scheduleStatus') {
        const st = String(val || row?.scheduleStatus || '').toUpperCase();
        if (st === 'RUNNING') {
            return '<span class="badge text-bg-success"><i class="bi bi-play-circle-fill me-1"></i>Running</span>';
        }
        if (st === 'NOT_RUNNING') {
            return '<span class="badge bg-danger-subtle text-danger-emphasis border border-danger-subtle"><i class="bi bi-pause-circle-fill me-1"></i>Not Running</span>';
        }
        if (st === 'PENDING') {
            return '<span class="badge text-bg-warning text-dark"><i class="bi bi-clock-fill me-1"></i>Pending</span>';
        }
        if (st === 'FINISH') {
            return '<span class="badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle"><i class="bi bi-check2-circle me-1"></i>Finish</span>';
        }
        return escapeHtml(val ?? '-');
    }
    if (col === 'promoPeriod' && row) {
        const s = row.startAt ? row.startAt.replace('T', ' ').slice(0, 16) : '-';
        const e = row.endAt ? row.endAt.replace('T', ' ').slice(0, 16) : '-';
        return `<div class="small text-nowrap">${s}<br><span class="text-body-secondary">s/d ${e}</span></div>`;
    }
    if (col === 'promoScope' && row) {
        let modeBadge = '';
        if ((row.itemCount ?? 0) > 0) {
            const tQty = Number(row.triggerQty ?? 1);
            const rQty = Number(row.rewardQty ?? 0);
            if (row.itemMatchMode === 'ALL_REQUIRED') {
                modeBadge = '<span class="badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle me-1" title="Wajib beli seluruh komponen item">Wajib Semua</span>';
            } else if (rQty > 0) {
                modeBadge = `<span class="badge bg-primary-subtle text-primary-emphasis border border-primary-subtle me-1" title="Mix &amp; Match: ${tQty} Trigger &rarr; ${rQty} Reward">Mix ${tQty}&rarr;${rQty}</span>`;
            } else if (tQty > 1) {
                modeBadge = `<span class="badge bg-primary-subtle text-primary-emphasis border border-primary-subtle me-1" title="Mix &amp; Match minimal beli ${tQty} item">Mix &ge;${tQty}</span>`;
            }
        }
        const itemBadge = `<span class="badge text-bg-light border text-dark me-1"><i class="bi bi-box-seam me-1"></i>${row.itemCount ?? 0} Item</span>`;
        const siteLabel = (row.siteCount ?? 0) > 0 ? `${row.siteCount} Site` : 'Semua Site';
        const siteBadge = `<span class="badge text-bg-light border text-dark me-1"><i class="bi bi-shop me-1"></i>${siteLabel}</span>`;
        const tierBadge = (row.tierCount ?? 0) > 0 ? `<span class="badge text-bg-light border text-dark"><i class="bi bi-layers me-1"></i>${row.tierCount} Tier</span>` : '';
        return `<div class="text-nowrap">${modeBadge}${itemBadge}${siteBadge}${tierBadge}</div>`;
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
        return `<span class="fw-medium" title="${escapeHtml(row.brandName || '')}">${escapeHtml(row.brandCode || ('Brand ' + row.brandId))}</span>`;
    }
    if (col === 'sitetypeLabel' && row) {
        if (!row.sitetypeName && !row.sitetypeId) return '<span class="text-body-secondary">-</span>';
        return `<span class="badge text-bg-light border text-dark">${escapeHtml(row.sitetypeName || ('Tipe #' + row.sitetypeId))}</span>`;
    }
    if (col === 'sitegradeLabel' && row) {
        if (!row.sitegradeName && !row.sitegradeId) return '<span class="text-body-secondary">-</span>';
        const g = String(row.sitegradeName || row.sitegradeId);
        const cls = g === 'A'
            ? 'text-bg-success-subtle text-success-emphasis'
            : (g === 'B' ? 'text-bg-primary-subtle text-primary-emphasis' : 'text-bg-warning-subtle text-warning-emphasis');
        return `<span class="badge ${cls} border">Grade ${escapeHtml(g)}</span>`;
    }
    if (col === 'skuStatus' && row) {
        return row.skuIsdisabled
            ? '<span class="badge text-bg-secondary">Nonaktif</span>'
            : '<span class="badge text-bg-success">Aktif</span>';
    }
    if (col === 'consignmentPartnerLabel' && row) {
        if (row.isConsignment) {
            const pText = escapeHtml(row.partnerName || (row.partnerId ? `Partner #${row.partnerId}` : '-'));
            return `<div class="text-nowrap"><span class="badge bg-warning-subtle text-warning-emphasis border border-warning-subtle me-1">Consignment</span><span class="small fw-medium">${pText}</span></div>`;
        }
        return '<span class="badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle">Reguler</span>';
    }
    if (col === 'partnerLabel' && row) {
        if (!row.partnerId && !row.partnerName) {
            return '<span class="text-body-secondary small">-</span>';
        }
        return `<span class="badge bg-warning-subtle text-warning-emphasis border border-warning-subtle">${escapeHtml(row.partnerName || ('Partner #' + row.partnerId))}</span>`;
    }
    if (col === 'roleLabel' && row) {
        const codeUpper = String(row.roleCode || '').toUpperCase();
        const color = codeUpper === 'ADMIN'
            ? 'danger'
            : (codeUpper === 'SUPERVISOR' ? 'primary' : (codeUpper === 'PARTNER' ? 'warning text-dark' : 'secondary'));
        return `<span class="badge text-bg-${color}">${escapeHtml(row.roleCode || row.roleId)}</span>`;
    }
    if (col === 'managedUnits' && row) {
        const roleCode = String(row.roleCode || '').toUpperCase();
        if (roleCode === 'CASHIER' || roleCode === 'SUPERVISOR') {
            return '<span class="text-body-secondary small">-</span>';
        }
        const list = row.units || [];
        if (!list.length) return '<span class="badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle">Semua Unit</span>';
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
        if (!list.length) return '<span class="badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle">Semua Site</span>';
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
    if (col === 'userInfo' && row) {
        const unameHtml = `<div class="fw-semibold font-monospace lh-sm">${escapeHtml(row.username || '-')}</div>`;
        const nameHtml = `<div class="lh-sm mt-1">${escapeHtml(row.fullName || '-')}</div>`;
        const emailHtml = row.email
            ? `<div class="small text-body-secondary lh-sm mt-1">${escapeHtml(row.email)}</div>`
            : '<div class="small text-body-secondary lh-sm mt-1">-</div>';
        return `<div>${unameHtml}${nameHtml}${emailHtml}</div>`;
    }
    if (col === 'userRolePartner' && row) {
        const isPartnerRole = String(row.roleCode || '').toUpperCase() === 'PARTNER';
        if (isPartnerRole && (row.partnerId || row.partnerName)) {
            return `<div>${formatCell('partnerLabel', null, row)}</div>`;
        }
        const roleHtml = `<div>${formatCell('roleLabel', null, row)}</div>`;
        const partnerHtml = (row.partnerId || row.partnerName)
            ? `<div class="mt-1">${formatCell('partnerLabel', null, row)}</div>`
            : '';
        return `<div>${roleHtml}${partnerHtml}</div>`;
    }
    if (col === 'userAuthority' && row) {
        const units = Array.isArray(row.units) ? row.units : [];
        let unitsHtml;
        if (!units.length) {
            unitsHtml = '<span class="badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle">Semua Unit</span>';
        } else {
            const maxShow = 3;
            const shown = units.slice(0, maxShow)
                .map(u => `<span class="badge text-bg-light border text-dark me-1" title="${escapeHtml(u.unitName)}">${escapeHtml(u.unitCode)}</span>`)
                .join('');
            const extra = units.length > maxShow
                ? `<span class="badge text-bg-secondary" title="${escapeHtml(units.slice(maxShow).map(u => `${u.unitCode} - ${u.unitName}`).join(', '))}">+${units.length - maxShow} lainnya</span>`
                : '';
            unitsHtml = `<div class="text-nowrap">${shown}${extra}</div>`;
        }
        const sites = Array.isArray(row.sites) ? row.sites : [];
        let sitesHtml;
        if (!sites.length) {
            sitesHtml = '<span class="badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle">Semua Sites</span>';
        } else {
            const maxShow = 3;
            const shown = sites.slice(0, maxShow)
                .map(s => `<span class="badge text-bg-info-subtle text-info-emphasis border me-1" title="${escapeHtml(s.siteName)}">${escapeHtml(s.siteCode)}</span>`)
                .join('');
            const extra = sites.length > maxShow
                ? `<span class="badge text-bg-secondary" title="${escapeHtml(sites.slice(maxShow).map(s => `${s.siteCode} - ${s.siteName}`).join(', '))}">+${sites.length - maxShow} lainnya</span>`
                : '';
            sitesHtml = `<div class="text-nowrap">${shown}${extra}</div>`;
        }
        return `<div><div>${unitsHtml}</div><div class="mt-1">${sitesHtml}</div></div>`;
    }
    if (col === 'userStatusLogin' && row) {
        return `<div><div>${formatCell('isActive', row.isActive, row)}</div><div class="mt-1">${formatCell('lastLoginAt', row.lastLoginAt, row)}</div></div>`;
    }
    if (col === 'lastLoginAt') {
        if (!val) return '<span class="text-body-secondary small">Belum pernah login</span>';
        const info = formatRelativeLogin(val);
        return `<div class="small text-nowrap">${info.exact}<div>${info.badge}</div></div>`;
    }
    if (col === 'promoInfo' && row) {
        const codeHtml = `<div class="font-monospace text-body-secondary lh-sm" style="font-size: 0.78rem;">${escapeHtml(row.promoCode || '-')}</div>`;
        const nameHtml = `<div class="fw-semibold lh-sm mt-1">${escapeHtml(row.promoName || '-')}</div>`;
        const partnerHtml = row.partnerId
            ? `<div class="mt-1"><span class="badge bg-warning-subtle text-warning-emphasis border border-warning-subtle">${escapeHtml(row.partnerName || ('#' + row.partnerId))}</span></div>`
            : '';
        const uBadge = row.unitId
            ? `<span class="badge text-bg-light border text-dark" title="${escapeHtml(row.unitName || '')}"><i class="bi bi-diagram-3 me-1"></i>${escapeHtml(row.unitCode || ('Unit ' + row.unitId))}</span>`
            : '<span class="badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle"><i class="bi bi-diagram-3 me-1"></i>Semua Unit</span>';
        const sites = Array.isArray(row.sites) ? row.sites : [];
        let siteBadge;
        if (sites.length > 0) {
            const maxShow = 3;
            const shown = sites.slice(0, maxShow)
                .map(s => `<span class="badge text-bg-info-subtle text-info-emphasis border" title="${escapeHtml(s.siteName || '')}">${escapeHtml(s.siteCode || ('#' + s.siteId))}</span>`)
                .join('');
            const extra = sites.length > maxShow
                ? `<span class="badge text-bg-secondary" title="${escapeHtml(sites.slice(maxShow).map(s => `${s.siteCode} - ${s.siteName}`).join(', '))}">+${sites.length - maxShow} lainnya</span>`
                : '';
            siteBadge = `${shown}${extra}`;
        } else {
            const fallbackLabel = (row.siteCount ?? 0) > 0 ? `${row.siteCount} Site` : 'Semua Site';
            siteBadge = `<span class="badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle"><i class="bi bi-shop me-1"></i>${fallbackLabel}</span>`;
        }
        return `<div>${codeHtml}${nameHtml}${partnerHtml}<div class="d-flex flex-wrap align-items-center gap-1 mt-1">${uBadge}${siteBadge}</div></div>`;
    }
    if (col === 'promoTypeScope' && row) {
        return `<div><div>${formatCell('promoType', row.promoType, row)}</div><div class="mt-1">${formatCell('promoScope', null, row)}</div></div>`;
    }
    if (col === 'approvalStatus') {
        const st = String(val || row?.approvalStatus || 'DRAFT').toUpperCase();
        const map = {
            DRAFT: '<span class="badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle">DRAFT</span>',
            REQUESTED: '<span class="badge bg-info-subtle text-info-emphasis border border-info-subtle"><i class="bi bi-send me-1"></i>REQUESTED</span>',
            RETURNED: '<span class="badge bg-warning-subtle text-warning-emphasis border border-warning-subtle"><i class="bi bi-arrow-return-left me-1"></i>RETURNED</span>',
            APPROVED: '<span class="badge text-bg-success"><i class="bi bi-check-circle me-1"></i>APPROVED</span>',
            REJECTED: '<span class="badge text-bg-danger"><i class="bi bi-x-circle me-1"></i>REJECTED</span>'
        };
        return map[st] || escapeHtml(st);
    }
    if (col === 'promoSchedulePeriod' && row) {
        const urgentBadge = row.isUrgent ? ' <span class="badge text-bg-danger">URGENT</span>' : '';
        return `<div><div class="d-flex flex-wrap gap-1">${formatCell('scheduleStatus', row.scheduleStatus, row)}${formatCell('approvalStatus', row.approvalStatus, row)}${urgentBadge}</div><div class="mt-1">${formatCell('promoPeriod', null, row)}</div></div>`;
    }
    if (col === 'promoUnitBrand' && row) {
        const uBadge = row.unitId
            ? `<span class="badge text-bg-light border text-dark" title="${escapeHtml(row.unitName || '')}"><i class="bi bi-diagram-3 me-1"></i>${escapeHtml(row.unitCode || ('Unit ' + row.unitId))}</span>`
            : '<span class="badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle"><i class="bi bi-diagram-3 me-1"></i>Semua Unit</span>';
        const brands = Array.isArray(row.brands) ? row.brands : [];
        let bBadge;
        if (brands.length > 0) {
            const maxShow = 2;
            const shown = brands.slice(0, maxShow)
                .map(b => `<span class="badge bg-primary-subtle text-primary-emphasis border border-primary-subtle me-1" title="${escapeHtml(b.brandName || '')}">${escapeHtml(b.brandCode || ('#' + b.brandId))}</span>`)
                .join('');
            const extra = brands.length > maxShow
                ? `<span class="badge text-bg-secondary" title="${escapeHtml(brands.slice(maxShow).map(b => b.brandCode).join(', '))}">+${brands.length - maxShow}</span>`
                : '';
            bBadge = `<div class="small mt-1 text-nowrap">${shown}${extra}</div>`;
        } else {
            bBadge = `<div class="small mt-1"><span class="badge bg-success-subtle text-success-emphasis border border-success-subtle">${row.unitId ? 'Semua Barang Unit' : 'Semua Brand'}</span></div>`;
        }
        const pBadge = row.partnerId
            ? `<div class="small mt-1"><span class="badge bg-warning-subtle text-warning-emphasis border border-warning-subtle">${escapeHtml(row.partnerName || ('#' + row.partnerId))}</span></div>`
            : '';
        return `<div>${uBadge}${bBadge}${pBadge}</div>`;
    }
    return val ?? '-';
}
