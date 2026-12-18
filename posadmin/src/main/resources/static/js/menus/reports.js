import { endpoints } from '../core/config.js';
import { formatNumberComma } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';

registerMenu('reports', {
    renderCustom(content, r, url) {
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
    }
});
