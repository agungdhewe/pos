import { loadShiftTerminals } from '../core/cache.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { renderList, renderTemplate } from '../core/template.js';

export async function showShiftDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Shift #${row.shiftId} — ${row.siteCode} / ${row.terminalCode}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail shift...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { ...row, paymentBreakdown: [], transactions: [] };
    try {
        const res = await fetch(`/api/admin/shifts/${row.shiftId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const pmRowsHtml = renderList(
        'shift',
        'pm-row',
        detail.paymentBreakdown || [],
        pm => ({
            paymentmethodCode: pm.paymentmethodCode,
            paymentmethodName: pm.paymentmethodName,
            txCountText: Number(pm.txCount ?? 0).toLocaleString('id-ID'),
            totalAmountText: Number(pm.totalAmount ?? 0).toLocaleString('id-ID')
        }),
        'pm-empty'
    );

    const txRowsHtml = renderList(
        'shift',
        'tx-row',
        detail.transactions || [],
        tx => ({
            txNumber: tx.txNumber,
            txDateText: tx.txDate ? tx.txDate.replace('T', ' ').slice(0, 19) : '-',
            customerName: tx.customerName || 'Walk-in',
            statusBadge: formatCell('txstatusCode', tx.txstatusCode),
            netAmountText: Number(tx.netAmount ?? 0).toLocaleString('id-ID')
        }),
        'tx-empty'
    );

    const nonCash = detail.nonCashSales != null
        ? Number(detail.nonCashSales)
        : Number(detail.totalSales ?? 0) - Number(detail.cashSales ?? 0);
    const expected = detail.expectedCash != null
        ? Number(detail.expectedCash)
        : Number(detail.openingCash ?? 0) + Number(detail.cashSales ?? 0);

    body.innerHTML = renderTemplate('shift', 'detail', {
        shiftId: detail.shiftId,
        statusBadge: formatCell('shiftStatus', detail.shiftStatus),
        cashierName: detail.cashierName,
        cashierUsername: detail.cashierUsername || '-',
        siteText: detail.siteName ? `${detail.siteCode} — ${detail.siteName}` : detail.siteCode,
        terminalText: detail.terminalName ? `${detail.terminalCode} — ${detail.terminalName}` : detail.terminalCode,
        openedAtText: detail.openedAt ? detail.openedAt.replace('T', ' ').slice(0, 19) : '-',
        closedAtText: detail.closedAt ? detail.closedAt.replace('T', ' ').slice(0, 19) : 'Masih Buka (OPEN)',
        txCountText: Number(detail.txCount ?? 0).toLocaleString('id-ID'),
        openingCashText: Number(detail.openingCash ?? 0).toLocaleString('id-ID'),
        cashSalesText: Number(detail.cashSales ?? 0).toLocaleString('id-ID'),
        nonCashSalesText: nonCash.toLocaleString('id-ID'),
        expectedCashText: expected.toLocaleString('id-ID'),
        closingCashText: detail.closingCash != null ? `Rp ${Number(detail.closingCash).toLocaleString('id-ID')}` : 'Belum ditutup',
        varianceBadge: formatCell('variance', detail.variance, detail),
        pmRowsHtml,
        txRowsHtml
    });
}

registerMenu('shift', {
    title: 'Shift Kasir',
    url: '/api/admin/shifts',
    cols: ['rowNumber', 'siteCode', 'terminalCode', 'cashierName', 'openedAt', 'closedAt', 'openingCash', 'totalSales', 'closingCash', 'variance', 'shiftStatus'],
    paginatedLabel: 'Shift',
    filterBarId: 'shiftFilterBar',
    idField: 'shiftId',
    formatCell(col, val, row) {
        if (col === 'shiftId' && row) {
            return renderTemplate('shift', 'col-shiftId', { shiftId: val });
        }
        return undefined;
    },
    buildParams(params) {
        const q = document.getElementById('shiftSearch')?.value.trim() || '';
        const siteId = document.getElementById('shiftSiteFilter')?.value || '';
        const terminalId = document.getElementById('shiftTerminalFilter')?.value || '';
        const shiftStatus = document.getElementById('shiftStatusFilter')?.value || '';
        const dates = state.shiftRangePicker ? state.shiftRangePicker.selectedDates : [];
        const fmtDate = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
        const dateFrom = dates[0] ? fmtDate(dates[0]) : '';
        const dateTo = dates[1] ? fmtDate(dates[1]) : dateFrom;
        if (q) params.set('q', q);
        if (siteId) params.set('siteId', siteId);
        if (terminalId) params.set('terminalId', terminalId);
        if (shiftStatus) params.set('shiftStatus', shiftStatus);
        if (dateFrom) params.set('dateFrom', dateFrom);
        if (dateTo) params.set('dateTo', dateTo);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-shift-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.shiftId) === Number(link.dataset.shiftId));
                if (target) showShiftDetail(target);
            });
        });
    },
    initEvents() {
        const searchBtn = document.getElementById('shiftSearchBtn');
        if (!searchBtn) return;

        state.shiftRangePicker = typeof flatpickr !== 'undefined'
            ? flatpickr('#shiftDateRange', { mode: 'range', dateFormat: 'Y-m-d' })
            : null;

        searchBtn.addEventListener('click', () => {
            resetTabPage('shift');
            loadTab('shift');
        });
        document.querySelectorAll('.shift-date-preset').forEach(btn => {
            btn.addEventListener('click', () => {
                const now = new Date();
                let from = new Date(now);
                if (btn.dataset.preset === '7d') {
                    from.setDate(from.getDate() - 6);
                } else if (btn.dataset.preset === 'month') {
                    from = new Date(now.getFullYear(), now.getMonth(), 1);
                }
                if (state.shiftRangePicker) state.shiftRangePicker.setDate([from, now], true);
                resetTabPage('shift');
                loadTab('shift');
            });
        });
        document.getElementById('shiftSiteFilter').addEventListener('change', e => {
            loadShiftTerminals(e.target.value);
            resetTabPage('shift');
            loadTab('shift');
        });
        document.getElementById('shiftTerminalFilter').addEventListener('change', () => {
            resetTabPage('shift');
            loadTab('shift');
        });
        document.getElementById('shiftStatusFilter').addEventListener('change', () => {
            resetTabPage('shift');
            loadTab('shift');
        });
        document.getElementById('shiftSearch').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('shift');
                loadTab('shift');
            }
        });
        document.getElementById('shiftResetBtn').addEventListener('click', () => {
            document.getElementById('shiftSearch').value = '';
            document.getElementById('shiftSiteFilter').value = '';
            loadShiftTerminals('');
            if (state.shiftRangePicker) state.shiftRangePicker.clear();
            document.getElementById('shiftStatusFilter').value = '';
            resetTabPage('shift');
            loadTab('shift');
        });
    }
});
