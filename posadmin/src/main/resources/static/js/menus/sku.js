import { refreshSkuBrandFilterDropdown } from '../core/cache.js';
import { buildUnitSelectOptions, formatNumberComma, populateBrandSelectEl, populatePartnerSelectEl } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';
import { showConfirmDialog, showNotice } from '../core/ui.js';

export async function showSkuDetail(sku) {
    document.getElementById('skuDetailTitle').textContent = `${sku.skuCode || ''} — ${sku.skuName || ''}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let barcodes = [];
    try {
        const res = await fetch(`/api/admin/skus/${sku.skuId}/barcodes`);
        if (res.ok) barcodes = await res.json();
    } catch (_) {}

    const colSpan = state.isAdmin ? 5 : 4;
    const barcodeRowsHtml = renderList(
        'sku',
        'barcode-row',
        barcodes,
        b => ({
            barcodeId: b.barcodeId,
            barcode: b.barcode,
            isPrimary: Boolean(b.isPrimary),
            isActive: Boolean(b.isActive),
            syncVersion: b.syncVersion,
            isAdmin: state.isAdmin
        }),
        'barcode-empty',
        { colSpan }
    );

    body.innerHTML = renderTemplate('sku', 'detail', {
        skuId: sku.skuId,
        skuCodeText: sku.skuCode ?? '-',
        unitText: sku.unitCode ? `${sku.unitCode} — ${sku.unitName}` : '-',
        brandText: sku.brandCode ? `${sku.brandCode} — ${sku.brandName}` : (sku.brandId ?? '-'),
        isConsignment: Boolean(sku.isConsignment),
        partnerText: sku.partnerName || (sku.partnerId ? `Partner #${sku.partnerId}` : '-'),
        productCodeText: sku.productCode || '-',
        orictgText: sku.orictg || '-',
        varianceCodeText: sku.varianceCode || '-',
        skuoptCodeText: sku.skuoptCode || '-',
        sellpriceText: formatNumberComma(sku.sellprice),
        disctype: sku.disctype ?? 'NONE',
        discvalue: sku.discvalue ?? 0,
        taxableText: sku.isTaxable ? 'Taxable' : 'Non-Tax',
        isDisabled: Boolean(sku.skuIsdisabled),
        isAdmin: state.isAdmin,
        barcodeRowsHtml
    });

    if (state.isAdmin) {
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

registerMenu('sku', {
    idField: 'skuId',
    modalTitle: 'Master SKU',
    largeModal: true,
    buildParams(params) {
        const q = document.getElementById('skuSearch').value.trim();
        const unitId = document.getElementById('skuUnitFilter')?.value || '';
        const brandId = document.getElementById('brandFilter').value;
        const isConsignment = document.getElementById('skuConsignmentFilter')?.value ?? '';
        const partnerId = document.getElementById('skuPartnerFilter')?.value || '';
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (brandId) params.set('brandId', brandId);
        if (isConsignment !== '') params.set('isConsignment', isConsignment);
        if (partnerId) params.set('partnerId', partnerId);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-sku-btn').forEach(btn => {
            btn.addEventListener('click', () => showSkuDetail(rows[Number(btn.dataset.idx)]));
        });
    },
    renderForm(body, row, isEdit) {
        const initialBrand = state.allBrandsCache.find(b => b.brandId === row?.brandId) || state.allBrandsCache[0];
        const initialUnitId = row?.unitId ?? initialBrand?.unitId ?? state.allUnitsCache[0]?.unitId;
        const discTypeVal = row?.disctype || 'NONE';

        body.innerHTML = renderTemplate('sku', 'form', {
            isEdit,
            unitOptionsHtml: buildUnitSelectOptions(initialUnitId),
            discDisabled: discTypeVal === 'NONE'
        });

        const uSel = document.getElementById('crudSkuUnitSelect');
        const bSel = document.getElementById('crudSkuBrandSelect');
        const consChk = document.getElementById('crudSkuIsConsignment');
        const partnerSel = document.getElementById('crudSkuPartnerSelect');
        populatePartnerSelectEl(partnerSel, row?.partnerId ?? initialBrand?.partnerId, '-- Pilih Partner Pemilik SKU --');

        const syncConsignmentUi = () => {
            if (consChk.checked) {
                partnerSel.disabled = false;
                partnerSel.required = true;
            } else {
                partnerSel.value = '';
                partnerSel.required = false;
                partnerSel.disabled = true;
            }
        };
        consChk.addEventListener('change', syncConsignmentUi);

        const applyBrandConsignmentDefault = () => {
            if (isEdit) return;
            const chosenBrand = state.allBrandsCache.find(b => String(b.brandId) === String(bSel.value));
            if (chosenBrand) {
                consChk.checked = Boolean(chosenBrand.isConsignment);
                syncConsignmentUi();
                if (chosenBrand.isConsignment && chosenBrand.partnerId) {
                    partnerSel.value = String(chosenBrand.partnerId);
                }
            }
        };

        const syncSkuBrands = preferredBrandId => {
            const uid = Number(uSel.value);
            const list = state.allBrandsCache.filter(b => b.unitId === uid);
            if (list.length) {
                bSel.disabled = false;
                const defaultBrand = list.find(b => b.brandId === preferredBrandId)
                    || list.find(b => b.isActive !== false)
                    || list[0];
                populateBrandSelectEl(bSel, defaultBrand?.brandId ?? '', '-- Pilih Brand --', { brandsList: list });
            } else {
                bSel.disabled = true;
                populateBrandSelectEl(bSel, '', '-- Belum ada Brand di Unit ini --', { brandsList: [] });
            }
            applyBrandConsignmentDefault();
        };
        uSel.addEventListener('change', () => syncSkuBrands(null));
        bSel.addEventListener('change', applyBrandConsignmentDefault);
        syncSkuBrands(row?.brandId ?? initialBrand?.brandId);

        if (row) {
            fillForm(body, {
                skuId: row.skuId ?? '',
                brandId: row.brandId ?? initialBrand?.brandId ?? '',
                skuCode: row.skuCode ?? '',
                skuName: row.skuName ?? '',
                isConsignment: Boolean(row.isConsignment),
                partnerId: row.isConsignment ? (row.partnerId ?? '') : '',
                productCode: row.productCode ?? '',
                varianceCode: row.varianceCode ?? '',
                skuoptCode: row.skuoptCode ?? '',
                origro: row.origro ?? '',
                orictg: row.orictg ?? '',
                sellprice: row.sellprice ?? 0,
                disctype: discTypeVal,
                discvalue: discTypeVal === 'NONE' ? 0 : (row.discvalue ?? 0),
                isTaxable: row.isTaxable !== false,
                isActive: !row.skuIsdisabled
            });
            syncConsignmentUi();
        }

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
    },
    buildPayload(payload, formEl) {
        payload.skuId = payload.skuId ? Number(payload.skuId) : null;
        payload.brandId = Number(payload.brandId);
        payload.isConsignment = Boolean(formEl.querySelector('[name="isConsignment"]')?.checked);
        const rawPartnerId = document.getElementById('crudSkuPartnerSelect')?.value || '';
        payload.partnerId = payload.isConsignment && rawPartnerId ? Number(rawPartnerId) : null;
        if (payload.isConsignment && !payload.partnerId) {
            showNotice('Partner wajib dipilih apabila SKU berstatus Consignment.', 'warning');
            return false;
        }
        payload.sellprice = Number(payload.sellprice || 0);
        payload.disctype = payload.disctype || 'NONE';
        payload.discvalue = payload.disctype === 'NONE' ? 0 : Number(document.getElementById('crudSkuDiscvalue')?.value || 0);
        payload.isTaxable = Boolean(formEl.querySelector('[name="isTaxable"]')?.checked);
        payload.skuIsdisabled = !payload.isActive;
        delete payload.isActive;
    },
    describeForDelete(row) {
        return `Master SKU: ${row.skuCode || '-'} — ${row.skuName || '-'} (#${row.skuId})`;
    },
    initEvents() {
        const searchBtn = document.getElementById('skuSearchBtn');
        if (!searchBtn) return;
        searchBtn.addEventListener('click', () => {
            resetTabPage('sku');
            loadTab('sku');
        });
        const skuUnitFilterEl = document.getElementById('skuUnitFilter');
        if (skuUnitFilterEl) {
            skuUnitFilterEl.addEventListener('change', () => {
                refreshSkuBrandFilterDropdown();
                resetTabPage('sku');
                loadTab('sku');
            });
        }
        document.getElementById('brandFilter').addEventListener('change', () => {
            resetTabPage('sku');
            loadTab('sku');
        });
        document.getElementById('skuConsignmentFilter').addEventListener('change', () => {
            resetTabPage('sku');
            loadTab('sku');
        });
        document.getElementById('skuPartnerFilter').addEventListener('change', () => {
            resetTabPage('sku');
            loadTab('sku');
        });
        document.getElementById('skuSearch').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('sku');
                loadTab('sku');
            }
        });
        document.getElementById('skuResetBtn').addEventListener('click', () => {
            document.getElementById('skuSearch').value = '';
            if (skuUnitFilterEl) skuUnitFilterEl.value = '';
            refreshSkuBrandFilterDropdown();
            document.getElementById('brandFilter').value = '';
            document.getElementById('skuConsignmentFilter').value = '';
            document.getElementById('skuPartnerFilter').value = '';
            resetTabPage('sku');
            loadTab('sku');
        });
    }
});
