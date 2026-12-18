import { loadBrands, loadMe, loadRoles, loadSalesTerminals, loadSites, loadUnits } from './core/cache.js';
import { deleteRow, initCrudForm, openCrudModal } from './core/crud.js';
import { menuRegistry } from './core/registry.js';
import { loadTab, setCrudActionHandler } from './core/router.js';
import { state } from './core/state.js';

import './menus/dashboard.js';
import './menus/sales.js';
import './menus/units.js';
import './menus/brands.js';
import './menus/skus.js';
import './menus/sites.js';
import './menus/terminals.js';
import './menus/users.js';
import './menus/salespersons.js';
import './menus/promos.js';
import './menus/roles.js';
import './menus/branchPrices.js';
import './menus/reports.js';
import './menus/auditLogs.js';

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

Object.values(menuRegistry).forEach(handler => {
    if (handler.initEvents) handler.initEvents();
});

initCrudForm();

loadMe().then(async () => {
    await Promise.all([loadUnits(), loadBrands(), loadSites(), loadRoles()]);
    loadSalesTerminals('');
    loadTab('dashboard');
});
