import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage } from '../core/state.js';
import { fillForm, renderTemplate } from '../core/template.js';

async function fetchGroupsList() {
    try {
        const res = await fetch('/api/admin/groups');
        if (res.ok) return await res.json();
    } catch (_) {}
    return [];
}

async function refreshCategoryGroupFilter() {
    const sel = document.getElementById('categoryGroupFilter');
    if (!sel) return;
    const prev = sel.value;
    const groups = await fetchGroupsList();
    sel.replaceChildren(
        new Option('Semua Group', ''),
        ...groups.map(g => new Option(g.groName, String(g.groId)))
    );
    if (prev && groups.some(g => String(g.groId) === prev)) sel.value = prev;
}

export async function showCategoryDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Category — ${row.ctgCode}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail category...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let d = row;
    try {
        const res = await fetch(`/api/admin/categories/${row.ctgId}`);
        if (res.ok) d = await res.json();
    } catch (_) {}

    body.innerHTML = renderTemplate('category', 'detail', {
        ctgId: d.ctgId,
        ctgCode: d.ctgCode,
        ctgName: d.ctgName,
        groName: d.groName || '-',
        ctgDescr: d.ctgDescr || '-',
        totalSkusText: Number(d.totalSkus ?? 0).toLocaleString('id-ID'),
        statusBadge: formatCell('isActive', d.isActive)
    });
    renderStandardDetailEditFooter('category', d, () => showCategoryDetail(row));
}

registerMenu('category', {
    title: 'Category Produk',
    url: '/api/admin/categories',
    cols: ['rowNumber', 'categoryInfo', 'groName', 'totalSkus', 'isActive'],
    editable: true,
    paginatedLabel: 'Category',
    filterBarId: 'categoryFilterBar',
    idField: 'ctgId',
    modalTitle: 'Category Produk',
    formatCell(col, val, row) {
        if (col === 'categoryInfo' && row) {
            return renderTemplate('category', 'col-categoryInfo', {
                ctgId: row.ctgId,
                ctgCode: row.ctgCode || '-',
                ctgName: row.ctgName || '-',
                ctgDescr: row.ctgDescr || ''
            });
        }
        return undefined;
    },
    buildParams(params) {
        const q = document.getElementById('categorySearchInput')?.value.trim() || '';
        const groId = document.getElementById('categoryGroupFilter')?.value || '';
        const isActive = document.getElementById('categoryActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (groId) params.set('groId', groId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-category-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.ctgId) === Number(link.dataset.ctgId));
                if (target) showCategoryDetail(target);
            });
        });
    },
    async renderForm(body, row, isEdit) {
        const groups = await fetchGroupsList();
        body.innerHTML = renderTemplate('category', 'form', {
            isEdit,
            ctgId: row?.ctgId ?? ''
        });
        const groSel = document.getElementById('crudCategoryGroupSelect');
        if (groSel) {
            groSel.replaceChildren(
                new Option('-- Pilih Group --', ''),
                ...groups.map(g => new Option(g.groName, String(g.groId), false, Number(row?.groId) === Number(g.groId)))
            );
        }
        if (row) {
            fillForm(body, {
                ctgCode: row.ctgCode ?? '',
                ctgName: row.ctgName ?? '',
                ctgDescr: row.ctgDescr ?? '',
                groId: row.groId ?? '',
                isActive: row.isActive !== false
            });
        }
    },
    buildPayload(payload, _form, isEdit) {
        payload.ctgId = isEdit && payload.ctgId ? Number(payload.ctgId) : null;
        payload.ctgCode = (payload.ctgCode || '').trim().toUpperCase();
        payload.groId = payload.groId ? Number(payload.groId) : null;
        payload.ctgDescr = payload.ctgDescr && payload.ctgDescr.trim() ? payload.ctgDescr.trim() : null;
    },
    describeForDelete(row) {
        return `Category: ${row.ctgCode} — ${row.ctgName} (#${row.ctgId})`;
    },
    initEvents() {
        refreshCategoryGroupFilter();
        const searchBtn = document.getElementById('categorySearchBtn');
        if (!searchBtn) return;
        searchBtn.addEventListener('click', () => {
            resetTabPage('category');
            loadTab('category');
        });
        document.getElementById('categoryGroupFilter')?.addEventListener('change', () => {
            resetTabPage('category');
            loadTab('category');
        });
        document.getElementById('categoryActiveFilter')?.addEventListener('change', () => {
            resetTabPage('category');
            loadTab('category');
        });
        document.getElementById('categorySearchInput')?.addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('category');
                loadTab('category');
            }
        });
        document.getElementById('categoryResetBtn')?.addEventListener('click', () => {
            document.getElementById('categorySearchInput').value = '';
            document.getElementById('categoryGroupFilter').value = '';
            document.getElementById('categoryActiveFilter').value = '';
            resetTabPage('category');
            loadTab('category');
        });
    }
});
