import { formatNumberComma } from '../core/format.js';
import { getMenuHandler, registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { renderList, renderTemplate } from '../core/template.js';

function renderGroupCard(title, items) {
    const rowsHtml = renderList(
        'report',
        'group-row',
        items || [],
        i => ({
            label: i.label,
            txCount: i.txCount,
            totalAmount: formatNumberComma(i.totalAmount)
        }),
        'group-empty'
    );
    return renderTemplate('report', 'group-card', { title, rowsHtml });
}

registerMenu('report', {
    title: 'Laporan Penjualan & Shift',
    url: '/api/admin/reports/summary',
    renderCustom(content, r, url) {
        const shiftRowsHtml = renderList(
            'report',
            'shift-row',
            r.shifts || [],
            s => ({
                shiftId: s.shiftId,
                siteCode: s.siteCode,
                terminalCode: s.terminalCode,
                cashierName: s.cashierName,
                openedAt: s.openedAt ? s.openedAt.slice(0, 19) : '-',
                closedAt: s.closedAt ? s.closedAt.slice(0, 19) : '-',
                txCount: s.txCount ?? 0,
                totalSales: formatNumberComma(s.totalSales),
                openingCash: formatNumberComma(s.openingCash),
                closingCash: s.closingCash != null ? `Rp ${formatNumberComma(s.closingCash)}` : '-',
                hasVariance: s.variance != null && s.variance !== 0,
                variance: s.variance != null ? `Rp ${formatNumberComma(s.variance)}` : '-',
                isOpen: s.shiftStatus === 'OPEN',
                shiftStatus: s.shiftStatus
            }),
            'shift-empty'
        );

        const currentParams = new URLSearchParams(url.split('?')[1] || '');
        const dfVal = currentParams.get('dateFrom') || '';
        const dtVal = currentParams.get('dateTo') || '';
        const rangeVal = dfVal && dtVal ? `${dfVal} to ${dtVal}` : (dfVal || '');
        const exportParams = new URLSearchParams();
        if (dfVal) exportParams.set('dateFrom', dfVal);
        if (dtVal) exportParams.set('dateTo', dtVal);
        const exportUrl = '/api/admin/reports/sales/export' + (exportParams.toString() ? `?${exportParams.toString()}` : '');

        content.innerHTML = renderTemplate('report', 'view', {
            rangeVal,
            exportUrl,
            bySiteCard: renderGroupCard('Penjualan per Site', r.bySite),
            byCashierCard: renderGroupCard('Penjualan per Kasir', r.byCashier),
            byPaymentMethodCard: renderGroupCard('Metode Pembayaran', r.byPaymentMethod),
            shiftRowsHtml
        });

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
            getMenuHandler('report').url = '/api/admin/reports/summary' + (p.toString() ? `?${p.toString()}` : '');
            await loadTab('report');
        });

        document.getElementById('reportResetBtn').addEventListener('click', async () => {
            getMenuHandler('report').url = '/api/admin/reports/summary';
            await loadTab('report');
        });
    }
});
