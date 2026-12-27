import { loadRoles } from '../core/cache.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { renderList, renderTemplate } from '../core/template.js';
import { showNotice } from '../core/ui.js';

function getAllSidebarMenus() {
    return Array.from(document.querySelectorAll('#adminTabs .nav-link')).map(btn => ({
        menuKey: btn.dataset.tab,
        menuLabel: btn.textContent.trim()
    }));
}

function openRolePermModal(row) {
    const modalEl = document.getElementById('rolePermModal');
    const titleEl = document.getElementById('rolePermTitle');
    const bodyEl = document.getElementById('rolePermBody');
    const formEl = document.getElementById('rolePermForm');
    if (!modalEl || !bodyEl || !formEl) return;

    const isSystemAdmin = String(row.roleCode || '').toUpperCase() === 'ADMIN';
    titleEl.textContent = `Edit Menu & Akses — ${row.roleCode} (${row.roleName})`;
    const allMenus = getAllSidebarMenus();
    const selectedSet = isSystemAdmin
        ? new Set(allMenus.map(m => m.menuKey))
        : new Set(Array.isArray(row.menuKeys) ? row.menuKeys : []);

    const menuItemsHtml = renderList('role', 'menu-check-item', allMenus, m => ({
        menuKey: m.menuKey,
        menuLabel: m.menuLabel,
        checked: selectedSet.has(m.menuKey)
    }));

    bodyEl.innerHTML = renderTemplate('role', 'perm-body', {
        roleId: row.roleId,
        roleCode: row.roleCode,
        roleName: row.roleName,
        allowWebLogin: isSystemAdmin ? true : Boolean(row.allowWebLogin),
        allowViewItemCost: isSystemAdmin ? true : Boolean(row.allowViewItemCost),
        selectedCount: selectedSet.size,
        menuItemsHtml
    });

    const webLoginChk = document.getElementById('roleAllowWebLoginChk');
    const viewCostChk = document.getElementById('roleAllowViewItemCostChk');
    const selectAllBtn = document.getElementById('roleMenuSelectAllBtn');
    const clearAllBtn = document.getElementById('roleMenuClearAllBtn');
    const submitBtn = formEl.querySelector('button[type="submit"]');

    if (isSystemAdmin) {
        if (webLoginChk) webLoginChk.disabled = true;
        if (viewCostChk) viewCostChk.disabled = true;
        bodyEl.querySelectorAll('.role-menu-chk').forEach(chk => { chk.disabled = true; });
        if (selectAllBtn) selectAllBtn.classList.add('d-none');
        if (clearAllBtn) clearAllBtn.classList.add('d-none');
        if (submitBtn) submitBtn.classList.add('d-none');
    } else {
        if (submitBtn) submitBtn.classList.remove('d-none');
    }

    const updateCountBadge = () => {
        const badgeEl = document.getElementById('roleMenuSelectedCountBadge');
        if (badgeEl) {
            badgeEl.textContent = String(bodyEl.querySelectorAll('.role-menu-chk:checked').length);
        }
    };

    bodyEl.querySelectorAll('.role-menu-chk').forEach(chk => {
        chk.addEventListener('change', updateCountBadge);
    });

    document.getElementById('roleMenuSelectAllBtn')?.addEventListener('click', () => {
        bodyEl.querySelectorAll('.role-menu-chk').forEach(chk => { chk.checked = true; });
        updateCountBadge();
    });
    document.getElementById('roleMenuClearAllBtn')?.addEventListener('click', () => {
        bodyEl.querySelectorAll('.role-menu-chk').forEach(chk => { chk.checked = false; });
        updateCountBadge();
    });

    formEl.onsubmit = async ev => {
        ev.preventDefault();
        if (isSystemAdmin) return;
        const menuKeys = Array.from(bodyEl.querySelectorAll('.role-menu-chk:checked')).map(c => c.value);
        const payload = {
            allowWebLogin: Boolean(document.getElementById('roleAllowWebLoginChk')?.checked),
            allowViewItemCost: Boolean(document.getElementById('roleAllowViewItemCostChk')?.checked),
            menuKeys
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
        showNotice(`Menu & akses role ${row.roleCode} berhasil disimpan.`, 'success');
        await loadRoles();
        await loadTab('role');
    };

    bootstrap.Modal.getOrCreateInstance(modalEl).show();
}

registerMenu('role', {
    idField: 'roleId',
    bindActions(container, rows) {
        container.querySelectorAll('.edit-role-perm-btn').forEach(btn => {
            btn.addEventListener('click', () => openRolePermModal(rows[Number(btn.dataset.idx)]));
        });
    }
});
