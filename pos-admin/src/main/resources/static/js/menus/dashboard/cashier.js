import { formatCell } from '../../core/format.js';
import { renderList, renderTemplate } from '../../core/template.js';

const TPL = 'dashboard/cashier';

export const cashierDashboard = {
    templateKey: TPL,
    render(d, { fmtInt }) {
        const recentShiftRowsHtml = renderList(
            TPL,
            'shift-row',
            d.myRecentShifts || [],
            sh => ({
                shiftId: sh.shiftId,
                siteCode: sh.siteCode,
                terminalCode: sh.terminalCode,
                openedAtText: sh.openedAt ? sh.openedAt.replace('T', ' ').slice(0, 16) : '-',
                closedAtText: sh.closedAt ? sh.closedAt.replace('T', ' ').slice(0, 16) : '-',
                openingCashText: fmtInt(sh.openingCash),
                totalSalesText: fmtInt(sh.totalSales),
                statusBadge: formatCell('shiftStatus', sh.shiftStatus)
            }),
            'shift-empty'
        );

        return renderTemplate(TPL, 'view', {
            fullName: d.fullName || d.username || 'Kasir',
            username: d.username || '-',
            myTodaySalesAmount: fmtInt(d.myTodaySalesAmount),
            myTodayTxCount: fmtInt(d.myTodayTxCount),
            myTodaySalesQty: fmtInt(d.myTodaySalesQty),
            myOpenShiftsCount: fmtInt(d.myOpenShiftsCount),
            recentShiftRowsHtml
        });
    }
};
