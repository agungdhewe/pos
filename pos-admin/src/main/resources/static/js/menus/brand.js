import { renderStandardDetailEditFooter } from '../core/crud.js';
import { buildUnitSelectOptions, formatCell, populatePartnerSelectEl } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';
import { showNotice } from '../core/ui.js';

export async function showBrandDetail(brandRow) {
    document.getElementById('skuDetailTitle').textContent = `Detail Brand — ${brandRow.brandCode}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail brand...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let b = { ...brandRow, sites: [], activeSkus: brandRow.totalSkus ?? 0, totalPromos: 0 };
    try {
        const res = await fetch(`/api/admin/brands/${brandRow.brandId}`);
        if (res.ok) b = await res.json();
    } catch (_) {}

    const sites = b.sites || [];
    const siteRowsHtml = renderList(
        'brand',
        'site-row',
        sites,
        st => ({
            siteId: st.siteId,
            siteCode: st.siteCode,
            siteName: st.siteName,
            allUnitBrands: Boolean(st.allUnitBrands),
            terminalCountText: Number(st.terminalCount ?? 0).toLocaleString('id-ID'),
            statusBadge: formatCell('isActive', st.isActive)
        }),
        'site-empty'
    );

    body.innerHTML = renderTemplate('brand', 'detail', {
        brandId: b.brandId,
        brandCode: b.brandCode,
        brandName: b.brandName,
        statusBadge: formatCell('isActive', b.isActive),
        unitBadgeText: b.unitCode || `Unit #${b.unitId}`,
        unitName: b.unitName || '',
        unitInactive: b.unitIsActive === false,
        isConsignment: Boolean(b.isConsignment),
        partnerText: b.partnerName || (b.partnerId ? `Partner #${b.partnerId}` : '-'),
        totalSitesText: Number(b.totalSites ?? sites.length).toLocaleString('id-ID'),
        totalSkusText: Number(b.totalSkus ?? 0).toLocaleString('id-ID'),
        activeSkusText: Number(b.activeSkus ?? 0).toLocaleString('id-ID'),
        totalPromosText: Number(b.totalPromos ?? 0).toLocaleString('id-ID'),
        siteCount: sites.length,
        siteRowsHtml
    });
    renderStandardDetailEditFooter('brand', brandRow, () => showBrandDetail(brandRow));
}

registerMenu('brand', {
    title: 'Brand',
    url: '/api/admin/brands',
    cols: ['rowNumber', 'brandInfo', 'totalSites', 'totalSkus', 'isActive'],
    editable: true,
    paginatedLabel: 'Brand',
    filterBarId: 'brandFilterBar',
    idField: 'brandId',
    modalTitle: 'Brand',
    formatCell(col, val, row, coreFormatCell) {
        if (col === 'brandInfo' && row) {
            return renderTemplate('brand', 'col-brandInfo', {
                brandId: row.brandId,
                brandCode: row.brandCode || '-',
                brandName: row.brandName || '-',
                unitHtml: coreFormatCell('unitLabel', null, row),
                typeHtml: coreFormatCell('consignmentPartnerLabel', null, row)
            });
        }
        return undefined;
    },
    buildParams(params) {
        const code = document.getElementById('brandFilterCode')?.value.trim() || '';
        const name = document.getElementById('brandFilterName')?.value.trim() || '';
        const unitId = document.getElementById('brandFilterUnit')?.value || '';
        const isConsignment = document.getElementById('brandFilterConsignment')?.value ?? '';
        const partnerId = document.getElementById('brandFilterPartner')?.value || '';
        const isActive = document.getElementById('brandFilterActive')?.value ?? '';
        if (code) params.set('code', code);
        if (name) params.set('name', name);
        if (unitId) params.set('unitId', unitId);
        if (isConsignment !== '') params.set('isConsignment', isConsignment);
        if (partnerId) params.set('partnerId', partnerId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-brand-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.brandId) === Number(link.dataset.brandId));
                if (target) showBrandDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        const selectedUnitId = row?.unitId ?? state.allUnitsCache[0]?.unitId;
        body.innerHTML = renderTemplate('brand', 'form', {
            isEdit,
            brandId: row?.brandId ?? '',
            unitOptionsHtml: buildUnitSelectOptions(selectedUnitId)
        });
        const consChk = document.getElementById('crudBrandIsConsignment');
        const partnerSel = document.getElementById('crudBrandPartnerSelect');
        populatePartnerSelectEl(partnerSel, row?.partnerId, '-- Pilih Partner Konsinyasi --');

        const syncConsignmentUi = () => {
            if (consChk.checked) {
                partnerSel.disabled = false;
                partnerSel.required = true;
            } else {
                partnerSel.value = '';
                partnerSel.required = false;
                partnerSel.disabled = true;
            }
        };
        consChk.addEventListener('change', syncConsignmentUi);

        if (row) {
            fillForm(body, {
                unitId: selectedUnitId,
                brandCode: row.brandCode ?? '',
                brandName: row.brandName ?? '',
                isConsignment: Boolean(row.isConsignment),
                partnerId: row.isConsignment ? (row.partnerId ?? '') : '',
                isActive: row.isActive !== false
            });
        }
        syncConsignmentUi();
    },
    buildPayload(payload, formEl, isEdit) {
        payload.brandId = isEdit && payload.brandId ? Number(payload.brandId) : null;
        payload.unitId = Number(payload.unitId);
        payload.isConsignment = Boolean(formEl.querySelector('[name="isConsignment"]')?.checked);
        const rawPartnerId = document.getElementById('crudBrandPartnerSelect')?.value || '';
        payload.partnerId = payload.isConsignment && rawPartnerId ? Number(rawPartnerId) : null;
        if (payload.isConsignment && !payload.partnerId) {
            showNotice('Partner wajib dipilih apabila Brand berstatus Consignment.', 'warning');
            return false;
        }
    },
    describeForDelete(row) {
        return `Brand: ${row.brandCode} — ${row.brandName} (#${row.brandId})`;
    },
    initEvents() {
        const brandSearchBtnEl = document.getElementById('brandSearchBtn');
        if (!brandSearchBtnEl) return;
        brandSearchBtnEl.addEventListener('click', () => {
            resetTabPage('brand');
            loadTab('brand');
        });
        document.getElementById('brandFilterUnit').addEventListener('change', () => {
            resetTabPage('brand');
            loadTab('brand');
        });
        document.getElementById('brandFilterConsignment').addEventListener('change', () => {
            resetTabPage('brand');
            loadTab('brand');
        });
        document.getElementById('brandFilterPartner').addEventListener('change', () => {
            resetTabPage('brand');
            loadTab('brand');
        });
        document.getElementById('brandFilterActive').addEventListener('change', () => {
            resetTabPage('brand');
            loadTab('brand');
        });
        ['brandFilterCode', 'brandFilterName'].forEach(id => {
            document.getElementById(id).addEventListener('keydown', e => {
                if (e.key === 'Enter') {
                    resetTabPage('brand');
                    loadTab('brand');
                }
            });
        });
        document.getElementById('brandResetBtn').addEventListener('click', () => {
            document.getElementById('brandFilterCode').value = '';
            document.getElementById('brandFilterName').value = '';
            document.getElementById('brandFilterUnit').value = '';
            document.getElementById('brandFilterConsignment').value = '';
            const partnerEl = document.getElementById('brandFilterPartner');
            if (partnerEl) {
                partnerEl.value = state.userPartnerId != null ? String(state.userPartnerId) : '';
            }
            document.getElementById('brandFilterActive').value = '';
            resetTabPage('brand');
            loadTab('brand');
        });
    }
});
