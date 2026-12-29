import { loadBrands, loadPaymentMethods, loadSites } from '../core/cache.js';
import { DAY_LABELS } from '../core/config.js';
import { formatCell, formatNumberComma, populateBrandSelectEl } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { renderList, renderTemplate } from '../core/template.js';
import { showNotice } from '../core/ui.js';

let formBrands = [];
let formExcludeBins = new Set();
let formSites = new Set();

function formatPpCell(col, _val, row) {
    if (!row) return undefined;
    if (col === 'ppInfo') {
        return renderTemplate('promopayment', 'col-ppInfo', {
            promopaymentId: row.promopaymentId,
            code: row.promopaymentCode,
            name: row.promopaymentName,
            pmCode: row.paymentmethodCode,
            pmName: row.paymentmethodName
        });
    }
    if (col === 'ppBenefit') {
        const benefitText = row.discountType === 'VALUE'
            ? `Rp ${formatNumberComma(row.discountValue)}`
            : `${Number(row.discountValue ?? 0)}%`;
        return renderTemplate('promopayment', 'col-ppBenefit', {
            benefitText,
            minPayText: formatNumberComma(row.minPaymentAmount),
            hasMaxCap: row.maxDiscountAmount != null,
            maxCapText: formatNumberComma(row.maxDiscountAmount),
            allowSplit: Boolean(row.allowSplitPayment),
            hasMaxItemDisc: row.maxItemDiscountPct != null,
            maxItemDiscPct: row.maxItemDiscountPct
        });
    }
    if (col === 'ppSchedule') {
        const schedColors = {
            ALWAYS: 'text-bg-primary',
            RUNNING: 'text-bg-success',
            NOT_RUNNING: 'text-bg-danger',
            PENDING: 'text-bg-warning text-dark',
            FINISH: 'text-bg-secondary'
        };
        const appColors = {
            DRAFT: 'text-bg-secondary',
            REQUESTED: 'text-bg-info',
            RETURNED: 'text-bg-warning text-dark',
            APPROVED: 'text-bg-success',
            REJECTED: 'text-bg-danger'
        };
        const periodText = row.isAlways
            ? 'Berlaku Terus (Fallback)'
            : `${row.startDate || '-'} s/d ${row.endDate || '-'}`;
        const timeWindowText = (row.validTimeFrom && row.validTimeTo)
            ? `${String(row.validTimeFrom).slice(0, 5)}–${String(row.validTimeTo).slice(0, 5)}`
            : '';
        return renderTemplate('promopayment', 'col-ppSchedule', {
            schedBadgeClass: schedColors[row.scheduleStatus] || 'text-bg-secondary',
            scheduleStatus: row.scheduleStatus,
            appBadgeClass: appColors[row.approvalStatus] || 'text-bg-secondary',
            approvalStatus: row.approvalStatus,
            periodText,
            timeWindowText
        });
    }
    if (col === 'ppScope') {
        return renderTemplate('promopayment', 'col-ppScope', {
            brandLabel: (row.brandCount ?? 0) > 0 ? `${row.brandCount} Brand` : 'Semua Brand',
            siteLabel: (row.siteCount ?? 0) > 0 ? `${row.siteCount} Site` : 'Nasional',
            excludeBinCount: row.excludeBinCount ?? 0,
            costBearer: row.costBearer || 'COMPANY',
            shareSummary: `${row.companySharePct ?? 100}/${row.partnerSharePct ?? 0}/${row.bankSharePct ?? 0}%`
        });
    }
    return undefined;
}

async function showPromoPaymentDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Promo Payment — ${row.promopaymentCode}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail promo payment...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { header: row, excludeBins: [], brands: [], sites: [] };
    try {
        const res = await fetch(`/api/admin/promopayments/${row.promopaymentId}/details`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const h = detail.header || row;
    const benefitText = h.discountType === 'VALUE'
        ? `Rp ${formatNumberComma(h.discountValue)}`
        : `${Number(h.discountValue ?? 0)}%${h.maxDiscountAmount != null ? ` (maks Rp ${formatNumberComma(h.maxDiscountAmount)})` : ''}`;

    body.innerHTML = renderTemplate('promopayment', 'detail', {
        code: h.promopaymentCode,
        name: h.promopaymentName,
        pmCode: h.paymentmethodCode,
        pmName: h.paymentmethodName,
        scheduleStatus: h.scheduleStatus,
        approvalStatus: h.approvalStatus,
        statusBadge: formatCell('isActive', h.isActive),
        periodText: h.isAlways ? 'Berlaku Terus (ALWAYS)' : `${h.startDate || '-'} s/d ${h.endDate || '-'}`,
        validDaysText: h.validDays || 'Semua Hari',
        timeWindowText: (h.validTimeFrom && h.validTimeTo) ? `${String(h.validTimeFrom).slice(0, 5)}–${String(h.validTimeTo).slice(0, 5)}` : '24 Jam',
        benefitText,
        minPayText: formatNumberComma(h.minPaymentAmount),
        splitText: h.allowSplitPayment ? 'Ya' : 'Tidak',
        maxItemDiscText: h.maxItemDiscountPct != null ? `${h.maxItemDiscountPct}%` : 'Tanpa Batas',
        costBearer: h.costBearer,
        shareSummary: `${h.companySharePct}/${h.partnerSharePct}/${h.bankSharePct}%`,
        fundingBankNote: h.fundingBankNote || '-',
        approvalNote: h.approvalNote || '',
        brandRowsHtml: renderList('promopayment', 'detail-brand-row', detail.brands || [], b => ({
            brandCode: b.brandCode,
            brandName: b.brandName,
            costBearer: b.costBearer,
            companyPct: b.companySharePct,
            partnerPct: b.partnerSharePct,
            bankPct: b.bankSharePct
        }), 'detail-brand-empty'),
        excludeBinsHtml: (detail.excludeBins && detail.excludeBins.length)
            ? renderList('promopayment', 'detail-bin-badge', detail.excludeBins, bin => ({ binNumber: bin }))
            : renderTemplate('promopayment', 'bin-empty', { message: 'Tidak ada BIN yang dikecualikan.' }),
        siteBadgesHtml: (detail.sites && detail.sites.length)
            ? renderList('promopayment', 'detail-site-badge', detail.sites)
            : renderTemplate('promopayment', 'bin-empty', { message: 'Berlaku Nasional (Semua Site).' })
    });
}

async function runWorkflowAction(id, action, bodyPayload = null) {
    const res = await fetch(`/api/admin/promopayments/${id}/${action}`, {
        method: 'POST',
        headers: bodyPayload ? { 'Content-Type': 'application/json' } : {},
        body: bodyPayload ? JSON.stringify(bodyPayload) : undefined
    });
    if (!res.ok) {
        showNotice((await res.text()) || `HTTP ${res.status}`, 'danger');
        return false;
    }
    showNotice(`Aksi ${action} berhasil diproses.`, 'success');
    await loadTab('promopayment');
    return true;
}

registerMenu('promopayment', {
    title: 'Promo Payment',
    url: '/api/admin/promopayments',
    cols: ['rowNumber', 'ppInfo', 'ppBenefit', 'ppSchedule', 'ppScope', 'isActive'],
    editable: true,
    paginatedLabel: 'Promo Payment',
    filterBarId: 'ppFilterBar',
    idField: 'promopaymentId',
    modalTitle: 'Promo Payment',
    xlModal: true,
    canDeleteInModal(row) {
        return row?.approvalStatus === 'DRAFT' || row?.approvalStatus === 'RETURNED';
    },
    formatCell(col, val, row) {
        return formatPpCell(col, val, row);
    },
    renderActions(row, idx, _editable, idVal) {
        const isCreatorRole = state.isAdmin || state.userRoleCode === 'MARKETING';
        const isApproverRole = state.isAdmin || state.userRoleCode === 'MANAGER';
        const isDraftOrReturned = row.approvalStatus === 'DRAFT' || row.approvalStatus === 'RETURNED';
        const isRequested = row.approvalStatus === 'REQUESTED';
        const isApprovedActive = row.approvalStatus === 'APPROVED' && row.isActive;

        return renderTemplate('promopayment', 'actions', {
            idx,
            idVal,
            canEditDraft: isCreatorRole && isDraftOrReturned,
            canApprove: isApproverRole && isRequested,
            canDeactivate: isApproverRole && isApprovedActive,
            canClone: isCreatorRole
        });
    },
    buildParams(params) {
        const q = document.getElementById('ppSearch')?.value.trim() || '';
        const pmId = document.getElementById('ppPmFilter')?.value || '';
        const sched = document.getElementById('ppScheduleFilter')?.value || '';
        const app = document.getElementById('ppApprovalFilter')?.value || '';
        const act = document.getElementById('ppActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (pmId) params.set('paymentmethodId', pmId);
        if (sched) params.set('scheduleStatus', sched);
        if (app) params.set('approvalStatus', app);
        if (act !== '') params.set('isActive', act);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-pp-link').forEach(link => {
            link.addEventListener('click', (ev) => {
                ev.preventDefault();
                const row = rows.find(r => String(r.promopaymentId) === String(link.dataset.ppId));
                if (row) showPromoPaymentDetail(row);
            });
        });
        container.querySelectorAll('.pp-request-btn').forEach(btn => {
            btn.addEventListener('click', () => runWorkflowAction(rows[Number(btn.dataset.idx)].promopaymentId, 'request'));
        });
        container.querySelectorAll('.pp-approve-btn').forEach(btn => {
            btn.addEventListener('click', () => runWorkflowAction(rows[Number(btn.dataset.idx)].promopaymentId, 'approve'));
        });
        container.querySelectorAll('.pp-return-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const note = window.prompt('Masukkan alasan pengembalian (Return):');
                if (note && note.trim()) {
                    runWorkflowAction(rows[Number(btn.dataset.idx)].promopaymentId, 'return', { approvalNote: note.trim() });
                }
            });
        });
        container.querySelectorAll('.pp-reject-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const note = window.prompt('Masukkan alasan penolakan (Reject):');
                if (note && note.trim()) {
                    runWorkflowAction(rows[Number(btn.dataset.idx)].promopaymentId, 'reject', { approvalNote: note.trim() });
                }
            });
        });
        container.querySelectorAll('.pp-deactivate-btn').forEach(btn => {
            btn.addEventListener('click', () => runWorkflowAction(rows[Number(btn.dataset.idx)].promopaymentId, 'deactivate'));
        });
        container.querySelectorAll('.pp-clone-btn').forEach(btn => {
            btn.addEventListener('click', () => runWorkflowAction(rows[Number(btn.dataset.idx)].promopaymentId, 'clone'));
        });
    },
    async renderForm(body, row, isEdit) {
        if (!state.allPaymentMethodsCache.length) await loadPaymentMethods();
        if (!state.allBrandsCache.length) await loadBrands();
        if (!state.allSitesCache.length) await loadSites();

        let detail = null;
        if (isEdit && row?.promopaymentId) {
            try {
                const res = await fetch(`/api/admin/promopayments/${row.promopaymentId}/details`);
                if (res.ok) detail = await res.json();
            } catch (_) {}
        }
        const h = detail?.header || row || {};
        formBrands = (detail?.brands || []).map(b => ({
            brandId: b.brandId,
            brandCode: b.brandCode,
            brandName: b.brandName,
            costBearer: b.costBearer || 'COMPANY',
            companySharePct: b.companySharePct ?? 100,
            partnerSharePct: b.partnerSharePct ?? 0,
            bankSharePct: b.bankSharePct ?? 0
        }));
        formExcludeBins = new Set(detail?.excludeBins || []);
        formSites = new Set((detail?.sites || []).map(s => Number(s.siteId)));

        body.innerHTML = renderTemplate('promopayment', 'form', {
            promopaymentId: h.promopaymentId ?? ''
        });

        const pmSel = document.getElementById('ppPaymentMethodSelect');
        pmSel.replaceChildren(
            ...state.allPaymentMethodsCache.map(pm =>
                new Option(`${pm.paymentmethodCode} — ${pm.paymentmethodName}`, String(pm.paymentmethodId), false, Number(h.paymentmethodId) === Number(pm.paymentmethodId))
            )
        );

        if (isEdit) {
            body.querySelector('[name="promopaymentCode"]').value = h.promopaymentCode || '';
            body.querySelector('[name="promopaymentName"]').value = h.promopaymentName || '';
            document.getElementById('crudActive').checked = h.isActive !== false;
        }

        const isAlwaysChk = document.getElementById('ppIsAlwaysChk');
        const startDateEl = document.getElementById('ppStartDate');
        const endDateEl = document.getElementById('ppEndDate');
        const timeFromEl = document.getElementById('ppTimeFrom');
        const timeToEl = document.getElementById('ppTimeTo');
        isAlwaysChk.checked = Boolean(h.isAlways);
        startDateEl.value = h.startDate || '';
        endDateEl.value = h.endDate || '';
        timeFromEl.value = h.validTimeFrom ? String(h.validTimeFrom).slice(0, 5) : '';
        timeToEl.value = h.validTimeTo ? String(h.validTimeTo).slice(0, 5) : '';

        const syncAlwaysUi = () => {
            const always = isAlwaysChk.checked;
            startDateEl.disabled = always;
            endDateEl.disabled = always;
            startDateEl.required = !always;
            endDateEl.required = !always;
            if (always) {
                startDateEl.value = '';
                endDateEl.value = '';
            }
        };
        isAlwaysChk.addEventListener('change', syncAlwaysUi);
        syncAlwaysUi();

        const activeDays = new Set((h.validDays || '').split(',').map(s => s.trim()).filter(Boolean));
        document.getElementById('ppValidDaysContainer').innerHTML = renderList(
            'promopayment',
            'day-check',
            DAY_LABELS,
            d => ({ val: d.val, label: d.label, checked: activeDays.has(d.val) })
        );

        document.getElementById('ppDiscountType').value = h.discountType || 'RATE';
        document.getElementById('ppDiscountValue').value = h.discountValue ?? 0;
        document.getElementById('ppMaxDiscountAmount').value = h.maxDiscountAmount ?? '';
        document.getElementById('ppMinPaymentAmount').value = h.minPaymentAmount ?? 0;
        document.getElementById('ppMaxItemDiscPct').value = h.maxItemDiscountPct ?? '';
        document.getElementById('ppAllowSplitChk').checked = Boolean(h.allowSplitPayment);

        const bearerSel = document.getElementById('ppCostBearer');
        const compPctEl = document.getElementById('ppCompanyPct');
        const partPctEl = document.getElementById('ppPartnerPct');
        const bankPctEl = document.getElementById('ppBankPct');
        bearerSel.value = h.costBearer || 'COMPANY';
        compPctEl.value = h.companySharePct ?? 100;
        partPctEl.value = h.partnerSharePct ?? 0;
        bankPctEl.value = h.bankSharePct ?? 0;
        document.getElementById('ppFundingNote').value = h.fundingBankNote || '';

        const syncHeaderCostInputs = () => {
            const b = bearerSel.value;
            const locked = b !== 'SHARED';
            compPctEl.readOnly = locked;
            partPctEl.readOnly = locked;
            bankPctEl.readOnly = locked;
            if (b === 'COMPANY') { compPctEl.value = 100; partPctEl.value = 0; bankPctEl.value = 0; }
            else if (b === 'PARTNER') { compPctEl.value = 0; partPctEl.value = 100; bankPctEl.value = 0; }
            else if (b === 'BANK') { compPctEl.value = 0; partPctEl.value = 0; bankPctEl.value = 100; }
        };
        bearerSel.addEventListener('change', syncHeaderCostInputs);
        syncHeaderCostInputs();

        const addBrandSel = document.getElementById('ppAddBrandSelect');
        populateBrandSelectEl(addBrandSel, '', '-- Pilih Brand --');

        const renderBrandsTable = () => {
            const tbody = document.getElementById('ppBrandsTbody');
            tbody.innerHTML = renderList(
                'promopayment',
                'brand-row',
                formBrands,
                (b, idx) => ({
                    idx,
                    brandCode: b.brandCode,
                    brandName: b.brandName,
                    isCompany: b.costBearer === 'COMPANY',
                    isPartner: b.costBearer === 'PARTNER',
                    isBank: b.costBearer === 'BANK',
                    isShared: b.costBearer === 'SHARED',
                    companySharePct: b.companySharePct,
                    partnerSharePct: b.partnerSharePct,
                    bankSharePct: b.bankSharePct
                }),
                'brand-empty'
            );
            tbody.querySelectorAll('.pp-brand-bearer').forEach(sel => {
                sel.addEventListener('change', () => {
                    const rowObj = formBrands[Number(sel.dataset.idx)];
                    rowObj.costBearer = sel.value;
                    if (sel.value === 'COMPANY') { rowObj.companySharePct = 100; rowObj.partnerSharePct = 0; rowObj.bankSharePct = 0; }
                    else if (sel.value === 'PARTNER') { rowObj.companySharePct = 0; rowObj.partnerSharePct = 100; rowObj.bankSharePct = 0; }
                    else if (sel.value === 'BANK') { rowObj.companySharePct = 0; rowObj.partnerSharePct = 0; rowObj.bankSharePct = 100; }
                    renderBrandsTable();
                });
            });
            tbody.querySelectorAll('.pp-brand-comp').forEach(inp => {
                inp.addEventListener('input', () => { formBrands[Number(inp.dataset.idx)].companySharePct = Number(inp.value || 0); });
            });
            tbody.querySelectorAll('.pp-brand-part').forEach(inp => {
                inp.addEventListener('input', () => { formBrands[Number(inp.dataset.idx)].partnerSharePct = Number(inp.value || 0); });
            });
            tbody.querySelectorAll('.pp-brand-bank').forEach(inp => {
                inp.addEventListener('input', () => { formBrands[Number(inp.dataset.idx)].bankSharePct = Number(inp.value || 0); });
            });
            tbody.querySelectorAll('.pp-brand-del').forEach(btn => {
                btn.addEventListener('click', () => {
                    formBrands.splice(Number(btn.dataset.idx), 1);
                    renderBrandsTable();
                });
            });
        };

        document.getElementById('ppAddBrandBtn').addEventListener('click', () => {
            const bid = Number(addBrandSel.value);
            if (!bid) return;
            if (formBrands.some(b => Number(b.brandId) === bid)) {
                showNotice('Brand sudah ada di daftar.', 'warning');
                return;
            }
            const brandObj = state.allBrandsCache.find(b => Number(b.brandId) === bid);
            if (!brandObj) return;
            formBrands.push({
                brandId: bid,
                brandCode: brandObj.brandCode,
                brandName: brandObj.brandName,
                costBearer: bearerSel.value,
                companySharePct: Number(compPctEl.value || 0),
                partnerSharePct: Number(partPctEl.value || 0),
                bankSharePct: Number(bankPctEl.value || 0)
            });
            renderBrandsTable();
        });
        renderBrandsTable();

        const loadAvailableBins = async () => {
            const container = document.getElementById('ppAvailableBinsContainer');
            const pmId = pmSel.value;
            if (!pmId) {
                container.innerHTML = renderTemplate('promopayment', 'bin-empty', { message: 'Pilih metode pembayaran terlebih dahulu.' });
                return;
            }
            try {
                const res = await fetch(`/api/admin/promopayments/available-bins?paymentmethodId=${encodeURIComponent(pmId)}`);
                const bins = res.ok ? await res.json() : [];
                container.innerHTML = renderList(
                    'promopayment',
                    'bin-check-item',
                    bins,
                    item => ({
                        binNumber: item.binNumber,
                        binsetNamesText: (item.binsetNames || []).join(', '),
                        checked: formExcludeBins.has(item.binNumber)
                    }),
                    'bin-empty',
                    { message: 'Metode pembayaran ini belum memiliki BIN Set terpasang.' }
                );
                container.querySelectorAll('.pp-exclude-bin-chk').forEach(chk => {
                    chk.addEventListener('change', () => {
                        if (chk.checked) formExcludeBins.add(chk.value);
                        else formExcludeBins.delete(chk.value);
                    });
                });
            } catch (_) {}
        };
        pmSel.addEventListener('change', () => {
            formExcludeBins.clear();
            loadAvailableBins();
        });
        await loadAvailableBins();

        const renderSites = () => {
            const container = document.getElementById('ppSitesContainer');
            container.innerHTML = renderList(
                'promopayment',
                'site-check-item',
                state.allSitesCache,
                s => ({
                    siteId: s.siteId,
                    siteCode: s.siteCode,
                    siteName: s.siteName,
                    checked: formSites.has(Number(s.siteId))
                })
            );
            container.querySelectorAll('.pp-site-chk').forEach(chk => {
                chk.addEventListener('change', () => {
                    const sid = Number(chk.value);
                    if (chk.checked) formSites.add(sid);
                    else formSites.delete(sid);
                });
            });
        };
        document.getElementById('ppSiteSelectAllBtn').addEventListener('click', () => {
            state.allSitesCache.forEach(s => formSites.add(Number(s.siteId)));
            renderSites();
        });
        document.getElementById('ppSiteClearBtn').addEventListener('click', () => {
            formSites.clear();
            renderSites();
        });
        renderSites();
    },
    buildPayload(payload, _form, isEdit) {
        payload.promopaymentId = isEdit && payload.promopaymentId ? Number(payload.promopaymentId) : null;
        payload.promopaymentCode = payload.promopaymentCode ? String(payload.promopaymentCode).trim().toUpperCase() : '';
        payload.promopaymentName = payload.promopaymentName ? String(payload.promopaymentName).trim() : '';
        payload.paymentmethodId = Number(document.getElementById('ppPaymentMethodSelect').value);
        payload.isAlways = document.getElementById('ppIsAlwaysChk').checked;
        payload.startDate = payload.isAlways ? null : (document.getElementById('ppStartDate').value || null);
        payload.endDate = payload.isAlways ? null : (document.getElementById('ppEndDate').value || null);
        const days = Array.from(document.querySelectorAll('.pp-day-chk:checked')).map(c => c.value);
        payload.validDays = days.length ? days.join(',') : null;
        payload.validTimeFrom = document.getElementById('ppTimeFrom').value || null;
        payload.validTimeTo = document.getElementById('ppTimeTo').value || null;
        payload.allowSplitPayment = document.getElementById('ppAllowSplitChk').checked;
        payload.discountType = document.getElementById('ppDiscountType').value;
        payload.discountValue = Number(document.getElementById('ppDiscountValue').value || 0);
        const maxCap = document.getElementById('ppMaxDiscountAmount').value;
        payload.maxDiscountAmount = maxCap !== '' ? Number(maxCap) : null;
        payload.minPaymentAmount = Number(document.getElementById('ppMinPaymentAmount').value || 0);
        const maxItemDisc = document.getElementById('ppMaxItemDiscPct').value;
        payload.maxItemDiscountPct = maxItemDisc !== '' ? Number(maxItemDisc) : null;
        payload.costBearer = document.getElementById('ppCostBearer').value;
        payload.companySharePct = Number(document.getElementById('ppCompanyPct').value || 0);
        payload.partnerSharePct = Number(document.getElementById('ppPartnerPct').value || 0);
        payload.bankSharePct = Number(document.getElementById('ppBankPct').value || 0);
        payload.fundingBankNote = document.getElementById('ppFundingNote').value.trim() || null;
        payload.excludeBins = Array.from(formExcludeBins);
        payload.brands = formBrands.map(b => ({
            brandId: b.brandId,
            costBearer: b.costBearer,
            companySharePct: Number(b.companySharePct),
            partnerSharePct: Number(b.partnerSharePct),
            bankSharePct: Number(b.bankSharePct)
        }));
        payload.siteIds = Array.from(formSites);
    },
    describeForDelete(row) {
        return `Promo Payment: ${row.promopaymentCode} — ${row.promopaymentName} (#${row.promopaymentId})`;
    },
    initEvents() {
        const searchBtn = document.getElementById('ppSearchBtn');
        if (!searchBtn) return;

        const pmFilterEl = document.getElementById('ppPmFilter');
        if (pmFilterEl && state.allPaymentMethodsCache.length) {
            pmFilterEl.replaceChildren(
                new Option('Semua Metode Pembayaran', ''),
                ...state.allPaymentMethodsCache.map(pm => new Option(`${pm.paymentmethodCode} — ${pm.paymentmethodName}`, String(pm.paymentmethodId)))
            );
        }

        const reload = () => {
            resetTabPage('promopayment');
            loadTab('promopayment');
        };
        searchBtn.addEventListener('click', reload);
        ['ppPmFilter', 'ppScheduleFilter', 'ppApprovalFilter', 'ppActiveFilter'].forEach(id => {
            document.getElementById(id)?.addEventListener('change', reload);
        });
        document.getElementById('ppSearch')?.addEventListener('keydown', e => {
            if (e.key === 'Enter') reload();
        });
        document.getElementById('ppResetBtn')?.addEventListener('click', () => {
            document.getElementById('ppSearch').value = '';
            document.getElementById('ppPmFilter').value = '';
            document.getElementById('ppScheduleFilter').value = '';
            document.getElementById('ppApprovalFilter').value = '';
            document.getElementById('ppActiveFilter').value = '';
            reload();
        });
    }
});
