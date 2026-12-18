import { refreshSpSiteFilterDropdown } from '../core/cache.js';
import { buildUnitSelectOptions, formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';

export function showSalespersonDetail(sp) {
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

registerMenu('salespersons', {
    idField: 'salespersonId',
    modalTitle: 'Salesperson',
    buildParams(params) {
        const q = document.getElementById('spSearch')?.value.trim() || '';
        const unitId = document.getElementById('spUnitFilter')?.value || '';
        const siteId = document.getElementById('spSiteFilter')?.value || '';
        const isActive = document.getElementById('spActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (siteId) params.set('siteId', siteId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    renderActions(row, idx, editable, idVal) {
        return `<td class="text-nowrap">
            <button class="btn btn-outline-info btn-sm me-1 view-sp-btn" data-idx="${idx}" title="Lihat Detail Salesperson"><i class="bi bi-eye me-1"></i>View</button>` +
            (editable ? `
            <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
            <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
            `</td>`;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-sp-btn').forEach(btn => {
            btn.addEventListener('click', () => showSalespersonDetail(rows[Number(btn.dataset.idx)]));
        });
    },
    renderForm(body, row, isEdit) {
        const initialSite = state.allSitesCache.find(s => s.siteId === row?.siteId) || state.allSitesCache[0];
        const initialUnitId = row?.unitIds?.[0] ?? initialSite?.unitIds?.[0] ?? state.allUnitsCache[0]?.unitId;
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
            const list = state.allSitesCache.filter(s => !uid || (s.unitIds || []).includes(uid));
            sSel.innerHTML = list.length
                ? list.map(s => `<option value="${s.siteId}" ${s.siteId === preferredSiteId ? 'selected' : ''}>${s.siteCode} — ${s.siteName}</option>`).join('')
                : '<option value="">-- Belum ada Cabang di Unit ini --</option>';
        };
        uSel.addEventListener('change', () => syncSpSites(null));
        syncSpSites(row?.siteId ?? initialSite?.siteId);
    },
    buildPayload(payload, _form, isEdit) {
        payload.salespersonId = isEdit && payload.salespersonId ? Number(payload.salespersonId) : null;
        payload.siteId = Number(payload.siteId);
    },
    describeForDelete(row) {
        return `Salesperson: ${row.salespersonCode} — ${row.salespersonName} (#${row.salespersonId})`;
    },
    initEvents() {
        const spSearchBtnEl = document.getElementById('spSearchBtn');
        if (!spSearchBtnEl) return;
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
});
