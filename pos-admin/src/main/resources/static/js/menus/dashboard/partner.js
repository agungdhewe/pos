import { renderList, renderTemplate } from '../../core/template.js';

const TPL = 'dashboard/partner';

export const partnerDashboard = {
    templateKey: TPL,
    render(d, { fmtInt, canAccessTab }) {
        const topSkuRowsHtml = renderList(
            TPL,
            'sku-row',
            d.topPartnerSkus || [],
            sk => ({
                skuCode: sk.skuCode,
                skuName: sk.skuName,
                totalQtyText: fmtInt(sk.totalQty),
                totalSubtotalText: fmtInt(sk.totalSubtotal)
            }),
            'sku-empty'
        );

        const siteSalesRowsHtml = renderList(
            TPL,
            'site-row',
            d.partnerSiteSales || [],
            s => ({
                siteCode: s.siteCode,
                siteName: s.siteName,
                txCountText: fmtInt(s.txCount),
                salesAmountText: fmtInt(s.salesAmount)
            }),
            'site-empty'
        );

        return renderTemplate(TPL, 'view', {
            fullName: d.fullName || d.username || 'Partner',
            partnerTitle: d.partnerName || (d.partnerId ? `Partner #${d.partnerId}` : 'Partner Konsinyasi'),
            partnerTodayAmount: fmtInt(d.partnerTodayAmount),
            partnerTodayTxCount: fmtInt(d.partnerTodayTxCount),
            partnerTodayQty: fmtInt(d.partnerTodayQty),
            partnerMonthAmount: fmtInt(d.partnerMonthAmount),
            partnerMonthTxCount: fmtInt(d.partnerMonthTxCount),
            partnerMonthQty: fmtInt(d.partnerMonthQty),
            partnerBrandsCount: fmtInt(d.partnerBrandsCount),
            partnerActiveSkusCount: fmtInt(d.partnerActiveSkusCount),
            partnerRunningPromosCount: fmtInt(d.partnerRunningPromosCount),
            partnerSalespersonsCount: fmtInt(d.partnerSalespersonsCount),
            canOpenSku: canAccessTab('sku'),
            canOpenPromo: canAccessTab('promoitem'),
            topSkuRowsHtml,
            siteSalesRowsHtml
        });
    }
};
