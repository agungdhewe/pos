import { loadBrands, loadPartners, loadRoles, loadSitegrades, loadSites, loadSitetypes, loadUnits } from './cache.js';
import { endpoints } from './config.js';
import { getMenuHandler } from './registry.js';
import { loadTab } from './router.js';
import { state } from './state.js';
import { showConfirmDialog, showNotice } from './ui.js';

export async function openCrudModal(tab, row = null) {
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
    document.getElementById('crudModalTitle').textContent = `${isEdit ? 'Edit' : 'Tambah'} ${handler.modalTitle || endpoints[tab]?.title || tab}`;
    const dialog = document.getElementById('crudModalDialog');
    if (dialog) dialog.classList.toggle('modal-lg', Boolean(handler.largeModal));
    const body = document.getElementById('crudModalBody');

    if (handler.renderForm) {
        await handler.renderForm(body, row, isEdit);
    }
    bootstrap.Modal.getOrCreateInstance(document.getElementById('crudModal')).show();
}

export async function deleteRow(tab, id, row = null) {
    const handler = getMenuHandler(tab);
    const itemLabel = handler.describeForDelete
        ? handler.describeForDelete(row, id)
        : `${endpoints[tab]?.title || tab} (#${id})`;

    const confirmed = await showConfirmDialog({
        title: `Konfirmasi Hapus ${endpoints[tab]?.title || 'Data'}`,
        message: 'Apakah Anda yakin ingin menghapus data berikut?',
        itemLabel
    });
    if (!confirmed) return;

    const baseUrl = endpoints[tab].url.split('?')[0];
    const res = await fetch(`${baseUrl}/${id}`, { method: 'DELETE' });
    if (res.status === 409) {
        showNotice(await res.text(), 'warning', 'Tidak Dapat Menghapus');
        return;
    }
    if (!res.ok) {
        const msg = await res.text();
        showNotice(`Gagal menghapus: ${msg || ('HTTP ' + res.status)}`, 'danger');
        return;
    }
    showNotice('Data berhasil dihapus.', 'success');
    if (['unit', 'partner', 'brand', 'site', 'sitetype', 'sitegrade'].includes(tab)) {
        await Promise.all([loadUnits(), loadPartners(), loadBrands(), loadSites(), loadSitetypes(), loadSitegrades()]);
    }
    loadTab(tab);
}

export function initCrudForm() {
    document.getElementById('addBtn').addEventListener('click', () => openCrudModal(state.currentTab, null));

    document.getElementById('crudForm').addEventListener('submit', async e => {
        e.preventDefault();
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

        const openRulesNext = tab === 'promo' && !state.editingCrudMode && Boolean(document.getElementById('openRulesAfterSave')?.checked);
        const baseUrl = endpoints[tab].url.split('?')[0];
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
        let saved = null;
        try { saved = await res.json(); } catch (_) {}
        bootstrap.Modal.getOrCreateInstance(document.getElementById('crudModal')).hide();
        showNotice('Data berhasil disimpan.', 'success');
        if (['unit', 'brand', 'site', 'sitetype', 'sitegrade'].includes(tab)) {
            await Promise.all([loadUnits(), loadBrands(), loadSites(), loadSitetypes(), loadSitegrades()]);
        }
        await loadTab(tab);
        if (openRulesNext && saved?.promoId && handler.afterCreate) {
            handler.afterCreate(saved);
        }
    });
}
