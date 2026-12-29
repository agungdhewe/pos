import { registerMenu } from '../core/registry.js';

registerMenu('auditLog', {
    title: 'Audit Log',
    url: '/api/admin/audit-logs',
    cols: ['auditId', 'siteCode', 'terminalCode', 'username', 'action', 'entityName', 'entityId', 'reason', 'createdAt'],
    paginatedLabel: 'Audit Log'
});
