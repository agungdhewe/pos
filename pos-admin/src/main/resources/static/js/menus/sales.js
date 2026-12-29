import { loadSalesTerminals } from '../core/cache.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { renderList, renderTemplate } from '../core/template.js';

export async function showSalesDetail(tx) {
    document.getElementById('skuDetailTitle').textContent = `Detail Transaksi — ${tx.txNumber}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { items: [], payments: [] };
    try {
        const res = await fetch(`/api/admin/sales/${tx.txId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const itemRowsHtml = renderList(
        'sales',
        'item-row',
        detail.items || [],
        i => ({
            skuCode: i.skuCode,
            skuName: i.skuName,
            hasPartner: Boolean(i.partnerId || i.partnerName),
            partnerText: i.partnerName || (i.partnerId ? `Partner #${i.partnerId}` : '-'),
            qty: i.qty,
            sellpriceText: Number(i.sellprice).toLocaleString('id-ID'),
            promoDiscountText: Number(i.promoDiscount).toLocaleString('id-ID'),
            subtotalText: Number(i.subtotal).toLocaleString('id-ID')
        }),
        'item-empty'
    );

    const paymentRowsHtml = renderList(
        'sales',
        'payment-row',
        detail.payments || [],
        p => ({
            paymentMethodName: p.paymentMethodName,
            amountText: Number(p.amount).toLocaleString('id-ID'),
            referenceNo: p.referenceNo ?? '-',
            paidAtText: p.paidAt ? p.paidAt.replace('T', ' ').slice(0, 19) : '-'
        }),
        'payment-empty'
    );

    body.innerHTML = renderTemplate('sales', 'detail', {
        siteCode: tx.siteCode,
        terminalCode: tx.terminalCode,
        cashierName: tx.cashierName,
        statusBadge: formatCell('txstatusCode', tx.txstatusCode),
        txDateText: tx.txDate ? tx.txDate.replace('T', ' ').slice(0, 19) : '-',
        grossAmountText: Number(tx.grossAmount).toLocaleString('id-ID'),
        netAmountText: Number(tx.netAmount).toLocaleString('id-ID'),
        itemRowsHtml,
        paymentRowsHtml
    });
}

registerMenu('sales', {
    title: 'Sales (Transaksi)',
    url: '/api/admin/sales',
    cols: ['txNumber', 'siteCode', 'terminalCode', 'cashierName', 'txDate', 'txstatusCode', 'netAmount'],
    paginatedLabel: 'Transaksi',
    filterBarId: 'salesFilterBar',
    idField: 'txId',
    colWidths: {},
    formatCell(col, val, row) {
        if (col === 'txNumber' && row) {
            return renderTemplate('sales', 'col-txNumber', {
                txId: row.txId,
                txNumber: val || '-'
            });
        }
        return undefined;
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
    bindActions(container, rows) {
        container.querySelectorAll('.view-sales-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.txId) === Number(link.dataset.txId));
                if (target) showSalesDetail(target);
            });
        });
    },
    initEvents() {
        const searchBtn = document.getElementById('salesSearchBtn');
        if (!searchBtn) return;

        state.salesRangePicker = typeof flatpickr !== 'undefined'
            ? flatpickr('#salesDateRange', { mode: 'range', dateFormat: 'Y-m-d' })
            : null;

        searchBtn.addEventListener('click', () => {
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
