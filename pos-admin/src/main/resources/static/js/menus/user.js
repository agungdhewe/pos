import { formatCell, formatRelativeLogin, populatePartnerSelectEl } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';
import { showNotice } from '../core/ui.js';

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
}

registerMenu('user', {
    idField: 'userId',
    modalTitle: 'Pengguna',
    largeModal: true,
    buildParams(params) {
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
        container.querySelectorAll('.view-user-btn').forEach(btn => {
            btn.addEventListener('click', () => showUserDetail(rows[Number(btn.dataset.idx)]));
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
        userSearchBtnEl.addEventListener('click', () => {
            resetTabPage('user');
            loadTab('user');
        });
        document.getElementById('userFilterRole').addEventListener('change', () => {
            resetTabPage('user');
            loadTab('user');
        });
        const userFilterPartnerEl = document.getElementById('userFilterPartner');
        if (userFilterPartnerEl) {
            userFilterPartnerEl.addEventListener('change', () => {
                resetTabPage('user');
                loadTab('user');
            });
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
                    resetTabPage('user');
                    loadTab('user');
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
            resetTabPage('user');
            loadTab('user');
        });
    }
});
