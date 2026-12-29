import { refreshSpSiteFilterDropdown } from '../core/cache.js';
import { renderStandardDetailEditFooter } from '../core/crud.js';
import { buildUnitSelectOptions, formatCell, populatePartnerSelectEl } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';

export function showSalespersonDetail(sp) {
    document.getElementById('skuDetailTitle').textContent = `Detail Salesperson — ${sp.salespersonCode}`;
    const fmtTs = ts => (ts ? ts.replace('T', ' ').slice(0, 19) : '-');
    const unitBadgesHtml = (sp.units || []).length
        ? renderList('salesperson', 'unit-badge', sp.units)
        : '-';

    document.getElementById('skuDetailBody').innerHTML = renderTemplate('salesperson', 'detail', {
        salespersonId: sp.salespersonId,
        salespersonCode: sp.salespersonCode,
        salespersonName: sp.salespersonName,
        siteText: sp.siteCode ? `${sp.siteCode} — ${sp.siteName}` : sp.siteId,
        partnerText: sp.partnerName || (sp.partnerId ? `Partner #${sp.partnerId}` : 'Internal (Tanpa Partner)'),
        unitBadgesHtml,
        statusBadge: formatCell('isActive', sp.isActive),
        syncVersion: sp.syncVersion ?? 1,
        updatedAtText: fmtTs(sp.updatedAt),
        totalTxCountText: Number(sp.totalTxCount ?? 0).toLocaleString('id-ID'),
        totalSalesAmountText: Number(sp.totalSalesAmount ?? 0).toLocaleString('id-ID')
    });
    renderStandardDetailEditFooter('salesperson', sp, () => showSalespersonDetail(sp));
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();
}

registerMenu('salesperson', {
    title: 'Sales Person (SPG)',
    url: '/api/admin/salespersons',
    cols: ['salespersonId', 'salespersonCode', 'salespersonName', 'siteLabel', 'partnerLabel', 'managedUnits', 'totalTxCount', 'totalSalesAmount', 'isActive'],
    editable: true,
    paginatedLabel: 'Salesperson',
    filterBarId: 'salespersonFilterBar',
    idField: 'salespersonId',
    modalTitle: 'Salesperson',
    formatCell(col, val, row) {
        if (col === 'salespersonName' && row) {
            return renderTemplate('salesperson', 'col-salespersonName', { salespersonId: row.salespersonId, salespersonName: val || '-' });
        }
        return undefined;
    },
    buildParams(params) {
        const q = document.getElementById('spSearch')?.value.trim() || '';
        const unitId = document.getElementById('spUnitFilter')?.value || '';
        const siteId = document.getElementById('spSiteFilter')?.value || '';
        const partnerId = document.getElementById('spPartnerFilter')?.value || '';
        const isActive = document.getElementById('spActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (siteId) params.set('siteId', siteId);
        if (partnerId) params.set('partnerId', partnerId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-sp-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.salespersonId) === Number(link.dataset.spId));
                if (target) showSalespersonDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        const initialSite = state.allSitesCache.find(s => s.siteId === row?.siteId) || state.allSitesCache[0];
        const initialUnitId = row?.unitIds?.[0] ?? initialSite?.unitIds?.[0] ?? state.allUnitsCache[0]?.unitId;

        body.innerHTML = renderTemplate('salesperson', 'form', {
            isEdit,
            salespersonId: row?.salespersonId ?? '',
            unitOptionsHtml: buildUnitSelectOptions(initialUnitId)
        });

        const uSel = document.getElementById('crudSpUnitSelect');
        const sSel = document.getElementById('crudSpSiteSelect');
        const pSel = document.getElementById('crudSpPartnerSelect');
        populatePartnerSelectEl(pSel, row?.partnerId, '-- Internal / Tanpa Partner --');

        const syncSpSites = preferredSiteId => {
            const uid = uSel.value ? Number(uSel.value) : null;
            const list = state.allSitesCache.filter(s => !uid || (s.unitIds || []).includes(uid));
            if (list.length) {
                sSel.replaceChildren(
                    ...list.map(s => new Option(`${s.siteCode} — ${s.siteName}`, String(s.siteId), false, s.siteId === preferredSiteId))
                );
            } else {
                sSel.replaceChildren(new Option('-- Belum ada Site di Unit ini --', ''));
            }
        };
        uSel.addEventListener('change', () => syncSpSites(null));
        syncSpSites(row?.siteId ?? initialSite?.siteId);

        if (row) {
            fillForm(body, {
                salespersonCode: row.salespersonCode ?? '',
                salespersonName: row.salespersonName ?? '',
                siteId: row.siteId ?? initialSite?.siteId ?? '',
                partnerId: row.partnerId ?? '',
                isActive: row.isActive !== false
            });
        }
    },
    buildPayload(payload, _form, isEdit) {
        payload.salespersonId = isEdit && payload.salespersonId ? Number(payload.salespersonId) : null;
        payload.siteId = Number(payload.siteId);
        payload.partnerId = payload.partnerId ? Number(payload.partnerId) : null;
    },
    describeForDelete(row) {
        return `Salesperson: ${row.salespersonCode} — ${row.salespersonName} (#${row.salespersonId})`;
    },
    initEvents() {
        const spSearchBtnEl = document.getElementById('spSearchBtn');
        if (!spSearchBtnEl) return;
        spSearchBtnEl.addEventListener('click', () => {
            resetTabPage('salesperson');
            loadTab('salesperson');
        });
        document.getElementById('spUnitFilter').addEventListener('change', () => {
            refreshSpSiteFilterDropdown();
            resetTabPage('salesperson');
            loadTab('salesperson');
        });
        document.getElementById('spSiteFilter').addEventListener('change', () => {
            resetTabPage('salesperson');
            loadTab('salesperson');
        });
        document.getElementById('spPartnerFilter').addEventListener('change', () => {
            resetTabPage('salesperson');
            loadTab('salesperson');
        });
        document.getElementById('spActiveFilter').addEventListener('change', () => {
            resetTabPage('salesperson');
            loadTab('salesperson');
        });
        document.getElementById('spSearch').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('salesperson');
                loadTab('salesperson');
            }
        });
        document.getElementById('spResetBtn').addEventListener('click', () => {
            document.getElementById('spSearch').value = '';
            document.getElementById('spUnitFilter').value = '';
            refreshSpSiteFilterDropdown();
            document.getElementById('spSiteFilter').value = '';
            const partnerEl = document.getElementById('spPartnerFilter');
            if (partnerEl) {
                partnerEl.value = (state.userRoleCode === 'PARTNER' && state.userPartnerId != null)
                    ? String(state.userPartnerId)
                    : '';
            }
            document.getElementById('spActiveFilter').value = '';
            resetTabPage('salesperson');
            loadTab('salesperson');
        });
    }
});
