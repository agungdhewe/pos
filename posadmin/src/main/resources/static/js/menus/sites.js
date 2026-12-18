import { refreshSiteBrandFilterDropdown } from '../core/cache.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { showNotice } from '../core/ui.js';

export function showSiteDetail(site) {
    document.getElementById('skuDetailTitle').textContent = `Detail Cabang (Site) — ${site.siteCode}`;
    const fmtTs = ts => ts ? ts.replace('T', ' ').slice(0, 19) : '-';
    const units = site.units || [];
    const effectiveBrands = site.effectiveBrands || [];

    const unitRows = units.length
        ? units.map(u => `<tr><td>${u.unitId}</td><td><code>${u.unitCode}</code></td><td>${u.unitName}</td><td>${formatCell('isActive', u.isActive)}</td></tr>`).join('')
        : '<tr><td colspan="4" class="text-center text-muted py-2">Belum ada unit.</td></tr>';

    const brandRows = effectiveBrands.length
        ? effectiveBrands.map(b => `<tr><td>${b.brandId}</td><td><code>${b.brandCode}</code></td><td>${b.brandName}</td><td><span class="badge text-bg-light border text-dark">${b.unitCode}</span></td><td>${formatCell('isActive', b.isActive)}</td></tr>`).join('')
        : '<tr><td colspan="5" class="text-center text-muted py-2">Belum ada brand aktif pada unit terpilih.</td></tr>';

    document.getElementById('skuDetailBody').innerHTML = `
        <div class="bg-body-tertiary rounded-3 p-3 mb-4">
            <div class="row g-3 small">
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Site ID / Kode</div>
                    <div class="fw-semibold">#${site.siteId} — <code>${site.siteCode}</code></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Nama Cabang</div>
                    <div class="fw-semibold">${site.siteName}</div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Status & Terminal</div>
                    <div class="mt-1">${formatCell('isActive', site.isActive)} <span class="ms-2 fw-semibold">${site.terminalCount ?? 0} Terminal</span></div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Jumlah Unit Bisnis</div>
                    <div class="fw-semibold">${units.length} Unit</div>
                </div>
                <div class="col-6 col-md-4">
                    <div class="text-body-secondary">Mode Cakupan Brand</div>
                    <div class="mt-1">${site.allUnitBrands
                        ? '<span class="badge text-bg-success"><i class="bi bi-check2-all me-1"></i>Otomatis Semua Brand Unit</span>'
                        : `<span class="badge text-bg-primary">Pilihan Brand Spesifik (${(site.brandIds || []).length})</span>`}</div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="text-body-secondary">Update Terakhir & Sync</div>
                    <div class="fw-semibold">${fmtTs(site.updatedAt)} <span class="text-body-secondary">(v${site.syncVersion ?? 1})</span></div>
                </div>
            </div>
        </div>

        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Unit Bisnis pada Cabang Ini (<code>site_unit</code>)</h6>
            <span class="badge text-bg-secondary">${units.length} Unit</span>
        </div>
        <div class="table-responsive mb-4" style="max-height: 170px; overflow-y: auto;">
            <table class="table table-sm table-bordered align-middle mb-0">
                <thead class="table-light"><tr><th>ID</th><th>Kode Unit</th><th>Nama Unit</th><th>Status</th></tr></thead>
                <tbody>${unitRows}</tbody>
            </table>
        </div>

        <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="fw-semibold mb-0">Daftar Brand Berlaku Efektif (${site.allUnitBrands ? 'Semua Brand dari Unit Terpilih' : 'Brand Spesifik Terpilih'})</h6>
            <span class="badge text-bg-primary">${effectiveBrands.length} Brand</span>
        </div>
        <div class="table-responsive" style="max-height: 200px; overflow-y: auto;">
            <table class="table table-sm table-bordered align-middle mb-0">
                <thead class="table-light"><tr><th>ID</th><th>Kode Brand</th><th>Nama Brand</th><th>Unit</th><th>Status</th></tr></thead>
                <tbody>${brandRows}</tbody>
            </table>
        </div>
    `;
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();
}

registerMenu('sites', {
    idField: 'siteId',
    modalTitle: 'Cabang (Site)',
    largeModal: true,
    buildParams(params) {
        const q = document.getElementById('siteSearchInput')?.value.trim() || '';
        const unitId = document.getElementById('siteUnitFilter')?.value || '';
        const brandId = document.getElementById('siteBrandFilter')?.value || '';
        const isActive = document.getElementById('siteActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (brandId) params.set('brandId', brandId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    renderActions(row, idx, editable, idVal) {
        return `<td class="text-nowrap">
            <button class="btn btn-outline-info btn-sm me-1 view-site-btn" data-idx="${idx}" title="Lihat Detail Cabang"><i class="bi bi-eye me-1"></i>View</button>` +
            (editable ? `
            <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
            <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
            `</td>`;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-site-btn').forEach(btn => {
            btn.addEventListener('click', () => showSiteDetail(rows[Number(btn.dataset.idx)]));
        });
    },
    renderForm(body, row, isEdit) {
        const selectedSiteUnits = new Set((row?.unitIds || []).map(Number));
        const selectedSiteBrands = new Set((row?.brandIds || []).map(Number));

        body.innerHTML = `
            <div class="row g-2 mb-3">
                <div class="col-md-3">
                    <label class="form-label small">Site ID</label>
                    ${isEdit
                        ? `<input type="text" class="form-control form-control-sm bg-body-secondary" value="#${row.siteId}" readonly tabindex="-1">
                           <input type="hidden" name="siteId" value="${row.siteId}">`
                        : `<input type="text" class="form-control form-control-sm bg-body-secondary text-body-secondary" value="Otomatis" disabled tabindex="-1">`}
                </div>
                <div class="col-md-3"><label class="form-label small">Kode Cabang</label>
                    <input type="text" class="form-control form-control-sm" name="siteCode" value="${row?.siteCode ?? ''}" maxlength="20" placeholder="Mis. JKT03" required></div>
                <div class="col-md-6"><label class="form-label small">Nama Cabang (Site Name)</label>
                    <input type="text" class="form-control form-control-sm" name="siteName" value="${row?.siteName ?? ''}" maxlength="100" required></div>
            </div>

            <div class="border rounded-3 p-3 bg-body-tertiary mb-3">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                    <div>
                        <span class="small fw-semibold">1. Unit Bisnis pada Cabang Ini</span>
                        <span class="badge text-bg-primary ms-1" id="siteUnitCountBadge">0 / ${state.allUnitsCache.length} dipilih</span>
                    </div>
                    <div class="d-flex align-items-center gap-2">
                        <div class="form-check form-check-inline mb-0 me-1">
                            <input class="form-check-input" type="checkbox" id="siteUnitOnlyActive" checked>
                            <label class="form-check-label small" for="siteUnitOnlyActive">Hanya Aktif</label>
                        </div>
                        <button type="button" class="btn btn-outline-primary btn-sm py-0 px-2" id="siteUnitSelectFilteredBtn">Pilih Terfilter</button>
                        <button type="button" class="btn btn-outline-secondary btn-sm py-0 px-2" id="siteUnitClearBtn">Reset</button>
                    </div>
                </div>
                <input type="hidden" name="siteUnitIdsCsv" id="siteUnitIdsCsv" value="">
                <div class="d-flex flex-wrap gap-1 mb-2" id="siteSelectedUnitChips"></div>
                <div class="input-group input-group-sm mb-2">
                    <span class="input-group-text"><i class="bi bi-search"></i></span>
                    <input type="text" class="form-control" id="siteUnitSearchInput" placeholder="Cari kode atau nama unit...">
                </div>
                <div class="border rounded-2 bg-body p-2" id="siteUnitScrollList" style="max-height: 160px; overflow-y: auto;"></div>
            </div>

            <div class="border rounded-3 p-3 bg-body-tertiary mb-2">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                    <div>
                        <span class="small fw-semibold">2. Cakupan Brand pada Cabang Ini <span class="text-body-secondary fw-normal">(Opsional)</span></span>
                    </div>
                    <div class="d-flex align-items-center gap-2">
                        <button type="button" class="btn btn-outline-primary btn-sm py-0 px-2" id="siteBrandSelectFilteredBtn">Pilih Brand Terfilter</button>
                        <button type="button" class="btn btn-outline-success btn-sm py-0 px-2" id="siteBrandClearBtn">Kosongkan (Semua Brand Unit)</button>
                    </div>
                </div>
                <div id="siteBrandModeBanner" class="mb-2"></div>
                <input type="hidden" name="siteBrandIdsCsv" id="siteBrandIdsCsv" value="">
                <div class="d-flex flex-wrap gap-1 mb-2" id="siteSelectedBrandChips"></div>
                <div class="row g-2 mb-2">
                    <div class="col-sm-5">
                        <select class="form-select form-select-sm" id="siteBrandUnitSubFilter">
                            <option value="">Semua Unit Terpilih</option>
                        </select>
                    </div>
                    <div class="col-sm-7">
                        <div class="input-group input-group-sm">
                            <span class="input-group-text"><i class="bi bi-search"></i></span>
                            <input type="text" class="form-control" id="siteBrandSearchInput" placeholder="Cari kode atau nama brand...">
                        </div>
                    </div>
                </div>
                <div class="border rounded-2 bg-body p-2" id="siteBrandScrollList" style="max-height: 165px; overflow-y: auto;"></div>
            </div>

            <div class="form-check mt-3 pt-2 border-top">
                <input class="form-check-input" type="checkbox" name="isActive" id="crudActive" ${row?.isActive !== false ? 'checked' : ''}>
                <label class="form-check-label small" for="crudActive">Cabang Aktif</label>
            </div>`;

        const uSearch = document.getElementById('siteUnitSearchInput');
        const uOnlyActive = document.getElementById('siteUnitOnlyActive');
        const uListEl = document.getElementById('siteUnitScrollList');
        const uChipsEl = document.getElementById('siteSelectedUnitChips');
        const uBadgeEl = document.getElementById('siteUnitCountBadge');
        const uCsvEl = document.getElementById('siteUnitIdsCsv');

        const bSearch = document.getElementById('siteBrandSearchInput');
        const bUnitSub = document.getElementById('siteBrandUnitSubFilter');
        const bListEl = document.getElementById('siteBrandScrollList');
        const bChipsEl = document.getElementById('siteSelectedBrandChips');
        const bBannerEl = document.getElementById('siteBrandModeBanner');
        const bCsvEl = document.getElementById('siteBrandIdsCsv');

        const getFilteredUnits = () => {
            const kw = uSearch.value.trim().toLowerCase();
            const onlyAct = uOnlyActive.checked;
            return state.allUnitsCache.filter(u => {
                if (onlyAct && !u.isActive && !selectedSiteUnits.has(u.unitId)) return false;
                if (!kw) return true;
                return u.unitCode.toLowerCase().includes(kw)
                    || u.unitName.toLowerCase().includes(kw)
                    || (u.description || '').toLowerCase().includes(kw);
            });
        };

        const getAvailableBrandsForSelectedUnits = () =>
            state.allBrandsCache.filter(b => selectedSiteUnits.has(b.unitId));

        const getFilteredBrands = () => {
            const kw = bSearch.value.trim().toLowerCase();
            const subUid = bUnitSub.value;
            return getAvailableBrandsForSelectedUnits().filter(b => {
                if (subUid && String(b.unitId) !== String(subUid)) return false;
                if (!kw) return true;
                return b.brandCode.toLowerCase().includes(kw)
                    || b.brandName.toLowerCase().includes(kw)
                    || (b.unitCode || '').toLowerCase().includes(kw);
            });
        };

        const pruneOrphanBrands = () => {
            Array.from(selectedSiteBrands).forEach(bid => {
                const br = state.allBrandsCache.find(x => x.brandId === bid);
                if (!br || !selectedSiteUnits.has(br.unitId)) {
                    selectedSiteBrands.delete(bid);
                }
            });
        };

        const renderSiteBrandPicker = () => {
            pruneOrphanBrands();
            const availBrands = getAvailableBrandsForSelectedUnits();
            const sortedBIds = Array.from(selectedSiteBrands).sort((a, b) => a - b);
            bCsvEl.value = sortedBIds.join(',');

            const curSub = bUnitSub.value;
            const chosenUnits = state.allUnitsCache.filter(u => selectedSiteUnits.has(u.unitId));
            bUnitSub.innerHTML = '<option value="">Semua Unit Terpilih</option>' +
                chosenUnits.map(u => `<option value="${u.unitId}">${u.unitCode} — ${u.unitName}</option>`).join('');
            bUnitSub.value = chosenUnits.some(u => String(u.unitId) === String(curSub)) ? curSub : '';

            if (!selectedSiteUnits.size) {
                bBannerEl.innerHTML = '<div class="alert alert-warning py-1 px-2 small mb-0">Pilih minimal 1 Unit Bisnis terlebih dahulu di atas.</div>';
                bChipsEl.innerHTML = '';
                bListEl.innerHTML = '<div class="text-center text-muted small py-2">Belum ada Unit dipilih.</div>';
                return;
            }

            if (sortedBIds.length === 0) {
                bBannerEl.innerHTML = `<div class="alert alert-success py-1 px-2 small mb-0"><i class="bi bi-check2-all me-1"></i><strong>Mode Otomatis: Semua Brand pada Unit Terpilih (${availBrands.length} Brand)</strong> — Karena dikosongkan, seluruh brand di unit terpilih otomatis berlaku di cabang ini.</div>`;
                bChipsEl.innerHTML = '';
            } else {
                bBannerEl.innerHTML = `<div class="alert alert-primary py-1 px-2 small mb-0"><i class="bi bi-funnel me-1"></i><strong>Mode Brand Spesifik (${sortedBIds.length} dari ${availBrands.length} Brand dipilih)</strong> — Hanya brand yang dicentang yang berlaku di cabang ini.</div>`;
                bChipsEl.innerHTML = sortedBIds.map(bid => {
                    const br = state.allBrandsCache.find(x => x.brandId === bid);
                    const lbl = br ? `${br.brandCode}` : `Brand ${bid}`;
                    return `<span class="badge text-bg-primary-subtle text-primary-emphasis border d-inline-flex align-items-center gap-1">${lbl}<button type="button" class="btn-close remove-site-brand-chip" data-bid="${bid}" style="font-size:0.55rem;"></button></span>`;
                }).join('');
                bChipsEl.querySelectorAll('.remove-site-brand-chip').forEach(btn => {
                    btn.addEventListener('click', () => {
                        selectedSiteBrands.delete(Number(btn.dataset.bid));
                        renderSiteBrandPicker();
                    });
                });
            }

            const filteredBrands = getFilteredBrands();
            if (!filteredBrands.length) {
                bListEl.innerHTML = '<div class="text-center text-muted small py-2">Tidak ada brand pada filter unit/pencarian ini.</div>';
                return;
            }
            bListEl.innerHTML = filteredBrands.map(b => `
                <label class="d-flex align-items-center justify-content-between py-1 px-2 rounded small" style="cursor:pointer;">
                    <span class="d-flex align-items-center gap-2">
                        <input class="form-check-input mt-0 site-brand-item-chk" type="checkbox" value="${b.brandId}" ${selectedSiteBrands.has(b.brandId) ? 'checked' : ''}>
                        <span><strong>${b.brandCode}</strong> — ${b.brandName}</span>
                    </span>
                    <span class="badge text-bg-light border text-dark">${b.unitCode || ('Unit ' + b.unitId)}</span>
                </label>`).join('');

            bListEl.querySelectorAll('.site-brand-item-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const bid = Number(chk.value);
                    if (chk.checked) selectedSiteBrands.add(bid);
                    else selectedSiteBrands.delete(bid);
                    renderSiteBrandPicker();
                });
            });
        };

        const renderSiteUnitPicker = () => {
            const sortedUIds = Array.from(selectedSiteUnits).sort((a, b) => a - b);
            uCsvEl.value = sortedUIds.join(',');
            uBadgeEl.textContent = `${sortedUIds.length} / ${state.allUnitsCache.length} dipilih`;

            uChipsEl.innerHTML = sortedUIds.length
                ? sortedUIds.map(uid => {
                    const u = state.allUnitsCache.find(x => x.unitId === uid);
                    const lbl = u ? u.unitCode : `Unit ${uid}`;
                    return `<span class="badge text-bg-primary-subtle text-primary-emphasis border d-inline-flex align-items-center gap-1">${lbl}<button type="button" class="btn-close remove-site-unit-chip" data-uid="${uid}" style="font-size:0.55rem;"></button></span>`;
                }).join('')
                : '<span class="small text-danger">Wajib pilih minimal 1 Unit Bisnis.</span>';

            uChipsEl.querySelectorAll('.remove-site-unit-chip').forEach(btn => {
                btn.addEventListener('click', () => {
                    selectedSiteUnits.delete(Number(btn.dataset.uid));
                    renderSiteUnitPicker();
                });
            });

            const filtered = getFilteredUnits();
            uListEl.innerHTML = filtered.length
                ? filtered.map(u => `
                    <label class="d-flex align-items-center justify-content-between py-1 px-2 rounded small" style="cursor:pointer;">
                        <span class="d-flex align-items-center gap-2">
                            <input class="form-check-input mt-0 site-unit-item-chk" type="checkbox" value="${u.unitId}" ${selectedSiteUnits.has(u.unitId) ? 'checked' : ''}>
                            <span><strong>${u.unitCode}</strong> — ${u.unitName}</span>
                        </span>
                        ${u.isActive ? '<span class="badge text-bg-success-subtle text-success-emphasis">Aktif</span>' : '<span class="badge text-bg-secondary">Nonaktif</span>'}
                    </label>`).join('')
                : '<div class="text-center text-muted small py-2">Tidak ada unit yang cocok.</div>';

            uListEl.querySelectorAll('.site-unit-item-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const uid = Number(chk.value);
                    if (chk.checked) selectedSiteUnits.add(uid);
                    else selectedSiteUnits.delete(uid);
                    renderSiteUnitPicker();
                });
            });

            renderSiteBrandPicker();
        };

        uSearch.addEventListener('input', renderSiteUnitPicker);
        uOnlyActive.addEventListener('change', renderSiteUnitPicker);
        document.getElementById('siteUnitSelectFilteredBtn').addEventListener('click', () => {
            getFilteredUnits().forEach(u => selectedSiteUnits.add(u.unitId));
            renderSiteUnitPicker();
        });
        document.getElementById('siteUnitClearBtn').addEventListener('click', () => {
            selectedSiteUnits.clear();
            selectedSiteBrands.clear();
            renderSiteUnitPicker();
        });

        bSearch.addEventListener('input', renderSiteBrandPicker);
        bUnitSub.addEventListener('change', renderSiteBrandPicker);
        document.getElementById('siteBrandSelectFilteredBtn').addEventListener('click', () => {
            getFilteredBrands().forEach(b => selectedSiteBrands.add(b.brandId));
            renderSiteBrandPicker();
        });
        document.getElementById('siteBrandClearBtn').addEventListener('click', () => {
            selectedSiteBrands.clear();
            renderSiteBrandPicker();
        });

        renderSiteUnitPicker();
    },
    buildPayload(payload, _form, isEdit) {
        payload.siteId = isEdit && payload.siteId ? Number(payload.siteId) : null;
        const uCsv = payload.siteUnitIdsCsv || '';
        const bCsv = payload.siteBrandIdsCsv || '';
        delete payload.siteUnitIdsCsv;
        delete payload.siteBrandIdsCsv;
        payload.unitIds = uCsv ? uCsv.split(',').filter(Boolean).map(Number) : [];
        payload.brandIds = bCsv ? bCsv.split(',').filter(Boolean).map(Number) : [];
        if (payload.unitIds.length === 0) {
            showNotice('Minimal 1 Unit Bisnis wajib dipilih untuk Cabang (Site).', 'warning');
            return false;
        }
        return true;
    },
    describeForDelete(row) {
        return `Cabang (Site): ${row.siteCode} — ${row.siteName} (#${row.siteId})`;
    },
    initEvents() {
        const siteSearchBtnEl = document.getElementById('siteSearchBtn');
        if (!siteSearchBtnEl) return;
        siteSearchBtnEl.addEventListener('click', () => {
            resetTabPage('sites');
            loadTab('sites');
        });
        document.getElementById('siteUnitFilter').addEventListener('change', () => {
            refreshSiteBrandFilterDropdown();
            resetTabPage('sites');
            loadTab('sites');
        });
        document.getElementById('siteBrandFilter').addEventListener('change', () => {
            resetTabPage('sites');
            loadTab('sites');
        });
        document.getElementById('siteActiveFilter').addEventListener('change', () => {
            resetTabPage('sites');
            loadTab('sites');
        });
        document.getElementById('siteSearchInput').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('sites');
                loadTab('sites');
            }
        });
        document.getElementById('siteResetBtn').addEventListener('click', () => {
            document.getElementById('siteSearchInput').value = '';
            document.getElementById('siteUnitFilter').value = '';
            refreshSiteBrandFilterDropdown();
            document.getElementById('siteBrandFilter').value = '';
            document.getElementById('siteActiveFilter').value = '';
            resetTabPage('sites');
            loadTab('sites');
        });
    }
});
