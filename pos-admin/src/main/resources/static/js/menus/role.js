import { loadRoles } from '../core/cache.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { renderTemplate } from '../core/template.js';
import { showNotice } from '../core/ui.js';

function openRolePermModal(row) {
    const modalEl = document.getElementById('rolePermModal');
    const titleEl = document.getElementById('rolePermTitle');
    const bodyEl = document.getElementById('rolePermBody');
    const formEl = document.getElementById('rolePermForm');
    if (!modalEl || !bodyEl || !formEl) return;

    const isSystemAdmin = String(row.roleCode || '').toUpperCase() === 'ADMIN';
    titleEl.textContent = `Edit Akses Role — ${row.roleCode} (${row.roleName})`;

    bodyEl.innerHTML = renderTemplate('role', 'perm-body', {
        roleId: row.roleId,
        roleCode: row.roleCode,
        roleName: row.roleName,
        allowWebLogin: isSystemAdmin ? true : Boolean(row.allowWebLogin),
        allowViewItemCost: isSystemAdmin ? true : Boolean(row.allowViewItemCost)
    });

    const webLoginChk = document.getElementById('roleAllowWebLoginChk');
    const viewCostChk = document.getElementById('roleAllowViewItemCostChk');
    const submitBtn = formEl.querySelector('button[type="submit"]');

    if (isSystemAdmin) {
        if (webLoginChk) webLoginChk.disabled = true;
        if (viewCostChk) viewCostChk.disabled = true;
        if (submitBtn) submitBtn.classList.add('d-none');
    } else {
        if (submitBtn) submitBtn.classList.remove('d-none');
    }

    formEl.onsubmit = async ev => {
        ev.preventDefault();
        if (isSystemAdmin) return;
        const payload = {
            allowWebLogin: Boolean(document.getElementById('roleAllowWebLoginChk')?.checked),
            allowViewItemCost: Boolean(document.getElementById('roleAllowViewItemCostChk')?.checked)
        };
        const res = await fetch(`/api/admin/roles/${row.roleId}/permissions`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const msg = await res.text();
            showNotice(`Gagal menyimpan akses role: ${msg || ('HTTP ' + res.status)}`, 'danger');
            return;
        }
        bootstrap.Modal.getOrCreateInstance(modalEl).hide();
        showNotice(`Hak akses role ${row.roleCode} berhasil disimpan.`, 'success');
        await loadRoles();
        await loadTab('role');
    };

    bootstrap.Modal.getOrCreateInstance(modalEl).show();
}

registerMenu('role', {
    title: 'Role',
    url: '/api/admin/roles',
    cols: ['roleId', 'roleCode', 'roleName', 'allowWebLogin', 'allowViewItemCost', 'roleMenusSummary'],
    paginatedLabel: 'Role',
    idField: 'roleId',
    bindActions(container, rows) {
        container.querySelectorAll('.edit-role-perm-btn').forEach(btn => {
            btn.addEventListener('click', () => openRolePermModal(rows[Number(btn.dataset.idx)]));
        });
    }
});
