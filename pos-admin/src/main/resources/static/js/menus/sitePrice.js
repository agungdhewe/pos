import { formatNumberComma } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { renderTemplate } from '../core/template.js';
import { renderDetailFooterActions } from '../core/ui.js';

function showSitePriceDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Harga Site — ${row.siteCode} / ${row.skuCode}`;
    document.getElementById('skuDetailBody').innerHTML = renderTemplate('sitePrice', 'detail', {
        siteCode: row.siteCode || '-',
        skuCode: row.skuCode || '-',
        skuName: row.skuName || '-',
        sellpriceText: formatNumberComma(row.sellprice),
        disctype: row.disctype || 'NONE',
        discvalue: row.discvalue ?? 0,
        effectiveFromText: row.effectiveFrom ? String(row.effectiveFrom).replace('T', ' ').slice(0, 19) : '-',
        effectiveToText: row.effectiveTo ? String(row.effectiveTo).replace('T', ' ').slice(0, 19) : '-'
    });
    renderDetailFooterActions([]);
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();
}

registerMenu('sitePrice', {
    title: 'Harga per Site',
    url: '/api/admin/branch-prices',
    cols: ['siteCode', 'skuCode', 'skuName', 'sellprice', 'disctype', 'discvalue', 'effectiveFrom', 'effectiveTo'],
    paginatedLabel: 'Harga per Site',
    formatCell(col, val, row) {
        if (col === 'skuName' && row) {
            const key = `${row.siteId}_${row.skuId}_${row.effectiveFrom ?? ''}`;
            return renderTemplate('sitePrice', 'col-skuName', {
                idx: key,
                skuName: val || '-'
            });
        }
        return undefined;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-siteprice-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const row = rows.find(r => `${r.siteId}_${r.skuId}_${r.effectiveFrom ?? ''}` === link.dataset.idx);
                if (row) showSitePriceDetail(row);
            });
        });
    }
});
