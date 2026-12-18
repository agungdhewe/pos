import { buildUnitSelectOptions, formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';

export async function showBrandDetail(brandRow) {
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

registerMenu('brands', {
    idField: 'brandId',
    modalTitle: 'Brand',
    buildParams(params) {
        const code = document.getElementById('brandFilterCode')?.value.trim() || '';
        const name = document.getElementById('brandFilterName')?.value.trim() || '';
        const unitId = document.getElementById('brandFilterUnit')?.value || '';
        const isActive = document.getElementById('brandFilterActive')?.value ?? '';
        if (code) params.set('code', code);
        if (name) params.set('name', name);
        if (unitId) params.set('unitId', unitId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    renderActions(row, idx, editable, idVal) {
        return `<td class="text-nowrap">
            <button class="btn btn-outline-info btn-sm me-1 view-brand-btn" data-idx="${idx}" title="Lihat Detail Brand & Daftar Cabang"><i class="bi bi-eye me-1"></i>View</button>` +
            (editable ? `
            <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
            <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
            `</td>`;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-brand-btn').forEach(btn => {
            btn.addEventListener('click', () => showBrandDetail(rows[Number(btn.dataset.idx)]));
        });
    },
    renderForm(body, row, isEdit) {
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
                        ${buildUnitSelectOptions(row?.unitId ?? state.allUnitsCache[0]?.unitId)}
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
    },
    buildPayload(payload, _form, isEdit) {
        payload.brandId = isEdit && payload.brandId ? Number(payload.brandId) : null;
        payload.unitId = Number(payload.unitId);
    },
    describeForDelete(row) {
        return `Brand: ${row.brandCode} — ${row.brandName} (#${row.brandId})`;
    },
    initEvents() {
        const brandSearchBtnEl = document.getElementById('brandSearchBtn');
        if (!brandSearchBtnEl) return;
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
});
