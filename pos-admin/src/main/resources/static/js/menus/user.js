import { loadPartners, loadRoles, loadSites, loadUnits } from '../core/cache.js';
import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell, formatRelativeLogin, populatePartnerSelectEl } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';
import { showConfirmDialog, showNotice } from '../core/ui.js';

let userViewMode = 'users';

function showEmailSendingPopup() {
    const modalEl = document.getElementById('emailSendingModal');
    const spinnerEl = document.getElementById('emailSendingSpinner');
    const iconWrapEl = document.getElementById('emailSendingIcon');
    const iconSymbolEl = document.getElementById('emailSendingIconSymbol');
    const titleEl = document.getElementById('emailSendingTitle');
    const msgEl = document.getElementById('emailSendingMessage');
    const closeBtn = document.getElementById('emailSendingCloseBtn');

    spinnerEl?.classList.remove('d-none');
    iconWrapEl?.classList.add('d-none');
    closeBtn?.classList.add('d-none');
    if (titleEl) titleEl.textContent = 'Sedang Mengirimkan Email...';
    if (msgEl) msgEl.textContent = 'Mohon tunggu, jangan tutup window atau halaman ini sampai proses selesai.';

    const modal = bootstrap.Modal.getOrCreateInstance(modalEl);
    modal.show();

    return {
        success(message) {
            spinnerEl?.classList.add('d-none');
            iconWrapEl?.classList.remove('d-none');
            if (iconSymbolEl) iconSymbolEl.className = 'bi bi-check-circle-fill text-success fs-1';
            if (titleEl) titleEl.textContent = 'Email Berhasil Terkirim';
            if (msgEl) msgEl.textContent = message;
            closeBtn?.classList.remove('d-none');
        },
        error(message) {
            spinnerEl?.classList.add('d-none');
            iconWrapEl?.classList.remove('d-none');
            if (iconSymbolEl) iconSymbolEl.className = 'bi bi-exclamation-octagon-fill text-danger fs-1';
            if (titleEl) titleEl.textContent = 'Gagal Mengirim Email';
            if (msgEl) msgEl.textContent = message;
            closeBtn?.classList.remove('d-none');
        }
    };
}

function syncUserFilterBarMode() {
    const isInv = userViewMode === 'invitations';
    const usersBtn = document.getElementById('userViewUsersBtn');
    const invitesBtn = document.getElementById('userViewInvitesBtn');
    const openInviteBtn = document.getElementById('userOpenInviteBtn');
    const switchGroup = document.getElementById('userViewSwitchGroup');

    if (switchGroup) switchGroup.classList.toggle('d-none', !state.isAdmin);
    if (openInviteBtn) openInviteBtn.classList.toggle('d-none', !state.isAdmin);

    if (usersBtn) {
        usersBtn.classList.toggle('btn-primary', !isInv);
        usersBtn.classList.toggle('btn-outline-primary', isInv);
        usersBtn.classList.toggle('active', !isInv);
    }
    if (invitesBtn) {
        invitesBtn.classList.toggle('btn-primary', isInv);
        invitesBtn.classList.toggle('btn-outline-primary', !isInv);
        invitesBtn.classList.toggle('active', isInv);
    }

    document.getElementById('inviteFilterStatus')?.classList.toggle('d-none', !isInv);
    document.getElementById('userFilterFullName')?.classList.toggle('d-none', isInv);
    document.getElementById('userFilterSite')?.classList.toggle('d-none', isInv);
    document.getElementById('userFilterActive')?.classList.toggle('d-none', isInv);
}

function formatInvitationStatusBadge(status) {
    const map = {
        PENDING: 'text-bg-warning',
        ACCEPTED: 'text-bg-success',
        EXPIRED: 'text-bg-secondary',
        REVOKED: 'text-bg-danger'
    };
    const cls = map[status] || 'text-bg-secondary';
    return `<span class="badge ${cls}">${status || '-'}</span>`;
}

async function loadInvitationsTab() {
    userViewMode = 'invitations';
    syncUserFilterBarMode();
    const content = document.getElementById('content');
    if (!content) return;
    content.textContent = 'Memuat daftar undangan...';

    const params = new URLSearchParams();
    const status = document.getElementById('inviteFilterStatus')?.value || '';
    const email = document.getElementById('userFilterUsername')?.value.trim() || '';
    const roleId = document.getElementById('userFilterRole')?.value || '';
    const partnerId = document.getElementById('userFilterPartner')?.value || '';
    if (status) params.set('status', status);
    if (email) params.set('email', email);
    if (roleId) params.set('roleId', roleId);
    if (partnerId) params.set('partnerId', partnerId);

    const url = '/api/admin/users/invitations' + (params.toString() ? `?${params.toString()}` : '');
    try {
        const res = await fetch(url);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const rows = await res.json();
        const rowsHtml = renderList(
            'user',
            'invitation-row',
            rows,
            inv => {
                const isPending = inv.status === 'PENDING';
                const canResend = inv.status === 'PENDING' || inv.status === 'EXPIRED';
                const isDone = !isPending && !canResend;
                return {
                    invitationId: inv.invitationId,
                    email: inv.email,
                    roleBadge: formatCell('roleLabel', null, inv),
                    partnerLabel: inv.partnerName || '-',
                    unitsLabel: (inv.unitCodes && inv.unitCodes.length) ? inv.unitCodes.join(', ') : 'Semua',
                    sitesLabel: (inv.siteCodes && inv.siteCodes.length) ? inv.siteCodes.join(', ') : 'Semua',
                    statusBadge: formatInvitationStatusBadge(inv.status),
                    expiresAtText: inv.expiresAt ? String(inv.expiresAt).replace('T', ' ').slice(0, 16) : '-',
                    invitedBy: inv.invitedByUsername || '-',
                    isPending,
                    canResend,
                    isDone,
                    acceptedInfo: inv.acceptedUsername ? `Akun: ${inv.acceptedUsername}` : '-'
                };
            },
            'invitation-empty'
        );

        content.innerHTML = renderTemplate('user', 'invitations-table', { rowsHtml });

        content.querySelectorAll('.invite-resend-btn').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = btn.dataset.id;
                btn.disabled = true;
                const popup = showEmailSendingPopup();
                try {
                    const r = await fetch(`/api/admin/users/invitations/${id}/resend`, { method: 'POST' });
                    if (!r.ok) {
                        popup.error((await r.text()) || `HTTP ${r.status}`);
                        return;
                    }
                    popup.success('Email undangan telah berhasil dikirim ulang.');
                    await loadInvitationsTab();
                } catch (_) {
                    popup.error('Gagal menghubungi server saat mengirim email.');
                } finally {
                    btn.disabled = false;
                }
            });
        });

        content.querySelectorAll('.invite-revoke-btn').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = btn.dataset.id;
                const emailLabel = btn.dataset.email || `#${id}`;
                const confirmed = await showConfirmDialog({
                    title: 'Konfirmasi Batalkan Undangan',
                    message: 'Apakah Anda yakin ingin membatalkan undangan ini?',
                    itemLabel: emailLabel,
                    subNote: 'Link undangan tidak akan dapat digunakan lagi setelah dibatalkan.',
                    confirmText: 'Ya, Batalkan'
                });
                if (!confirmed) return;

                const r = await fetch(`/api/admin/users/invitations/${id}/revoke`, { method: 'POST' });
                if (!r.ok) {
                    showNotice((await r.text()) || `HTTP ${r.status}`, 'danger');
                    return;
                }
                showNotice('Undangan berhasil dibatalkan.', 'success');
                await loadInvitationsTab();
            });
        });
    } catch (err) {
        content.textContent = `Gagal memuat undangan: ${err.message}`;
    }
}

async function openInviteModal() {
    if (!state.allUnitsCache.length) await loadUnits();
    if (!state.allPartnersCache.length) await loadPartners();
    if (!state.allSitesCache.length) await loadSites();
    if (!state.allRolesCache.length) await loadRoles();

    const modalEl = document.getElementById('userInviteModal');
    const formEl = document.getElementById('userInviteForm');
    if (!modalEl || !formEl) return;

    formEl.reset();
    const emailInput = document.getElementById('inviteEmailInput');
    const roleSel = document.getElementById('inviteRoleSelect');
    const partnerSel = document.getElementById('invitePartnerSelect');
    const unitSectionEl = document.getElementById('inviteUnitSection');

    const rolesList = state.allRolesCache;
    roleSel.replaceChildren(
        ...rolesList.map(r => new Option(`${r.roleCode} — ${r.roleName}`, String(r.roleId), false, Number(r.roleId) === 3))
    );
    populatePartnerSelectEl(partnerSel, '', '-- Pilih Partner (Khusus Role Partner) --');

    const selectedUnitSet = new Set();
    const selectedSiteSet = new Set();

    const getRoleCode = () => {
        const chosen = rolesList.find(r => String(r.roleId) === String(roleSel.value));
        return String(chosen?.roleCode || '').toUpperCase();
    };
    const isPosRole = () => {
        const rc = getRoleCode();
        return rc === 'CASHIER' || rc === 'SUPERVISOR';
    };
    const isManager = () => getRoleCode() === 'MANAGER';

    const unitSearchInp = document.getElementById('inviteUnitSearchInput');
    const unitOnlyActiveChk = document.getElementById('inviteUnitOnlyActive');
    const unitListEl = document.getElementById('inviteUnitScrollList');
    const unitChipsEl = document.getElementById('inviteSelectedUnitChips');
    const unitBadgeEl = document.getElementById('inviteUnitCountBadge');

    const siteSearchInp = document.getElementById('inviteSiteSearchInput');
    const siteUnitSubSel = document.getElementById('inviteSiteUnitSubFilter');
    const siteOnlyActiveChk = document.getElementById('inviteSiteOnlyActive');
    const siteListEl = document.getElementById('inviteSiteScrollList');
    const siteChipsEl = document.getElementById('inviteSelectedSiteChips');
    const siteBadgeEl = document.getElementById('inviteSiteCountBadge');

    const syncUnitDisabled = () => {
        const disabled = isManager();
        unitSectionEl?.classList.toggle('opacity-75', disabled);
        ['inviteUnitOnlyActive', 'inviteUnitSelectFilteredBtn', 'inviteUnitClearBtn', 'inviteUnitSearchInput'].forEach(id => {
            const el = document.getElementById(id);
            if (el) el.disabled = disabled;
        });
        unitListEl.querySelectorAll('.user-unit-item-chk').forEach(chk => { chk.disabled = disabled; });
    };

    const syncRoleUi = () => {
        const rc = getRoleCode();
        const partnerMode = rc === 'PARTNER';
        partnerSel.disabled = !partnerMode;
        partnerSel.required = partnerMode;
        if (!partnerMode) partnerSel.value = '';
        unitSectionEl?.classList.toggle('d-none', isPosRole());
        if (isManager() || isPosRole()) selectedUnitSet.clear();
        syncUnitDisabled();
    };

    const getFilteredUnits = () => {
        const kw = unitSearchInp.value.trim().toLowerCase();
        const onlyAct = unitOnlyActiveChk.checked;
        return state.allUnitsCache.filter(u => {
            if (onlyAct && !u.isActive && !selectedUnitSet.has(u.unitId)) return false;
            if (!kw) return true;
            return u.unitCode.toLowerCase().includes(kw) || u.unitName.toLowerCase().includes(kw);
        });
    };

    const getEligibleSites = () => {
        if (!isPosRole() && selectedUnitSet.size > 0) {
            return state.allSitesCache.filter(s => (s.unitIds || []).some(uid => selectedUnitSet.has(uid)));
        }
        return state.allSitesCache;
    };

    const pruneSites = () => {
        if (isPosRole() || selectedUnitSet.size === 0) return;
        for (const sid of Array.from(selectedSiteSet)) {
            const s = state.allSitesCache.find(x => x.siteId === sid);
            if (!s || !(s.unitIds || []).some(uid => selectedUnitSet.has(uid))) {
                selectedSiteSet.delete(sid);
            }
        }
    };

    const syncSiteUnitSubFilter = () => {
        const prev = siteUnitSubSel.value;
        const restrict = !isPosRole() && selectedUnitSet.size > 0;
        const opts = restrict ? state.allUnitsCache.filter(u => selectedUnitSet.has(u.unitId)) : state.allUnitsCache;
        siteUnitSubSel.replaceChildren(
            new Option(restrict ? 'Semua Unit Terpilih' : 'Semua Unit', ''),
            ...opts.map(u => new Option(`${u.unitCode} — ${u.unitName}`, String(u.unitId)))
        );
        siteUnitSubSel.value = (prev && (!restrict || selectedUnitSet.has(Number(prev)))) ? prev : '';
    };

    const renderUnitPicker = () => {
        const sortedIds = Array.from(selectedUnitSet).sort((a, b) => a - b);
        unitBadgeEl.textContent = `${sortedIds.length} / ${state.allUnitsCache.length} dipilih`;
        unitChipsEl.innerHTML = renderList(
            'user',
            'unit-chip',
            sortedIds,
            uid => {
                const u = state.allUnitsCache.find(x => x.unitId === uid);
                return { unitId: uid, label: u ? u.unitCode : `Unit ${uid}` };
            },
            'chip-empty',
            { message: 'Semua Unit (mengelola seluruh unit bisnis).' }
        );
        unitChipsEl.querySelectorAll('.remove-unit-chip').forEach(btn => {
            btn.addEventListener('click', () => {
                selectedUnitSet.delete(Number(btn.dataset.uid));
                onUnitChanged();
            });
        });
        unitListEl.innerHTML = renderList(
            'user',
            'unit-picker-item',
            getFilteredUnits(),
            u => ({
                unitId: u.unitId,
                unitCode: u.unitCode,
                unitName: u.unitName,
                isActive: Boolean(u.isActive),
                checked: selectedUnitSet.has(u.unitId)
            }),
            'picker-empty',
            { message: 'Tidak ada unit yang cocok.' }
        );
        unitListEl.querySelectorAll('.user-unit-item-chk').forEach(chk => {
            chk.disabled = isManager();
            chk.addEventListener('change', () => {
                if (isManager()) return;
                const uid = Number(chk.value);
                if (chk.checked) selectedUnitSet.add(uid);
                else selectedUnitSet.delete(uid);
                onUnitChanged();
            });
        });
        syncUnitDisabled();
    };

    const renderSitePicker = () => {
        const eligible = getEligibleSites();
        const sortedSiteIds = Array.from(selectedSiteSet).sort((a, b) => a - b);
        siteBadgeEl.textContent = `${sortedSiteIds.length} / ${eligible.length} dipilih`;
        siteChipsEl.innerHTML = renderList(
            'user',
            'site-chip',
            sortedSiteIds,
            sid => {
                const s = state.allSitesCache.find(x => x.siteId === sid);
                return { siteId: sid, label: s ? s.siteCode : `Site ${sid}` };
            },
            'chip-empty',
            { message: 'Semua Site (mengelola seluruh site).' }
        );
        siteChipsEl.querySelectorAll('.remove-user-site-chip').forEach(btn => {
            btn.addEventListener('click', () => {
                selectedSiteSet.delete(Number(btn.dataset.sid));
                renderSitePicker();
            });
        });
        const kw = siteSearchInp.value.trim().toLowerCase();
        const subUid = siteUnitSubSel.value ? Number(siteUnitSubSel.value) : null;
        const onlyAct = siteOnlyActiveChk.checked;
        const filtered = eligible.filter(s => {
            if (onlyAct && !s.isActive && !selectedSiteSet.has(s.siteId)) return false;
            if (subUid && !(s.unitIds || []).includes(subUid)) return false;
            if (!kw) return true;
            return s.siteCode.toLowerCase().includes(kw) || s.siteName.toLowerCase().includes(kw);
        });
        siteListEl.innerHTML = renderList(
            'user',
            'site-picker-item',
            filtered,
            s => ({
                siteId: s.siteId,
                siteCode: s.siteCode,
                siteName: s.siteName,
                unitCodes: (s.units || []).map(u => u.unitCode).join(', '),
                isActive: Boolean(s.isActive),
                checked: selectedSiteSet.has(s.siteId)
            }),
            'picker-empty',
            { message: 'Tidak ada site yang cocok.' }
        );
        siteListEl.querySelectorAll('.user-site-item-chk').forEach(chk => {
            chk.addEventListener('change', () => {
                const sid = Number(chk.value);
                if (chk.checked) selectedSiteSet.add(sid);
                else selectedSiteSet.delete(sid);
                renderSitePicker();
            });
        });
    };

    const onUnitChanged = () => {
        renderUnitPicker();
        pruneSites();
        syncSiteUnitSubFilter();
        renderSitePicker();
    };

    roleSel.onchange = () => {
        syncRoleUi();
        renderUnitPicker();
        pruneSites();
        syncSiteUnitSubFilter();
        renderSitePicker();
    };
    unitSearchInp.oninput = renderUnitPicker;
    unitOnlyActiveChk.onchange = renderUnitPicker;
    document.getElementById('inviteUnitSelectFilteredBtn').onclick = () => {
        getFilteredUnits().forEach(u => selectedUnitSet.add(u.unitId));
        onUnitChanged();
    };
    document.getElementById('inviteUnitClearBtn').onclick = () => {
        selectedUnitSet.clear();
        onUnitChanged();
    };

    siteSearchInp.oninput = renderSitePicker;
    siteUnitSubSel.onchange = renderSitePicker;
    siteOnlyActiveChk.onchange = renderSitePicker;
    document.getElementById('inviteSiteSelectFilteredBtn').onclick = () => {
        const kw = siteSearchInp.value.trim().toLowerCase();
        const subUid = siteUnitSubSel.value ? Number(siteUnitSubSel.value) : null;
        const onlyAct = siteOnlyActiveChk.checked;
        getEligibleSites().filter(s => {
            if (onlyAct && !s.isActive && !selectedSiteSet.has(s.siteId)) return false;
            if (subUid && !(s.unitIds || []).includes(subUid)) return false;
            if (!kw) return true;
            return s.siteCode.toLowerCase().includes(kw) || s.siteName.toLowerCase().includes(kw);
        }).forEach(s => selectedSiteSet.add(s.siteId));
        renderSitePicker();
    };
    document.getElementById('inviteSiteClearBtn').onclick = () => {
        selectedSiteSet.clear();
        renderSitePicker();
    };

    formEl.onsubmit = async e => {
        e.preventDefault();
        const email = emailInput.value.trim();
        const roleId = Number(roleSel.value);
        const partnerId = getRoleCode() === 'PARTNER' && partnerSel.value ? Number(partnerSel.value) : null;
        if (getRoleCode() === 'PARTNER' && !partnerId) {
            showNotice('Partner wajib dipilih untuk Role Partner.', 'warning');
            return;
        }
        const submitBtn = document.getElementById('inviteSubmitBtn');
        submitBtn.disabled = true;
        const popup = showEmailSendingPopup();
        try {
            const res = await fetch('/api/admin/users/invitations', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    email,
                    roleId,
                    partnerId,
                    unitIds: (isPosRole() || isManager()) ? [] : Array.from(selectedUnitSet),
                    siteIds: Array.from(selectedSiteSet)
                })
            });
            if (!res.ok) {
                popup.error((await res.text()) || `HTTP ${res.status}`);
                return;
            }
            bootstrap.Modal.getOrCreateInstance(modalEl).hide();
            popup.success(`Email undangan telah berhasil dikirim ke ${email}.`);
            await loadInvitationsTab();
        } catch (_) {
            popup.error('Gagal menghubungi server saat mengirim email.');
        } finally {
            submitBtn.disabled = false;
        }
    };

    syncRoleUi();
    renderUnitPicker();
    syncSiteUnitSubFilter();
    renderSitePicker();
    bootstrap.Modal.getOrCreateInstance(modalEl).show();
}

export async function showUserDetail(userRow) {
    document.getElementById('skuDetailTitle').textContent = `Detail Pengguna — ${userRow.username}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail pengguna...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let u = userRow;
    try {
        const res = await fetch(`/api/admin/users/${userRow.userId}`);
        if (res.ok) u = await res.json();
    } catch (_) {}

    const loginInfo = formatRelativeLogin(u.lastLoginAt);
    const fmtTs = ts => (ts ? ts.replace('T', ' ').slice(0, 19) : '-');
    const units = u.units || [];
    const sites = u.sites || [];

    const unitRowsHtml = renderList(
        'user',
        'unit-row',
        units,
        un => ({
            unitId: un.unitId,
            unitCode: un.unitCode,
            unitName: un.unitName,
            statusBadge: formatCell('isActive', un.isActive)
        }),
        'unit-empty'
    );

    const siteRowsHtml = renderList(
        'user',
        'site-row',
        sites,
        st => ({
            siteId: st.siteId,
            siteCode: st.siteCode,
            siteName: st.siteName,
            statusBadge: formatCell('isActive', st.isActive)
        }),
        'site-empty'
    );

    body.innerHTML = renderTemplate('user', 'detail', {
        userId: u.userId,
        username: u.username,
        fullName: u.fullName,
        email: u.email || '',
        roleBadge: formatCell('roleLabel', null, u),
        roleName: u.roleName || '',
        hasPartner: Boolean(u.partnerId || u.partnerName),
        partnerText: u.partnerName || (u.partnerId ? `Partner #${u.partnerId}` : '-'),
        statusBadge: formatCell('isActive', u.isActive),
        loginExact: loginInfo.exact,
        loginBadge: loginInfo.badge,
        hasPassword: Boolean(u.hasPassword),
        hasPin: Boolean(u.hasPin),
        createdAtText: fmtTs(u.createdAt),
        updatedAtText: fmtTs(u.updatedAt),
        totalShiftsText: Number(u.totalShifts ?? 0).toLocaleString('id-ID'),
        totalSalesTxText: Number(u.totalSalesTx ?? 0).toLocaleString('id-ID'),
        syncVersion: u.syncVersion ?? 1,
        unitCount: units.length,
        siteCount: sites.length,
        unitRowsHtml,
        siteRowsHtml
    });
    renderStandardDetailEditFooter('user', u, () => showUserDetail(userRow));
}

registerMenu('user', {
    title: 'User',
    url: '/api/admin/users',
    cols: ['rowNumber', 'userInfo', 'userRolePartner', 'userAuthority', 'userStatusLogin'],
    editable: true,
    paginatedLabel: 'Pengguna',
    filterBarId: 'userFilterBar',
    idField: 'userId',
    modalTitle: 'Pengguna',
    largeModal: true,
    formatCell(col, _val, row, coreFormatCell) {
        if (!row) return undefined;
        if (col === 'userInfo') {
            return renderTemplate('user', 'col-userInfo', {
                userId: row.userId,
                username: row.username || '-',
                fullName: row.fullName || '-',
                emailText: row.email || '-'
            });
        }
        if (col === 'userRolePartner') {
            const isPartnerRole = String(row.roleCode || '').toUpperCase() === 'PARTNER';
            if (isPartnerRole && (row.partnerId || row.partnerName)) {
                return renderTemplate('user', 'col-userRolePartner', {
                    primaryBadge: coreFormatCell('partnerLabel', null, row),
                    secondaryBadge: ''
                });
            }
            return renderTemplate('user', 'col-userRolePartner', {
                primaryBadge: coreFormatCell('roleLabel', null, row),
                secondaryBadge: (row.partnerId || row.partnerName) ? coreFormatCell('partnerLabel', null, row) : ''
            });
        }
        if (col === 'userAuthority') {
            const units = Array.isArray(row.units) ? row.units : [];
            const sites = Array.isArray(row.sites) ? row.sites : [];
            const maxShow = 3;
            const shownUnits = units.slice(0, maxShow);
            const extraUnits = units.slice(maxShow);
            const shownSites = sites.slice(0, maxShow);
            const extraSites = sites.slice(maxShow);
            return renderTemplate('user', 'col-userAuthority', {
                hasUnits: units.length > 0,
                unitsBadgesHtml: renderList('user', 'col-unit-badge', shownUnits),
                extraUnitsCount: extraUnits.length,
                extraUnitsTitle: extraUnits.map(u => `${u.unitCode} - ${u.unitName}`).join(', '),
                hasSites: sites.length > 0,
                sitesBadgesHtml: renderList('user', 'col-site-badge', shownSites),
                extraSitesCount: extraSites.length,
                extraSitesTitle: extraSites.map(s => `${s.siteCode} - ${s.siteName}`).join(', ')
            });
        }
        if (col === 'userStatusLogin') {
            return renderTemplate('user', 'col-userStatusLogin', {
                statusBadge: coreFormatCell('isActive', row.isActive, row),
                lastLoginHtml: coreFormatCell('lastLoginAt', row.lastLoginAt, row)
            });
        }
        return undefined;
    },
    buildParams(params) {
        userViewMode = 'users';
        syncUserFilterBarMode();
        const username = document.getElementById('userFilterUsername')?.value.trim() || '';
        const fullName = document.getElementById('userFilterFullName')?.value.trim() || '';
        const roleId = document.getElementById('userFilterRole')?.value || '';
        const partnerId = document.getElementById('userFilterPartner')?.value || '';
        const siteId = document.getElementById('userFilterSite')?.value || '';
        const isActive = document.getElementById('userFilterActive')?.value ?? '';
        if (username) params.set('username', username);
        if (fullName) params.set('fullName', fullName);
        if (roleId) params.set('roleId', roleId);
        if (partnerId) params.set('partnerId', partnerId);
        if (siteId) params.set('siteId', siteId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        userViewMode = 'users';
        syncUserFilterBarMode();
        container.querySelectorAll('.view-user-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.userId) === Number(link.dataset.userId));
                if (target) showUserDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        const selectedUnitSet = new Set((row?.unitIds || []).map(Number));
        const selectedSiteSet = new Set((row?.siteIds || []).map(Number));
        const rolesList = state.allRolesCache.length
            ? state.allRolesCache
            : [
                { roleId: 1, roleCode: 'ADMIN', roleName: 'Administrator' },
                { roleId: 2, roleCode: 'SUPERVISOR', roleName: 'Supervisor' },
                { roleId: 3, roleCode: 'CASHIER', roleName: 'Kasir' },
                { roleId: 4, roleCode: 'PARTNER', roleName: 'Partner' },
                { roleId: 5, roleCode: 'MANAGER', roleName: 'Manager' },
                { roleId: 6, roleCode: 'MANAGER-UNIT', roleName: 'Manager Unit' }
            ];
        body.innerHTML = renderTemplate('user', 'form', {
            isEdit,
            userId: row?.userId ?? '',
            totalUnitsCount: state.allUnitsCache.length,
            totalSitesCount: state.allSitesCache.length
        });

        const roleSel = document.getElementById('crudUserRoleSelect');
        roleSel.replaceChildren(
            ...rolesList.map(r => new Option(`${r.roleCode} — ${r.roleName}`, String(r.roleId), false, Number(row?.roleId ?? 3) === r.roleId))
        );

        const partnerSel = document.getElementById('crudUserPartnerSelect');
        populatePartnerSelectEl(partnerSel, row?.partnerId, '-- Pilih Partner (Khusus Role Partner) --');

        const getSelectedRoleCode = () => {
            const chosenRole = rolesList.find(r => String(r.roleId) === String(roleSel.value));
            return String(chosenRole?.roleCode || '').toUpperCase();
        };

        const pinColEl = document.getElementById('crudUserPinCol');
        const pinInputEl = document.getElementById('crudUserPinInput');
        const unitSectionEl = document.getElementById('crudUserUnitSection');

        const isPosRoleSelected = () => {
            const roleCode = getSelectedRoleCode();
            return roleCode === 'CASHIER' || roleCode === 'SUPERVISOR';
        };

        const isManagerSelected = () => getSelectedRoleCode() === 'MANAGER';

        const syncUnitSectionDisabledState = () => {
            const disabled = isManagerSelected();
            if (unitSectionEl) {
                unitSectionEl.classList.toggle('opacity-75', disabled);
            }
            ['userUnitOnlyActive', 'userUnitSelectFilteredBtn', 'userUnitClearBtn', 'userUnitSearchInput'].forEach(id => {
                const el = document.getElementById(id);
                if (el) el.disabled = disabled;
            });
            document.querySelectorAll('#userUnitScrollList .user-unit-item-chk').forEach(chk => {
                chk.disabled = disabled;
            });
        };

        const syncRoleDependentUi = () => {
            const roleCode = getSelectedRoleCode();
            const isPartner = roleCode === 'PARTNER';
            const isPosRole = roleCode === 'CASHIER' || roleCode === 'SUPERVISOR';
            const isManager = roleCode === 'MANAGER';

            if (isPartner) {
                partnerSel.disabled = false;
                partnerSel.required = true;
            } else {
                partnerSel.value = '';
                partnerSel.required = false;
                partnerSel.disabled = true;
            }

            if (unitSectionEl) {
                unitSectionEl.classList.toggle('d-none', isPosRole);
            }
            if (isManager) {
                selectedUnitSet.clear();
            }
            syncUnitSectionDisabledState();

            if (pinColEl) {
                pinColEl.classList.toggle('d-none', !isPosRole);
            }
            if (!isPosRole && pinInputEl) {
                pinInputEl.value = '';
            }
        };

        const siteUnitFilterSel = document.getElementById('userSiteUnitSubFilter');

        if (row) {
            fillForm(body, {
                username: row.username ?? '',
                roleId: row.roleId ?? 3,
                partnerId: row.partnerId ?? '',
                fullName: row.fullName ?? '',
                email: row.email ?? '',
                isActive: row.isActive !== false
            });
        }
        syncRoleDependentUi();

        const searchInp = document.getElementById('userUnitSearchInput');
        const onlyActiveChk = document.getElementById('userUnitOnlyActive');
        const listEl = document.getElementById('userUnitScrollList');
        const chipsEl = document.getElementById('userSelectedUnitChips');
        const badgeEl = document.getElementById('userUnitCountBadge');
        const hiddenCsvEl = document.getElementById('selectedUnitIdsCsv');

        const getFilteredUnits = () => {
            const kw = searchInp.value.trim().toLowerCase();
            const onlyActive = onlyActiveChk.checked;
            return state.allUnitsCache.filter(u => {
                if (onlyActive && !u.isActive && !selectedUnitSet.has(u.unitId)) return false;
                if (!kw) return true;
                return u.unitCode.toLowerCase().includes(kw)
                    || u.unitName.toLowerCase().includes(kw)
                    || (u.description || '').toLowerCase().includes(kw);
            });
        };

        const renderUnitPicker = () => {
            const sortedIds = Array.from(selectedUnitSet).sort((a, b) => a - b);
            hiddenCsvEl.value = sortedIds.join(',');
            badgeEl.textContent = `${sortedIds.length} / ${state.allUnitsCache.length} dipilih`;

            chipsEl.innerHTML = renderList(
                'user',
                'unit-chip',
                sortedIds,
                uid => {
                    const u = state.allUnitsCache.find(x => x.unitId === uid);
                    return { unitId: uid, label: u ? u.unitCode : `Unit ${uid}` };
                },
                'chip-empty',
                { message: 'Semua Unit (mengelola seluruh unit bisnis).' }
            );

            chipsEl.querySelectorAll('.remove-unit-chip').forEach(btn => {
                btn.addEventListener('click', () => {
                    selectedUnitSet.delete(Number(btn.dataset.uid));
                    onUnitSelectionChanged();
                });
            });

            const filtered = getFilteredUnits();
            listEl.innerHTML = renderList(
                'user',
                'unit-picker-item',
                filtered,
                u => ({
                    unitId: u.unitId,
                    unitCode: u.unitCode,
                    unitName: u.unitName,
                    isActive: Boolean(u.isActive),
                    checked: selectedUnitSet.has(u.unitId)
                }),
                'picker-empty',
                { message: 'Tidak ada unit yang cocok dengan pencarian.' }
            );

            listEl.querySelectorAll('.user-unit-item-chk').forEach(chk => {
                chk.disabled = isManagerSelected();
                chk.addEventListener('change', () => {
                    if (isManagerSelected()) return;
                    const uid = Number(chk.value);
                    if (chk.checked) selectedUnitSet.add(uid);
                    else selectedUnitSet.delete(uid);
                    onUnitSelectionChanged();
                });
            });
            syncUnitSectionDisabledState();
        };

        searchInp.addEventListener('input', renderUnitPicker);
        onlyActiveChk.addEventListener('change', renderUnitPicker);
        document.getElementById('userUnitSelectFilteredBtn').addEventListener('click', () => {
            getFilteredUnits().forEach(u => selectedUnitSet.add(u.unitId));
            onUnitSelectionChanged();
        });
        document.getElementById('userUnitClearBtn').addEventListener('click', () => {
            selectedUnitSet.clear();
            onUnitSelectionChanged();
        });

        const siteSearchInp = document.getElementById('userSiteSearchInput');
        const siteUnitSubSel = document.getElementById('userSiteUnitSubFilter');
        const siteOnlyActiveChk = document.getElementById('userSiteOnlyActive');
        const siteListEl = document.getElementById('userSiteScrollList');
        const siteChipsEl = document.getElementById('userSelectedSiteChips');
        const siteBadgeEl = document.getElementById('userSiteCountBadge');
        const hiddenSiteCsvEl = document.getElementById('selectedSiteIdsCsv');

        const getEligibleSites = () => {
            if (!isPosRoleSelected() && selectedUnitSet.size > 0) {
                return state.allSitesCache.filter(s => (s.unitIds || []).some(uid => selectedUnitSet.has(uid)));
            }
            return state.allSitesCache;
        };

        const pruneSitesBySelectedUnits = () => {
            if (isPosRoleSelected() || selectedUnitSet.size === 0) return;
            for (const sid of Array.from(selectedSiteSet)) {
                const s = state.allSitesCache.find(x => x.siteId === sid);
                if (!s || !(s.unitIds || []).some(uid => selectedUnitSet.has(uid))) {
                    selectedSiteSet.delete(sid);
                }
            }
        };

        const syncSiteUnitSubFilter = () => {
            const prevVal = siteUnitSubSel.value;
            const restrictToUnits = !isPosRoleSelected() && selectedUnitSet.size > 0;
            const unitOptions = restrictToUnits
                ? state.allUnitsCache.filter(u => selectedUnitSet.has(u.unitId))
                : state.allUnitsCache;
            const defaultLabel = restrictToUnits ? 'Semua Unit Terpilih' : 'Semua Unit';
            siteUnitSubSel.replaceChildren(
                new Option(defaultLabel, ''),
                ...unitOptions.map(u => new Option(`${u.unitCode} — ${u.unitName}`, String(u.unitId)))
            );
            if (prevVal && (!restrictToUnits || selectedUnitSet.has(Number(prevVal)))) {
                siteUnitSubSel.value = prevVal;
            } else {
                siteUnitSubSel.value = '';
            }
        };

        const getFilteredSites = () => {
            const kw = siteSearchInp.value.trim().toLowerCase();
            const subUid = siteUnitSubSel.value ? Number(siteUnitSubSel.value) : null;
            const onlyAct = siteOnlyActiveChk.checked;
            return getEligibleSites().filter(s => {
                if (onlyAct && !s.isActive && !selectedSiteSet.has(s.siteId)) return false;
                if (subUid && !(s.unitIds || []).includes(subUid)) return false;
                if (!kw) return true;
                return s.siteCode.toLowerCase().includes(kw)
                    || s.siteName.toLowerCase().includes(kw);
            });
        };

        const renderUserSitePicker = () => {
            const eligibleSites = getEligibleSites();
            const sortedSiteIds = Array.from(selectedSiteSet).sort((a, b) => a - b);
            hiddenSiteCsvEl.value = sortedSiteIds.join(',');
            siteBadgeEl.textContent = `${sortedSiteIds.length} / ${eligibleSites.length} dipilih`;

            siteChipsEl.innerHTML = renderList(
                'user',
                'site-chip',
                sortedSiteIds,
                sid => {
                    const s = state.allSitesCache.find(x => x.siteId === sid);
                    return { siteId: sid, label: s ? s.siteCode : `Site ${sid}` };
                },
                'chip-empty',
                { message: 'Semua Site (mengelola seluruh site).' }
            );

            siteChipsEl.querySelectorAll('.remove-user-site-chip').forEach(btn => {
                btn.addEventListener('click', () => {
                    selectedSiteSet.delete(Number(btn.dataset.sid));
                    renderUserSitePicker();
                });
            });

            const filteredSites = getFilteredSites();
            siteListEl.innerHTML = renderList(
                'user',
                'site-picker-item',
                filteredSites,
                s => ({
                    siteId: s.siteId,
                    siteCode: s.siteCode,
                    siteName: s.siteName,
                    unitCodes: (s.units || []).map(u => u.unitCode).join(', '),
                    isActive: Boolean(s.isActive),
                    checked: selectedSiteSet.has(s.siteId)
                }),
                'picker-empty',
                { message: 'Tidak ada site yang cocok dengan filter/pencarian.' }
            );

            siteListEl.querySelectorAll('.user-site-item-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const sid = Number(chk.value);
                    if (chk.checked) selectedSiteSet.add(sid);
                    else selectedSiteSet.delete(sid);
                    renderUserSitePicker();
                });
            });
        };

        const onUnitSelectionChanged = () => {
            renderUnitPicker();
            pruneSitesBySelectedUnits();
            syncSiteUnitSubFilter();
            renderUserSitePicker();
        };

        roleSel.addEventListener('change', () => {
            syncRoleDependentUi();
            renderUnitPicker();
            pruneSitesBySelectedUnits();
            syncSiteUnitSubFilter();
            renderUserSitePicker();
        });

        siteSearchInp.addEventListener('input', renderUserSitePicker);
        siteUnitSubSel.addEventListener('change', renderUserSitePicker);
        siteOnlyActiveChk.addEventListener('change', renderUserSitePicker);
        document.getElementById('userSiteSelectFilteredBtn').addEventListener('click', () => {
            getFilteredSites().forEach(s => selectedSiteSet.add(s.siteId));
            renderUserSitePicker();
        });
        document.getElementById('userSiteClearBtn').addEventListener('click', () => {
            selectedSiteSet.clear();
            renderUserSitePicker();
        });
        renderUnitPicker();
        pruneSitesBySelectedUnits();
        syncSiteUnitSubFilter();
        renderUserSitePicker();
    },
    buildPayload(payload, _form, isEdit) {
        payload.userId = isEdit && payload.userId ? Number(payload.userId) : null;
        payload.roleId = Number(payload.roleId);
        const chosenRole = state.allRolesCache.find(r => Number(r.roleId) === payload.roleId);
        const isPartnerRole = chosenRole
            ? String(chosenRole.roleCode || '').toUpperCase() === 'PARTNER'
            : payload.roleId === 4;
        const rawPartnerId = document.getElementById('crudUserPartnerSelect')?.value || '';
        payload.partnerId = isPartnerRole && rawPartnerId ? Number(rawPartnerId) : null;
        if (isPartnerRole && !payload.partnerId) {
            showNotice('Partner wajib dipilih apabila Role pengguna adalah Partner.', 'warning');
            return false;
        }
        payload.email = payload.email && payload.email.trim() ? payload.email.trim() : null;
        const roleCode = chosenRole
            ? String(chosenRole.roleCode || '').toUpperCase()
            : (payload.roleId === 4 ? 'PARTNER' : (payload.roleId === 2 ? 'SUPERVISOR' : (payload.roleId === 3 ? 'CASHIER' : (payload.roleId === 5 ? 'MANAGER' : (payload.roleId === 6 ? 'MANAGER-UNIT' : 'ADMIN')))));
        const isPosRole = roleCode === 'CASHIER' || roleCode === 'SUPERVISOR';
        const isManagerRole = roleCode === 'MANAGER';

        if (!payload.passwordHash) delete payload.passwordHash;
        if (!isPosRole || !payload.pinHash) delete payload.pinHash;
        const csv = payload.selectedUnitIdsCsv || '';
        const siteCsv = payload.selectedSiteIdsCsv || '';
        delete payload.selectedUnitIdsCsv;
        delete payload.selectedSiteIdsCsv;
        payload.unitIds = (isPosRole || isManagerRole) ? [] : (csv ? csv.split(',').filter(Boolean).map(Number) : []);
        payload.siteIds = siteCsv ? siteCsv.split(',').filter(Boolean).map(Number) : [];
    },
    describeForDelete(row) {
        return `Pengguna: ${row.username} — ${row.fullName} (#${row.userId})`;
    },
    initEvents() {
        const userSearchBtnEl = document.getElementById('userSearchBtn');
        if (!userSearchBtnEl) return;

        const reloadActiveUserView = () => {
            if (userViewMode === 'invitations') {
                loadInvitationsTab();
            } else {
                resetTabPage('user');
                loadTab('user');
            }
        };

        document.getElementById('userViewUsersBtn')?.addEventListener('click', () => {
            userViewMode = 'users';
            syncUserFilterBarMode();
            resetTabPage('user');
            loadTab('user');
        });
        document.getElementById('userViewInvitesBtn')?.addEventListener('click', () => {
            loadInvitationsTab();
        });
        document.getElementById('userOpenInviteBtn')?.addEventListener('click', () => {
            openInviteModal();
        });
        document.getElementById('inviteFilterStatus')?.addEventListener('change', () => {
            if (userViewMode === 'invitations') loadInvitationsTab();
        });

        userSearchBtnEl.addEventListener('click', reloadActiveUserView);
        document.getElementById('userFilterRole').addEventListener('change', reloadActiveUserView);
        const userFilterPartnerEl = document.getElementById('userFilterPartner');
        if (userFilterPartnerEl) {
            userFilterPartnerEl.addEventListener('change', reloadActiveUserView);
        }
        const userFilterSiteEl = document.getElementById('userFilterSite');
        if (userFilterSiteEl) {
            userFilterSiteEl.addEventListener('change', () => {
                resetTabPage('user');
                loadTab('user');
            });
        }
        document.getElementById('userFilterActive').addEventListener('change', () => {
            resetTabPage('user');
            loadTab('user');
        });
        ['userFilterUsername', 'userFilterFullName'].forEach(id => {
            document.getElementById(id).addEventListener('keydown', e => {
                if (e.key === 'Enter') {
                    reloadActiveUserView();
                }
            });
        });
        document.getElementById('userResetBtn').addEventListener('click', () => {
            document.getElementById('userFilterUsername').value = '';
            document.getElementById('userFilterFullName').value = '';
            document.getElementById('userFilterRole').value = '';
            if (userFilterPartnerEl) userFilterPartnerEl.value = '';
            if (userFilterSiteEl) userFilterSiteEl.value = '';
            document.getElementById('userFilterActive').value = '';
            const invStatusEl = document.getElementById('inviteFilterStatus');
            if (invStatusEl) invStatusEl.value = '';
            reloadActiveUserView();
        });
    }
});
