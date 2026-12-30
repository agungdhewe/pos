import { registerMenu } from '../core/registry.js';
import { renderTemplate } from '../core/template.js';
import { renderDetailFooterActions } from '../core/ui.js';

function showAuditLogDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail Audit Log #${row.auditId}`;
    document.getElementById('skuDetailBody').innerHTML = renderTemplate('auditLog', 'detail', {
        auditId: row.auditId,
        action: row.action || '-',
        createdAtText: row.createdAt ? String(row.createdAt).replace('T', ' ').slice(0, 19) : '-',
        siteCode: row.siteCode || '-',
        terminalCode: row.terminalCode || '-',
        username: row.username || '-',
        entityName: row.entityName || '-',
        entityId: row.entityId ?? '-',
        reason: row.reason || '-'
    });
    renderDetailFooterActions([]);
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();
}

registerMenu('auditLog', {
    title: 'Audit Log',
    url: '/api/admin/audit-logs',
    cols: ['rowNumber', 'siteCode', 'terminalCode', 'username', 'action', 'entityName', 'entityId', 'reason', 'createdAt'],
    paginatedLabel: 'Audit Log',
    formatCell(col, val, row) {
        if (col === 'action' && row) {
            return renderTemplate('auditLog', 'col-action', {
                auditId: row.auditId,
                action: val || '-'
            });
        }
        return undefined;
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-audit-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const row = rows.find(r => String(r.auditId) === String(link.dataset.auditId));
                if (row) showAuditLogDetail(row);
            });
        });
    }
});
