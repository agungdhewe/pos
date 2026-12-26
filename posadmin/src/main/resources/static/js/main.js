import { loadBrands, loadMe, loadPartners, loadPaymentMethods, loadRoles, loadSalesTerminals, loadShiftTerminals, loadSitegrades, loadSites, loadSitetypes, loadUnits } from './core/cache.js';
import { deleteRow, initCrudForm, openCrudModal } from './core/crud.js';
import { menuRegistry } from './core/registry.js';
import { loadTab, setCrudActionHandler } from './core/router.js';
import { state } from './core/state.js';
import { mountMenuShellTemplates, preloadMenuTemplates } from './core/template.js';

import { initResizableModals } from './core/ui.js';

import './menus/dashboard.js';
import './menus/sales.js';
import './menus/shift.js';
import './menus/unit.js';
import './menus/partner.js';
import './menus/brand.js';
import './menus/sku.js';
import './menus/site.js';
import './menus/sitetype.js';
import './menus/sitegrade.js';
import './menus/terminal.js';
import './menus/paymentmethod.js';
import './menus/binset.js';
import './menus/device.js';
import './menus/user.js';
import './menus/salesperson.js';
import './menus/customer.js';
import './menus/promo.js';
import './menus/role.js';
import './menus/sitePrice.js';
import './menus/report.js';
import './menus/auditLog.js';

setCrudActionHandler({ openCrudModal, deleteRow });

function applyTheme(theme) {
    document.documentElement.setAttribute('data-bs-theme', theme);
    localStorage.setItem('posadmin_theme', theme);
    const btn = document.getElementById('themeToggle');
    if (btn) btn.textContent = theme === 'dark' ? 'Light' : 'Dark';
}

applyTheme(localStorage.getItem('posadmin_theme') || 'light');
document.getElementById('themeToggle').addEventListener('click', () => {
    const next = document.documentElement.getAttribute('data-bs-theme') === 'dark' ? 'light' : 'dark';
    applyTheme(next);
});

document.querySelectorAll('#adminTabs .nav-link').forEach(btn => {
    btn.addEventListener('click', () => {
        loadTab(btn.dataset.tab);
        const sidebar = document.getElementById('sidebarMenu');
        const offcanvas = bootstrap.Offcanvas.getInstance(sidebar);
        if (offcanvas) offcanvas.hide();
    });
});

document.getElementById('refreshBtn').addEventListener('click', () => loadTab(state.currentTab));

async function bootstrapApp() {
    const menuNames = Object.keys(menuRegistry);
    await preloadMenuTemplates(menuNames);
    mountMenuShellTemplates(menuNames);
    initResizableModals();

    Object.values(menuRegistry).forEach(handler => {
        if (handler.initEvents) handler.initEvents();
    });

    initCrudForm();

    await loadMe();
    const allowedMenuSet = Array.isArray(state.allowedMenus) ? new Set(state.allowedMenus) : null;
    let firstAllowedTab = null;
    document.querySelectorAll('#adminTabs .nav-link').forEach(btn => {
        const tabKey = btn.dataset.tab;
        const allowed = !allowedMenuSet || allowedMenuSet.has(tabKey);
        btn.closest('li')?.classList.toggle('d-none', !allowed);
        if (allowed && !firstAllowedTab) firstAllowedTab = tabKey;
    });
    document.getElementById('adminTabs')?.classList.remove('d-none');
    await Promise.all([loadUnits(), loadPartners(), loadBrands(), loadSites(), loadSitetypes(), loadSitegrades(), loadRoles(), loadPaymentMethods()]);
    loadSalesTerminals('');
    loadShiftTerminals('');
    const initialTab = (!allowedMenuSet || allowedMenuSet.has('dashboard')) ? 'dashboard' : (firstAllowedTab || 'dashboard');
    loadTab(initialTab);
}

bootstrapApp();
