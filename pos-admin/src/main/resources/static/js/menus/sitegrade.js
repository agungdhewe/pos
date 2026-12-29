import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';

export async function showSitegradeDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Site Grade — Grade ${row.sitegradeName}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail grade site...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { ...row, sites: [] };
    try {
        const res = await fetch(`/api/admin/sitegrades/${row.sitegradeId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const sites = detail.sites || [];
    const siteRowsHtml = renderList(
        'sitegrade',
        'site-row',
        sites,
        s => ({
            siteId: s.siteId,
            siteCode: s.siteCode,
            siteName: s.siteName,
            typeBadge: formatCell('sitetypeLabel', null, s),
            terminalCountText: Number(s.terminalCount ?? 0).toLocaleString('id-ID'),
            statusBadge: formatCell('isActive', s.isActive)
        }),
        'site-empty'
    );

    body.innerHTML = renderTemplate('sitegrade', 'detail', {
        sitegradeId: detail.sitegradeId,
        gradeBadge: formatCell('sitegradeLabel', null, detail),
        siteCount: sites.length,
        siteRowsHtml
    });
    renderStandardDetailEditFooter('sitegrade', row, () => showSitegradeDetail(row));
}

registerMenu('sitegrade', {
    title: 'Site Grade',
    url: '/api/admin/sitegrades',
    cols: ['sitegradeId', 'sitegradeName', 'totalSites'],
    editable: true,
    paginatedLabel: 'Site Grade',
    filterBarId: 'sitegradeFilterBar',
    idField: 'sitegradeId',
    modalTitle: 'Site Grade',
    formatCell(col, val, row) {
        if (col === 'sitegradeName' && row) {
            return renderTemplate('sitegrade', 'col-sitegradeName', { sitegradeId: row.sitegradeId, sitegradeName: val || '-' });
        }
        return undefined;
    },
    buildParams(params) {
        const q = document.getElementById('sitegradeSearchInput')?.value.trim() || '';
        if (q) params.set('q', q);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-sitegrade-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.sitegradeId) === Number(link.dataset.sgId));
                if (target) showSitegradeDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        body.innerHTML = renderTemplate('sitegrade', 'form', {
            isEdit,
            sitegradeId: row?.sitegradeId ?? ''
        });
        if (row) {
            fillForm(body, { sitegradeName: row.sitegradeName ?? '' });
        }
    },
    buildPayload(payload, _form, isEdit) {
        payload.sitegradeId = isEdit && payload.sitegradeId ? Number(payload.sitegradeId) : null;
        delete payload.isActive;
    },
    describeForDelete(row) {
        return `Site Grade: ${row.sitegradeName} (#${row.sitegradeId})`;
    },
    initEvents() {
        const searchBtn = document.getElementById('sitegradeSearchBtn');
        if (!searchBtn) return;
        searchBtn.addEventListener('click', () => {
            resetTabPage('sitegrade');
            loadTab('sitegrade');
        });
        document.getElementById('sitegradeSearchInput').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('sitegrade');
                loadTab('sitegrade');
            }
        });
        document.getElementById('sitegradeResetBtn').addEventListener('click', () => {
            document.getElementById('sitegradeSearchInput').value = '';
            resetTabPage('sitegrade');
            loadTab('sitegrade');
        });
    }
});
