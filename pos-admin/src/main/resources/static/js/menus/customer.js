import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';

export async function showCustomerDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Customer — ${row.customerCode}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail customer...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { ...row, recentTransactions: [] };
    try {
        const res = await fetch(`/api/admin/customers/${row.customerId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const txRowsHtml = renderList(
        'customer',
        'tx-row',
        detail.recentTransactions || [],
        tx => ({
            txNumber: tx.txNumber,
            siteCode: tx.siteCode,
            terminalCode: tx.terminalCode,
            txDateText: tx.txDate ? tx.txDate.replace('T', ' ').slice(0, 19) : '-',
            statusBadge: formatCell('txstatusCode', tx.txstatusCode),
            netAmountText: Number(tx.netAmount ?? 0).toLocaleString('id-ID')
        }),
        'tx-empty'
    );

    body.innerHTML = renderTemplate('customer', 'detail', {
        customerId: detail.customerId,
        customerCode: detail.customerCode,
        customerName: detail.customerName,
        genderBadge: formatCell('gender', detail.gender, detail),
        phoneText: detail.phone || '-',
        emailText: detail.email || '-',
        statusBadge: formatCell('isActive', detail.isActive),
        totalTxCountText: Number(detail.totalTxCount ?? 0).toLocaleString('id-ID'),
        totalSalesAmountText: Number(detail.totalSalesAmount ?? 0).toLocaleString('id-ID'),
        txRowsHtml
    });
    renderStandardDetailEditFooter('customer', row, () => showCustomerDetail(row));
}

registerMenu('customer', {
    title: 'Customer',
    url: '/api/admin/customers',
    cols: ['customerId', 'customerCode', 'customerName', 'gender', 'phone', 'email', 'totalTxCount', 'totalSalesAmount', 'isActive'],
    editable: true,
    paginatedLabel: 'Customer',
    filterBarId: 'customerFilterBar',
    idField: 'customerId',
    modalTitle: 'Customer',
    formatCell(col, val, row) {
        if (col === 'customerName' && row) {
            return renderTemplate('customer', 'col-customerName', { customerId: row.customerId, customerName: val || '-' });
        }
        return undefined;
    },
    buildParams(params) {
        const q = document.getElementById('customerSearch')?.value.trim() || '';
        const gender = document.getElementById('customerGenderFilter')?.value || '';
        const isActive = document.getElementById('customerActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (gender) params.set('gender', gender);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-customer-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.customerId) === Number(link.dataset.customerId));
                if (target) showCustomerDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        body.innerHTML = renderTemplate('customer', 'form', {
            isEdit,
            customerId: row?.customerId ?? ''
        });
        const genderSel = document.getElementById('crudCustomerGenderSelect');
        if (genderSel && isEdit && String(row?.customerCode || '').toUpperCase() === 'WALKIN' && !row?.gender) {
            genderSel.required = false;
        }
        if (row) {
            fillForm(body, {
                customerCode: row.customerCode ?? '',
                customerName: row.customerName ?? '',
                gender: row.gender ?? '',
                phone: row.phone ?? '',
                email: row.email ?? '',
                isActive: row.isActive !== false
            });
        }
    },
    buildPayload(payload, _form, isEdit) {
        payload.customerId = isEdit && payload.customerId ? Number(payload.customerId) : null;
        payload.gender = payload.gender ? String(payload.gender).trim().toUpperCase() : null;
        payload.phone = payload.phone ? String(payload.phone).trim() : null;
        payload.email = payload.email ? String(payload.email).trim() : null;
    },
    describeForDelete(row) {
        return `Customer: ${row.customerCode} — ${row.customerName} (#${row.customerId})`;
    },
    initEvents() {
        const searchBtn = document.getElementById('customerSearchBtn');
        if (!searchBtn) return;
        searchBtn.addEventListener('click', () => {
            resetTabPage('customer');
            loadTab('customer');
        });
        document.getElementById('customerGenderFilter').addEventListener('change', () => {
            resetTabPage('customer');
            loadTab('customer');
        });
        document.getElementById('customerActiveFilter').addEventListener('change', () => {
            resetTabPage('customer');
            loadTab('customer');
        });
        document.getElementById('customerSearch').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('customer');
                loadTab('customer');
            }
        });
        document.getElementById('customerResetBtn').addEventListener('click', () => {
            document.getElementById('customerSearch').value = '';
            document.getElementById('customerGenderFilter').value = '';
            document.getElementById('customerActiveFilter').value = '';
            resetTabPage('customer');
            loadTab('customer');
        });
    }
});
