import { refreshSiteBrandFilterDropdown } from '../core/cache.js';
import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';
import { showNotice } from '../core/ui.js';

export function showSiteDetail(site) {
    document.getElementById('skuDetailTitle').textContent = `Detail Site — ${site.siteCode}`;
    const fmtTs = ts => (ts ? ts.replace('T', ' ').slice(0, 19) : '-');
    const units = site.units || [];
    const effectiveBrands = site.effectiveBrands || [];

    const unitRowsHtml = renderList(
        'site',
        'unit-row',
        units,
        u => ({
            unitId: u.unitId,
            unitCode: u.unitCode,
            unitName: u.unitName,
            statusBadge: formatCell('isActive', u.isActive)
        }),
        'unit-empty'
    );

    const brandRowsHtml = renderList(
        'site',
        'brand-row',
        effectiveBrands,
        b => ({
            brandId: b.brandId,
            brandCode: b.brandCode,
            brandName: b.brandName,
            unitCode: b.unitCode,
            statusBadge: formatCell('isActive', b.isActive)
        }),
        'brand-empty'
    );

    document.getElementById('skuDetailBody').innerHTML = renderTemplate('site', 'detail', {
        siteId: site.siteId,
        siteCode: site.siteCode,
        siteName: site.siteName,
        siteTitle: site.siteTitle || '',
        siteAddress: site.siteAddress || '',
        sitePhone: site.sitePhone || '',
        siteEmail: site.siteEmail || '',
        sitetypeBadge: formatCell('sitetypeLabel', null, site),
        sitegradeBadge: formatCell('sitegradeLabel', null, site),
        statusBadge: formatCell('isActive', site.isActive),
        terminalCount: site.terminalCount ?? 0,
        unitCount: units.length,
        allUnitBrands: Boolean(site.allUnitBrands),
        specificBrandCount: (site.brandIds || []).length,
        updatedAtText: fmtTs(site.updatedAt),
        syncVersion: site.syncVersion ?? 1,
        brandScopeTitle: site.allUnitBrands ? 'Semua Brand dari Unit Terpilih' : 'Brand Spesifik Terpilih',
        effectiveBrandCount: effectiveBrands.length,
        unitRowsHtml,
        brandRowsHtml
    });
    renderStandardDetailEditFooter('site', site, () => showSiteDetail(site));
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();
}

registerMenu('site', {
    title: 'Site',
    url: '/api/admin/sites',
    cols: ['rowNumber', 'siteInfo', 'siteUnitsBrands', 'terminalCount', 'isActive'],
    editable: true,
    paginatedLabel: 'Site',
    filterBarId: 'siteFilterBar',
    idField: 'siteId',
    modalTitle: 'Site',
    largeModal: true,
    formatCell(col, _val, row, coreFormatCell) {
        if (!row) return undefined;
        if (col === 'siteInfo') {
            return renderTemplate('site', 'col-siteInfo', {
                siteId: row.siteId,
                siteCode: row.siteCode || '-',
                siteName: row.siteName || '-',
                sitetypeBadge: coreFormatCell('sitetypeLabel', null, row),
                sitegradeBadge: coreFormatCell('sitegradeLabel', null, row)
            });
        }
        if (col === 'siteUnitsBrands') {
            return renderTemplate('site', 'col-siteUnitsBrands', {
                unitsHtml: coreFormatCell('managedUnits', null, row),
                brandsHtml: coreFormatCell('siteBrandsSummary', null, row)
            });
        }
        return undefined;
    },
    buildParams(params) {
        const q = document.getElementById('siteSearchInput')?.value.trim() || '';
        const sitetypeId = document.getElementById('siteTypeFilter')?.value || '';
        const sitegradeId = document.getElementById('siteGradeFilter')?.value || '';
        const unitId = document.getElementById('siteUnitFilter')?.value || '';
        const brandId = document.getElementById('siteBrandFilter')?.value || '';
        const isActive = document.getElementById('siteActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (sitetypeId) params.set('sitetypeId', sitetypeId);
        if (sitegradeId) params.set('sitegradeId', sitegradeId);
        if (unitId) params.set('unitId', unitId);
        if (brandId) params.set('brandId', brandId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-site-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.siteId) === Number(link.dataset.siteId));
                if (target) showSiteDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        const selectedSiteUnits = new Set((row?.unitIds || []).map(Number));
        const selectedSiteBrands = new Set((row?.brandIds || []).map(Number));

        body.innerHTML = renderTemplate('site', 'form', {
            isEdit,
            siteId: row?.siteId ?? '',
            totalUnitsCount: state.allUnitsCache.length
        });

        const typeSel = document.getElementById('crudSiteTypeSelect');
        const defaultTypeId = row?.sitetypeId ?? state.allSitetypesCache[0]?.sitetypeId ?? 1;
        typeSel.replaceChildren(
            ...state.allSitetypesCache.map(st =>
                new Option(st.sitetypeName, String(st.sitetypeId), false, Number(st.sitetypeId) === Number(defaultTypeId))
            )
        );

        const gradeSel = document.getElementById('crudSiteGradeSelect');
        const defaultGradeId = row?.sitegradeId ?? state.allSitegradesCache[0]?.sitegradeId ?? 1;
        gradeSel.replaceChildren(
            ...state.allSitegradesCache.map(sg =>
                new Option(`Grade ${sg.sitegradeName}`, String(sg.sitegradeId), false, Number(sg.sitegradeId) === Number(defaultGradeId))
            )
        );

        if (row) {
            fillForm(body, {
                siteCode: row.siteCode ?? '',
                siteName: row.siteName ?? '',
                siteTitle: row.siteTitle ?? '',
                siteAddress: row.siteAddress ?? '',
                sitePhone: row.sitePhone ?? '',
                siteEmail: row.siteEmail ?? '',
                sitetypeId: defaultTypeId,
                sitegradeId: defaultGradeId,
                isActive: row.isActive !== false
            });
        }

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
            bUnitSub.replaceChildren(
                new Option('Semua Unit Terpilih', ''),
                ...chosenUnits.map(u => new Option(`${u.unitCode} — ${u.unitName}`, String(u.unitId)))
            );
            bUnitSub.value = chosenUnits.some(u => String(u.unitId) === String(curSub)) ? curSub : '';

            if (!selectedSiteUnits.size) {
                bBannerEl.innerHTML = renderTemplate('site', 'brand-banner-no-unit');
                bChipsEl.innerHTML = '';
                bListEl.innerHTML = renderTemplate('site', 'picker-empty', { message: 'Belum ada Unit dipilih.' });
                return;
            }

            if (sortedBIds.length === 0) {
                bBannerEl.innerHTML = renderTemplate('site', 'brand-banner-auto', { availCount: availBrands.length });
                bChipsEl.innerHTML = '';
            } else {
                bBannerEl.innerHTML = renderTemplate('site', 'brand-banner-specific', {
                    selectedCount: sortedBIds.length,
                    availCount: availBrands.length
                });
                bChipsEl.innerHTML = renderList('site', 'brand-chip', sortedBIds, bid => {
                    const br = state.allBrandsCache.find(x => x.brandId === bid);
                    return { brandId: bid, label: br ? br.brandCode : `Brand ${bid}` };
                });
                bChipsEl.querySelectorAll('.remove-site-brand-chip').forEach(btn => {
                    btn.addEventListener('click', () => {
                        selectedSiteBrands.delete(Number(btn.dataset.bid));
                        renderSiteBrandPicker();
                    });
                });
            }

            const filteredBrands = getFilteredBrands();
            bListEl.innerHTML = renderList(
                'site',
                'brand-picker-item',
                filteredBrands,
                b => ({
                    brandId: b.brandId,
                    brandCode: b.brandCode,
                    brandName: b.brandName,
                    unitBadgeText: b.unitCode || `Unit ${b.unitId}`,
                    checked: selectedSiteBrands.has(b.brandId)
                }),
                'picker-empty',
                { message: 'Tidak ada brand pada filter unit/pencarian ini.' }
            );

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

            uChipsEl.innerHTML = renderList(
                'site',
                'unit-chip',
                sortedUIds,
                uid => {
                    const u = state.allUnitsCache.find(x => x.unitId === uid);
                    return { unitId: uid, label: u ? u.unitCode : `Unit ${uid}` };
                },
                'unit-chip-empty'
            );

            uChipsEl.querySelectorAll('.remove-site-unit-chip').forEach(btn => {
                btn.addEventListener('click', () => {
                    selectedSiteUnits.delete(Number(btn.dataset.uid));
                    renderSiteUnitPicker();
                });
            });

            const filtered = getFilteredUnits();
            uListEl.innerHTML = renderList(
                'site',
                'unit-picker-item',
                filtered,
                u => ({
                    unitId: u.unitId,
                    unitCode: u.unitCode,
                    unitName: u.unitName,
                    isActive: Boolean(u.isActive),
                    checked: selectedSiteUnits.has(u.unitId)
                }),
                'picker-empty',
                { message: 'Tidak ada unit yang cocok.' }
            );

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
        payload.siteTitle = payload.siteTitle?.trim() || null;
        payload.siteAddress = payload.siteAddress?.trim() || null;
        payload.sitePhone = payload.sitePhone?.trim() || null;
        payload.siteEmail = payload.siteEmail?.trim() || null;
        payload.sitetypeId = payload.sitetypeId ? Number(payload.sitetypeId) : null;
        payload.sitegradeId = payload.sitegradeId ? Number(payload.sitegradeId) : null;
        if (!payload.sitetypeId || !payload.sitegradeId) {
            showNotice('Tipe Site dan Grade Site wajib dipilih.', 'warning');
            return false;
        }
        const uCsv = payload.siteUnitIdsCsv || '';
        const bCsv = payload.siteBrandIdsCsv || '';
        delete payload.siteUnitIdsCsv;
        delete payload.siteBrandIdsCsv;
        payload.unitIds = uCsv ? uCsv.split(',').filter(Boolean).map(Number) : [];
        payload.brandIds = bCsv ? bCsv.split(',').filter(Boolean).map(Number) : [];
        if (payload.unitIds.length === 0) {
            showNotice('Minimal 1 Unit Bisnis wajib dipilih untuk Site.', 'warning');
            return false;
        }
        return true;
    },
    describeForDelete(row) {
        return `Site: ${row.siteCode} — ${row.siteName} (#${row.siteId})`;
    },
    initEvents() {
        const siteSearchBtnEl = document.getElementById('siteSearchBtn');
        if (!siteSearchBtnEl) return;
        siteSearchBtnEl.addEventListener('click', () => {
            resetTabPage('site');
            loadTab('site');
        });
        document.getElementById('siteTypeFilter').addEventListener('change', () => {
            resetTabPage('site');
            loadTab('site');
        });
        document.getElementById('siteGradeFilter').addEventListener('change', () => {
            resetTabPage('site');
            loadTab('site');
        });
        document.getElementById('siteUnitFilter').addEventListener('change', () => {
            refreshSiteBrandFilterDropdown();
            resetTabPage('site');
            loadTab('site');
        });
        document.getElementById('siteBrandFilter').addEventListener('change', () => {
            resetTabPage('site');
            loadTab('site');
        });
        document.getElementById('siteActiveFilter').addEventListener('change', () => {
            resetTabPage('site');
            loadTab('site');
        });
        document.getElementById('siteSearchInput').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('site');
                loadTab('site');
            }
        });
        document.getElementById('siteResetBtn').addEventListener('click', () => {
            document.getElementById('siteSearchInput').value = '';
            document.getElementById('siteTypeFilter').value = '';
            document.getElementById('siteGradeFilter').value = '';
            document.getElementById('siteUnitFilter').value = '';
            refreshSiteBrandFilterDropdown();
            document.getElementById('siteBrandFilter').value = '';
            document.getElementById('siteActiveFilter').value = '';
            resetTabPage('site');
            loadTab('site');
        });
    }
});
