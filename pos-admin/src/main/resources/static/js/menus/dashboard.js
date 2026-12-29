import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { state } from '../core/state.js';
import { loadMenuTemplateFile } from '../core/template.js';

const ROLE_MODULES = {
    ADMIN: { path: './dashboard/admin.js', exportName: 'adminDashboard' },
    MANAGER: { path: './dashboard/manager.js', exportName: 'managerDashboard' },
    SUPERVISOR: { path: './dashboard/supervisor.js', exportName: 'supervisorDashboard' },
    PARTNER: { path: './dashboard/partner.js', exportName: 'partnerDashboard' },
    CASHIER: { path: './dashboard/cashier.js', exportName: 'cashierDashboard' }
};

function fmtInt(val) {
    if (val === undefined || val === null) return '...';
    return Number(val).toLocaleString('id-ID');
}

function canAccessTab(tabKey) {
    if (!tabKey) return false;
    if (!Array.isArray(state.allowedMenus)) return true;
    return state.allowedMenus.includes(tabKey);
}

let activeRenderToken = 0;

registerMenu('dashboard', {
    title: 'Dashboard',
    url: '/api/admin/dashboard',
    async renderCustom(content, meta) {
        const renderToken = ++activeRenderToken;
        const roleCode = String(meta?.roleCode || state.userRoleCode || 'ADMIN').toUpperCase();
        const roleSpec = ROLE_MODULES[roleCode] || ROLE_MODULES.ADMIN;
        const mod = await import(roleSpec.path);
        const roleModule = mod[roleSpec.exportName];
        await loadMenuTemplateFile(roleModule.templateKey);

        if (renderToken !== activeRenderToken || state.currentTab !== 'dashboard') return;

        const mergedData = { ...(meta || {}) };
        const renderView = () => {
            if (renderToken !== activeRenderToken || state.currentTab !== 'dashboard') return;
            const prevScroll = window.scrollY;
            content.innerHTML = roleModule.render(mergedData, { fmtInt, canAccessTab });
            content.querySelectorAll('.dash-nav').forEach(btn => {
                const targetTab = btn.dataset.tab;
                if (!canAccessTab(targetTab)) {
                    btn.classList.add('d-none');
                    return;
                }
                btn.addEventListener('click', () => loadTab(targetTab));
            });
            if (prevScroll > 0) {
                window.scrollTo({ top: prevScroll, behavior: 'instant' });
            }
        };

        renderView();

        const parts = roleCode === 'CASHIER'
            ? ['kpi', 'activity']
            : ['kpi', 'counts', 'activity'];

        parts.forEach(part => {
            fetch(`/api/admin/dashboard/${part}`, { credentials: 'same-origin' })
                .then(res => (res.ok ? res.json() : null))
                .then(partData => {
                    if (!partData || renderToken !== activeRenderToken || state.currentTab !== 'dashboard') return;
                    Object.assign(mergedData, partData);
                    renderView();
                })
                .catch(err => console.error(`Gagal memuat dashboard part "${part}":`, err));
        });
    }
});
