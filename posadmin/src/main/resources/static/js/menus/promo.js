import { refreshPromoBrandFilterDropdown } from '../core/cache.js';
import { DAY_LABELS } from '../core/config.js';
import { buildUnitSelectOptions, formatCell, formatNumberComma, formatValidDays, populateBrandSelectEl, populatePartnerSelectEl } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';
import { showConfirmDialog, showNotice } from '../core/ui.js';

const TYPE_HINTS = {
    ITEM_DISC: 'Tambahkan SKU, Brand, atau Kategori yang mendapatkan potongan harga item (Peran: TRIGGER).',
    TX_DISC: 'Promo diskon transaksi berdasarkan minimum belanja. Tambahkan item TRIGGER hanya jika ingin membatasi produk tertentu.',
    BUY_X_GET_Y: 'Tambahkan item syarat beli sebagai TRIGGER (mis. Min Qty 2) dan item hadiah/diskon sebagai REWARD (mis. Min Qty 1).',
    BUNDLE: 'Tambahkan seluruh item komponen paket bundling dengan peran TRIGGER beserta Min Qty masing-masing.'
};

async function getPromoTargetOptions() {
    if (state.cachedPromoTargetOptions) return state.cachedPromoTargetOptions;
    const res = await fetch('/api/admin/promos/target-options');
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    state.cachedPromoTargetOptions = await res.json();
    return state.cachedPromoTargetOptions;
}

export async function showPromoRulesModal(promoId, activeSubTab = 'items') {
    const modalEl = document.getElementById('promoRulesModal');
    const titleEl = document.getElementById('promoRulesTitle');
    const bodyEl = document.getElementById('promoRulesBody');
    titleEl.textContent = 'Atur Item, Cabang & Tier Promo';
    bodyEl.textContent = 'Memuat detail aturan promo...';
    bootstrap.Modal.getOrCreateInstance(modalEl).show();

    try {
        state.cachedPromoTargetOptions = null;
        const [detailRes, options] = await Promise.all([
            fetch(`/api/admin/promos/${promoId}/details`),
            getPromoTargetOptions()
        ]);
        if (!detailRes.ok) throw new Error(`HTTP ${detailRes.status}`);
        const detail = await detailRes.json();
        const p = detail.promo;
        titleEl.textContent = `Atur Promo — ${p.promoCode} (${p.promoName})`;

        const timeWindow = (p.validTimeFrom || p.validTimeTo)
            ? `${(p.validTimeFrom || '00:00').slice(0, 5)} - ${(p.validTimeTo || '23:59').slice(0, 5)}`
            : 'Sepanjang Hari';

        const selectedSiteIds = new Set((detail.sites || []).map(s => s.siteId));

        const itemRowsHtml = renderList(
            'promo',
            'item-row',
            detail.items || [],
            it => ({
                promoItemId: it.promoItemId,
                targetType: it.targetType,
                targetCode: it.targetCode,
                targetLabel: it.targetLabel,
                itemRole: it.itemRole,
                isReward: it.itemRole === 'REWARD',
                minQtyText: Number(it.minQty).toLocaleString('id-ID'),
                itemDeleteLabel: `${it.targetType}: ${it.targetCode} (${it.itemRole})`,
                isAdmin: state.isAdmin
            }),
            'item-empty',
            { colSpan: state.isAdmin ? 6 : 5 }
        );

        const promoUnitObj = p.unitId ? (options.units || []).find(u => u.unitId === p.unitId) : null;
        const promoBrandObj = p.brandId ? (options.brands || []).find(b => b.brandId === p.brandId) : null;
        const promoPartnerObj = p.partnerId ? (options.partners || []).find(pr => pr.partnerId === p.partnerId) : null;
        const unitLabelText = p.unitId
            ? (promoUnitObj ? promoUnitObj.unitCode : `Unit ${p.unitId}`)
            : 'Semua Unit';
        const baseScopeText = promoBrandObj
            ? `${unitLabelText} • Khusus Brand ${promoBrandObj.brandCode}`
            : (p.unitId ? `${unitLabelText} • Semua Barang di Unit` : `${unitLabelText} • Semua Brand`);
        const scopeSummaryText = p.partnerId
            ? `${baseScopeText} • Khusus SKU Partner: ${promoPartnerObj ? promoPartnerObj.partnerName : `#${p.partnerId}`}`
            : baseScopeText;

        const effectiveBrandUnitId = promoBrandObj?.unitId ?? p.unitId ?? null;
        const unitSites = (options.sites || []).filter(s =>
            (!effectiveBrandUnitId || (s.unitIds || []).includes(effectiveBrandUnitId))
            && (!p.brandId || !(s.explicitBrandIds || []).length || s.explicitBrandIds.includes(p.brandId))
        );
        const siteChecksHtml = renderList(
            'promo',
            'site-check',
            unitSites,
            s => ({
                siteId: s.siteId,
                siteCode: s.siteCode,
                siteName: s.siteName,
                checked: selectedSiteIds.has(s.siteId),
                isAdmin: state.isAdmin
            }),
            'site-empty'
        );

        const tierRowsHtml = renderList(
            'promo',
            'tier-row',
            detail.tiers || [],
            tr => ({
                promoTierId: tr.promoTierId,
                minQtyText: Number(tr.minQty).toLocaleString('id-ID'),
                customerTier: tr.customerTier,
                discountType: tr.discountType,
                discountValueText: tr.discountType === 'RATE'
                    ? `${Number(tr.discountValue)}%`
                    : `Rp ${formatNumberComma(tr.discountValue)}`,
                tierDeleteLabel: `Min Qty ${Number(tr.minQty)} • Tier ${tr.customerTier} (${tr.discountType} ${tr.discountValue})`,
                isAdmin: state.isAdmin
            }),
            'tier-empty',
            { colSpan: state.isAdmin ? 5 : 4 }
        );

        bodyEl.innerHTML = renderTemplate('promo', 'rules-body', {
            scopeSummaryText,
            promoTypeBadge: formatCell('promoType', p.promoType, p),
            promoBenefitBadge: formatCell('promoBenefit', null, p),
            minTxAmountText: formatNumberComma(p.minTxAmount),
            startDateText: p.startAt ? p.startAt.replace('T', ' ').slice(0, 10) : '-',
            endDateText: p.endAt ? p.endAt.replace('T', ' ').slice(0, 10) : '-',
            validDaysText: formatValidDays(p.validDays),
            timeWindow,
            isItemsTab: activeSubTab === 'items',
            isSitesTab: activeSubTab === 'sites',
            isTiersTab: activeSubTab === 'tiers',
            itemCount: (detail.items || []).length,
            siteScopeBadgeText: (detail.sites || []).length ? `${detail.sites.length} Cabang` : 'Semua',
            tierCount: (detail.tiers || []).length,
            typeHint: TYPE_HINTS[p.promoType] || '',
            isAdmin: state.isAdmin,
            allowUnitTarget: !p.brandId,
            defaultRewardRole: p.promoType === 'BUY_X_GET_Y',
            itemRowsHtml,
            siteChecksHtml,
            tierRowsHtml
        });

        if (state.isAdmin) {
            const typeSelect = document.getElementById('promoTargetType');
            const codeSelect = document.getElementById('promoTargetCodeSelect');
            const skuSearch = document.getElementById('promoSkuQuickSearch');

            const scopedSkus = (options.skus || []).filter(s =>
                (!p.unitId || s.unitId === p.unitId)
                && (!p.brandId || s.brandId === p.brandId)
                && (!p.partnerId || s.partnerId === p.partnerId)
            );
            const brandIdsWithPartnerSkus = p.partnerId
                ? new Set(scopedSkus.map(s => s.brandId).filter(Boolean))
                : null;
            const scopedBrands = (options.brands || []).filter(b =>
                (!p.unitId || b.unitId === p.unitId)
                && (!p.brandId || b.brandId === p.brandId)
                && (!p.partnerId || b.partnerId === p.partnerId || brandIdsWithPartnerSkus.has(b.brandId))
            );
            const scopedCategories = Array.from(new Set(scopedSkus.map(s => s.category).filter(Boolean))).sort();

            const populateTargetOptions = () => {
                const t = typeSelect.value;
                skuSearch.classList.toggle('d-none', t !== 'SKU');
                if (t === 'UNIT') {
                    if (p.unitId) {
                        codeSelect.replaceChildren(
                            promoUnitObj
                                ? new Option(`${promoUnitObj.unitCode} — Semua Barang di ${promoUnitObj.unitName}`, promoUnitObj.unitCode)
                                : new Option(`Unit ${p.unitId}`, String(p.unitId))
                        );
                    } else {
                        codeSelect.replaceChildren(
                            ...(options.units || []).map(u => new Option(`${u.unitCode} — Semua Barang di ${u.unitName}`, u.unitCode))
                        );
                    }
                } else if (t === 'SKU') {
                    const kw = skuSearch.value.trim().toLowerCase();
                    const filtered = scopedSkus.filter(s =>
                        !kw || s.skuCode.toLowerCase().includes(kw) || (s.skuName || '').toLowerCase().includes(kw)
                    );
                    if (filtered.length) {
                        codeSelect.replaceChildren(
                            ...filtered.map(s => new Option(
                                `${s.skuCode} — ${s.skuName} (${s.brandCode || '-'} • ${s.category || '-'} • Rp ${formatNumberComma(s.sellprice)})`,
                                s.skuCode
                            ))
                        );
                    } else {
                        codeSelect.replaceChildren(new Option('Tidak ada SKU cocok pada cakupan Unit/Brand promo ini', ''));
                    }
                } else if (t === 'BRAND') {
                    if (scopedBrands.length) {
                        codeSelect.replaceChildren(
                            ...scopedBrands.map(b => new Option(`${b.brandCode} — ${b.brandName} (ID: ${b.brandId})`, b.brandCode))
                        );
                    } else {
                        codeSelect.replaceChildren(new Option('Tidak ada Brand pada Unit ini', ''));
                    }
                } else {
                    const cats = scopedCategories.length ? scopedCategories : (options.categories || []);
                    codeSelect.replaceChildren(...cats.map(c => new Option(c, c)));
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
                if (state.currentTab === 'promo') loadTab('promo');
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
                    if (state.currentTab === 'promo') loadTab('promo');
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
                if (state.currentTab === 'promo') loadTab('promo');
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
                if (state.currentTab === 'promo') loadTab('promo');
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
                    if (state.currentTab === 'promo') loadTab('promo');
                });
            });
        }
    } catch (err) {
        bodyEl.textContent = `Gagal memuat aturan promo: ${err.message}`;
    }
}

registerMenu('promo', {
    idField: 'promoId',
    modalTitle: 'Promo',
    largeModal: true,
    buildParams(params) {
        const q = document.getElementById('promoSearch')?.value.trim() || '';
        const unitId = document.getElementById('promoUnitFilter')?.value || '';
        const partnerId = document.getElementById('promoPartnerFilter')?.value || '';
        const brandId = document.getElementById('promoBrandFilter')?.value || '';
        const promoType = document.getElementById('promoTypeFilter')?.value || '';
        const isActive = document.getElementById('promoActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (partnerId) params.set('partnerId', partnerId);
        if (brandId) params.set('brandId', brandId);
        if (promoType) params.set('promoType', promoType);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.manage-promo-btn').forEach(btn => {
            btn.addEventListener('click', () => showPromoRulesModal(rows[Number(btn.dataset.idx)].promoId));
        });
    },
    renderForm(body, row, isEdit) {
        const selectedDays = new Set((row?.validDays || '').split(',').map(s => s.trim()).filter(Boolean));
        const dayChecksHtml = renderList('promo', 'day-check', DAY_LABELS, d => ({
            val: d.val,
            label: d.label,
            checked: selectedDays.has(d.val)
        }));
        const initialUnitId = row ? (row.unitId ?? '') : '';

        body.innerHTML = renderTemplate('promo', 'form', {
            isEdit,
            unitOptionsHtml: buildUnitSelectOptions(initialUnitId, true, 'Semua Unit (Tanpa Batasan Unit)'),
            dayChecksHtml
        });

        const uSel = document.getElementById('crudPromoUnitSelect');
        const pSel = document.getElementById('crudPromoPartnerSelect');
        const bSel = document.getElementById('crudPromoBrandSelect');
        populatePartnerSelectEl(pSel, row?.partnerId, 'Semua (Tanpa Batasan Partner)');

        const syncPromoBrands = preferredBrandId => {
            const uid = uSel.value ? Number(uSel.value) : null;
            const pid = pSel.value ? Number(pSel.value) : null;
            const list = state.allBrandsCache.filter(b =>
                (!uid || b.unitId === uid)
                && (!pid || b.partnerId === pid)
            );
            let allLabel;
            if (uid && pid) {
                allLabel = 'Semua Brand Partner Ini di Unit Terpilih';
            } else if (pid) {
                allLabel = 'Semua Brand Partner Ini (Semua Unit)';
            } else if (uid) {
                allLabel = 'Semua Barang / Semua Brand di Unit Ini';
            } else {
                allLabel = 'Semua Brand (Semua Unit)';
            }
            const validBrandId = (preferredBrandId && list.some(b => Number(b.brandId) === Number(preferredBrandId)))
                ? preferredBrandId
                : '';
            populateBrandSelectEl(bSel, validBrandId, allLabel, { brandsList: list });
        };

        uSel.addEventListener('change', () => syncPromoBrands(bSel.value ? Number(bSel.value) : null));
        pSel.addEventListener('change', () => syncPromoBrands(bSel.value ? Number(bSel.value) : null));

        if (row) {
            fillForm(body, {
                promoId: row.promoId ?? '',
                promoCode: row.promoCode ?? '',
                promoType: row.promoType ?? 'ITEM_DISC',
                promoName: row.promoName ?? '',
                unitId: initialUnitId ?? '',
                partnerId: row.partnerId ?? '',
                startAt: row.startAt ? row.startAt.slice(0, 16) : '2026-01-01T00:00',
                endAt: row.endAt ? row.endAt.slice(0, 16) : '2026-12-31T23:59',
                discountType: row.discountType ?? 'RATE',
                discountValue: row.discountValue ?? 0,
                maxDiscountAmount: row.maxDiscountAmount ?? '',
                minTxAmount: row.minTxAmount ?? 0,
                priority: row.priority ?? 100,
                validTimeFrom: row.validTimeFrom ? row.validTimeFrom.slice(0, 5) : '',
                validTimeTo: row.validTimeTo ? row.validTimeTo.slice(0, 5) : '',
                isCombinable: Boolean(row.isCombinable),
                isActive: row.isActive !== false
            });
        }
        syncPromoBrands(row?.brandId ?? null);
    },
    buildPayload(payload, formEl) {
        payload.promoId = payload.promoId ? Number(payload.promoId) : null;
        payload.unitId = payload.unitId ? Number(payload.unitId) : null;
        payload.brandId = payload.brandId ? Number(payload.brandId) : null;
        payload.partnerId = payload.partnerId ? Number(payload.partnerId) : null;
        payload.discountValue = Number(payload.discountValue || 0);
        payload.minTxAmount = Number(payload.minTxAmount || 0);
        payload.priority = Number(payload.priority || 100);
        payload.maxDiscountAmount = payload.maxDiscountAmount !== '' ? Number(payload.maxDiscountAmount) : null;
        payload.isCombinable = Boolean(formEl.querySelector('[name="isCombinable"]')?.checked);
        if (payload.startAt && payload.startAt.length === 16) payload.startAt += ':00';
        if (payload.endAt && payload.endAt.length === 16) payload.endAt += ':00';
        payload.validTimeFrom = payload.validTimeFrom ? (payload.validTimeFrom.length === 5 ? payload.validTimeFrom + ':00' : payload.validTimeFrom) : null;
        payload.validTimeTo = payload.validTimeTo ? (payload.validTimeTo.length === 5 ? payload.validTimeTo + ':00' : payload.validTimeTo) : null;
        const days = Array.from(formEl.querySelectorAll('.promo-day-chk:checked')).map(c => c.value);
        payload.validDays = days.length > 0 && days.length < 7 ? days.join(',') : null;
    },
    afterCreate(saved) {
        showPromoRulesModal(saved.promoId);
    },
    describeForDelete(row) {
        return `Promo: ${row.promoCode} — ${row.promoName} (#${row.promoId})`;
    },
    initEvents() {
        const promoSearchBtnEl = document.getElementById('promoSearchBtn');
        if (!promoSearchBtnEl) return;
        promoSearchBtnEl.addEventListener('click', () => {
            resetTabPage('promo');
            loadTab('promo');
        });
        const promoUnitFilterEl = document.getElementById('promoUnitFilter');
        if (promoUnitFilterEl) {
            promoUnitFilterEl.addEventListener('change', () => {
                refreshPromoBrandFilterDropdown();
                resetTabPage('promo');
                loadTab('promo');
            });
        }
        const promoPartnerFilterEl = document.getElementById('promoPartnerFilter');
        if (promoPartnerFilterEl) {
            promoPartnerFilterEl.addEventListener('change', () => {
                refreshPromoBrandFilterDropdown();
                resetTabPage('promo');
                loadTab('promo');
            });
        }
        const promoBrandFilterEl = document.getElementById('promoBrandFilter');
        if (promoBrandFilterEl) {
            promoBrandFilterEl.addEventListener('change', () => {
                resetTabPage('promo');
                loadTab('promo');
            });
        }
        document.getElementById('promoTypeFilter').addEventListener('change', () => {
            resetTabPage('promo');
            loadTab('promo');
        });
        document.getElementById('promoActiveFilter').addEventListener('change', () => {
            resetTabPage('promo');
            loadTab('promo');
        });
        document.getElementById('promoSearch').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('promo');
                loadTab('promo');
            }
        });
        document.getElementById('promoResetBtn').addEventListener('click', () => {
            document.getElementById('promoSearch').value = '';
            if (promoUnitFilterEl) promoUnitFilterEl.value = '';
            if (promoPartnerFilterEl) promoPartnerFilterEl.value = '';
            refreshPromoBrandFilterDropdown();
            if (promoBrandFilterEl) promoBrandFilterEl.value = '';
            document.getElementById('promoTypeFilter').value = '';
            document.getElementById('promoActiveFilter').value = '';
            resetTabPage('promo');
            loadTab('promo');
        });
    }
});
