import { loadBrands, loadPartners, loadPaymentMethods, loadRoles, loadSitegrades, loadSites, loadSitetypes, loadUnits } from './cache.js';
import { getMenuHandler } from './registry.js';
import { canEditTab, loadTab } from './router.js';
import { state } from './state.js';
import { setBusyCursor, showActionConfirmDialog, showConfirmDialog, showNotice, switchDetailToModal, switchModalToDetail, renderDetailFooterActions } from './ui.js';

let crudFormDirty = false;
let isCrudSaving = false;
let crudDetailReturnCallback = null;

export function setCrudFormDirty(dirty) {
    crudFormDirty = Boolean(dirty);
    const modalEl = document.getElementById('crudModal');
    if (!modalEl) return;
    const instance = bootstrap.Modal.getOrCreateInstance(modalEl);
    if (instance && instance._config) {
        instance._config.backdrop = crudFormDirty ? 'static' : true;
    }
}

export async function prepareCrudModal(tab, row = null) {
    const isEdit = row !== null;
    state.editingCrudMode = isEdit;
    if (!state.allUnitsCache.length) await loadUnits();
    if (!state.allPartnersCache.length) await loadPartners();
    if (!state.allBrandsCache.length) await loadBrands();
    if (!state.allSitesCache.length) await loadSites();
    if (!state.allSitetypesCache.length) await loadSitetypes();
    if (!state.allSitegradesCache.length) await loadSitegrades();
    if (!state.allRolesCache.length) await loadRoles();

    const handler = getMenuHandler(tab);
    document.getElementById('crudModalTitle').textContent = `${isEdit ? 'Edit' : 'Tambah'} ${handler.modalTitle || handler.title || tab}`;
    const dialog = document.getElementById('crudModalDialog');
    if (dialog) {
        dialog.classList.toggle('modal-xl', Boolean(handler.xlModal));
        dialog.classList.toggle('modal-lg', Boolean(handler.largeModal) && !handler.xlModal);
    }
    const body = document.getElementById('crudModalBody');

    const delBtn = document.getElementById('crudDeleteBtn');
    if (delBtn) {
        const allowDelete = typeof handler.canDeleteInModal === 'function'
            ? handler.canDeleteInModal(row)
            : handler.allowDeleteInModal !== false;
        const canDelete = isEdit && canEditTab(tab) && handler.idField && allowDelete;
        delBtn.classList.toggle('d-none', !canDelete);
        delBtn.onclick = canDelete
            ? async () => {
                if (delBtn.disabled) return;
                delBtn.disabled = true;
                try {
                    const deleted = await deleteRow(tab, row[handler.idField], row);
                    if (deleted) {
                        bootstrap.Modal.getOrCreateInstance(document.getElementById('crudModal')).hide();
                    }
                } finally {
                    delBtn.disabled = false;
                }
            }
            : null;
    }

    if (handler.renderForm) {
        await handler.renderForm(body, row, isEdit);
    }
    setCrudFormDirty(false);
}

export async function openCrudModal(tab, row = null) {
    crudDetailReturnCallback = null;
    await prepareCrudModal(tab, row);
    bootstrap.Modal.getOrCreateInstance(document.getElementById('crudModal')).show();
}

export async function openEditFromDetail(tab, row, triggerEl = null, reopenDetail = null) {
    setBusyCursor(true);
    try {
        crudDetailReturnCallback = typeof reopenDetail === 'function' ? reopenDetail : null;
        await prepareCrudModal(tab, row);
        switchDetailToModal(document.getElementById('crudModal'), triggerEl);
    } finally {
        setBusyCursor(false);
    }
}

export function renderStandardDetailEditFooter(tab, row, reopenDetail = null) {
    if (!canEditTab(tab)) {
        renderDetailFooterActions([]);
        return;
    }
    renderDetailFooterActions([
        {
            label: 'Edit',
            icon: 'bi-pencil',
            btnClass: 'btn-primary',
            onClick: btn => openEditFromDetail(tab, row, btn, reopenDetail)
        }
    ]);
}

export async function deleteRow(tab, id, row = null) {
    const handler = getMenuHandler(tab);
    const itemLabel = handler.describeForDelete
        ? handler.describeForDelete(row, id)
        : `${handler.title || tab} (#${id})`;

    const confirmed = await showConfirmDialog({
        title: `Konfirmasi Hapus ${handler.title || 'Data'}`,
        message: 'Apakah Anda yakin ingin menghapus data berikut?',
        itemLabel
    });
    if (!confirmed) return false;

    setBusyCursor(true);
    try {
        const baseUrl = handler.url.split('?')[0];
        const res = await fetch(`${baseUrl}/${id}`, { method: 'DELETE' });
        if (res.status === 409) {
            showNotice(await res.text(), 'warning', 'Tidak Dapat Menghapus');
            return false;
        }
        if (!res.ok) {
            const msg = await res.text();
            showNotice(`Gagal menghapus: ${msg || ('HTTP ' + res.status)}`, 'danger');
            return false;
        }
        showNotice('Data berhasil dihapus.', 'success');
        if (['unit', 'partner', 'brand', 'site', 'sitetype', 'sitegrade', 'paymentmethod'].includes(tab)) {
            await Promise.all([loadUnits(), loadPartners(), loadBrands(), loadSites(), loadSitetypes(), loadSitegrades(), loadPaymentMethods()]);
        }
        loadTab(tab);
        return true;
    } finally {
        setBusyCursor(false);
    }
}

export function initCrudForm() {
    const crudModalEl = document.getElementById('crudModal');
    const crudFormEl = document.getElementById('crudForm');
    const closeBtn = document.getElementById('crudCloseBtn');
    const cancelBtn = document.getElementById('crudCancelBtn');

    const handleCrudExit = async mode => {
        if (isCrudSaving) return;
        if (crudFormDirty) {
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
        setCrudFormDirty(false);
        if (mode === 'back' && typeof crudDetailReturnCallback === 'function') {
            const reopen = crudDetailReturnCallback;
            crudDetailReturnCallback = null;
            switchModalToDetail(crudModalEl, reopen);
            return;
        }
        crudDetailReturnCallback = null;
        bootstrap.Modal.getOrCreateInstance(crudModalEl).hide();
    };

    if (crudFormEl) {
        crudFormEl.addEventListener('input', () => setCrudFormDirty(true));
        crudFormEl.addEventListener('change', () => setCrudFormDirty(true));
    }
    if (closeBtn) {
        closeBtn.addEventListener('click', () => handleCrudExit('grid'));
    }
    if (cancelBtn) {
        cancelBtn.addEventListener('click', () => handleCrudExit('back'));
    }
    if (crudModalEl) {
        crudModalEl.addEventListener('keydown', e => {
            if (e.key !== 'Escape') return;
            if (document.getElementById('appConfirmModal')?.classList.contains('show')) return;
            e.preventDefault();
            handleCrudExit('back');
        });
        crudModalEl.addEventListener('hidden.bs.modal', () => {
            setCrudFormDirty(false);
            crudDetailReturnCallback = null;
        });
    }

    const addBtn = document.getElementById('addBtn');
    addBtn.addEventListener('click', async () => {
        if (addBtn.disabled) return;
        addBtn.disabled = true;
        setBusyCursor(true);
        try {
            await openCrudModal(state.currentTab, null);
        } finally {
            setBusyCursor(false);
            addBtn.disabled = false;
        }
    });

    document.getElementById('crudForm').addEventListener('submit', async e => {
        e.preventDefault();
        const submitBtn = e.target.querySelector('button[type="submit"]');
        if (isCrudSaving || submitBtn?.disabled) return;
        isCrudSaving = true;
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
            const formData = new FormData(e.target);
            const payload = {};
            formData.forEach((v, k) => { payload[k] = v; });
            const activeChk = e.target.querySelector('[name="isActive"]');
            payload.isActive = activeChk ? activeChk.checked : true;

            const tab = state.currentTab;
            const handler = getMenuHandler(tab);
            if (handler.buildPayload) {
                const valid = handler.buildPayload(payload, e.target, state.editingCrudMode);
                if (valid === false) return;
            }

            const baseUrl = handler.url.split('?')[0];
            const res = await fetch(baseUrl, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            if (!res.ok) {
                const msg = await res.text();
                showNotice(`Gagal menyimpan: ${msg || ('HTTP ' + res.status)}`, 'danger');
                return;
            }
            if (['unit', 'partner', 'brand', 'site', 'sitetype', 'sitegrade', 'paymentmethod'].includes(tab)) {
                await Promise.all([loadUnits(), loadPartners(), loadBrands(), loadSites(), loadSitetypes(), loadSitegrades(), loadPaymentMethods()]);
            }
            await loadTab(tab);
            setCrudFormDirty(false);
            crudDetailReturnCallback = null;
            bootstrap.Modal.getOrCreateInstance(crudModalEl).hide();
            showNotice('Data berhasil disimpan.', 'success');
        } catch (err) {
            showNotice(`Gagal menyimpan: ${err?.message || 'Terjadi kesalahan jaringan.'}`, 'danger');
        } finally {
            isCrudSaving = false;
            setBusyCursor(false);
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.replaceChildren(...origChildren);
            }
        }
    });
}
