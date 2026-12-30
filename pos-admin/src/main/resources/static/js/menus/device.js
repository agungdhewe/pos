import { renderStandardDetailEditFooter } from '../core/crud.js';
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
        statusBadge: formatCell('isActive', detail.isActive),
        totalTxCountText: Number(detail.totalTxCount ?? 0).toLocaleString('id-ID'),
        totalPaymentAmountText: Number(detail.totalPaymentAmount ?? 0).toLocaleString('id-ID'),
        paymentRowsHtml
    });
    renderStandardDetailEditFooter('device', row, () => showDeviceDetail(row));
}

registerMenu('device', {
    title: 'Device',
    url: '/api/admin/devices',
    cols: ['rowNumber', 'deviceCode', 'deviceName', 'siteLabel', 'totalTxCount', 'totalPaymentAmount', 'isActive'],
    editable: true,
    paginatedLabel: 'Device',
    filterBarId: 'deviceFilterBar',
    idField: 'deviceId',
    modalTitle: 'Device',
    formatCell(col, val, row) {
        if (col === 'deviceName' && row) {
            return renderTemplate('device', 'col-deviceName', { deviceId: row.deviceId, deviceName: val || '-' });
        }
        return undefined;
    },
    buildParams(params) {
        const q = document.getElementById('deviceSearch')?.value.trim() || '';
        const siteId = document.getElementById('deviceSiteFilter')?.value || '';
        const isActive = document.getElementById('deviceActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (siteId) params.set('siteId', siteId);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-device-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.deviceId) === Number(link.dataset.deviceId));
                if (target) showDeviceDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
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

        if (row) {
            fillForm(body, {
                deviceCode: row.deviceCode ?? '',
                deviceName: row.deviceName ?? '',
                siteId: row.siteId ?? '',
                isActive: row.isActive !== false
            });
        }
    },
    buildPayload(payload, _form, isEdit) {
        payload.deviceId = isEdit && payload.deviceId ? Number(payload.deviceId) : null;
        payload.deviceCode = payload.deviceCode ? String(payload.deviceCode).trim() : '';
        payload.deviceName = payload.deviceName ? String(payload.deviceName).trim() : '';
        payload.siteId = Number(payload.siteId);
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
            document.getElementById('deviceActiveFilter').value = '';
            resetTabPage('device');
            loadTab('device');
        });
    }
});
