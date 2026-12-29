import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';

export async function showPartnerDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Partner — ${row.partnerName}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail partner...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = {
        ...row,
        activeSkus: row.totalSkus ?? 0,
        brands: [],
        users: [],
        salespersons: []
    };
    try {
        const res = await fetch(`/api/admin/partners/${row.partnerId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const brands = detail.brands || [];
    const users = detail.users || [];
    const salespersons = detail.salespersons || [];

    const brandRowsHtml = renderList(
        'partner',
        'brand-row',
        brands,
        b => ({
            brandId: b.brandId,
            brandCode: b.brandCode,
            brandName: b.brandName,
            unitCode: b.unitCode,
            skuCountText: Number(b.skuCount ?? 0).toLocaleString('id-ID'),
            statusBadge: formatCell('isActive', b.isActive)
        }),
        'brand-empty'
    );

    const userRowsHtml = renderList(
        'partner',
        'user-row',
        users,
        u => ({
            username: u.username,
            fullName: u.fullName,
            statusBadge: formatCell('isActive', u.isActive)
        }),
        'user-empty'
    );

    const spRowsHtml = renderList(
        'partner',
        'sp-row',
        salespersons,
        sp => ({
            salespersonCode: sp.salespersonCode,
            salespersonName: sp.salespersonName,
            siteCode: sp.siteCode,
            statusBadge: formatCell('isActive', sp.isActive)
        }),
        'sp-empty'
    );

    body.innerHTML = renderTemplate('partner', 'detail', {
        partnerId: detail.partnerId,
        partnerName: detail.partnerName,
        statusBadge: formatCell('isActive', detail.isActive),
        totalBrandsText: Number(detail.totalBrands ?? brands.length).toLocaleString('id-ID'),
        totalSkusText: Number(detail.totalSkus ?? 0).toLocaleString('id-ID'),
        activeSkusText: Number(detail.activeSkus ?? 0).toLocaleString('id-ID'),
        totalPromosText: Number(detail.totalPromos ?? 0).toLocaleString('id-ID'),
        totalUsersText: Number(detail.totalUsers ?? users.length).toLocaleString('id-ID'),
        totalSalespersonsText: Number(detail.totalSalespersons ?? salespersons.length).toLocaleString('id-ID'),
        brandCount: brands.length,
        userCount: users.length,
        spCount: salespersons.length,
        brandRowsHtml,
        userRowsHtml,
        spRowsHtml
    });
    renderStandardDetailEditFooter('partner', row, () => showPartnerDetail(row));
}

registerMenu('partner', {
    title: 'Partner',
    url: '/api/admin/partners',
    cols: ['partnerId', 'partnerName', 'totalBrands', 'totalSkus', 'totalPromos', 'totalSalespersons', 'totalUsers', 'isActive'],
    editable: true,
    paginatedLabel: 'Partner',
    filterBarId: 'partnerFilterBar',
    idField: 'partnerId',
    modalTitle: 'Partner',
    formatCell(col, val, row) {
        if (col === 'partnerName' && row) {
            return renderTemplate('partner', 'col-partnerName', { partnerId: row.partnerId, partnerName: val || '-' });
        }
        return undefined;
    },
    buildParams(params) {
        const q = document.getElementById('partnerSearchInput')?.value.trim() || '';
        const isActive = document.getElementById('partnerActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-partner-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.partnerId) === Number(link.dataset.partnerId));
                if (target) showPartnerDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        body.innerHTML = renderTemplate('partner', 'form', {
            isEdit,
            partnerId: row?.partnerId ?? ''
        });
        if (row) {
            fillForm(body, {
                partnerName: row.partnerName ?? '',
                isActive: row.isActive !== false
            });
        }
    },
    buildPayload(payload, _form, isEdit) {
        payload.partnerId = isEdit && payload.partnerId ? Number(payload.partnerId) : null;
    },
    describeForDelete(row) {
        return `Partner: ${row.partnerName} (#${row.partnerId})`;
    },
    initEvents() {
        const searchBtn = document.getElementById('partnerSearchBtn');
        if (!searchBtn) return;
        searchBtn.addEventListener('click', () => {
            resetTabPage('partner');
            loadTab('partner');
        });
        document.getElementById('partnerActiveFilter').addEventListener('change', () => {
            resetTabPage('partner');
            loadTab('partner');
        });
        document.getElementById('partnerSearchInput').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('partner');
                loadTab('partner');
            }
        });
        document.getElementById('partnerResetBtn').addEventListener('click', () => {
            document.getElementById('partnerSearchInput').value = '';
            document.getElementById('partnerActiveFilter').value = '';
            resetTabPage('partner');
            loadTab('partner');
        });
    }
});
