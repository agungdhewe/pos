import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { state } from '../core/state.js';
import { loadMenuTemplateFile } from '../core/template.js';
import { adminDashboard } from './dashboard/admin.js';
import { cashierDashboard } from './dashboard/cashier.js';
import { managerDashboard } from './dashboard/manager.js';
import { partnerDashboard } from './dashboard/partner.js';
import { supervisorDashboard } from './dashboard/supervisor.js';

const ROLE_DASHBOARDS = {
    ADMIN: adminDashboard,
    MANAGER: managerDashboard,
    SUPERVISOR: supervisorDashboard,
    PARTNER: partnerDashboard,
    CASHIER: cashierDashboard
};

function fmtInt(val) {
    return Number(val ?? 0).toLocaleString('id-ID');
}

function canAccessTab(tabKey) {
    if (!tabKey) return false;
    if (!Array.isArray(state.allowedMenus)) return true;
    return state.allowedMenus.includes(tabKey);
}

registerMenu('dashboard', {
    async renderCustom(content, d) {
        const roleCode = String(d?.roleCode || state.userRoleCode || 'ADMIN').toUpperCase();
        const roleModule = ROLE_DASHBOARDS[roleCode] || adminDashboard;

        await loadMenuTemplateFile(roleModule.templateKey);
        content.innerHTML = roleModule.render(d || {}, { fmtInt, canAccessTab });

        content.querySelectorAll('.dash-nav').forEach(btn => {
            const targetTab = btn.dataset.tab;
            if (!canAccessTab(targetTab)) {
                btn.classList.add('d-none');
                return;
            }
            btn.addEventListener('click', () => loadTab(targetTab));
        });
    }
});
