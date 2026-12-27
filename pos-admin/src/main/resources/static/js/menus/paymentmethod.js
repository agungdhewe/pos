import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';

export async function showPaymentMethodDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Payment Method — ${row.paymentmethodCode}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail metode pembayaran...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { ...row, devices: [] };
    try {
        const res = await fetch(`/api/admin/payment-methods/${row.paymentmethodId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const devices = detail.devices || [];
    const deviceRowsHtml = renderList(
        'paymentmethod',
        'device-row',
        devices,
        d => ({
            deviceId: d.deviceId,
            deviceCode: d.deviceCode,
            deviceName: d.deviceName,
            siteCode: d.siteCode,
            siteName: d.siteName,
            statusBadge: formatCell('isActive', d.isActive)
        }),
        'device-empty'
    );

    body.innerHTML = renderTemplate('paymentmethod', 'detail', {
        paymentmethodId: detail.paymentmethodId,
        paymentmethodCode: detail.paymentmethodCode,
        paymentmethodName: detail.paymentmethodName,
        statusBadge: formatCell('isActive', detail.isActive),
        totalDevicesText: Number(detail.totalDevices ?? devices.length).toLocaleString('id-ID'),
        totalTxCountText: Number(detail.totalTxCount ?? 0).toLocaleString('id-ID'),
        totalPaymentAmountText: Number(detail.totalPaymentAmount ?? 0).toLocaleString('id-ID'),
        deviceCount: devices.length,
        deviceRowsHtml
    });
}

registerMenu('paymentmethod', {
    idField: 'paymentmethodId',
    modalTitle: 'Payment Method',
    buildParams(params) {
        const q = document.getElementById('pmSearch')?.value.trim() || '';
        const isActive = document.getElementById('pmActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-pm-btn').forEach(btn => {
            btn.addEventListener('click', () => showPaymentMethodDetail(rows[Number(btn.dataset.idx)]));
        });
    },
    renderForm(body, row, isEdit) {
        body.innerHTML = renderTemplate('paymentmethod', 'form', {
            isEdit,
            paymentmethodId: row?.paymentmethodId ?? ''
        });
        if (row) {
            fillForm(body, {
                paymentmethodCode: row.paymentmethodCode ?? '',
                paymentmethodName: row.paymentmethodName ?? '',
                isActive: row.isActive !== false
            });
        }
    },
    buildPayload(payload, _form, isEdit) {
        payload.paymentmethodId = isEdit && payload.paymentmethodId ? Number(payload.paymentmethodId) : null;
        payload.paymentmethodCode = payload.paymentmethodCode ? String(payload.paymentmethodCode).trim().toUpperCase() : '';
        payload.paymentmethodName = payload.paymentmethodName ? String(payload.paymentmethodName).trim() : '';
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
