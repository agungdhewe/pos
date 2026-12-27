import { loadPaymentMethods } from '../core/cache.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage, state } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';

export async function showDeviceDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Device — ${row.deviceCode}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail device...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { ...row, recentPayments: [] };
    try {
        const res = await fetch(`/api/admin/devices/${row.deviceId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const paymentRowsHtml = renderList(
        'device',
        'payment-row',
        detail.recentPayments || [],
        p => ({
            txNumber: p.txNumber,
            terminalCode: p.terminalCode,
            referenceNo: p.referenceNo || '-',
            paidAtText: p.paidAt ? p.paidAt.replace('T', ' ').slice(0, 19) : '-',
            statusBadge: formatCell('txstatusCode', p.txstatusCode),
            amountText: Number(p.amount ?? 0).toLocaleString('id-ID')
        }),
        'payment-empty'
    );

    body.innerHTML = renderTemplate('device', 'detail', {
        deviceId: detail.deviceId,
        deviceCode: detail.deviceCode,
        deviceName: detail.deviceName,
        siteText: detail.siteCode ? `${detail.siteCode} — ${detail.siteName}` : detail.siteId,
        paymentMethodText: detail.paymentmethodCode
            ? `${detail.paymentmethodCode} — ${detail.paymentmethodName}`
            : detail.paymentmethodId,
        statusBadge: formatCell('isActive', detail.isActive),
        totalTxCountText: Number(detail.totalTxCount ?? 0).toLocaleString('id-ID'),
        totalPaymentAmountText: Number(detail.totalPaymentAmount ?? 0).toLocaleString('id-ID'),
        paymentRowsHtml
    });
}

registerMenu('device', {
    idField: 'deviceId',
    modalTitle: 'Device',
    buildParams(params) {
        const q = document.getElementById('deviceSearch')?.value.trim() || '';
        const siteId = document.getElementById('deviceSiteFilter')?.value || '';
        const paymentmethodId = document.getElementById('devicePmFilter')?.value || '';
        const isActive = document.getElementById('deviceActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (siteId) params.set('siteId', siteId);
        if (paymentmethodId) params.set('paymentmethodId', paymentmethodId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-device-btn').forEach(btn => {
            btn.addEventListener('click', () => showDeviceDetail(rows[Number(btn.dataset.idx)]));
        });
    },
    async renderForm(body, row, isEdit) {
        if (!state.allPaymentMethodsCache.length) {
            await loadPaymentMethods();
        }
        body.innerHTML = renderTemplate('device', 'form', {
            isEdit,
            deviceId: row?.deviceId ?? ''
        });

        const siteSel = document.getElementById('crudDeviceSiteSelect');
        if (siteSel) {
            siteSel.replaceChildren(
                ...state.allSitesCache.map(s => {
                    const label = `${s.siteCode} — ${s.siteName}${s.isActive === false ? ' (Nonaktif)' : ''}`;
                    return new Option(label, String(s.siteId), false, s.siteId === row?.siteId);
                })
            );
        }

        const pmSel = document.getElementById('crudDevicePmSelect');
        if (pmSel) {
            pmSel.replaceChildren(
                ...state.allPaymentMethodsCache.map(pm => {
                    const label = `${pm.paymentmethodCode} — ${pm.paymentmethodName}${pm.isActive === false ? ' (Nonaktif)' : ''}`;
                    return new Option(label, String(pm.paymentmethodId), false, pm.paymentmethodId === row?.paymentmethodId);
                })
            );
        }

        if (row) {
            fillForm(body, {
                deviceCode: row.deviceCode ?? '',
                deviceName: row.deviceName ?? '',
                siteId: row.siteId ?? '',
                paymentmethodId: row.paymentmethodId ?? '',
                isActive: row.isActive !== false
            });
        }
    },
    buildPayload(payload, _form, isEdit) {
        payload.deviceId = isEdit && payload.deviceId ? Number(payload.deviceId) : null;
        payload.deviceCode = payload.deviceCode ? String(payload.deviceCode).trim() : '';
        payload.deviceName = payload.deviceName ? String(payload.deviceName).trim() : '';
        payload.siteId = Number(payload.siteId);
        payload.paymentmethodId = Number(payload.paymentmethodId);
    },
    describeForDelete(row) {
        return `Device: ${row.deviceCode} — ${row.deviceName} (#${row.deviceId})`;
    },
    initEvents() {
        const searchBtn = document.getElementById('deviceSearchBtn');
        if (!searchBtn) return;
        searchBtn.addEventListener('click', () => {
            resetTabPage('device');
            loadTab('device');
        });
        document.getElementById('deviceSiteFilter').addEventListener('change', () => {
            resetTabPage('device');
            loadTab('device');
        });
        document.getElementById('devicePmFilter').addEventListener('change', () => {
            resetTabPage('device');
            loadTab('device');
        });
        document.getElementById('deviceActiveFilter').addEventListener('change', () => {
            resetTabPage('device');
            loadTab('device');
        });
        document.getElementById('deviceSearch').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('device');
                loadTab('device');
            }
        });
        document.getElementById('deviceResetBtn').addEventListener('click', () => {
            document.getElementById('deviceSearch').value = '';
            document.getElementById('deviceSiteFilter').value = '';
            document.getElementById('devicePmFilter').value = '';
            document.getElementById('deviceActiveFilter').value = '';
            resetTabPage('device');
            loadTab('device');
        });
    }
});
