import { formatCell } from '../../core/format.js';
import { renderList, renderTemplate } from '../../core/template.js';

const TPL = 'dashboard/supervisor';

export const supervisorDashboard = {
    templateKey: TPL,
    render(d, { fmtInt, canAccessTab }) {
        const siteCodes = Array.isArray(d.managedSiteCodes) ? d.managedSiteCodes : [];
        const siteBadgesHtml = siteCodes.length > 0
            ? renderList(TPL, 'site-badge', siteCodes, code => ({ siteCode: code }))
            : renderTemplate(TPL, 'site-badge-all', {});

        const openShiftRowsHtml = renderList(
            TPL,
            'shift-row',
            d.openShifts || [],
            sh => ({
                siteCode: sh.siteCode,
                terminalCode: sh.terminalCode,
                cashierName: sh.cashierName,
                openedAtText: sh.openedAt ? sh.openedAt.replace('T', ' ').slice(11, 16) : '-',
                openingCashText: fmtInt(sh.openingCash),
                currentSalesText: fmtInt(sh.currentSales)
            }),
            'shift-empty'
        );

        const voidReturnRowsHtml = renderList(
            TPL,
            'alert-row',
            d.recentVoidReturns || [],
            tx => ({
                txNumber: tx.txNumber,
                siteCode: tx.siteCode,
                txDateText: tx.txDate ? tx.txDate.replace('T', ' ').slice(0, 16) : '-',
                statusBadge: formatCell('txstatusCode', tx.txstatusCode),
                cashierName: tx.cashierName,
                voidReason: tx.voidReason || '-',
                netAmountText: fmtInt(tx.netAmount)
            }),
            'alert-empty'
        );

        return renderTemplate(TPL, 'view', {
            fullName: d.fullName || d.username || 'Supervisor',
            siteBadgesHtml,
            todaySalesAmount: fmtInt(d.todaySalesAmount),
            todayTxCount: fmtInt(d.todayTxCount),
            todaySalesQty: fmtInt(d.todaySalesQty),
            openShiftsCount: fmtInt(d.openShiftsCount),
            onlineTerminals: fmtInt(d.onlineTerminals),
            offlineTerminals: fmtInt(d.offlineTerminals),
            todayVoidCount: fmtInt(d.todayVoidCount),
            todayReturnCount: fmtInt(d.todayReturnCount),
            canOpenShift: canAccessTab('shift'),
            canOpenTerminal: canAccessTab('terminal'),
            canOpenSales: canAccessTab('sales'),
            openShiftRowsHtml,
            voidReturnRowsHtml
        });
    }
};
