import { loadBrands, loadMe, loadPartners, loadPaymentMethods, loadRoles, loadSalesTerminals, loadShiftTerminals, loadSitegrades, loadSites, loadSitetypes, loadUnits } from './core/cache.js';
import { deleteRow, initCrudForm, openCrudModal } from './core/crud.js';
import { getMenuHandler } from './core/registry.js';
import { loadTab, setCrudActionHandler } from './core/router.js';
import { state } from './core/state.js';
import { applyTheme, initResizableModals, showActionConfirmDialog } from './core/ui.js';

setCrudActionHandler({ openCrudModal, deleteRow });

applyTheme(localStorage.getItem('posadmin_theme') || 'light');

const SIDEBAR_GROUPS_STORAGE_PREFIX = 'posadmin_sidebar_groups_';
const SIDEBAR_COLLAPSED_STORAGE_KEY = 'posadmin_sidebar_collapsed';

function applySidebarCollapsed(collapsed) {
    document.body.classList.toggle('sidebar-collapsed', Boolean(collapsed));
    const btn = document.getElementById('sidebarCollapseBtn');
    if (btn) {
        btn.title = collapsed ? 'Perlebar sidebar' : 'Kecilkan sidebar';
        const icon = btn.querySelector('i');
        if (icon) {
            icon.className = collapsed ? 'bi bi-layout-sidebar-inset-reverse' : 'bi bi-layout-sidebar-inset';
        }
    }
}

function initSidebarCollapseToggle() {
    applySidebarCollapsed(localStorage.getItem(SIDEBAR_COLLAPSED_STORAGE_KEY) === '1');
    const btn = document.getElementById('sidebarCollapseBtn');
    if (!btn) return;
    btn.addEventListener('click', () => {
        const next = !document.body.classList.contains('sidebar-collapsed');
        applySidebarCollapsed(next);
        try {
            localStorage.setItem(SIDEBAR_COLLAPSED_STORAGE_KEY, next ? '1' : '0');
        } catch (_) {}
    });
}

function getSidebarGroupStateMap() {
    const key = SIDEBAR_GROUPS_STORAGE_PREFIX + (document.getElementById('navbarUserName')?.textContent || 'default');
    try {
        const raw = localStorage.getItem(key);
        return raw ? JSON.parse(raw) : {};
    } catch (_) {
        return {};
    }
}

function saveSidebarGroupState(groupCode, expanded) {
    if (!groupCode) return;
    const key = SIDEBAR_GROUPS_STORAGE_PREFIX + (document.getElementById('navbarUserName')?.textContent || 'default');
    const map = getSidebarGroupStateMap();
    map[groupCode] = Boolean(expanded);
    try {
        localStorage.setItem(key, JSON.stringify(map));
    } catch (_) {}
}

function createMenuNavItem(item, isPinned = false) {
    const li = document.createElement('li');
    li.className = isPinned ? 'nav-item sidebar-pinned-item' : 'nav-item';

    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'nav-link w-100 text-start' + (state.currentTab === item.menuKey ? ' active' : '');
    btn.dataset.tab = item.menuKey;
    btn.dataset.roleAllowed = '1';
    btn.title = item.menuLabel || item.menuKey;

    const icon = document.createElement('i');
    icon.className = `bi ${item.iconClass || 'bi-circle'} sidebar-item-icon`;
    btn.appendChild(icon);

    const label = document.createElement('span');
    label.className = 'sidebar-item-label text-truncate';
    label.textContent = item.menuLabel || item.menuKey;
    btn.appendChild(label);

    btn.addEventListener('click', () => {
        loadTab(item.menuKey);
        const sidebar = document.getElementById('sidebarMenu');
        const offcanvas = bootstrap.Offcanvas.getInstance(sidebar);
        if (offcanvas) offcanvas.hide();
    });

    li.appendChild(btn);
    return li;
}

function renderDynamicSidebar() {
    const tabsEl = document.getElementById('adminTabs');
    if (!tabsEl) return null;

    const groups = Array.isArray(state.menuGroups) ? state.menuGroups : [];
    const savedState = getSidebarGroupStateMap();
    const frag = document.createDocumentFragment();
    let firstAllowedTab = null;

    groups.forEach(group => {
        const items = Array.isArray(group.items) ? group.items : [];
        if (items.length === 0) return;

        if (group.groupId == null) {
            items.forEach(item => {
                if (!firstAllowedTab) firstAllowedTab = item.menuKey;
                frag.appendChild(createMenuNavItem(item, true));
            });
            return;
        }

        const groupLi = document.createElement('li');
        groupLi.className = 'nav-item sidebar-group-wrap mt-2';
        groupLi.dataset.groupCode = group.groupCode || '';

        const isCollapsible = Boolean(group.isCollapsible);
        const hasSaved = Object.prototype.hasOwnProperty.call(savedState, group.groupCode);
        const initialExpanded = !isCollapsible || (hasSaved ? Boolean(savedState[group.groupCode]) : Boolean(group.defaultExpanded));
        groupLi.dataset.expanded = initialExpanded ? '1' : '0';

        const headerBtn = document.createElement('button');
        headerBtn.type = 'button';
        headerBtn.className = 'btn btn-link w-100 text-start text-decoration-none d-flex align-items-center justify-content-between px-2 py-1 small fw-semibold text-body-secondary sidebar-group-header';
        headerBtn.disabled = !isCollapsible;

        const leftSpan = document.createElement('span');
        leftSpan.className = 'd-flex align-items-center gap-2 text-uppercase';
        if (group.iconClass) {
            const gIcon = document.createElement('i');
            gIcon.className = `bi ${group.iconClass}`;
            leftSpan.appendChild(gIcon);
        }
        leftSpan.appendChild(document.createTextNode(group.groupName || group.groupCode || ''));
        headerBtn.appendChild(leftSpan);

        const chevron = document.createElement('i');
        chevron.className = `bi ${initialExpanded ? 'bi-chevron-down' : 'bi-chevron-right'} sidebar-group-chevron`;
        if (!isCollapsible) chevron.classList.add('d-none');
        headerBtn.appendChild(chevron);

        const subList = document.createElement('ul');
        subList.className = 'nav nav-pills flex-column w-100 gap-1 ps-2 mt-1 sidebar-group-list' + (initialExpanded ? '' : ' d-none');

        items.forEach(item => {
            if (!firstAllowedTab) firstAllowedTab = item.menuKey;
            subList.appendChild(createMenuNavItem(item, false));
        });

        if (isCollapsible) {
            headerBtn.addEventListener('click', () => {
                const nextExpanded = groupLi.dataset.expanded !== '1';
                groupLi.dataset.expanded = nextExpanded ? '1' : '0';
                subList.classList.toggle('d-none', !nextExpanded);
                chevron.className = `bi ${nextExpanded ? 'bi-chevron-down' : 'bi-chevron-right'} sidebar-group-chevron`;
                saveSidebarGroupState(group.groupCode, nextExpanded);
            });
        }

        groupLi.appendChild(headerBtn);
        groupLi.appendChild(subList);
        frag.appendChild(groupLi);
    });

    tabsEl.replaceChildren(frag);
    return firstAllowedTab;
}

function applySidebarMenuFilter() {
    const searchEl = document.getElementById('sidebarMenuSearch');
    const clearBtn = document.getElementById('sidebarMenuSearchClear');
    const emptyEl = document.getElementById('sidebarMenuEmpty');
    const kw = (searchEl?.value || '').trim().toLowerCase();

    if (clearBtn) {
        clearBtn.classList.toggle('d-none', !kw);
    }

    let visibleCount = 0;
    document.querySelectorAll('#adminTabs .nav-link').forEach(btn => {
        const roleAllowed = btn.dataset.roleAllowed !== '0';
        if (!roleAllowed) {
            btn.closest('li')?.classList.add('d-none');
            return;
        }
        const tabKey = btn.dataset.tab || '';
        const labelText = btn.textContent.trim().toLowerCase();
        const fullTitle = String(getMenuHandler(tabKey)?.title || '').toLowerCase();
        const matched = !kw
            || labelText.includes(kw)
            || tabKey.toLowerCase().includes(kw)
            || fullTitle.includes(kw);
        btn.closest('li')?.classList.toggle('d-none', !matched);
        if (matched) visibleCount += 1;
    });

    document.querySelectorAll('#adminTabs .sidebar-group-wrap').forEach(groupLi => {
        const subList = groupLi.querySelector('.sidebar-group-list');
        const chevron = groupLi.querySelector('.sidebar-group-chevron');
        const visibleItems = subList ? subList.querySelectorAll('li:not(.d-none)').length : 0;

        if (kw) {
            groupLi.classList.toggle('d-none', visibleItems === 0);
            if (visibleItems > 0 && subList) {
                subList.classList.remove('d-none');
                if (chevron && !chevron.classList.contains('d-none')) {
                    chevron.className = 'bi bi-chevron-down sidebar-group-chevron';
                }
            }
        } else {
            groupLi.classList.toggle('d-none', visibleItems === 0);
            const expanded = groupLi.dataset.expanded === '1';
            if (subList) subList.classList.toggle('d-none', !expanded);
            if (chevron && !chevron.classList.contains('d-none')) {
                chevron.className = `bi ${expanded ? 'bi-chevron-down' : 'bi-chevron-right'} sidebar-group-chevron`;
            }
        }
    });

    if (emptyEl) {
        emptyEl.classList.toggle('d-none', visibleCount > 0);
    }
}

function initSidebarMenuSearch() {
    const searchEl = document.getElementById('sidebarMenuSearch');
    const clearBtn = document.getElementById('sidebarMenuSearchClear');
    if (!searchEl) return;

    searchEl.addEventListener('input', applySidebarMenuFilter);

    searchEl.addEventListener('keydown', ev => {
        if (ev.key === 'Escape') {
            if (searchEl.value) {
                ev.preventDefault();
                ev.stopPropagation();
                searchEl.value = '';
                applySidebarMenuFilter();
            }
        } else if (ev.key === 'Enter') {
            ev.preventDefault();
            const firstVisibleBtn = document.querySelector('#adminTabs li:not(.d-none) .nav-link');
            if (firstVisibleBtn) {
                firstVisibleBtn.click();
            }
        }
    });

    clearBtn?.addEventListener('click', () => {
        searchEl.value = '';
        applySidebarMenuFilter();
        searchEl.focus();
    });
}

initSidebarMenuSearch();
initSidebarCollapseToggle();

document.getElementById('sidebarLogoutLink')?.addEventListener('click', async ev => {
    ev.preventDefault();
    const targetHref = ev.currentTarget.getAttribute('href') || '/logout';
    const { confirmed } = await showActionConfirmDialog({
        title: 'Konfirmasi Logout',
        message: 'Apakah Anda yakin ingin keluar dari sesi saat ini?',
        confirmText: 'Ya, Logout',
        confirmBtnClass: 'btn-danger',
        iconClass: 'bi-box-arrow-right text-danger',
        confirmIconClass: 'bi-box-arrow-right'
    });
    if (confirmed) {
        window.location.href = targetHref;
    }
});

document.getElementById('refreshBtn').addEventListener('click', () => loadTab(state.currentTab));
document.getElementById('navbarProfileBtn')?.addEventListener('click', () => loadTab('profile'));

async function bootstrapApp() {
    initResizableModals();
    initCrudForm();

    await loadMe();
    const firstAllowedTab = renderDynamicSidebar();
    const allowedMenuSet = Array.isArray(state.allowedMenus) ? new Set(state.allowedMenus) : null;
    document.getElementById('sidebarMenuSearchWrap')?.classList.remove('d-none');
    document.getElementById('adminTabs')?.classList.remove('d-none');
    applySidebarMenuFilter();
    window.addEventListener('posadmin:menu-tree-updated', () => {
        renderDynamicSidebar();
        applySidebarMenuFilter();
    });
    await Promise.all([loadUnits(), loadPartners(), loadBrands(), loadSites(), loadSitetypes(), loadSitegrades(), loadRoles(), loadPaymentMethods()]);
    loadSalesTerminals('');
    loadShiftTerminals('');
    const initialTab = (!allowedMenuSet || allowedMenuSet.has('dashboard')) ? 'dashboard' : (firstAllowedTab || 'dashboard');
    loadTab(initialTab);
}

bootstrapApp();
