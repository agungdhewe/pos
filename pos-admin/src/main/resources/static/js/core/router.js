import { syncFilterBarDropdowns } from './cache.js';
import { formatCell } from './format.js';
import { getMenuHandler } from './registry.js';
import { state } from './state.js';
import { getColumnClasses, getColumnLabels, loadMenuTemplateFile, mountMenuShellTemplates } from './template.js';
import { buildPaginationFooterHtml, initResizableModals, setBusyCursor } from './ui.js';

const loadedMenus = new Set();
const loadingMenuPromises = new Map();

export async function ensureMenuLoaded(tab) {
    if (loadedMenus.has(tab)) return;
    if (loadingMenuPromises.has(tab)) {
        await loadingMenuPromises.get(tab);
        return;
    }
    const loadPromise = (async () => {
        const safeTab = encodeURIComponent(tab);
        await Promise.all([
            import(`../menus/${safeTab}.js`),
            loadMenuTemplateFile(tab)
        ]);
        mountMenuShellTemplates([tab]);
        syncFilterBarDropdowns();
        initResizableModals();
        const handler = getMenuHandler(tab);
        if (handler.initEvents) {
            await handler.initEvents();
        }
        loadedMenus.add(tab);
    })();
    loadingMenuPromises.set(tab, loadPromise);
    try {
        await loadPromise;
    } finally {
        loadingMenuPromises.delete(tab);
    }
}

export function canEditTab(tab) {
    const handler = getMenuHandler(tab);
    if (!handler.editable) return false;
    if (state.isAdmin) return true;
    if (state.userRoleCode === 'PARTNER' && (tab === 'sku' || tab === 'promoitem')) return true;
    return state.userRoleCode === 'MARKETING' && tab === 'promopayment';
}

let crudActionHandler = null;
export function setCrudActionHandler(handler) {
    crudActionHandler = handler;
}

let mobileFilterInitBound = false;

function updateMobileFilterBadge(filterBarId) {
    const toggleBtn = document.getElementById('mobileFilterToggleBtn');
    const countBadge = document.getElementById('mobileFilterActiveCount');
    if (!toggleBtn || !countBadge) return;
    if (!filterBarId) {
        toggleBtn.classList.add('d-none');
        countBadge.classList.add('d-none');
        return;
    }
    toggleBtn.classList.remove('d-none');
    const bar = document.getElementById(filterBarId);
    let activeCount = 0;
    if (bar) {
        bar.querySelectorAll('input, select').forEach(el => {
            if (el.closest('.partner-combo-menu')) return;
            if (el.type === 'checkbox' || el.type === 'radio') {
                if (el.checked) activeCount += 1;
            } else if (String(el.value || '').trim() !== '') {
                activeCount += 1;
            }
        });
    }
    countBadge.textContent = String(activeCount);
    countBadge.classList.toggle('d-none', activeCount === 0);
    toggleBtn.classList.toggle('btn-outline-primary', activeCount > 0);
    toggleBtn.classList.toggle('btn-outline-secondary', activeCount === 0);
}

function initMobileFilterCollapse() {
    if (mobileFilterInitBound) return;
    const container = document.getElementById('filterBarContainer');
    const collapseEl = document.getElementById('filterBarCollapse');
    if (!container || !collapseEl) return;
    mobileFilterInitBound = true;

    const refreshBadge = () => {
        const handler = getMenuHandler(state.currentTab);
        updateMobileFilterBadge(handler?.filterBarId || null);
    };

    container.addEventListener('input', refreshBadge);
    container.addEventListener('change', refreshBadge);
    container.addEventListener('click', ev => {
        const btn = ev.target.closest('button');
        if (!btn) return;
        if (btn.closest('.partner-combo-wrap')) return;
        setTimeout(refreshBadge, 0);
        if (window.matchMedia?.('(max-width: 767.98px)').matches && collapseEl.classList.contains('show')) {
            bootstrap.Collapse.getOrCreateInstance(collapseEl, { toggle: false }).hide();
        }
    });
}

export async function loadTab(tab) {
    state.currentTab = tab;
    document.querySelectorAll('#adminTabs .nav-link').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.tab === tab);
    });

    const content = document.getElementById('content');
    content.innerHTML = '<div class="p-4 text-center text-muted">Memuat data...</div>';
    setBusyCursor(true);

    try {
        await ensureMenuLoaded(tab);
    } catch (err) {
        setBusyCursor(false);
        content.innerHTML = `<div class="p-4 text-danger">Gagal memuat modul ${tab}: ${err.message}</div>`;
        return;
    }

    const handler = getMenuHandler(tab);
    initMobileFilterCollapse();
    document.querySelectorAll('#filterBarContainer > *').forEach(el => {
        el.classList.add('d-none');
    });
    if (handler.filterBarId) {
        document.getElementById(handler.filterBarId)?.classList.remove('d-none');
    }
    updateMobileFilterBadge(handler.filterBarId || null);

    const editable = canEditTab(tab);
    document.getElementById('addBtn').classList.toggle('d-none', !editable);

    const titleText = handler.title || tab;
    const activeIcon = document.querySelector(`#adminTabs .nav-link[data-tab="${tab}"] i`);
    const titleIconEl = document.getElementById('tabTitleIcon');
    const titleTextEl = document.getElementById('tabTitleText');
    if (titleIconEl && activeIcon) {
        titleIconEl.className = activeIcon.className.replace(/\bme-\d+\b/g, '').trim();
    } else if (titleIconEl && tab === 'profile') {
        titleIconEl.className = 'bi bi-person-circle';
    }
    if (titleTextEl) {
        titleTextEl.textContent = titleText;
    } else {
        document.getElementById('tabTitle').textContent = titleText;
    }

    let url = handler.url;
    const params = new URLSearchParams();
    if (handler.buildParams) {
        handler.buildParams(params);
    }
    if (handler.paginatedLabel) {
        const st = state.tabPageState[tab];
        params.set('page', String(st.page));
        params.set('size', String(st.size));
    }
    if (params.toString()) {
        url += (url.includes('?') ? '&' : '?') + params.toString();
    }

    try {
        const res = await fetch(url);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);

        if (handler.renderCustom) {
            const payload = await res.json();
            await handler.renderCustom(content, payload, url);
            return;
        }

        const rawData = await res.json();
        let pageMeta = null;
        if (!Array.isArray(rawData) && rawData && Array.isArray(rawData.content)) {
            state.currentRows = rawData.content;
            pageMeta = rawData;
            if (state.tabPageState[tab]) {
                state.tabPageState[tab].page = rawData.page ?? 0;
                state.tabPageState[tab].size = rawData.size ?? state.tabPageState[tab].size;
            }
        } else {
            state.currentRows = rawData;
        }

        if (state.currentRows.length === 0) {
            content.innerHTML = '<div class="p-4 text-center text-muted">Belum ada data.</div>';
            return;
        }

        const colWidths = handler.colWidths || {};
        const colLabels = getColumnLabels(tab);
        const colClasses = getColumnClasses(tab);
        const getColClass = c => colClasses.get(c) ?? (c === 'sellprice' ? 'text-end' : '');
        const cols = handler.cols || [];
        const headers = cols.map(c => {
            const w = colWidths[c] ? ` style="width:${colWidths[c]};"` : '';
            const label = colLabels.get(c) ?? c;
            const cls = getColClass(c);
            return `<th${cls ? ` class="${cls}"` : ''}${w}>${label}</th>`;
        }).join('');

        const startRowNum = pageMeta ? ((pageMeta.page ?? 0) * (pageMeta.size ?? 15)) : 0;
        const body = state.currentRows.map((r, idx) => {
            const trClass = handler.rowClass ? handler.rowClass(r) : '';
            return `<tr${trClass ? ` class="${trClass}"` : ''}>${cols.map(c => {
                const cls = getColClass(c);
                const cellVal = c === 'rowNumber' ? (startRowNum + idx + 1) : r[c];
                const customHtml = handler.formatCell ? handler.formatCell(c, cellVal, r, formatCell) : undefined;
                const cellHtml = customHtml !== undefined ? customHtml : formatCell(c, cellVal, r);
                return `<td${cls ? ` class="${cls}"` : ''}>${cellHtml}</td>`;
            }).join('')}</tr>`;
        }).join('');

        const paginationHtml = (pageMeta && handler.paginatedLabel)
            ? buildPaginationFooterHtml(pageMeta, handler.paginatedLabel)
            : '';
        content.innerHTML = `<div class="table-grid-scroll"><table class="table table-striped table-hover align-middle mb-0"><thead><tr>${headers}</tr></thead><tbody>${body}</tbody></table></div>${paginationHtml}`;

        if (pageMeta && handler.paginatedLabel && state.tabPageState[tab]) {
            const activePage = state.tabPageState[tab].page;
            content.querySelectorAll('.table-page-btn').forEach(btn => {
                btn.addEventListener('click', () => {
                    const targetPage = Number(btn.dataset.page);
                    if (!Number.isNaN(targetPage) && targetPage >= 0 && targetPage < pageMeta.totalPages && targetPage !== activePage) {
                        state.tabPageState[tab].page = targetPage;
                        loadTab(tab);
                    }
                });
            });
            const sizeSel = document.getElementById('tablePageSizeSelect');
            if (sizeSel) {
                sizeSel.addEventListener('change', () => {
                    state.tabPageState[tab].size = Number(sizeSel.value) || 15;
                    state.tabPageState[tab].page = 0;
                    loadTab(tab);
                });
            }
        }

        if (handler.bindActions) {
            handler.bindActions(content, state.currentRows);
        }

        content.querySelectorAll('tbody tr').forEach(tr => {
            const viewLink = tr.querySelector('.grid-view-link');
            if (!viewLink) return;
            tr.classList.add('grid-row-clickable');
            tr.addEventListener('click', ev => {
                if (window.getSelection()?.toString().trim()) return;
                if (ev.target.closest('a, button, input, select, textarea, label')) return;
                viewLink.click();
            });
        });
    } catch (err) {
        content.innerHTML = `<div class="p-4 text-danger">Gagal memuat data: ${err.message}</div>`;
    } finally {
        setBusyCursor(false);
    }
}
