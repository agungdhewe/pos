import { registerMenu } from '../core/registry.js';

registerMenu('sitePrice', {
    title: 'Harga per Site',
    url: '/api/admin/branch-prices',
    cols: ['siteCode', 'skuCode', 'skuName', 'sellprice', 'disctype', 'discvalue', 'effectiveFrom', 'effectiveTo'],
    paginatedLabel: 'Harga per Site'
});
