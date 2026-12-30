import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage } from '../core/state.js';
import { fillForm, renderTemplate } from '../core/template.js';

export async function showSeasonDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Season — ${row.seaCode}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail season...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let d = row;
    try {
        const res = await fetch(`/api/admin/seasons/${row.seaId}`);
        if (res.ok) d = await res.json();
    } catch (_) {}

    body.innerHTML = renderTemplate('season', 'detail', {
        seaId: d.seaId,
        seaCode: d.seaCode,
        seaName: d.seaName,
        seaYear: d.seaYear,
        seagroup: d.seagroup,
        totalSkusText: Number(d.totalSkus ?? 0).toLocaleString('id-ID'),
        statusBadge: formatCell('isActive', d.isActive)
    });
    renderStandardDetailEditFooter('season', d, () => showSeasonDetail(row));
}

registerMenu('season', {
    title: 'Season Koleksi',
    url: '/api/admin/seasons',
    cols: ['rowNumber', 'seasonInfo', 'seaYear', 'seagroup', 'totalSkus', 'isActive'],
    editable: true,
    paginatedLabel: 'Season',
    filterBarId: 'seasonFilterBar',
    idField: 'seaId',
    modalTitle: 'Season Koleksi',
    buildParams(params) {
        const q = document.getElementById('seasonSearchInput')?.value.trim() || '';
        const seagroup = document.getElementById('seasonGroupFilter')?.value || '';
        const isActive = document.getElementById('seasonActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (seagroup) params.set('seagroup', seagroup);
        if (isActive !== '') params.set('isActive', isActive);
    },
    formatCell(col, val, row) {
        if (col === 'seasonInfo' && row) {
            return renderTemplate('season', 'col-seasonInfo', {
                seaId: row.seaId,
                seaCode: row.seaCode || '-',
                seaName: row.seaName || '-'
            });
        }
        return undefined;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-season-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.seaId) === Number(link.dataset.seaId));
                if (target) showSeasonDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        body.innerHTML = renderTemplate('season', 'form', {
            isEdit,
            seaId: row?.seaId ?? ''
        });
        const yearInp = document.getElementById('crudSeasonYearInput');
        const grpSel = document.getElementById('crudSeasonGroupSelect');
        const idInp = document.getElementById('crudSeasonIdInput');
        const codeInp = document.getElementById('crudSeasonCodeInput');

        const syncDerivedFields = () => {
            const yr = Number(yearInp?.value || 0);
            const grp = (grpSel?.value || 'SS').toUpperCase();
            if (yr >= 2000 && yr <= 2099) {
                const yy = yr % 100;
                const derivedId = (yy * 10) + (grp === 'SS' ? 1 : 2);
                const derivedCode = `${grp}${String(yy).padStart(2, '0')}`;
                if (idInp) idInp.value = String(derivedId);
                if (codeInp) codeInp.value = derivedCode;
            } else {
                if (idInp) idInp.value = '';
                if (codeInp) codeInp.value = '';
            }
        };

        if (row) {
            fillForm(body, {
                seaYear: row.seaYear ?? 2026,
                seagroup: row.seagroup ?? 'SS',
                seaId: row.seaId ?? '',
                seaCode: row.seaCode ?? '',
                seaName: row.seaName ?? '',
                isActive: row.isActive !== false
            });
        }
        yearInp?.addEventListener('input', syncDerivedFields);
        grpSel?.addEventListener('change', syncDerivedFields);
        syncDerivedFields();
    },
    buildPayload(payload, _form, isEdit) {
        const grp = (document.getElementById('crudSeasonGroupSelect')?.value || payload.seagroup || 'SS').toUpperCase();
        const yr = Number(payload.seaYear);
        payload.seaYear = yr;
        payload.seagroup = grp;
        payload.seaId = payload.seaId ? Number(payload.seaId) : null;
        payload.seaCode = payload.seaCode ? payload.seaCode.trim().toUpperCase() : null;
        payload.isEdit = Boolean(isEdit);
    },
    describeForDelete(row) {
        return `Season: ${row.seaCode} — ${row.seaName} (#${row.seaId})`;
    },
    initEvents() {
        const searchBtn = document.getElementById('seasonSearchBtn');
        if (!searchBtn) return;
        searchBtn.addEventListener('click', () => {
            resetTabPage('season');
            loadTab('season');
        });
        document.getElementById('seasonGroupFilter')?.addEventListener('change', () => {
            resetTabPage('season');
            loadTab('season');
        });
        document.getElementById('seasonActiveFilter')?.addEventListener('change', () => {
            resetTabPage('season');
            loadTab('season');
        });
        document.getElementById('seasonSearchInput')?.addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('season');
                loadTab('season');
            }
        });
        document.getElementById('seasonResetBtn')?.addEventListener('click', () => {
            document.getElementById('seasonSearchInput').value = '';
            document.getElementById('seasonGroupFilter').value = '';
            document.getElementById('seasonActiveFilter').value = '';
            resetTabPage('season');
            loadTab('season');
        });
    }
});
