import { loadSalesTerminals } from '../core/cache.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';

export async function showSalesDetail(tx) {
    document.getElementById('skuDetailTitle').textContent = `Detail Transaksi — ${tx.txNumber}`;
    const body = document.getElementById('skuDetailBody');
    body.innerHTML = '<div class="text-center text-muted py-3">Memuat detail...</div>';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { items: [], payments: [] };
    try {
        const res = await fetch(`/api/admin/sales/${tx.txId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const itemRows = detail.items.length
        ? detail.items.map(i => `<tr>
            <td><code>${i.skuCode}</code></td>
            <td>${i.skuName}</td>
            <td>${i.qty}</td>
            <td>Rp ${Number(i.sellprice).toLocaleString('id-ID')}</td>
            <td>Rp ${Number(i.promoDiscount).toLocaleString('id-ID')}</td>
            <td class="fw-semibold">Rp ${Number(i.subtotal).toLocaleString('id-ID')}</td>
          </tr>`).join('')
        : '<tr><td colspan="6" class="text-center text-muted">Tidak ada item.</td></tr>';

    const payRows = detail.payments.length
        ? detail.payments.map(p => `<tr>
            <td>${p.paymentMethodName}</td>
            <td class="fw-semibold">Rp ${Number(p.amount).toLocaleString('id-ID')}</td>
            <td>${p.referenceNo ?? '-'}</td>
            <td class="small">${p.paidAt ? p.paidAt.replace('T', ' ').slice(0, 19) : '-'}</td>
          </tr>`).join('')
        : '<tr><td colspan="4" class="text-center text-muted">Tidak ada pembayaran.</td></tr>';

    body.innerHTML = `
        <div class="row g-2 mb-3 small">
            <div class="col-md-4"><strong>Site / Terminal:</strong> ${tx.siteCode} / ${tx.terminalCode}</div>
            <div class="col-md-4"><strong>Kasir:</strong> ${tx.cashierName}</div>
            <div class="col-md-4"><strong>Status:</strong> ${formatCell('txstatusCode', tx.txstatusCode)}</div>
            <div class="col-md-4"><strong>Tanggal:</strong> ${tx.txDate ? tx.txDate.replace('T', ' ').slice(0, 19) : '-'}</div>
            <div class="col-md-4"><strong>Gross:</strong> Rp ${Number(tx.grossAmount).toLocaleString('id-ID')}</div>
            <div class="col-md-4"><strong>Net:</strong> <span class="fw-bold text-success">Rp ${Number(tx.netAmount).toLocaleString('id-ID')}</span></div>
        </div>
        <h6 class="fw-semibold mb-2">Daftar Item</h6>
        <table class="table table-sm table-bordered align-middle mb-4">
            <thead><tr><th>SKU</th><th>Nama</th><th>Qty</th><th>Harga</th><th>Diskon</th><th>Subtotal</th></tr></thead>
            <tbody>${itemRows}</tbody>
        </table>
        <h6 class="fw-semibold mb-2">Pembayaran</h6>
        <table class="table table-sm table-bordered align-middle mb-0">
            <thead><tr><th>Metode</th><th>Jumlah</th><th>Ref No</th><th>Waktu</th></tr></thead>
            <tbody>${payRows}</tbody>
        </table>
    `;
}

registerMenu('sales', {
    idField: 'txId',
    colWidths: {
        // Atur lebar kolom Sales di sini bila diperlukan, mis.: txNumber: '210px'
    },
    buildParams(params) {
        const txNumber = document.getElementById('salesTxNumber').value.trim();
        const siteId = document.getElementById('salesSiteFilter').value;
        const terminalId = document.getElementById('salesTerminalFilter').value;
        const dates = state.salesRangePicker ? state.salesRangePicker.selectedDates : [];
        const fmtDate = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
        const dateFrom = dates[0] ? fmtDate(dates[0]) : '';
        const dateTo = dates[1] ? fmtDate(dates[1]) : dateFrom;
        const txstatusId = document.getElementById('salesStatusFilter').value;
        if (txNumber) params.set('txNumber', txNumber);
        if (siteId) params.set('siteId', siteId);
        if (terminalId) params.set('terminalId', terminalId);
        if (dateFrom) params.set('dateFrom', dateFrom);
        if (dateTo) params.set('dateTo', dateTo);
        if (txstatusId) params.set('txstatusId', txstatusId);
    },
    renderActions(row, idx) {
        return `<td><button class="btn btn-outline-info btn-sm view-sales-btn" data-idx="${idx}" title="Lihat Detail"><i class="bi bi-eye me-1"></i>View</button></td>`;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-sales-btn').forEach(btn => {
            btn.addEventListener('click', () => showSalesDetail(rows[Number(btn.dataset.idx)]));
        });
    },
    initEvents() {
        state.salesRangePicker = typeof flatpickr !== 'undefined'
            ? flatpickr('#salesDateRange', { mode: 'range', dateFormat: 'Y-m-d' })
            : null;

        document.getElementById('salesSearchBtn').addEventListener('click', () => {
            resetTabPage('sales');
            loadTab('sales');
        });
        document.querySelectorAll('.sales-date-preset').forEach(btn => {
            btn.addEventListener('click', () => {
                const now = new Date();
                let from = new Date(now);
                if (btn.dataset.preset === '7d') {
                    from.setDate(from.getDate() - 6);
                } else if (btn.dataset.preset === 'month') {
                    from = new Date(now.getFullYear(), now.getMonth(), 1);
                }
                if (state.salesRangePicker) state.salesRangePicker.setDate([from, now], true);
                resetTabPage('sales');
                loadTab('sales');
            });
        });
        document.getElementById('salesSiteFilter').addEventListener('change', e => {
            loadSalesTerminals(e.target.value);
        });
        document.getElementById('salesTxNumber').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('sales');
                loadTab('sales');
            }
        });
        document.getElementById('salesResetBtn').addEventListener('click', () => {
            document.getElementById('salesTxNumber').value = '';
            document.getElementById('salesSiteFilter').value = '';
            loadSalesTerminals('');
            if (state.salesRangePicker) state.salesRangePicker.clear();
            document.getElementById('salesStatusFilter').value = '';
            resetTabPage('sales');
            loadTab('sales');
        });
    }
});
