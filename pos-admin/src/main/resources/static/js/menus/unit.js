import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';

export async function showUnitDetail(unitRow) {
    document.getElementById('skuDetailTitle').textContent = `Detail Unit Bisnis — ${unitRow.unitCode}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail unit...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let u = { ...unitRow, sites: [], brands: [], totalPromos: 0 };
    try {
        const res = await fetch(`/api/admin/units/${unitRow.unitId}`);
        if (res.ok) u = await res.json();
    } catch (_) {}

    const fmtTs = ts => (ts ? ts.replace('T', ' ').slice(0, 19) : '-');
    const sites = u.sites || [];
    const brands = u.brands || [];

    const siteRowsHtml = renderList(
        'unit',
        'site-row',
        sites,
        st => {
            const bList = st.unitBrandsInSite || [];
            const brandScopeHtml = st.allUnitBrands
                ? renderTemplate('unit', 'brand-scope-all', {
                    title: bList.join(', ') || 'Semua Brand Unit',
                    count: bList.length
                })
                : renderList('unit', 'brand-scope-item', bList, code => ({ code }), 'brand-scope-empty');

            return {
                siteId: st.siteId,
                siteCode: st.siteCode,
                siteName: st.siteName,
                brandScopeHtml,
                terminalCountText: Number(st.terminalCount ?? 0).toLocaleString('id-ID'),
                statusBadge: formatCell('isActive', st.isActive)
            };
        },
        'site-empty'
    );

    const brandRowsHtml = renderList(
        'unit',
        'brand-row',
        brands,
        b => ({
            brandId: b.brandId,
            brandCode: b.brandCode,
            brandName: b.brandName,
            totalSkusText: Number(b.totalSkus ?? 0).toLocaleString('id-ID'),
            statusBadge: formatCell('isActive', b.isActive)
        }),
        'brand-empty'
    );

    body.innerHTML = renderTemplate('unit', 'detail', {
        unitId: u.unitId,
        unitCode: u.unitCode,
        unitName: u.unitName,
        statusBadge: formatCell('isActive', u.isActive),
        description: u.description || '',
        updatedAtText: fmtTs(u.updatedAt),
        syncVersion: u.syncVersion ?? 1,
        totalSitesText: Number(u.totalSites ?? sites.length).toLocaleString('id-ID'),
        totalBrandsText: Number(u.totalBrands ?? brands.length).toLocaleString('id-ID'),
        totalUsersText: Number(u.totalUsers ?? 0).toLocaleString('id-ID'),
        totalPromosText: Number(u.totalPromos ?? 0).toLocaleString('id-ID'),
        siteCount: sites.length,
        brandCount: brands.length,
        siteRowsHtml,
        brandRowsHtml
    });
    renderStandardDetailEditFooter('unit', unitRow, () => showUnitDetail(unitRow));
}

registerMenu('unit', {
    title: 'Unit Bisnis',
    url: '/api/admin/units',
    cols: ['rowNumber', 'unitInfo', 'totalBrands', 'totalSites', 'totalUsers', 'isActive'],
    editable: true,
    paginatedLabel: 'Unit',
    idField: 'unitId',
    modalTitle: 'Unit Bisnis',
    formatCell(col, val, row) {
        if (col === 'unitInfo' && row) {
            return renderTemplate('unit', 'col-unitInfo', {
                unitId: row.unitId,
                unitCode: row.unitCode || '-',
                unitName: row.unitName || '-',
                description: row.description || ''
            });
        }
        return undefined;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-unit-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.unitId) === Number(link.dataset.unitId));
                if (target) showUnitDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        body.innerHTML = renderTemplate('unit', 'form', { isEdit });
        if (row) {
            fillForm(body, {
                unitId: row.unitId ?? '',
                unitCode: row.unitCode ?? '',
                unitName: row.unitName ?? '',
                description: row.description ?? '',
                isActive: row.isActive !== false
            });
        }
    },
    buildPayload(payload) {
        payload.unitId = payload.unitId ? Number(payload.unitId) : null;
    },
    describeForDelete(row) {
        return `Unit Bisnis: ${row.unitCode} — ${row.unitName} (#${row.unitId})`;
    }
});
