import { DAY_LABELS } from '../core/config.js';
import { buildUnitSelectOptions, escapeHtml, formatCell, formatNumberComma, formatValidDays } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { showConfirmDialog, showNotice } from '../core/ui.js';

async function getPromoTargetOptions() {
    if (state.cachedPromoTargetOptions) return state.cachedPromoTargetOptions;
    const res = await fetch('/api/admin/promos/target-options');
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    state.cachedPromoTargetOptions = await res.json();
    return state.cachedPromoTargetOptions;
}

export async function showPromoRulesModal(promoId, activeSubTab = 'items') {
    const modalEl = document.getElementById('promoRulesModal');
    const titleEl = document.getElementById('promoRulesTitle');
    const bodyEl = document.getElementById('promoRulesBody');
    titleEl.textContent = 'Atur Item, Cabang & Tier Promo';
    bodyEl.innerHTML = '<div class="text-center text-muted py-4">Memuat detail aturan promo...</div>';
    bootstrap.Modal.getOrCreateInstance(modalEl).show();

    try {
        state.cachedPromoTargetOptions = null;
        const [detailRes, options] = await Promise.all([
            fetch(`/api/admin/promos/${promoId}/details`),
            getPromoTargetOptions()
        ]);
        if (!detailRes.ok) throw new Error(`HTTP ${detailRes.status}`);
        const detail = await detailRes.json();
        const p = detail.promo;
        titleEl.textContent = `Atur Promo — ${p.promoCode} (${p.promoName})`;

        const typeHints = {
            ITEM_DISC: 'Tambahkan SKU, Brand, atau Kategori yang mendapatkan potongan harga item (Peran: TRIGGER).',
            TX_DISC: 'Promo diskon transaksi berdasarkan minimum belanja. Tambahkan item TRIGGER hanya jika ingin membatasi produk tertentu.',
            BUY_X_GET_Y: 'Tambahkan item syarat beli sebagai TRIGGER (mis. Min Qty 2) dan item hadiah/diskon sebagai REWARD (mis. Min Qty 1).',
            BUNDLE: 'Tambahkan seluruh item komponen paket bundling dengan peran TRIGGER beserta Min Qty masing-masing.'
        };

        const timeWindow = (p.validTimeFrom || p.validTimeTo)
            ? `${(p.validTimeFrom || '00:00').slice(0, 5)} - ${(p.validTimeTo || '23:59').slice(0, 5)}`
            : 'Sepanjang Hari';

        const selectedSiteIds = new Set((detail.sites || []).map(s => s.siteId));

        const itemRowsHtml = (detail.items || []).length
            ? detail.items.map(it => `
                <tr>
                    <td><span class="badge text-bg-secondary">${it.targetType}</span></td>
                    <td><code>${it.targetCode}</code></td>
                    <td>${it.targetLabel}</td>
                    <td><span class="badge ${it.itemRole === 'REWARD' ? 'text-bg-warning' : 'text-bg-primary'}">${it.itemRole}</span></td>
                    <td class="text-end">${Number(it.minQty).toLocaleString('id-ID')}</td>
                    ${state.isAdmin ? `<td class="text-end"><button type="button" class="btn btn-outline-danger btn-sm del-promo-item-btn" data-item-id="${it.promoItemId}" data-item-label="${escapeHtml(it.targetType + ': ' + it.targetCode + ' (' + it.itemRole + ')')}">Hapus</button></td>` : ''}
                </tr>`).join('')
            : `<tr><td colspan="${state.isAdmin ? 6 : 5}" class="text-center text-muted py-3">Belum ada target item promo.</td></tr>`;

        const promoUnitObj = (options.units || []).find(u => u.unitId === p.unitId);
        const promoBrandObj = p.brandId ? (options.brands || []).find(b => b.brandId === p.brandId) : null;
        const scopeSummaryText = promoBrandObj
            ? `${promoUnitObj ? promoUnitObj.unitCode : ('Unit ' + p.unitId)} • Khusus Brand ${promoBrandObj.brandCode}`
            : `${promoUnitObj ? promoUnitObj.unitCode : ('Unit ' + p.unitId)} • Semua Barang di Unit`;

        const unitSites = (options.sites || []).filter(s =>
            (s.unitIds || []).includes(p.unitId)
            && (!p.brandId || !(s.explicitBrandIds || []).length || s.explicitBrandIds.includes(p.brandId))
        );
        const siteChecksHtml = unitSites.length
            ? unitSites.map(s => `
            <div class="col-md-6">
                <label class="border rounded-3 p-2 d-flex align-items-center gap-2 w-100" style="cursor:pointer;">
                    <input class="form-check-input mt-0 promo-site-chk" type="checkbox" value="${s.siteId}" ${selectedSiteIds.has(s.siteId) ? 'checked' : ''} ${state.isAdmin ? '' : 'disabled'}>
                    <span><strong>${s.siteCode}</strong> — ${s.siteName}</span>
                </label>
            </div>`).join('')
            : '<div class="col-12 text-muted small">Belum ada cabang aktif pada Unit ini.</div>';

        const tierRowsHtml = (detail.tiers || []).length
            ? detail.tiers.map(tr => `
                <tr>
                    <td class="text-end">${Number(tr.minQty).toLocaleString('id-ID')}</td>
                    <td><span class="badge text-bg-info">${tr.customerTier}</span></td>
                    <td>${tr.discountType}</td>
                    <td class="text-end fw-semibold">${tr.discountType === 'RATE' ? Number(tr.discountValue) + '%' : 'Rp ' + formatNumberComma(tr.discountValue)}</td>
                    ${state.isAdmin ? `<td class="text-end"><button type="button" class="btn btn-outline-danger btn-sm del-promo-tier-btn" data-tier-id="${tr.promoTierId}" data-tier-label="${escapeHtml('Min Qty ' + Number(tr.minQty) + ' • Tier ' + tr.customerTier + ' (' + tr.discountType + ' ' + tr.discountValue + ')')}">Hapus</button></td>` : ''}
                </tr>`).join('')
            : `<tr><td colspan="${state.isAdmin ? 5 : 4}" class="text-center text-muted py-3">Belum ada aturan tier / member khusus.</td></tr>`;

        bodyEl.innerHTML = `
            <div class="bg-body-tertiary rounded-3 p-3 mb-3">
                <div class="row g-3 small">
                    <div class="col-6 col-md-3">
                        <div class="text-body-secondary">Cakupan Unit / Brand</div>
                        <div class="fw-semibold mt-1">${scopeSummaryText}</div>
                    </div>
                    <div class="col-6 col-md-3">
                        <div class="text-body-secondary">Tipe & Benefit</div>
                        <div class="fw-semibold mt-1">${formatCell('promoType', p.promoType, p)} ${formatCell('promoBenefit', null, p)}</div>
                    </div>
                    <div class="col-6 col-md-2">
                        <div class="text-body-secondary">Min. Transaksi</div>
                        <div class="fw-semibold">Rp ${formatNumberComma(p.minTxAmount)}</div>
                    </div>
                    <div class="col-6 col-md-2">
                        <div class="text-body-secondary">Periode</div>
                        <div class="fw-semibold">${p.startAt ? p.startAt.replace('T', ' ').slice(0, 10) : '-'} s/d ${p.endAt ? p.endAt.replace('T', ' ').slice(0, 10) : '-'}</div>
                    </div>
                    <div class="col-12 col-md-2">
                        <div class="text-body-secondary">Hari & Jam</div>
                        <div class="fw-semibold">${formatValidDays(p.validDays)} (${timeWindow})</div>
                    </div>
                </div>
            </div>

            <ul class="nav nav-tabs mb-3" role="tablist">
                <li class="nav-item" role="presentation">
                    <button class="nav-link ${activeSubTab === 'items' ? 'active' : ''}" data-bs-toggle="tab" data-bs-target="#promoItemsPane" type="button">
                        <i class="bi bi-box-seam me-1"></i>Item Promo <span class="badge text-bg-secondary ms-1">${detail.items.length}</span>
                    </button>
                </li>
                <li class="nav-item" role="presentation">
                    <button class="nav-link ${activeSubTab === 'sites' ? 'active' : ''}" data-bs-toggle="tab" data-bs-target="#promoSitesPane" type="button">
                        <i class="bi bi-shop me-1"></i>Scope Cabang <span class="badge text-bg-secondary ms-1">${detail.sites.length ? detail.sites.length + ' Cabang' : 'Semua'}</span>
                    </button>
                </li>
                <li class="nav-item" role="presentation">
                    <button class="nav-link ${activeSubTab === 'tiers' ? 'active' : ''}" data-bs-toggle="tab" data-bs-target="#promoTiersPane" type="button">
                        <i class="bi bi-layers me-1"></i>Harga Bertingkat / Member <span class="badge text-bg-secondary ms-1">${detail.tiers.length}</span>
                    </button>
                </li>
            </ul>

            <div class="tab-content">
                <div class="tab-pane fade ${activeSubTab === 'items' ? 'show active' : ''}" id="promoItemsPane">
                    <div class="alert alert-info py-2 px-3 small mb-3">
                        <i class="bi bi-info-circle me-1"></i>${typeHints[p.promoType] || ''}
                    </div>
                    ${state.isAdmin ? `
                    <form id="addPromoItemForm" class="card border bg-body-tertiary p-3 mb-3">
                        <div class="row g-2 align-items-end">
                            <div class="col-md-2">
                                <label class="form-label small mb-1">Tipe Target</label>
                                <select class="form-select form-select-sm" id="promoTargetType">
                                    ${!p.brandId ? '<option value="UNIT">UNIT (Semua Barang Unit)</option>' : ''}
                                    <option value="SKU" selected>SKU (Produk)</option>
                                    <option value="CATEGORY">CATEGORY (Kategori)</option>
                                    <option value="BRAND">BRAND (Merek)</option>
                                </select>
                            </div>
                            <div class="col-md-5">
                                <label class="form-label small mb-1">Pilih Produk / Kategori / Brand</label>
                                <input type="text" class="form-control form-control-sm mb-1" id="promoSkuQuickSearch" placeholder="Ketik untuk filter daftar SKU...">
                                <select class="form-select form-select-sm" id="promoTargetCodeSelect" required></select>
                            </div>
                            <div class="col-md-2">
                                <label class="form-label small mb-1">Peran Item</label>
                                <select class="form-select form-select-sm" id="promoItemRole">
                                    <option value="TRIGGER">TRIGGER (Syarat)</option>
                                    <option value="REWARD" ${p.promoType === 'BUY_X_GET_Y' ? 'selected' : ''}>REWARD (Hadiah)</option>
                                </select>
                            </div>
                            <div class="col-md-1">
                                <label class="form-label small mb-1">Min Qty</label>
                                <input type="number" step="0.001" min="0.001" class="form-control form-control-sm" id="promoItemMinQty" value="1" required>
                            </div>
                            <div class="col-md-2">
                                <button type="submit" class="btn btn-success btn-sm w-100">+ Tambah Item</button>
                            </div>
                        </div>
                    </form>` : ''}
                    <div class="table-responsive">
                        <table class="table table-sm table-bordered align-middle mb-0">
                            <thead>
                                <tr>
                                    <th>Tipe</th>
                                    <th>Kode Target</th>
                                    <th>Nama / Deskripsi</th>
                                    <th>Peran</th>
                                    <th class="text-end">Min Qty</th>
                                    ${state.isAdmin ? '<th class="text-end">Aksi</th>' : ''}
                                </tr>
                            </thead>
                            <tbody>${itemRowsHtml}</tbody>
                        </table>
                    </div>
                </div>

                <div class="tab-pane fade ${activeSubTab === 'sites' ? 'show active' : ''}" id="promoSitesPane">
                    <div class="alert alert-secondary py-2 px-3 small mb-3">
                        Pilih cabang tempat promo ini berlaku. <strong>Jika tidak ada cabang yang dicentang</strong>, maka promo berlaku secara <strong>Nasional (Semua Cabang)</strong>.
                    </div>
                    <div class="row g-2 mb-3">${siteChecksHtml}</div>
                    ${state.isAdmin ? `
                    <div class="d-flex gap-2">
                        <button type="button" class="btn btn-primary btn-sm" id="savePromoSitesBtn">Simpan Scope Cabang</button>
                        <button type="button" class="btn btn-outline-secondary btn-sm" id="clearPromoSitesBtn">Berlaku Semua Cabang (Reset)</button>
                    </div>` : ''}
                </div>

                <div class="tab-pane fade ${activeSubTab === 'tiers' ? 'show active' : ''}" id="promoTiersPane">
                    <div class="alert alert-secondary py-2 px-3 small mb-3">
                        Opsional: atur diskon bertingkat berdasarkan jumlah pembelian minimum atau tier pelanggan (mis. beli &ge; 2 untuk VIP diskon 15%).
                    </div>
                    ${state.isAdmin ? `
                    <form id="addPromoTierForm" class="card border bg-body-tertiary p-3 mb-3">
                        <div class="row g-2 align-items-end">
                            <div class="col-md-2">
                                <label class="form-label small mb-1">Min Qty</label>
                                <input type="number" step="0.001" min="0.001" class="form-control form-control-sm" id="tierMinQty" value="1" required>
                            </div>
                            <div class="col-md-3">
                                <label class="form-label small mb-1">Tier Pelanggan</label>
                                <select class="form-select form-select-sm" id="tierCustomer">
                                    <option value="ALL">ALL (Semua)</option>
                                    <option value="REGULAR">REGULAR</option>
                                    <option value="MEMBER">MEMBER</option>
                                    <option value="VIP">VIP</option>
                                </select>
                            </div>
                            <div class="col-md-3">
                                <label class="form-label small mb-1">Tipe Diskon</label>
                                <select class="form-select form-select-sm" id="tierDiscType">
                                    <option value="RATE">RATE (%)</option>
                                    <option value="VALUE">VALUE (Nominal Rp)</option>
                                </select>
                            </div>
                            <div class="col-md-2">
                                <label class="form-label small mb-1">Nilai Diskon</label>
                                <input type="number" step="0.01" min="0" class="form-control form-control-sm" id="tierDiscValue" value="10" required>
                            </div>
                            <div class="col-md-2">
                                <button type="submit" class="btn btn-success btn-sm w-100">+ Tambah Tier</button>
                            </div>
                        </div>
                    </form>` : ''}
                    <div class="table-responsive">
                        <table class="table table-sm table-bordered align-middle mb-0">
                            <thead>
                                <tr>
                                    <th class="text-end">Min Qty</th>
                                    <th>Tier Pelanggan</th>
                                    <th>Tipe Diskon</th>
                                    <th class="text-end">Nilai Diskon</th>
                                    ${state.isAdmin ? '<th class="text-end">Aksi</th>' : ''}
                                </tr>
                            </thead>
                            <tbody>${tierRowsHtml}</tbody>
                        </table>
                    </div>
                </div>
            </div>
        `;

        if (state.isAdmin) {
            const typeSelect = document.getElementById('promoTargetType');
            const codeSelect = document.getElementById('promoTargetCodeSelect');
            const skuSearch = document.getElementById('promoSkuQuickSearch');

            const scopedSkus = (options.skus || []).filter(s =>
                s.unitId === p.unitId && (!p.brandId || s.brandId === p.brandId)
            );
            const scopedBrands = (options.brands || []).filter(b =>
                b.unitId === p.unitId && (!p.brandId || b.brandId === p.brandId)
            );
            const scopedCategories = Array.from(new Set(scopedSkus.map(s => s.category).filter(Boolean))).sort();

            const populateTargetOptions = () => {
                const t = typeSelect.value;
                skuSearch.classList.toggle('d-none', t !== 'SKU');
                if (t === 'UNIT') {
                    codeSelect.innerHTML = promoUnitObj
                        ? `<option value="${promoUnitObj.unitCode}">${promoUnitObj.unitCode} — Semua Barang di ${promoUnitObj.unitName}</option>`
                        : `<option value="${p.unitId}">Unit ${p.unitId}</option>`;
                } else if (t === 'SKU') {
                    const kw = skuSearch.value.trim().toLowerCase();
                    const filtered = scopedSkus.filter(s =>
                        !kw || s.skuCode.toLowerCase().includes(kw) || (s.skuName || '').toLowerCase().includes(kw)
                    );
                    codeSelect.innerHTML = filtered.length
                        ? filtered.map(s => `<option value="${s.skuCode}">${s.skuCode} — ${s.skuName} (${s.brandCode || '-'} • ${s.category || '-'} • Rp ${formatNumberComma(s.sellprice)})</option>`).join('')
                        : '<option value="">Tidak ada SKU cocok pada cakupan Unit/Brand promo ini</option>';
                } else if (t === 'BRAND') {
                    codeSelect.innerHTML = scopedBrands.length
                        ? scopedBrands.map(b => `<option value="${b.brandCode}">${b.brandCode} — ${b.brandName} (ID: ${b.brandId})</option>`).join('')
                        : '<option value="">Tidak ada Brand pada Unit ini</option>';
                } else {
                    const cats = scopedCategories.length ? scopedCategories : (options.categories || []);
                    codeSelect.innerHTML = cats.map(c => `<option value="${c}">${c}</option>`).join('');
                }
            };

            typeSelect.addEventListener('change', populateTargetOptions);
            skuSearch.addEventListener('input', populateTargetOptions);
            populateTargetOptions();

            document.getElementById('addPromoItemForm').addEventListener('submit', async ev => {
                ev.preventDefault();
                if (!codeSelect.value) return;
                const res = await fetch(`/api/admin/promos/${promoId}/items`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        targetType: typeSelect.value,
                        targetCode: codeSelect.value,
                        itemRole: document.getElementById('promoItemRole').value,
                        minQty: Number(document.getElementById('promoItemMinQty').value || 1)
                    })
                });
                if (!res.ok) {
                    showNotice(`Gagal menambah item: ${await res.text()}`, 'danger');
                    return;
                }
                showNotice('Item promo berhasil ditambahkan.', 'success');
                await showPromoRulesModal(promoId, 'items');
                if (state.currentTab === 'promos') loadTab('promos');
            });

            bodyEl.querySelectorAll('.del-promo-item-btn').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const confirmed = await showConfirmDialog({
                        title: 'Konfirmasi Hapus Item Promo',
                        message: 'Apakah Anda yakin ingin menghapus target item promo berikut?',
                        itemLabel: btn.dataset.itemLabel || `Item #${btn.dataset.itemId}`
                    });
                    if (!confirmed) return;
                    const res = await fetch(`/api/admin/promos/${promoId}/items/${btn.dataset.itemId}`, { method: 'DELETE' });
                    if (!res.ok) {
                        showNotice(`Gagal menghapus item: HTTP ${res.status}`, 'danger');
                        return;
                    }
                    showNotice('Item promo berhasil dihapus.', 'success');
                    await showPromoRulesModal(promoId, 'items');
                    if (state.currentTab === 'promos') loadTab('promos');
                });
            });

            const saveSites = async siteIds => {
                const res = await fetch(`/api/admin/promos/${promoId}/sites`, {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ siteIds })
                });
                if (!res.ok) {
                    showNotice(`Gagal menyimpan cabang: ${await res.text() || ('HTTP ' + res.status)}`, 'danger');
                    return;
                }
                showNotice('Cakupan cabang promo berhasil disimpan.', 'success');
                await showPromoRulesModal(promoId, 'sites');
                if (state.currentTab === 'promos') loadTab('promos');
            };

            document.getElementById('savePromoSitesBtn').addEventListener('click', () => {
                const ids = Array.from(bodyEl.querySelectorAll('.promo-site-chk:checked')).map(c => Number(c.value));
                saveSites(ids);
            });
            document.getElementById('clearPromoSitesBtn').addEventListener('click', () => saveSites([]));

            document.getElementById('addPromoTierForm').addEventListener('submit', async ev => {
                ev.preventDefault();
                const res = await fetch(`/api/admin/promos/${promoId}/tiers`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        minQty: Number(document.getElementById('tierMinQty').value || 1),
                        customerTier: document.getElementById('tierCustomer').value,
                        discountType: document.getElementById('tierDiscType').value,
                        discountValue: Number(document.getElementById('tierDiscValue').value || 0)
                    })
                });
                if (!res.ok) {
                    showNotice(`Gagal menambah tier: ${await res.text()}`, 'danger');
                    return;
                }
                showNotice('Aturan tier promo berhasil ditambahkan.', 'success');
                await showPromoRulesModal(promoId, 'tiers');
                if (state.currentTab === 'promos') loadTab('promos');
            });

            bodyEl.querySelectorAll('.del-promo-tier-btn').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const confirmed = await showConfirmDialog({
                        title: 'Konfirmasi Hapus Tier Promo',
                        message: 'Apakah Anda yakin ingin menghapus aturan tier promo berikut?',
                        itemLabel: btn.dataset.tierLabel || `Tier #${btn.dataset.tierId}`
                    });
                    if (!confirmed) return;
                    const res = await fetch(`/api/admin/promos/${promoId}/tiers/${btn.dataset.tierId}`, { method: 'DELETE' });
                    if (!res.ok) {
                        showNotice(`Gagal menghapus tier: HTTP ${res.status}`, 'danger');
                        return;
                    }
                    showNotice('Aturan tier promo berhasil dihapus.', 'success');
                    await showPromoRulesModal(promoId, 'tiers');
                    if (state.currentTab === 'promos') loadTab('promos');
                });
            });
        }
    } catch (err) {
        bodyEl.innerHTML = `<div class="text-danger py-3">Gagal memuat aturan promo: ${err.message}</div>`;
    }
}

registerMenu('promos', {
    idField: 'promoId',
    modalTitle: 'Promo',
    largeModal: true,
    buildParams(params) {
        const q = document.getElementById('promoSearch')?.value.trim() || '';
        const unitId = document.getElementById('promoUnitFilter')?.value || '';
        const promoType = document.getElementById('promoTypeFilter')?.value || '';
        const isActive = document.getElementById('promoActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (unitId) params.set('unitId', unitId);
        if (promoType) params.set('promoType', promoType);
        if (isActive !== '') params.set('isActive', isActive);
    },
    renderActions(row, idx, editable, idVal) {
        return `<td class="text-nowrap">
            <button class="btn btn-outline-info btn-sm me-1 manage-promo-btn" data-idx="${idx}" title="Atur Item, Cabang & Tier Promo"><i class="bi bi-sliders me-1"></i>${editable ? 'Atur Item & Rules' : 'Detail Rules'}</button>` +
            (editable ? `
            <button class="btn btn-outline-primary btn-sm me-1 edit-btn" data-idx="${idx}">Edit</button>
            <button class="btn btn-outline-danger btn-sm del-btn" data-id="${idVal}" data-idx="${idx}">Hapus</button>` : '') +
            `</td>`;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.manage-promo-btn').forEach(btn => {
            btn.addEventListener('click', () => showPromoRulesModal(rows[Number(btn.dataset.idx)].promoId));
        });
    },
    renderForm(body, row, isEdit) {
        const selectedDays = new Set((row?.validDays || '').split(',').map(s => s.trim()).filter(Boolean));
        const dayChecks = DAY_LABELS.map(d => `
            <div class="form-check form-check-inline me-2">
                <input class="form-check-input promo-day-chk" type="checkbox" id="promoDay${d.val}" value="${d.val}" ${selectedDays.has(d.val) ? 'checked' : ''}>
                <label class="form-check-label small" for="promoDay${d.val}">${d.label}</label>
            </div>`).join('');
        const initialUnitId = row?.unitId ?? state.allUnitsCache[0]?.unitId;
        body.innerHTML = `
            <div class="row g-2 mb-2">
                <div class="col-md-3"><label class="form-label small">Promo ID</label>
                    <input type="number" class="form-control form-control-sm" name="promoId" value="${row?.promoId ?? ''}" placeholder="Otomatis" ${isEdit ? 'readonly' : ''}></div>
                <div class="col-md-4"><label class="form-label small">Kode Promo</label>
                    <input type="text" class="form-control form-control-sm" name="promoCode" value="${row?.promoCode ?? ''}" placeholder="Mis. DISC10-SEPATU" required></div>
                <div class="col-md-5"><label class="form-label small">Tipe Promo</label>
                    <select class="form-select form-select-sm" name="promoType">
                        <option value="ITEM_DISC" ${row?.promoType === 'ITEM_DISC' ? 'selected' : ''}>ITEM_DISC (Diskon Item)</option>
                        <option value="TX_DISC" ${row?.promoType === 'TX_DISC' ? 'selected' : ''}>TX_DISC (Diskon Transaksi)</option>
                        <option value="BUY_X_GET_Y" ${row?.promoType === 'BUY_X_GET_Y' ? 'selected' : ''}>BUY_X_GET_Y (Beli X Gratis/Diskon Y)</option>
                        <option value="BUNDLE" ${row?.promoType === 'BUNDLE' ? 'selected' : ''}>BUNDLE (Paket Bundling)</option>
                    </select></div>
            </div>
            <div class="mb-2"><label class="form-label small">Nama Promo</label>
                <input type="text" class="form-control form-control-sm" name="promoName" value="${row?.promoName ?? ''}" placeholder="Nama program promo..." required></div>
            <div class="row g-2 mb-2 p-2 rounded-3 bg-body-tertiary border">
                <div class="col-md-6">
                    <label class="form-label small fw-semibold mb-1">Unit Bisnis Promo</label>
                    <select class="form-select form-select-sm" name="unitId" id="crudPromoUnitSelect" required>
                        ${buildUnitSelectOptions(initialUnitId)}
                    </select>
                </div>
                <div class="col-md-6">
                    <label class="form-label small fw-semibold mb-1">Cakupan Brand di Unit Ini</label>
                    <select class="form-select form-select-sm" name="brandId" id="crudPromoBrandSelect"></select>
                </div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-6"><label class="form-label small">Mulai Berlaku</label>
                    <input type="datetime-local" class="form-control form-control-sm" name="startAt" value="${row?.startAt ? row.startAt.slice(0, 16) : '2026-01-01T00:00'}" required></div>
                <div class="col-md-6"><label class="form-label small">Selesai Berlaku</label>
                    <input type="datetime-local" class="form-control form-control-sm" name="endAt" value="${row?.endAt ? row.endAt.slice(0, 16) : '2026-12-31T23:59'}" required></div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-4"><label class="form-label small">Tipe Diskon</label>
                    <select class="form-select form-select-sm" name="discountType">
                        <option value="RATE" ${row?.discountType === 'RATE' ? 'selected' : ''}>RATE (%)</option>
                        <option value="VALUE" ${row?.discountType === 'VALUE' ? 'selected' : ''}>VALUE (Nominal Rp)</option>
                        <option value="FREE_ITEM" ${row?.discountType === 'FREE_ITEM' ? 'selected' : ''}>FREE_ITEM (Qty Gratis)</option>
                        <option value="NONE" ${row?.discountType === 'NONE' ? 'selected' : ''}>NONE</option>
                    </select></div>
                <div class="col-md-4"><label class="form-label small">Nilai Diskon</label>
                    <input type="number" step="0.01" class="form-control form-control-sm" name="discountValue" value="${row?.discountValue ?? 0}"></div>
                <div class="col-md-4"><label class="form-label small">Maks. Potongan / Cap (Rp)</label>
                    <input type="number" step="0.01" class="form-control form-control-sm" name="maxDiscountAmount" value="${row?.maxDiscountAmount ?? ''}" placeholder="Tanpa batas"></div>
            </div>
            <div class="row g-2 mb-2">
                <div class="col-md-4"><label class="form-label small">Min. Belanja Transaksi (Rp)</label>
                    <input type="number" step="0.01" class="form-control form-control-sm" name="minTxAmount" value="${row?.minTxAmount ?? 0}"></div>
                <div class="col-md-4"><label class="form-label small">Prioritas Eksekusi</label>
                    <input type="number" class="form-control form-control-sm" name="priority" value="${row?.priority ?? 100}"></div>
                <div class="col-md-4"><label class="form-label small">Jam Berlaku (Opsional)</label>
                    <div class="input-group input-group-sm">
                        <input type="time" class="form-control" name="validTimeFrom" value="${row?.validTimeFrom ? row.validTimeFrom.slice(0, 5) : ''}">
                        <span class="input-group-text">-</span>
                        <input type="time" class="form-control" name="validTimeTo" value="${row?.validTimeTo ? row.validTimeTo.slice(0, 5) : ''}">
                    </div>
                </div>
            </div>
            <div class="mb-2">
                <label class="form-label small d-block mb-1">Hari Berlaku <span class="text-body-secondary">(kosongkan jika berlaku setiap hari)</span></label>
                ${dayChecks}
            </div>
            <div class="d-flex flex-wrap gap-4 mt-3 pt-2 border-top">
                <div class="form-check">
                    <input class="form-check-input" type="checkbox" name="isCombinable" id="crudCombinable" ${row?.isCombinable ? 'checked' : ''}>
                    <label class="form-check-label small" for="crudCombinable">Dapat digabung dengan promo lain (Combinable)</label>
                </div>
                <div class="form-check">
                    <input class="form-check-input" type="checkbox" name="isActive" id="crudActive" ${row?.isActive !== false ? 'checked' : ''}>
                    <label class="form-check-label small" for="crudActive">Promo Aktif</label>
                </div>
                ${!isEdit ? `
                <div class="form-check">
                    <input class="form-check-input" type="checkbox" id="openRulesAfterSave" checked>
                    <label class="form-check-label small fw-medium text-primary" for="openRulesAfterSave">Lanjut atur Item & Cabang setelah simpan</label>
                </div>` : ''}
            </div>`;

        const uSel = document.getElementById('crudPromoUnitSelect');
        const bSel = document.getElementById('crudPromoBrandSelect');
        const syncPromoBrands = (preferredBrandId) => {
            const uid = Number(uSel.value);
            const list = state.allBrandsCache.filter(b => b.unitId === uid);
            bSel.innerHTML = `<option value="" ${!preferredBrandId ? 'selected' : ''}>Semua Barang / Semua Brand di Unit Ini</option>` +
                list.map(b => `<option value="${b.brandId}" ${b.brandId === preferredBrandId ? 'selected' : ''}>Khusus 1 Brand: ${b.brandCode} — ${b.brandName}</option>`).join('');
        };
        uSel.addEventListener('change', () => syncPromoBrands(null));
        syncPromoBrands(row?.brandId ?? null);
    },
    buildPayload(payload, formEl) {
        payload.promoId = payload.promoId ? Number(payload.promoId) : null;
        payload.unitId = Number(payload.unitId);
        payload.brandId = payload.brandId ? Number(payload.brandId) : null;
        payload.discountValue = Number(payload.discountValue || 0);
        payload.minTxAmount = Number(payload.minTxAmount || 0);
        payload.priority = Number(payload.priority || 100);
        payload.maxDiscountAmount = payload.maxDiscountAmount !== '' ? Number(payload.maxDiscountAmount) : null;
        payload.isCombinable = Boolean(formEl.querySelector('[name="isCombinable"]')?.checked);
        if (payload.startAt && payload.startAt.length === 16) payload.startAt += ':00';
        if (payload.endAt && payload.endAt.length === 16) payload.endAt += ':00';
        payload.validTimeFrom = payload.validTimeFrom ? (payload.validTimeFrom.length === 5 ? payload.validTimeFrom + ':00' : payload.validTimeFrom) : null;
        payload.validTimeTo = payload.validTimeTo ? (payload.validTimeTo.length === 5 ? payload.validTimeTo + ':00' : payload.validTimeTo) : null;
        const days = Array.from(formEl.querySelectorAll('.promo-day-chk:checked')).map(c => c.value);
        payload.validDays = days.length > 0 && days.length < 7 ? days.join(',') : null;
    },
    afterCreate(saved) {
        showPromoRulesModal(saved.promoId);
    },
    describeForDelete(row) {
        return `Promo: ${row.promoCode} — ${row.promoName} (#${row.promoId})`;
    },
    initEvents() {
        const promoSearchBtnEl = document.getElementById('promoSearchBtn');
        if (!promoSearchBtnEl) return;
        promoSearchBtnEl.addEventListener('click', () => {
            resetTabPage('promos');
            loadTab('promos');
        });
        const promoUnitFilterEl = document.getElementById('promoUnitFilter');
        if (promoUnitFilterEl) {
            promoUnitFilterEl.addEventListener('change', () => {
                resetTabPage('promos');
                loadTab('promos');
            });
        }
        document.getElementById('promoTypeFilter').addEventListener('change', () => {
            resetTabPage('promos');
            loadTab('promos');
        });
        document.getElementById('promoActiveFilter').addEventListener('change', () => {
            resetTabPage('promos');
            loadTab('promos');
        });
        document.getElementById('promoSearch').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('promos');
                loadTab('promos');
            }
        });
        document.getElementById('promoResetBtn').addEventListener('click', () => {
            document.getElementById('promoSearch').value = '';
            if (promoUnitFilterEl) promoUnitFilterEl.value = '';
            document.getElementById('promoTypeFilter').value = '';
            document.getElementById('promoActiveFilter').value = '';
            resetTabPage('promos');
            loadTab('promos');
        });
    }
});
