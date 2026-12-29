import { loadMe, loadRoles } from '../core/cache.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { state } from '../core/state.js';
import { renderList, renderTemplate } from '../core/template.js';
import { showConfirmDialog, showNotice } from '../core/ui.js';

let activeSubTab = 'menus';
let cachedMenus = [];
let cachedGroups = [];

async function notifySidebarUpdated() {
    await loadMe();
    window.dispatchEvent(new CustomEvent('posadmin:menu-tree-updated'));
}

async function fetchMenusAndGroups() {
    if (!state.allRolesCache.length) await loadRoles();
    const [mRes, gRes] = await Promise.all([
        fetch('/api/admin/menus'),
        fetch('/api/admin/menu-groups')
    ]);
    if (!mRes.ok) throw new Error(`HTTP ${mRes.status}`);
    if (!gRes.ok) throw new Error(`HTTP ${gRes.status}`);
    cachedMenus = await mRes.json();
    cachedGroups = await gRes.json();
}

function openEditMenuModal(menu) {
    const modalEl = document.getElementById('menuItemModal');
    const formEl = document.getElementById('menuItemForm');
    if (!modalEl || !formEl || !menu) return;

    document.getElementById('menuItemModalTitle').textContent = `Edit Menu — ${menu.menuLabel}`;
    document.getElementById('menuItemIdInput').value = String(menu.menuId);
    document.getElementById('menuItemKeyInput').value = menu.menuKey || '';
    document.getElementById('menuItemLabelInput').value = menu.menuLabel || '';
    document.getElementById('menuItemIconInput').value = menu.iconClass || '';
    document.getElementById('menuItemSortInput').value = String(menu.sortOrder ?? 100);

    const groupSel = document.getElementById('menuItemGroupSelect');
    groupSel.replaceChildren(
        new Option('Pinned (Tanpa Kelompok — Paling Atas)', '', false, menu.groupId == null),
        ...cachedGroups.map(g => new Option(`${g.groupName} (${g.groupCode})`, String(g.groupId), false, Number(menu.groupId) === Number(g.groupId)))
    );

    const activeChk = document.getElementById('menuItemActiveChk');
    const mandatoryNote = document.getElementById('menuItemMandatoryNote');
    activeChk.checked = Boolean(menu.isActive);
    activeChk.disabled = Boolean(menu.isAdminMandatory);
    mandatoryNote?.classList.toggle('d-none', !menu.isAdminMandatory);

    const selectedRoleSet = new Set((menu.roleIds || []).map(Number));
    const rolesContainer = document.getElementById('menuItemRolesContainer');
    rolesContainer.innerHTML = renderList('menusidebar', 'role-check-item', state.allRolesCache, r => {
        const isAdminRole = String(r.roleCode || '').toUpperCase() === 'ADMIN';
        const mandatoryAdmin = Boolean(menu.isAdminMandatory) && isAdminRole;
        return {
            roleId: r.roleId,
            roleCode: r.roleCode,
            checked: mandatoryAdmin || selectedRoleSet.has(Number(r.roleId)),
            disabled: mandatoryAdmin,
            isMandatoryAdmin: mandatoryAdmin
        };
    });

    formEl.onsubmit = async ev => {
        ev.preventDefault();
        const roleIds = Array.from(rolesContainer.querySelectorAll('.menu-item-role-chk:checked'))
            .map(chk => Number(chk.value));
        const rawGroupId = groupSel.value;
        const payload = {
            menuLabel: document.getElementById('menuItemLabelInput').value.trim(),
            iconClass: document.getElementById('menuItemIconInput').value.trim(),
            groupId: rawGroupId ? Number(rawGroupId) : null,
            sortOrder: Number(document.getElementById('menuItemSortInput').value || 100),
            isActive: activeChk.checked,
            roleIds
        };

        const submitBtn = document.getElementById('menuItemSubmitBtn');
        submitBtn.disabled = true;
        try {
            const res = await fetch(`/api/admin/menus/${menu.menuId}`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            if (!res.ok) {
                showNotice((await res.text()) || `HTTP ${res.status}`, 'danger');
                return;
            }
            bootstrap.Modal.getOrCreateInstance(modalEl).hide();
            showNotice(`Menu "${payload.menuLabel}" berhasil diperbarui.`, 'success');
            await notifySidebarUpdated();
            await loadTab('menusidebar');
        } finally {
            submitBtn.disabled = false;
        }
    };

    bootstrap.Modal.getOrCreateInstance(modalEl).show();
}

function openGroupModal(group = null) {
    const modalEl = document.getElementById('menuGroupModal');
    const formEl = document.getElementById('menuGroupForm');
    if (!modalEl || !formEl) return;

    const isEdit = Boolean(group);
    document.getElementById('menuGroupModalTitle').textContent = isEdit ? `Edit Kelompok — ${group.groupName}` : 'Tambah Kelompok Menu';
    document.getElementById('menuGroupIdInput').value = isEdit ? String(group.groupId) : '';
    document.getElementById('menuGroupCodeInput').value = isEdit ? (group.groupCode || '') : '';
    document.getElementById('menuGroupNameInput').value = isEdit ? (group.groupName || '') : '';
    document.getElementById('menuGroupIconInput').value = isEdit ? (group.iconClass || '') : 'bi-folder';
    document.getElementById('menuGroupSortInput').value = isEdit ? String(group.sortOrder ?? 100) : '100';
    document.getElementById('menuGroupCollapsibleChk').checked = isEdit ? Boolean(group.isCollapsible) : true;
    document.getElementById('menuGroupExpandedChk').checked = isEdit ? Boolean(group.defaultExpanded) : false;
    document.getElementById('menuGroupActiveChk').checked = isEdit ? Boolean(group.isActive) : true;

    formEl.onsubmit = async ev => {
        ev.preventDefault();
        const rawId = document.getElementById('menuGroupIdInput').value;
        const payload = {
            groupId: rawId ? Number(rawId) : null,
            groupCode: document.getElementById('menuGroupCodeInput').value.trim().toUpperCase(),
            groupName: document.getElementById('menuGroupNameInput').value.trim(),
            iconClass: document.getElementById('menuGroupIconInput').value.trim(),
            sortOrder: Number(document.getElementById('menuGroupSortInput').value || 100),
            isCollapsible: document.getElementById('menuGroupCollapsibleChk').checked,
            defaultExpanded: document.getElementById('menuGroupExpandedChk').checked,
            isActive: document.getElementById('menuGroupActiveChk').checked
        };
        const submitBtn = document.getElementById('menuGroupSubmitBtn');
        submitBtn.disabled = true;
        try {
            const res = await fetch('/api/admin/menu-groups', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            if (!res.ok) {
                showNotice((await res.text()) || `HTTP ${res.status}`, 'danger');
                return;
            }
            bootstrap.Modal.getOrCreateInstance(modalEl).hide();
            showNotice(`Kelompok "${payload.groupName}" berhasil disimpan.`, 'success');
            await notifySidebarUpdated();
            await loadTab('menusidebar');
        } finally {
            submitBtn.disabled = false;
        }
    };

    bootstrap.Modal.getOrCreateInstance(modalEl).show();
}

async function moveMenuOrder(menuId, direction) {
    const idx = cachedMenus.findIndex(m => Number(m.menuId) === Number(menuId));
    if (idx < 0) return;
    const target = cachedMenus[idx];
    const siblings = cachedMenus.filter(m => (m.groupId ?? null) === (target.groupId ?? null));
    const sibIdx = siblings.findIndex(m => Number(m.menuId) === Number(menuId));
    const swapIdx = direction === 'up' ? sibIdx - 1 : sibIdx + 1;
    if (swapIdx < 0 || swapIdx >= siblings.length) return;

    const reordered = [...siblings];
    const [removed] = reordered.splice(sibIdx, 1);
    reordered.splice(swapIdx, 0, removed);

    const items = reordered.map((m, i) => ({
        menuId: m.menuId,
        groupId: m.groupId ?? null,
        sortOrder: (i + 1) * 10
    }));

    const res = await fetch('/api/admin/menus/reorder', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ items })
    });
    if (!res.ok) {
        showNotice((await res.text()) || `HTTP ${res.status}`, 'danger');
        return;
    }
    showNotice('Urutan menu berhasil diperbarui.', 'success');
    await notifySidebarUpdated();
    await loadTab('menusidebar');
}

registerMenu('menusidebar', {
    title: 'Menu Sidebar',
    url: '/api/admin/menus',
    async renderCustom(content) {
        await fetchMenusAndGroups();

        const groupSiblingsMap = new Map();
        cachedMenus.forEach(m => {
            const key = m.groupId == null ? 'PINNED' : String(m.groupId);
            if (!groupSiblingsMap.has(key)) groupSiblingsMap.set(key, []);
            groupSiblingsMap.get(key).push(m.menuId);
        });

        const roleCodeMap = new Map(state.allRolesCache.map(r => [Number(r.roleId), r.roleCode]));

        const menuRowsHtml = renderList(
            'menusidebar',
            'menu-row',
            cachedMenus,
            m => {
                const key = m.groupId == null ? 'PINNED' : String(m.groupId);
                const sibs = groupSiblingsMap.get(key) || [];
                const pos = sibs.indexOf(m.menuId);
                const roleObjs = (m.roleIds || []).map(rid => ({ roleCode: roleCodeMap.get(Number(rid)) || `#${rid}` }));
                return {
                    menuId: m.menuId,
                    menuKey: m.menuKey,
                    menuLabel: m.menuLabel,
                    iconClass: m.iconClass || 'bi-circle',
                    groupName: m.groupName || '',
                    sortOrder: m.sortOrder ?? 100,
                    isAdminMandatory: Boolean(m.isAdminMandatory),
                    statusBadge: formatCell('isActive', m.isActive),
                    rolesHtml: renderList('menusidebar', 'menu-role-badge', roleObjs),
                    isAdmin: state.isAdmin,
                    isFirstInGroup: pos <= 0,
                    isLastInGroup: pos < 0 || pos >= sibs.length - 1
                };
            },
            'menu-empty'
        );

        const groupRowsHtml = renderList(
            'menusidebar',
            'group-row',
            cachedGroups,
            g => ({
                groupId: g.groupId,
                groupCode: g.groupCode,
                groupName: g.groupName,
                iconClass: g.iconClass || '',
                sortOrder: g.sortOrder ?? 100,
                collapsibleBadge: formatCell('allowWebLogin', g.isCollapsible),
                expandedBadge: formatCell('allowWebLogin', g.defaultExpanded),
                menuCount: g.menuCount ?? 0,
                statusBadge: formatCell('isActive', g.isActive),
                isAdmin: state.isAdmin
            }),
            'group-empty'
        );

        content.innerHTML = renderTemplate('menusidebar', 'view', {
            isMenusTab: activeSubTab === 'menus',
            isGroupsTab: activeSubTab === 'groups',
            isAdmin: state.isAdmin,
            menuRowsHtml,
            groupRowsHtml
        });

        document.getElementById('menuTabItemsBtn')?.addEventListener('click', () => {
            activeSubTab = 'menus';
            loadTab('menusidebar');
        });
        document.getElementById('menuTabGroupsBtn')?.addEventListener('click', () => {
            activeSubTab = 'groups';
            loadTab('menusidebar');
        });
        document.getElementById('menuGroupAddBtn')?.addEventListener('click', () => openGroupModal(null));

        content.querySelectorAll('.edit-menu-item-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const m = cachedMenus.find(x => Number(x.menuId) === Number(btn.dataset.id));
                openEditMenuModal(m);
            });
        });
        content.querySelectorAll('.menu-move-up-btn').forEach(btn => {
            btn.addEventListener('click', () => moveMenuOrder(btn.dataset.id, 'up'));
        });
        content.querySelectorAll('.menu-move-down-btn').forEach(btn => {
            btn.addEventListener('click', () => moveMenuOrder(btn.dataset.id, 'down'));
        });
        content.querySelectorAll('.edit-menu-group-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const g = cachedGroups.find(x => Number(x.groupId) === Number(btn.dataset.id));
                openGroupModal(g);
            });
        });
        content.querySelectorAll('.del-menu-group-btn').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = btn.dataset.id;
                const name = btn.dataset.name || `#${id}`;
                const confirmed = await showConfirmDialog({
                    title: 'Konfirmasi Hapus Kelompok Menu',
                    message: 'Apakah Anda yakin ingin menghapus kelompok menu ini?',
                    itemLabel: name
                });
                if (!confirmed) return;
                const res = await fetch(`/api/admin/menu-groups/${id}`, { method: 'DELETE' });
                if (!res.ok) {
                    showNotice((await res.text()) || `HTTP ${res.status}`, 'warning');
                    return;
                }
                showNotice(`Kelompok "${name}" berhasil dihapus.`, 'success');
                await notifySidebarUpdated();
                await loadTab('menusidebar');
            });
        });
    }
});
