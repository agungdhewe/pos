import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';

export async function showGroupDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Group — ${row.groName}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail group...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { ...row, categories: [] };
    try {
        const res = await fetch(`/api/admin/groups/${row.groId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const categories = detail.categories || [];
    const categoryRowsHtml = renderList(
        'group',
        'category-row',
        categories,
        c => ({
            ctgId: c.ctgId,
            ctgCode: c.ctgCode,
            ctgName: c.ctgName,
            totalSkusText: Number(c.totalSkus ?? 0).toLocaleString('id-ID'),
            statusBadge: formatCell('isActive', c.isActive)
        }),
        'category-empty'
    );

    body.innerHTML = renderTemplate('group', 'detail', {
        groId: detail.groId,
        groName: detail.groName,
        groDescr: detail.groDescr || '-',
        categoryCount: categories.length,
        categoryRowsHtml
    });
}

registerMenu('group', {
    idField: 'groId',
    modalTitle: 'Group Produk',
    buildParams(params) {
        const q = document.getElementById('groupSearchInput')?.value.trim() || '';
        if (q) params.set('q', q);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-group-btn').forEach(btn => {
            btn.addEventListener('click', () => showGroupDetail(rows[Number(btn.dataset.idx)]));
        });
    },
    renderForm(body, row, isEdit) {
        body.innerHTML = renderTemplate('group', 'form', {
            isEdit,
            groId: row?.groId ?? ''
        });
        if (row) {
            fillForm(body, {
                groName: row.groName ?? '',
                groDescr: row.groDescr ?? ''
            });
        }
    },
    buildPayload(payload, _form, isEdit) {
        payload.groId = isEdit && payload.groId ? Number(payload.groId) : null;
        payload.groDescr = payload.groDescr && payload.groDescr.trim() ? payload.groDescr.trim() : null;
        delete payload.isActive;
    },
    describeForDelete(row) {
        return `Group: ${row.groName} (#${row.groId})`;
    },
    initEvents() {
        const searchBtn = document.getElementById('groupSearchBtn');
        if (!searchBtn) return;
        searchBtn.addEventListener('click', () => {
            resetTabPage('group');
            loadTab('group');
        });
        document.getElementById('groupSearchInput')?.addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('group');
                loadTab('group');
            }
        });
        document.getElementById('groupResetBtn')?.addEventListener('click', () => {
            document.getElementById('groupSearchInput').value = '';
            resetTabPage('group');
            loadTab('group');
        });
    }
});
