import { refreshSkuBrandFilterDropdown } from '../core/cache.js';
import { buildUnitSelectOptions, escapeHtml, formatNumberComma } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { showConfirmDialog, showNotice } from '../core/ui.js';

export async function showSkuDetail(sku) {
    document.getElementById('skuDetailTitle').textContent = `${sku.skuCode || ''} — ${sku.skuName || ''}`;
    const body = document.getElementById('skuDetailBody');
    body.innerHTML = '<div class="text-center text-muted py-3">Memuat detail...</div>';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let barcodes = [];
    try {
        const res = await fetch(`/api/admin/skus/${sku.skuId}/barcodes`);
        if (res.ok) barcodes = await res.json();
    } catch (_) {}

    const colSpan = state.isAdmin ? 5 : 4;
    const barcodeRows = barcodes.length
        ? barcodes.map(b => `<tr>
            <td><code>${b.barcode}</code></td>
            <td>${b.isPrimary ? '<span class="badge text-bg-primary">Primary</span>' : '<span class="badge text-bg-secondary">Alt</span>'}</td>
            <td>${b.isActive ? '<span class="badge text-bg-success">Aktif</span>' : '<span class="badge text-bg-secondary">Nonaktif</span>'}</td>
            <td>${b.syncVersion}</td>
            ${state.isAdmin ? `<td class="text-end"><button type="button" class="btn btn-outline-danger btn-sm del-sku-bc-btn" data-bc-id="${b.barcodeId}" data-bc-code="${escapeHtml(b.barcode)}">Hapus</button></td>` : ''}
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
        ${state.isAdmin ? `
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
            <thead><tr><th>Barcode</th><th>Tipe</th><th>Status</th><th>Sync Version</th>${state.isAdmin ? '<th class="text-end">Aksi</th>' : ''}</tr></thead>
            <tbody>${barcodeRows}</tbody>
        </table>
    `;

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

registerMenu('skus', {
    idField: 'skuId',
    modalTitle: 'Master SKU',
    largeModal: true,
    buildParams(params) {
        const q = document.getElementById('skuSearch').value.trim();
        const unitId = document.getElementById('skuUnitFilter')?.value || '';
        const brandId = document.getElementById('brandFilter').value;
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (brandId) params.set('brandId', brandId);
    },
    renderActions(row, idx, editable, idVal) {
        return `<td class="text-nowrap">
            <button class="btn btn-outline-info btn-sm me-1 view-sku-btn" data-idx="${idx}" title="Lihat Detail & Barcode"><i class="bi bi-eye me-1"></i>View</button>` +
            (editable ? `
            <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
            <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
            `</td>`;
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
            const list = state.allBrandsCache.filter(b => b.unitId === uid);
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
    },
    buildPayload(payload, formEl) {
        payload.skuId = payload.skuId ? Number(payload.skuId) : null;
        payload.brandId = Number(payload.brandId);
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
    }
});
