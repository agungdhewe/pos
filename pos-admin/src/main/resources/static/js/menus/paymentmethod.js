import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';

function formatPmCell(col, val, row) {
    if (col === 'paymentmethodName' && row) {
        return renderTemplate('paymentmethod', 'col-paymentmethodName', {
            paymentmethodId: row.paymentmethodId,
            paymentmethodName: val || '-'
        });
    }
    if (col === 'pmFlags' && row) {
        const isCash = Boolean(row.isCash);
        const allowSplitDefault = Boolean(row.allowSplitDefault);
        const requiresBin = Boolean(row.requiresBin);
        return renderTemplate('paymentmethod', 'col-pmFlags', {
            isCash,
            allowSplitDefault,
            requiresBin,
            noFlags: !isCash && !allowSplitDefault && !requiresBin
        });
    }
    return undefined;
}

export async function showPaymentMethodDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Payment Method — ${row.paymentmethodCode}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail metode pembayaran...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { ...row, binsets: [], promoPayments: [] };
    try {
        const res = await fetch(`/api/admin/payment-methods/${row.paymentmethodId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const binsets = detail.binsets || [];
    const binsetRowsHtml = renderList(
        'paymentmethod',
        'binset-row',
        binsets,
        b => ({
            binsetId: b.binsetId,
            binsetName: b.binsetName,
            totalBins: b.totalBins ?? 0,
            statusBadge: formatCell('isActive', b.isActive)
        }),
        'binset-empty'
    );

    const promos = detail.promoPayments || [];
    const promoRowsHtml = renderList(
        'paymentmethod',
        'promo-row',
        promos,
        p => ({
            promopaymentCode: p.promopaymentCode,
            promopaymentName: p.promopaymentName,
            isAlways: Boolean(p.isAlways),
            approvalStatus: p.approvalStatus || 'DRAFT',
            statusBadge: formatCell('isActive', p.isActive)
        }),
        'promo-empty'
    );

    body.innerHTML = renderTemplate('paymentmethod', 'detail', {
        paymentmethodId: detail.paymentmethodId,
        paymentmethodCode: detail.paymentmethodCode,
        paymentmethodName: detail.paymentmethodName,
        statusBadge: formatCell('isActive', detail.isActive),
        flagsHtml: formatPmCell('pmFlags', null, detail),
        totalBinsetsText: Number(detail.totalBinsets ?? binsets.length).toLocaleString('id-ID'),
        totalTxCountText: Number(detail.totalTxCount ?? 0).toLocaleString('id-ID'),
        totalPaymentAmountText: Number(detail.totalPaymentAmount ?? 0).toLocaleString('id-ID'),
        binsetCount: binsets.length,
        binsetRowsHtml,
        promoCount: promos.length,
        promoRowsHtml
    });
    renderStandardDetailEditFooter('paymentmethod', row, () => showPaymentMethodDetail(row));
}

registerMenu('paymentmethod', {
    title: 'Payment Method',
    url: '/api/admin/payment-methods',
    cols: ['paymentmethodId', 'paymentmethodCode', 'paymentmethodName', 'pmFlags', 'totalBinsets', 'totalTxCount', 'totalPaymentAmount', 'isActive'],
    editable: true,
    paginatedLabel: 'Payment Method',
    filterBarId: 'paymentmethodFilterBar',
    idField: 'paymentmethodId',
    modalTitle: 'Payment Method',
    largeModal: true,
    formatCell(col, val, row) {
        return formatPmCell(col, val, row);
    },
    buildParams(params) {
        const q = document.getElementById('pmSearch')?.value.trim() || '';
        const isActive = document.getElementById('pmActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-pm-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.paymentmethodId) === Number(link.dataset.pmId));
                if (target) showPaymentMethodDetail(target);
            });
        });
    },
    async renderForm(body, row, isEdit) {
        body.innerHTML = renderTemplate('paymentmethod', 'form', {
            isEdit,
            paymentmethodId: row?.paymentmethodId ?? ''
        });
        if (row) {
            fillForm(body, {
                paymentmethodCode: row.paymentmethodCode ?? '',
                paymentmethodName: row.paymentmethodName ?? '',
                isCash: Boolean(row.isCash),
                allowSplitDefault: row.allowSplitDefault !== false,
                requiresBin: Boolean(row.requiresBin),
                isActive: row.isActive !== false
            });
        }

        const checklistEl = document.getElementById('pmBinsetChecklist');
        const badgeEl = document.getElementById('pmBinsetCountBadge');
        let allBinsets = [];
        try {
            const res = await fetch('/api/admin/binsets');
            if (res.ok) allBinsets = await res.json();
        } catch (_) {}

        const selectedSet = new Set((row?.binsetIds || []).map(Number));
        if (checklistEl) {
            checklistEl.innerHTML = renderList(
                'paymentmethod',
                'binset-check-item',
                allBinsets,
                b => ({
                    binsetId: b.binsetId,
                    binsetName: b.binsetName,
                    totalBins: b.totalBins ?? 0,
                    checked: selectedSet.has(Number(b.binsetId))
                }),
                'binset-check-empty'
            );
            const syncBadge = () => {
                const count = checklistEl.querySelectorAll('.pm-binset-chk:checked').length;
                if (badgeEl) badgeEl.textContent = `${count} dipilih`;
            };
            checklistEl.querySelectorAll('.pm-binset-chk').forEach(chk => {
                chk.addEventListener('change', syncBadge);
            });
            syncBadge();
        }
    },
    buildPayload(payload, _form, isEdit) {
        payload.paymentmethodId = isEdit && payload.paymentmethodId ? Number(payload.paymentmethodId) : null;
        payload.paymentmethodCode = payload.paymentmethodCode ? String(payload.paymentmethodCode).trim().toUpperCase() : '';
        payload.paymentmethodName = payload.paymentmethodName ? String(payload.paymentmethodName).trim() : '';
        payload.isCash = Boolean(document.getElementById('crudPmIsCash')?.checked);
        payload.allowSplitDefault = Boolean(document.getElementById('crudPmAllowSplit')?.checked);
        payload.requiresBin = Boolean(document.getElementById('crudPmRequiresBin')?.checked);
        payload.binsetIds = Array.from(document.querySelectorAll('#pmBinsetChecklist .pm-binset-chk:checked'))
            .map(chk => Number(chk.value));
    },
    describeForDelete(row) {
        return `Payment Method: ${row.paymentmethodCode} — ${row.paymentmethodName} (#${row.paymentmethodId})`;
    },
    initEvents() {
        const searchBtn = document.getElementById('pmSearchBtn');
        if (!searchBtn) return;
        searchBtn.addEventListener('click', () => {
            resetTabPage('paymentmethod');
            loadTab('paymentmethod');
        });
        document.getElementById('pmActiveFilter').addEventListener('change', () => {
            resetTabPage('paymentmethod');
            loadTab('paymentmethod');
        });
        document.getElementById('pmSearch').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('paymentmethod');
                loadTab('paymentmethod');
            }
        });
        document.getElementById('pmResetBtn').addEventListener('click', () => {
            document.getElementById('pmSearch').value = '';
            document.getElementById('pmActiveFilter').value = '';
            resetTabPage('paymentmethod');
            loadTab('paymentmethod');
        });
    }
});
