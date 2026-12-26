import { formatCell } from '../../core/format.js';
import { renderList, renderTemplate } from '../../core/template.js';

const TPL = 'dashboard/admin';

export const adminDashboard = {
    templateKey: TPL,
    render(d, { fmtInt, canAccessTab }) {
        const terminalRowsHtml = renderList(
            TPL,
            'terminal-row',
            d.attentionTerminals || [],
            t => ({
                terminalCode: t.terminalCode,
                terminalName: t.terminalName,
                siteCode: t.siteCode,
                posVersionText: t.posVersion || '-',
                lastSyncBadge: formatCell('lastSyncAt', t.lastSyncAt, { isActive: true }),
                onlineBadge: formatCell('online', t.online)
            }),
            'terminal-empty'
        );

        const auditRowsHtml = renderList(
            TPL,
            'audit-row',
            d.recentAudits || [],
            a => ({
                action: a.action,
                siteCode: a.siteCode,
                terminalCode: a.terminalCode,
                username: a.username,
                reason: a.reason || '-',
                createdAtText: a.createdAt ? a.createdAt.replace('T', ' ').slice(0, 16) : '-'
            }),
            'audit-empty'
        );

        const cards = [
            { label: 'Unit Bisnis', val: fmtInt(d.totalUnits), tab: 'unit', color: 'dark', icon: 'bi-diagram-3' },
            { label: 'Partner', val: fmtInt(d.totalPartners), tab: 'partner', color: 'warning', icon: 'bi-briefcase' },
            { label: 'Brand', val: fmtInt(d.totalBrands), tab: 'brand', color: 'danger', icon: 'bi-award' },
            { label: 'Master SKU', val: fmtInt(d.totalSkus), tab: 'sku', color: 'primary', icon: 'bi-box-seam' },
            { label: 'Cabang (Site)', val: fmtInt(d.totalSites), tab: 'site', color: 'success', icon: 'bi-shop' },
            { label: 'Payment Method', val: fmtInt(d.totalPaymentMethods), tab: 'paymentmethod', color: 'info', icon: 'bi-credit-card-2-front' },
            { label: 'BIN Set', val: fmtInt(d.totalBinsets), tab: 'binset', color: 'primary', icon: 'bi-credit-card-2-back' },
            { label: 'Device (EDC/QRIS)', val: fmtInt(d.totalDevices), tab: 'device', color: 'secondary', icon: 'bi-hdd-network' },
            { label: 'Pengguna (User)', val: fmtInt(d.totalUsers), tab: 'user', color: 'warning', icon: 'bi-people' },
            { label: 'Salesperson', val: fmtInt(d.totalSalespersons), tab: 'salesperson', color: 'primary', icon: 'bi-person-badge' },
            { label: 'Customer', val: fmtInt(d.totalCustomers), tab: 'customer', color: 'success', icon: 'bi-person-vcard' },
            { label: 'Promo Item', val: fmtInt(d.totalPromos), tab: 'promoitem', color: 'danger', icon: 'bi-tags' }
        ].map(c => ({ ...c, canNavigate: canAccessTab(c.tab) }));

        return renderTemplate(TPL, 'view', {
            fullName: d.fullName || d.username || 'Administrator',
            todaySalesAmount: fmtInt(d.todaySalesAmount),
            todayTxCount: fmtInt(d.todayTxCount),
            todaySalesQty: fmtInt(d.todaySalesQty),
            totalTerminals: fmtInt(d.totalTerminals),
            onlineTerminals: fmtInt(d.onlineTerminals),
            offlineTerminals: fmtInt(d.offlineTerminals),
            openShiftsCount: fmtInt(d.openShiftsCount),
            todayClosedShiftsCount: fmtInt(d.todayClosedShiftsCount),
            todayVoidReturnCount: fmtInt(d.todayVoidReturnCount),
            terminalRowsHtml,
            auditRowsHtml,
            cardsHtml: renderList('dashboard', 'quick-card', cards)
        });
    }
};
