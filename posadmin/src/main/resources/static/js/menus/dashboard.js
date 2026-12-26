import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { renderList, renderTemplate } from '../core/template.js';

registerMenu('dashboard', {
    renderCustom(content, d) {
        const cards = [
            { label: 'Unit Bisnis', val: d.totalUnits ?? 0, tab: 'unit', color: 'dark', icon: 'bi-diagram-3' },
            { label: 'Partner', val: d.totalPartners ?? 0, tab: 'partner', color: 'warning', icon: 'bi-briefcase' },
            { label: 'Brand', val: d.totalBrands ?? 0, tab: 'brand', color: 'danger', icon: 'bi-award' },
            { label: 'Master SKU', val: d.totalSkus ?? 0, tab: 'sku', color: 'primary', icon: 'bi-box-seam' },
            { label: 'Site', val: d.totalSites ?? 0, tab: 'site', color: 'success', icon: 'bi-shop' },
            { label: 'Terminal', val: d.totalTerminals ?? 0, tab: 'terminal', color: 'info', icon: 'bi-pc-display' },
            { label: 'Pengguna', val: d.totalUsers ?? 0, tab: 'user', color: 'warning', icon: 'bi-people' },
            { label: 'Salesperson', val: d.totalSalespersons ?? 0, tab: 'salesperson', color: 'primary', icon: 'bi-person-badge' },
            { label: 'Promo', val: d.totalPromos ?? 0, tab: 'promo', color: 'secondary', icon: 'bi-tags' }
        ];

        content.innerHTML = renderTemplate('dashboard', 'view', {
            todaySalesAmount: Number(d.todaySalesAmount ?? 0).toLocaleString('id-ID'),
            todayTxCount: Number(d.todayTxCount ?? 0).toLocaleString('id-ID'),
            todaySalesQty: Number(d.todaySalesQty ?? 0).toLocaleString('id-ID'),
            onlineTerminals: d.onlineTerminals ?? 0,
            offlineTerminals: d.offlineTerminals ?? 0,
            cardsHtml: renderList('dashboard', 'card', cards)
        });

        content.querySelectorAll('.dash-nav').forEach(b => {
            b.addEventListener('click', () => loadTab(b.dataset.tab));
        });
    }
});
