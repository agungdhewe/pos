import { formatCell, formatRelativeLogin } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';

export async function showUserDetail(userRow) {
    document.getElementById('skuDetailTitle').textContent = `Detail Pengguna — ${userRow.username}`;
    const body = document.getElementById('skuDetailBody');
    body.innerHTML = '<div class="text-center text-muted py-3">Memuat detail pengguna...</div>';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let u = userRow;
    try {
        const res = await fetch(`/api/admin/users/${userRow.userId}`);
        if (res.ok) u = await res.json();
    } catch (_) {}

    const loginInfo = formatRelativeLogin(u.lastLoginAt);
    const fmtTs = ts => ts ? ts.replace('T', ' ').slice(0, 19) : '-';
    const units = u.units || [];
    const unitRowsHtml = units.length
        ? units.map(un => `
            <tr>
                <td>${un.unitId}</td>
                <td><code>${un.unitCode}</code></td>
                <td>${un.unitName}</td>
                <td>${formatCell('isActive', un.isActive)}</td>
            </tr>`).join('')
        : '<tr><td colspan="4" class="text-center text-muted py-3">Belum ada unit bisnis yang ditugaskan ke pengguna ini.</td></tr>';

    const sites = u.sites || [];
    const siteRowsHtml = sites.length
        ? sites.map(st => `
            <tr>
                <td>${st.siteId}</td>
                <td><code>${st.siteCode}</code></td>
                <td>${st.siteName}</td>
                <td>${formatCell('isActive', st.isActive)}</td>
            </tr>`).join('')
        : '<tr><td colspan="4" class="text-center text-muted py-3">Belum ada cabang (site) yang ditugaskan ke pengguna ini.</td></tr>';

    body.innerHTML = `
        <div class="bg-body-tertiary rounded-3 p-3 mb-4">
            <div class="row g-3 small">
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">User ID / Username</div>
                    <div class="fw-semibold">#${u.userId} — <code>${u.username}</code></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Nama Lengkap</div>
                    <div class="fw-semibold">${u.fullName}</div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Email</div>
                    <div class="fw-semibold">${u.email ? `<a href="mailto:${u.email}" class="text-decoration-none">${u.email}</a>` : '<span class="text-body-secondary">Belum diatur</span>'}</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Role</div>
                    <div class="mt-1">${formatCell('roleLabel', null, u)} <span class="text-body-secondary ms-1">(${u.roleName || ''})</span></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Status Akun</div>
                    <div class="mt-1">${formatCell('isActive', u.isActive)}</div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Login Terakhir</div>
                    <div class="fw-semibold">${loginInfo.exact} <span class="ms-1">${loginInfo.badge}</span></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Kredensial Akses</div>
                    <div class="mt-1">
                        <span class="badge ${u.hasPassword ? 'text-bg-success' : 'text-bg-secondary'} me-1">Web Password: ${u.hasPassword ? 'Ada' : 'Belum'}</span>
                        <span class="badge ${u.hasPin ? 'text-bg-success' : 'text-bg-secondary'}">PIN POS: ${u.hasPin ? 'Ada' : 'Belum'}</span>
                    </div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Dibuat / Diperbarui</div>
                    <div class="fw-semibold">${fmtTs(u.createdAt)}<br><span class="text-body-secondary">Update: ${fmtTs(u.updatedAt)}</span></div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Aktivitas Kasir & Sync</div>
                    <div class="fw-semibold">${Number(u.totalShifts ?? 0).toLocaleString('id-ID')} Shift • ${Number(u.totalSalesTx ?? 0).toLocaleString('id-ID')} Transaksi <span class="text-body-secondary">(v${u.syncVersion ?? 1})</span></div>
                </div>
            </div>
        </div>
        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Unit Bisnis yang Dikelola (<code>user_unit</code>)</h6>
            <span class="badge text-bg-primary">${units.length} Unit</span>
        </div>
        <div class="table-responsive mb-4" style="max-height: 180px; overflow-y: auto;">
            <table class="table table-sm table-bordered align-middle mb-0">
                <thead class="table-light"><tr><th>Unit ID</th><th>Kode Unit</th><th>Nama Unit</th><th>Status Unit</th></tr></thead>
                <tbody>${unitRowsHtml}</tbody>
            </table>
        </div>
        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Cabang / Site yang Dikelola (<code>user_site</code>)</h6>
            <span class="badge text-bg-info">${sites.length} Cabang</span>
        </div>
        <div class="table-responsive" style="max-height: 180px; overflow-y: auto;">
            <table class="table table-sm table-bordered align-middle mb-0">
                <thead class="table-light"><tr><th>Site ID</th><th>Kode Cabang</th><th>Nama Cabang</th><th>Status Cabang</th></tr></thead>
                <tbody>${siteRowsHtml}</tbody>
            </table>
        </div>
    `;
}

registerMenu('users', {
    idField: 'userId',
    modalTitle: 'Pengguna',
    largeModal: true,
    buildParams(params) {
        const username = document.getElementById('userFilterUsername')?.value.trim() || '';
        const fullName = document.getElementById('userFilterFullName')?.value.trim() || '';
        const roleId = document.getElementById('userFilterRole')?.value || '';
        const siteId = document.getElementById('userFilterSite')?.value || '';
        const isActive = document.getElementById('userFilterActive')?.value ?? '';
        if (username) params.set('username', username);
        if (fullName) params.set('fullName', fullName);
        if (roleId) params.set('roleId', roleId);
        if (siteId) params.set('siteId', siteId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    renderActions(row, idx, editable, idVal) {
        return `<td class="text-nowrap">
            <button class="btn btn-outline-info btn-sm me-1 view-user-btn" data-idx="${idx}" title="Lihat Detail Pengguna"><i class="bi bi-eye me-1"></i>View</button>` +
            (editable ? `
            <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
            <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
            `</td>`;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-user-btn').forEach(btn => {
            btn.addEventListener('click', () => showUserDetail(rows[Number(btn.dataset.idx)]));
        });
    },
    renderForm(body, row, isEdit) {
        const selectedUnitSet = new Set((row?.unitIds || []).map(Number));
        const selectedSiteSet = new Set((row?.siteIds || []).map(Number));
        const roleOpts = (state.allRolesCache.length ? state.allRolesCache : [
            { roleId: 1, roleCode: 'ADMIN', roleName: 'Administrator' },
            { roleId: 2, roleCode: 'SUPERVISOR', roleName: 'Supervisor' },
            { roleId: 3, roleCode: 'CASHIER', roleName: 'Kasir' }
        ]).map(r => `<option value="${r.roleId}" ${Number(row?.roleId ?? 3) === r.roleId ? 'selected' : ''}>${r.roleCode} — ${r.roleName}</option>`).join('');

        const siteUnitFilterOpts = '<option value="">Semua Unit</option>' +
            state.allUnitsCache.map(u => `<option value="${u.unitId}">${u.unitCode} — ${u.unitName}</option>`).join('');

        body.innerHTML = `
            <div class="row g-2 mb-2">
                <div class="col-md-3">
                    <label class="form-label small">User ID</label>
                    ${isEdit
                        ? `<input type="text" class="form-control form-control-sm bg-body-secondary" value="#${row.userId}" readonly tabindex="-1">
                           <input type="hidden" name="userId" value="${row.userId}">`
                        : `<input type="text" class="form-control form-control-sm bg-body-secondary text-body-secondary" value="Otomatis" disabled tabindex="-1">`}
                </div>
                <div class="col-md-4"><label class="form-label small">Username</label>
                    <input type="text" class="form-control form-control-sm" name="username" value="${row?.username ?? ''}" maxlength="50" required></div>
                <div class="col-md-5"><label class="form-label small">Role</label>
                    <select class="form-select form-select-sm" name="roleId" required>${roleOpts}</select></div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-6"><label class="form-label small">Nama Lengkap</label>
                    <input type="text" class="form-control form-control-sm" name="fullName" value="${row?.fullName ?? ''}" maxlength="100" required></div>
                <div class="col-md-6"><label class="form-label small">Email</label>
                    <input type="email" class="form-control form-control-sm" name="email" value="${row?.email ?? ''}" maxlength="100" placeholder="nama@perusahaan.com"></div>
            </div>
            <div class="row g-2 mb-3">
                <div class="col-md-6"><label class="form-label small">Password Web Admin ${isEdit ? '(kosongkan jika tetap)' : ''}</label>
                    <input type="password" class="form-control form-control-sm" name="passwordHash" value="" placeholder="Password login posadmin"></div>
                <div class="col-md-6"><label class="form-label small">PIN Kasir/Supervisor ${isEdit ? '(kosongkan jika tetap)' : ''}</label>
                    <input type="password" class="form-control form-control-sm" name="pinHash" value="" placeholder="PIN otorisasi POS Desktop"></div>
            </div>

            <div class="border rounded-3 p-3 bg-body-tertiary mb-3">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                    <div>
                        <span class="small fw-semibold">1. Unit Bisnis yang Dikelola</span>
                        <span class="badge text-bg-primary ms-1" id="userUnitCountBadge">0 / ${state.allUnitsCache.length} dipilih</span>
                    </div>
                    <div class="d-flex align-items-center gap-2">
                        <div class="form-check form-check-inline mb-0 me-1">
                            <input class="form-check-input" type="checkbox" id="userUnitOnlyActive" checked>
                            <label class="form-check-label small" for="userUnitOnlyActive">Hanya Aktif</label>
                        </div>
                        <button type="button" class="btn btn-outline-primary btn-sm py-0 px-2" id="userUnitSelectFilteredBtn">Pilih Terfilter</button>
                        <button type="button" class="btn btn-outline-secondary btn-sm py-0 px-2" id="userUnitClearBtn">Reset</button>
                    </div>
                </div>
                <input type="hidden" name="selectedUnitIdsCsv" id="selectedUnitIdsCsv" value="">
                <div class="d-flex flex-wrap gap-1 mb-2" id="userSelectedUnitChips"></div>
                <div class="input-group input-group-sm mb-2">
                    <span class="input-group-text"><i class="bi bi-search"></i></span>
                    <input type="text" class="form-control" id="userUnitSearchInput" placeholder="Cari kode atau nama unit...">
                </div>
                <div class="border rounded-2 bg-body p-2" id="userUnitScrollList" style="max-height: 155px; overflow-y: auto;"></div>
            </div>

            <div class="border rounded-3 p-3 bg-body-tertiary mb-2">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                    <div>
                        <span class="small fw-semibold">2. Cabang / Site yang Dikelola</span>
                        <span class="badge text-bg-info ms-1" id="userSiteCountBadge">0 / ${state.allSitesCache.length} dipilih</span>
                    </div>
                    <div class="d-flex align-items-center gap-2">
                        <div class="form-check form-check-inline mb-0 me-1">
                            <input class="form-check-input" type="checkbox" id="userSiteOnlyActive" checked>
                            <label class="form-check-label small" for="userSiteOnlyActive">Hanya Aktif</label>
                        </div>
                        <button type="button" class="btn btn-outline-primary btn-sm py-0 px-2" id="userSiteSelectFilteredBtn">Pilih Terfilter</button>
                        <button type="button" class="btn btn-outline-secondary btn-sm py-0 px-2" id="userSiteClearBtn">Reset</button>
                    </div>
                </div>
                <input type="hidden" name="selectedSiteIdsCsv" id="selectedSiteIdsCsv" value="">
                <div class="d-flex flex-wrap gap-1 mb-2" id="userSelectedSiteChips"></div>
                <div class="row g-2 mb-2">
                    <div class="col-sm-5">
                        <select class="form-select form-select-sm" id="userSiteUnitSubFilter">${siteUnitFilterOpts}</select>
                    </div>
                    <div class="col-sm-7">
                        <div class="input-group input-group-sm">
                            <span class="input-group-text"><i class="bi bi-search"></i></span>
                            <input type="text" class="form-control" id="userSiteSearchInput" placeholder="Cari kode atau nama cabang...">
                        </div>
                    </div>
                </div>
                <div class="border rounded-2 bg-body p-2" id="userSiteScrollList" style="max-height: 165px; overflow-y: auto;"></div>
            </div>

            <div class="form-check mt-3 pt-2 border-top">
                <input class="form-check-input" type="checkbox" name="isActive" id="crudActive" ${row?.isActive !== false ? 'checked' : ''}>
                <label class="form-check-label small" for="crudActive">Pengguna Aktif</label>
            </div>`;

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

            chipsEl.innerHTML = sortedIds.length
                ? sortedIds.map(uid => {
                    const u = state.allUnitsCache.find(x => x.unitId === uid);
                    const label = u ? `${u.unitCode}` : `Unit ${uid}`;
                    return `<span class="badge text-bg-primary-subtle text-primary-emphasis border d-inline-flex align-items-center gap-1">${label}<button type="button" class="btn-close remove-unit-chip" data-uid="${uid}" style="font-size:0.55rem;" aria-label="Hapus"></button></span>`;
                }).join('')
                : '<span class="small text-body-secondary">Belum ada unit dipilih.</span>';

            chipsEl.querySelectorAll('.remove-unit-chip').forEach(btn => {
                btn.addEventListener('click', () => {
                    selectedUnitSet.delete(Number(btn.dataset.uid));
                    renderUnitPicker();
                });
            });

            const filtered = getFilteredUnits();
            if (!filtered.length) {
                listEl.innerHTML = '<div class="text-center text-muted small py-2">Tidak ada unit yang cocok dengan pencarian.</div>';
                return;
            }
            listEl.innerHTML = filtered.map(u => `
                <label class="d-flex align-items-center justify-content-between py-1 px-2 rounded hover-bg small" style="cursor:pointer;">
                    <span class="d-flex align-items-center gap-2">
                        <input class="form-check-input mt-0 user-unit-item-chk" type="checkbox" value="${u.unitId}" ${selectedUnitSet.has(u.unitId) ? 'checked' : ''}>
                        <span><strong>${u.unitCode}</strong> — ${u.unitName}</span>
                    </span>
                    ${u.isActive ? '<span class="badge text-bg-success-subtle text-success-emphasis">Aktif</span>' : '<span class="badge text-bg-secondary">Nonaktif</span>'}
                </label>`).join('');

            listEl.querySelectorAll('.user-unit-item-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const uid = Number(chk.value);
                    if (chk.checked) selectedUnitSet.add(uid);
                    else selectedUnitSet.delete(uid);
                    renderUnitPicker();
                });
            });
        };

        searchInp.addEventListener('input', renderUnitPicker);
        onlyActiveChk.addEventListener('change', renderUnitPicker);
        document.getElementById('userUnitSelectFilteredBtn').addEventListener('click', () => {
            getFilteredUnits().forEach(u => selectedUnitSet.add(u.unitId));
            renderUnitPicker();
        });
        document.getElementById('userUnitClearBtn').addEventListener('click', () => {
            selectedUnitSet.clear();
            renderUnitPicker();
        });
        renderUnitPicker();

        // Multi-Site Picker
        const siteSearchInp = document.getElementById('userSiteSearchInput');
        const siteUnitSubSel = document.getElementById('userSiteUnitSubFilter');
        const siteOnlyActiveChk = document.getElementById('userSiteOnlyActive');
        const siteListEl = document.getElementById('userSiteScrollList');
        const siteChipsEl = document.getElementById('userSelectedSiteChips');
        const siteBadgeEl = document.getElementById('userSiteCountBadge');
        const hiddenSiteCsvEl = document.getElementById('selectedSiteIdsCsv');

        const getFilteredSites = () => {
            const kw = siteSearchInp.value.trim().toLowerCase();
            const subUid = siteUnitSubSel.value ? Number(siteUnitSubSel.value) : null;
            const onlyAct = siteOnlyActiveChk.checked;
            return state.allSitesCache.filter(s => {
                if (onlyAct && !s.isActive && !selectedSiteSet.has(s.siteId)) return false;
                if (subUid && !(s.unitIds || []).includes(subUid)) return false;
                if (!kw) return true;
                return s.siteCode.toLowerCase().includes(kw)
                    || s.siteName.toLowerCase().includes(kw);
            });
        };

        const renderUserSitePicker = () => {
            const sortedSiteIds = Array.from(selectedSiteSet).sort((a, b) => a - b);
            hiddenSiteCsvEl.value = sortedSiteIds.join(',');
            siteBadgeEl.textContent = `${sortedSiteIds.length} / ${state.allSitesCache.length} dipilih`;

            siteChipsEl.innerHTML = sortedSiteIds.length
                ? sortedSiteIds.map(sid => {
                    const s = state.allSitesCache.find(x => x.siteId === sid);
                    const label = s ? s.siteCode : `Site ${sid}`;
                    return `<span class="badge text-bg-info-subtle text-info-emphasis border d-inline-flex align-items-center gap-1">${label}<button type="button" class="btn-close remove-user-site-chip" data-sid="${sid}" style="font-size:0.55rem;" aria-label="Hapus"></button></span>`;
                }).join('')
                : '<span class="small text-body-secondary">Belum ada cabang dipilih.</span>';

            siteChipsEl.querySelectorAll('.remove-user-site-chip').forEach(btn => {
                btn.addEventListener('click', () => {
                    selectedSiteSet.delete(Number(btn.dataset.sid));
                    renderUserSitePicker();
                });
            });

            const filteredSites = getFilteredSites();
            if (!filteredSites.length) {
                siteListEl.innerHTML = '<div class="text-center text-muted small py-2">Tidak ada cabang yang cocok dengan filter/pencarian.</div>';
                return;
            }
            siteListEl.innerHTML = filteredSites.map(s => {
                const uCodes = (s.units || []).map(u => u.unitCode).join(', ');
                return `
                    <label class="d-flex align-items-center justify-content-between py-1 px-2 rounded hover-bg small" style="cursor:pointer;">
                        <span class="d-flex align-items-center gap-2">
                            <input class="form-check-input mt-0 user-site-item-chk" type="checkbox" value="${s.siteId}" ${selectedSiteSet.has(s.siteId) ? 'checked' : ''}>
                            <span><strong>${s.siteCode}</strong> — ${s.siteName}${uCodes ? ` <span class="text-body-secondary">(${uCodes})</span>` : ''}</span>
                        </span>
                        ${s.isActive ? '<span class="badge text-bg-success-subtle text-success-emphasis">Aktif</span>' : '<span class="badge text-bg-secondary">Nonaktif</span>'}
                    </label>`;
            }).join('');

            siteListEl.querySelectorAll('.user-site-item-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const sid = Number(chk.value);
                    if (chk.checked) selectedSiteSet.add(sid);
                    else selectedSiteSet.delete(sid);
                    renderUserSitePicker();
                });
            });
        };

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
        renderUserSitePicker();
    },
    buildPayload(payload, _form, isEdit) {
        payload.userId = isEdit && payload.userId ? Number(payload.userId) : null;
        payload.roleId = Number(payload.roleId);
        payload.email = payload.email && payload.email.trim() ? payload.email.trim() : null;
        if (!payload.passwordHash) delete payload.passwordHash;
        if (!payload.pinHash) delete payload.pinHash;
        const csv = payload.selectedUnitIdsCsv || '';
        const siteCsv = payload.selectedSiteIdsCsv || '';
        delete payload.selectedUnitIdsCsv;
        delete payload.selectedSiteIdsCsv;
        payload.unitIds = csv ? csv.split(',').filter(Boolean).map(Number) : [];
        payload.siteIds = siteCsv ? siteCsv.split(',').filter(Boolean).map(Number) : [];
    },
    describeForDelete(row) {
        return `Pengguna: ${row.username} — ${row.fullName} (#${row.userId})`;
    },
    initEvents() {
        const userSearchBtnEl = document.getElementById('userSearchBtn');
        if (!userSearchBtnEl) return;
        userSearchBtnEl.addEventListener('click', () => {
            resetTabPage('users');
            loadTab('users');
        });
        document.getElementById('userFilterRole').addEventListener('change', () => {
            resetTabPage('users');
            loadTab('users');
        });
        const userFilterSiteEl = document.getElementById('userFilterSite');
        if (userFilterSiteEl) {
            userFilterSiteEl.addEventListener('change', () => {
                resetTabPage('users');
                loadTab('users');
            });
        }
        document.getElementById('userFilterActive').addEventListener('change', () => {
            resetTabPage('users');
            loadTab('users');
        });
        ['userFilterUsername', 'userFilterFullName'].forEach(id => {
            document.getElementById(id).addEventListener('keydown', e => {
                if (e.key === 'Enter') {
                    resetTabPage('users');
                    loadTab('users');
                }
            });
        });
        document.getElementById('userResetBtn').addEventListener('click', () => {
            document.getElementById('userFilterUsername').value = '';
            document.getElementById('userFilterFullName').value = '';
            document.getElementById('userFilterRole').value = '';
            if (userFilterSiteEl) userFilterSiteEl.value = '';
            document.getElementById('userFilterActive').value = '';
            resetTabPage('users');
            loadTab('users');
        });
    }
});
