import { renderList, renderTemplate } from '../../core/template.js';

const TPL = 'dashboard/manager';

export const managerDashboard = {
    templateKey: TPL,
    render(d, { fmtInt, canAccessTab }) {
        const topSiteRowsHtml = renderList(
            TPL,
            'site-row',
            d.topSites || [],
            (s, idx) => ({
                rank: idx + 1,
                siteCode: s.siteCode,
                siteName: s.siteName,
                txCountText: fmtInt(s.txCount),
                salesAmountText: fmtInt(s.salesAmount)
            }),
            'site-empty'
        );

        const paymentMixRowsHtml = renderList(
            TPL,
            'pm-row',
            d.paymentMix || [],
            pm => ({
                paymentmethodCode: pm.paymentmethodCode,
                paymentmethodName: pm.paymentmethodName,
                txCountText: fmtInt(pm.txCount),
                totalAmountText: fmtInt(pm.totalAmount)
            }),
            'pm-empty'
        );

        const quickLinks = [
            { label: 'Transaksi Sales', val: fmtInt(d.monthTxCount), tab: 'sales', color: 'success', icon: 'bi-receipt' },
            { label: 'Harga per Site', val: fmtInt(d.scopedSitesCount), tab: 'sitePrice', color: 'warning', icon: 'bi-cash-coin' },
            { label: 'Promo Item', val: fmtInt(d.runningPromosCount), tab: 'promoitem', color: 'danger', icon: 'bi-tags' },
            { label: 'Laporan & CSV', val: 'Analitik', tab: 'report', color: 'primary', icon: 'bi-bar-chart-line' }
        ]
            .filter(c => canAccessTab(c.tab))
            .map(c => ({ ...c, canNavigate: true }));

        return renderTemplate(TPL, 'view', {
            fullName: d.fullName || d.username || 'Manager',
            scopedUnitsCount: fmtInt(d.scopedUnitsCount),
            scopedSitesCount: fmtInt(d.scopedSitesCount),
            todaySalesAmount: fmtInt(d.todaySalesAmount),
            todayTxCount: fmtInt(d.todayTxCount),
            todaySalesQty: fmtInt(d.todaySalesQty),
            monthSalesAmount: fmtInt(d.monthSalesAmount),
            monthTxCount: fmtInt(d.monthTxCount),
            avgBasketSize: fmtInt(d.avgBasketSize),
            runningPromosCount: fmtInt(d.runningPromosCount),
            pendingPromosCount: fmtInt(d.pendingPromosCount),
            canOpenPromo: canAccessTab('promoitem'),
            canOpenReport: canAccessTab('report'),
            topSiteRowsHtml,
            paymentMixRowsHtml,
            cardsHtml: renderList('dashboard', 'quick-card', quickLinks)
        });
    }
};
