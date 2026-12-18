import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';

export function showTerminalDetail(t) {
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

registerMenu('terminals', {
    idField: 'terminalId',
    modalTitle: 'Terminal',
    buildParams(params) {
        const siteId = document.getElementById('siteFilter').value;
        const isActive = document.getElementById('terminalActiveFilter').value;
        if (siteId) params.set('siteId', siteId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    renderActions(row, idx, editable, idVal) {
        return `<td class="text-nowrap">
            <button class="btn btn-outline-info btn-sm me-1 view-term-btn" data-idx="${idx}"><i class="bi bi-eye me-1"></i>View</button>` +
            (editable ? `
            <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
            <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
            `</td>`;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-term-btn').forEach(btn => {
            btn.addEventListener('click', () => showTerminalDetail(rows[Number(btn.dataset.idx)]));
        });
    },
    renderForm(body, row, isEdit) {
        const siteOpts = state.allSitesCache.map(s => {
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
    },
    buildPayload(payload) {
        payload.terminalId = Number(payload.terminalId);
        payload.siteId = Number(payload.siteId);
    },
    describeForDelete(row) {
        return `Terminal: ${row.terminalCode} — ${row.terminalName} (#${row.terminalId})`;
    },
    initEvents() {
        document.getElementById('siteFilter').addEventListener('change', () => {
            resetTabPage('terminals');
            loadTab('terminals');
        });
        document.getElementById('terminalActiveFilter').addEventListener('change', () => {
            resetTabPage('terminals');
            loadTab('terminals');
        });
    }
});
