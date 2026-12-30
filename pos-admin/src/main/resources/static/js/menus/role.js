import { loadRoles } from '../core/cache.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { state } from '../core/state.js';
import { renderTemplate } from '../core/template.js';
import { renderDetailFooterActions, setBusyCursor, showActionConfirmDialog, showNotice, switchDetailToModal, switchModalToDetail } from '../core/ui.js';

function showRoleDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Role — ${row.roleCode}`;
    document.getElementById('skuDetailBody').innerHTML = renderTemplate('role', 'detail', {
        roleId: row.roleId,
        roleCode: row.roleCode,
        roleName: row.roleName,
        allowWebLoginBadge: formatCell('allowWebLogin', row.allowWebLogin, row),
        allowViewItemCostBadge: formatCell('allowViewItemCost', row.allowViewItemCost, row),
        menuSummaryBadge: formatCell('roleMenusSummary', null, row)
    });

    const isSystemAdmin = String(row.roleCode || '').toUpperCase() === 'ADMIN';
    if (state.isAdmin && !isSystemAdmin) {
        renderDetailFooterActions([
            {
                label: 'Edit Menu & Akses',
                icon: 'bi-sliders',
                btnClass: 'btn-primary',
                onClick: btn => openRolePermModal(row, btn)
            }
        ]);
    } else {
        renderDetailFooterActions([]);
    }
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();
}

function openRolePermModal(row, triggerEl = null) {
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

    const modalInstance = bootstrap.Modal.getOrCreateInstance(modalEl);
    let permDirty = false;
    let isSavingPerm = false;
    const setPermDirty = dirty => {
        permDirty = Boolean(dirty);
        if (modalInstance?._config) {
            modalInstance._config.backdrop = permDirty ? 'static' : true;
        }
    };
    setPermDirty(false);
    formEl.onchange = () => setPermDirty(true);

    const handleRolePermExit = async mode => {
        if (isSavingPerm) return;
        if (permDirty) {
            const { confirmed } = await showActionConfirmDialog({
                title: 'Buang Perubahan?',
                message: 'Perubahan pada form belum disimpan. Apakah Anda yakin ingin membuang perubahan ini?',
                confirmText: 'Ya, Buang',
                confirmBtnClass: 'btn-warning',
                iconClass: 'bi-exclamation-triangle-fill text-warning',
                confirmIconClass: 'bi-x-lg'
            });
            if (!confirmed) return;
        }
        setPermDirty(false);
        if (mode === 'back') {
            switchModalToDetail(modalEl, () => showRoleDetail(row));
            return;
        }
        modalInstance.hide();
    };

    const closeBtn = document.getElementById('rolePermCloseBtn');
    const cancelBtn = document.getElementById('rolePermCancelBtn');
    if (closeBtn) closeBtn.onclick = () => handleRolePermExit('grid');
    if (cancelBtn) cancelBtn.onclick = () => handleRolePermExit('back');
    modalEl.onkeydown = e => {
        if (e.key !== 'Escape') return;
        if (document.getElementById('appConfirmModal')?.classList.contains('show')) return;
        e.preventDefault();
        handleRolePermExit('back');
    };
    modalEl.addEventListener('hidden.bs.modal', () => setPermDirty(false), { once: true });

    formEl.onsubmit = async ev => {
        ev.preventDefault();
        if (isSystemAdmin || isSavingPerm || submitBtn?.disabled) return;
        isSavingPerm = true;
        const origChildren = submitBtn ? Array.from(submitBtn.childNodes) : [];
        if (submitBtn) {
            submitBtn.disabled = true;
            const spinner = document.createElement('span');
            spinner.className = 'spinner-border spinner-border-sm me-1';
            spinner.setAttribute('role', 'status');
            spinner.setAttribute('aria-hidden', 'true');
            submitBtn.replaceChildren(spinner, document.createTextNode('Menyimpan...'));
        }
        setBusyCursor(true);
        try {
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
            await loadRoles();
            await loadTab('role');
            setPermDirty(false);
            modalInstance.hide();
            showNotice(`Hak akses role ${row.roleCode} berhasil disimpan.`, 'success');
        } catch (err) {
            showNotice(`Gagal menyimpan akses role: ${err?.message || 'Terjadi kesalahan jaringan.'}`, 'danger');
        } finally {
            isSavingPerm = false;
            setBusyCursor(false);
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.replaceChildren(...origChildren);
            }
        }
    };

    switchDetailToModal(modalEl, triggerEl);
}

registerMenu('role', {
    title: 'Role',
    url: '/api/admin/roles',
    cols: ['rowNumber', 'roleCode', 'roleName', 'allowWebLogin', 'allowViewItemCost', 'roleMenusSummary'],
    paginatedLabel: 'Role',
    idField: 'roleId',
    formatCell(col, val, row) {
        if (col === 'roleName' && row) {
            return renderTemplate('role', 'col-roleName', {
                roleId: row.roleId,
                roleName: val || '-'
            });
        }
        return undefined;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-role-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const row = rows.find(r => String(r.roleId) === String(link.dataset.roleId));
                if (row) showRoleDetail(row);
            });
        });
    }
});
