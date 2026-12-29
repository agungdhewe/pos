import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { fillForm, renderTemplate } from '../core/template.js';

export function showTerminalDetail(t) {
    document.getElementById('skuDetailTitle').textContent = `Detail Terminal — ${t.terminalCode}`;
    document.getElementById('skuDetailBody').innerHTML = renderTemplate('terminal', 'detail', {
        terminalId: t.terminalId,
        terminalCode: t.terminalCode,
        siteId: t.siteId,
        terminalName: t.terminalName,
        onlineBadge: formatCell('online', t.online),
        statusBadge: formatCell('isActive', t.isActive),
        lastSyncAtText: t.lastSyncAt ? t.lastSyncAt.replace('T', ' ').slice(0, 19) : '-',
        posVersionText: t.posVersion ?? '-',
        todayTxCountText: Number(t.todayTxCount ?? 0).toLocaleString('id-ID'),
        todaySalesQtyText: Number(t.todaySalesQty ?? 0).toLocaleString('id-ID'),
        todaySalesAmountText: Number(t.todaySalesAmount ?? 0).toLocaleString('id-ID')
    });
    renderStandardDetailEditFooter('terminal', t, () => showTerminalDetail(t));
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();
}

registerMenu('terminal', {
    title: 'Terminal',
    url: '/api/admin/terminals',
    cols: ['terminalId', 'terminalCode', 'siteId', 'terminalName', 'online', 'lastSyncAt', 'isActive'],
    editable: true,
    paginatedLabel: 'Terminal',
    filterBarId: 'terminalFilterBar',
    idField: 'terminalId',
    modalTitle: 'Terminal',
    formatCell(col, val, row) {
        if (col === 'terminalName' && row) {
            return renderTemplate('terminal', 'col-terminalName', { terminalId: row.terminalId, terminalName: val || '-' });
        }
        return undefined;
    },
    buildParams(params) {
        const siteId = document.getElementById('siteFilter').value;
        const isActive = document.getElementById('terminalActiveFilter').value;
        if (siteId) params.set('siteId', siteId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-term-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.terminalId) === Number(link.dataset.termId));
                if (target) showTerminalDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        body.innerHTML = renderTemplate('terminal', 'form', { isEdit });
        const siteSel = document.getElementById('crudTerminalSiteSelect');
        siteSel.replaceChildren(
            ...state.allSitesCache.map(s => {
                const uCodes = (s.units || []).map(u => u.unitCode).join(', ');
                const label = `${s.siteCode} — ${s.siteName}${uCodes ? ` (${uCodes})` : ''}`;
                return new Option(label, String(s.siteId), false, s.siteId === row?.siteId);
            })
        );
        if (row) {
            fillForm(body, {
                terminalId: row.terminalId ?? '',
                terminalCode: row.terminalCode ?? '',
                siteId: row.siteId ?? '',
                terminalName: row.terminalName ?? '',
                isActive: row.isActive !== false
            });
        }
    },
    buildPayload(payload) {
        payload.terminalId = Number(payload.terminalId);
        payload.siteId = Number(payload.siteId);
    },
    describeForDelete(row) {
        return `Terminal: ${row.terminalCode} — ${row.terminalName} (#${row.terminalId})`;
    },
    initEvents() {
        const siteFilterEl = document.getElementById('siteFilter');
        if (!siteFilterEl) return;
        siteFilterEl.addEventListener('change', () => {
            resetTabPage('terminal');
            loadTab('terminal');
        });
        document.getElementById('terminalActiveFilter').addEventListener('change', () => {
            resetTabPage('terminal');
            loadTab('terminal');
        });
    }
});
