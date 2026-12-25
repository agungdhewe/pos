import { registerMenu } from '../core/registry.js';

registerMenu('role', {
    idField: 'roleId',
    describeForDelete(row) {
        return `Role: ${row.roleCode} — ${row.roleName} (#${row.roleId})`;
    }
});
