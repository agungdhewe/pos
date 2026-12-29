import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';

export async function showSitetypeDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Site Type — ${row.sitetypeName}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail tipe site...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { ...row, sites: [] };
    try {
        const res = await fetch(`/api/admin/sitetypes/${row.sitetypeId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const sites = detail.sites || [];
    const siteRowsHtml = renderList(
        'sitetype',
        'site-row',
        sites,
        s => ({
            siteId: s.siteId,
            siteCode: s.siteCode,
            siteName: s.siteName,
            gradeBadge: formatCell('sitegradeLabel', null, s),
            terminalCountText: Number(s.terminalCount ?? 0).toLocaleString('id-ID'),
            statusBadge: formatCell('isActive', s.isActive)
        }),
        'site-empty'
    );

    body.innerHTML = renderTemplate('sitetype', 'detail', {
        sitetypeId: detail.sitetypeId,
        sitetypeName: detail.sitetypeName,
        siteCount: sites.length,
        siteRowsHtml
    });
    renderStandardDetailEditFooter('sitetype', row, () => showSitetypeDetail(row));
}

registerMenu('sitetype', {
    title: 'Site Type',
    url: '/api/admin/sitetypes',
    cols: ['sitetypeId', 'sitetypeName', 'totalSites'],
    editable: true,
    paginatedLabel: 'Site Type',
    filterBarId: 'sitetypeFilterBar',
    idField: 'sitetypeId',
    modalTitle: 'Site Type',
    formatCell(col, val, row) {
        if (col === 'sitetypeName' && row) {
            return renderTemplate('sitetype', 'col-sitetypeName', { sitetypeId: row.sitetypeId, sitetypeName: val || '-' });
        }
        return undefined;
    },
    buildParams(params) {
        const q = document.getElementById('sitetypeSearchInput')?.value.trim() || '';
        if (q) params.set('q', q);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-sitetype-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.sitetypeId) === Number(link.dataset.stId));
                if (target) showSitetypeDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        body.innerHTML = renderTemplate('sitetype', 'form', {
            isEdit,
            sitetypeId: row?.sitetypeId ?? ''
        });
        if (row) {
            fillForm(body, { sitetypeName: row.sitetypeName ?? '' });
        }
    },
    buildPayload(payload, _form, isEdit) {
        payload.sitetypeId = isEdit && payload.sitetypeId ? Number(payload.sitetypeId) : null;
        delete payload.isActive;
    },
    describeForDelete(row) {
        return `Site Type: ${row.sitetypeName} (#${row.sitetypeId})`;
    },
    initEvents() {
        const searchBtn = document.getElementById('sitetypeSearchBtn');
        if (!searchBtn) return;
        searchBtn.addEventListener('click', () => {
            resetTabPage('sitetype');
            loadTab('sitetype');
        });
        document.getElementById('sitetypeSearchInput').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('sitetype');
                loadTab('sitetype');
            }
        });
        document.getElementById('sitetypeResetBtn').addEventListener('click', () => {
            document.getElementById('sitetypeSearchInput').value = '';
            resetTabPage('sitetype');
            loadTab('sitetype');
        });
    }
});
