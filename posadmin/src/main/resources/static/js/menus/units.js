import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';

export async function showUnitDetail(unitRow) {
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

registerMenu('units', {
    idField: 'unitId',
    modalTitle: 'Unit Bisnis',
    renderActions(row, idx, editable, idVal) {
        return `<td class="text-nowrap">
            <button class="btn btn-outline-info btn-sm me-1 view-unit-btn" data-idx="${idx}" title="Lihat Detail Unit & Cabang Terkait"><i class="bi bi-eye me-1"></i>View</button>` +
            (editable ? `
            <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
            <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
            `</td>`;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-unit-btn').forEach(btn => {
            btn.addEventListener('click', () => showUnitDetail(rows[Number(btn.dataset.idx)]));
        });
    },
    renderForm(body, row, isEdit) {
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
    },
    buildPayload(payload) {
        payload.unitId = payload.unitId ? Number(payload.unitId) : null;
    },
    describeForDelete(row) {
        return `Unit Bisnis: ${row.unitCode} — ${row.unitName} (#${row.unitId})`;
    }
});
