import { escapeHtml } from './format.js';

const templateStore = new Map();

function resolvePath(data, path) {
    if (!data || !path) return undefined;
    if (Object.prototype.hasOwnProperty.call(data, path)) {
        return data[path];
    }
    return path.split('.').reduce((acc, part) => (acc != null ? acc[part] : undefined), data);
}

function isTruthy(val) {
    if (Array.isArray(val)) return val.length > 0;
    return Boolean(val);
}

export function extractMenuTemplates(htmlText) {
    const map = new Map();
    if (!htmlText) return map;

    const cleaned = htmlText.replace(/<!--[\s\S]*?-->/g, '');
    const openTagRegex = /<template\b[^>]*\bdata-tpl\s*=\s*(?:"([^"]+)"|'([^']+)')[^>]*>/gi;
    let openMatch;

    while ((openMatch = openTagRegex.exec(cleaned)) !== null) {
        const key = (openMatch[1] || openMatch[2] || '').trim();
        const contentStart = openTagRegex.lastIndex;
        let depth = 1;
        const tagScan = /<\/?template\b[^>]*>/gi;
        tagScan.lastIndex = contentStart;
        let scanMatch;
        let contentEnd = -1;

        while ((scanMatch = tagScan.exec(cleaned)) !== null) {
            if (scanMatch[0].startsWith('</')) {
                depth -= 1;
                if (depth === 0) {
                    contentEnd = scanMatch.index;
                    openTagRegex.lastIndex = tagScan.lastIndex;
                    break;
                }
            } else {
                depth += 1;
            }
        }

        if (contentEnd < 0) break;
        if (key) {
            map.set(key, cleaned.slice(contentStart, contentEnd).trim());
        }
    }
    return map;
}

export async function loadMenuTemplateFile(menuName) {
    if (templateStore.has(menuName)) return templateStore.get(menuName);
    let map = new Map();
    templateStore.set(menuName, map);

    try {
        const safePath = String(menuName).split('/').map(encodeURIComponent).join('/');
        const res = await fetch(`/views/menus/${safePath}.html`, {
            credentials: 'same-origin'
        });
        if (!res.ok || (res.redirected && res.url.includes('/login'))) {
            return map;
        }
        const htmlText = await res.text();
        map = extractMenuTemplates(htmlText);
        templateStore.set(menuName, map);
    } catch (err) {
        console.error(`Gagal memuat template HTML untuk menu "${menuName}":`, err);
    }
    return map;
}

export async function preloadMenuTemplates(menuNames) {
    await Promise.all(menuNames.map(name => loadMenuTemplateFile(name)));
}

export function hasTemplate(menuName, tplName) {
    return Boolean(templateStore.get(menuName)?.has(tplName));
}

export function getRawTemplate(menuName, tplName) {
    return templateStore.get(menuName)?.get(tplName) ?? '';
}

const columnLabelCache = new Map();
const columnClassCache = new Map();

function parseColumnsTemplate(menuName) {
    if (columnLabelCache.has(menuName) && columnClassCache.has(menuName)) return;
    const labelMap = new Map();
    const classMap = new Map();
    const raw = getRawTemplate(menuName, 'columns');
    if (raw) {
        const tpl = document.createElement('template');
        tpl.innerHTML = `<table><thead><tr>${raw}</tr></thead></table>`;
        tpl.content.querySelectorAll('[data-col]').forEach(el => {
            const key = el.getAttribute('data-col');
            if (!key) return;
            labelMap.set(key, el.innerHTML.trim());
            const cls = el.getAttribute('class')?.trim() || '';
            if (cls) classMap.set(key, cls);
        });
    }
    columnLabelCache.set(menuName, labelMap);
    columnClassCache.set(menuName, classMap);
}

/**
 * Membaca judul kolom grid dari template view `<template data-tpl="columns">`
 * berisi elemen `<th data-col="namaField">Judul</th>`.
 * Mengembalikan Map: namaField -> innerHTML judul kolom.
 */
export function getColumnLabels(menuName) {
    parseColumnsTemplate(menuName);
    return columnLabelCache.get(menuName);
}

/**
 * Membaca class CSS kolom grid (mis. `text-center`, `text-end`) dari `<th data-col="..." class="...">`.
 * Mengembalikan Map: namaField -> className.
 */
export function getColumnClasses(menuName) {
    parseColumnsTemplate(menuName);
    return columnClassCache.get(menuName);
}

export function mountMenuShellTemplates(menuNames) {
    const filterContainer = document.getElementById('filterBarContainer');
    menuNames.forEach(menu => {
        if (filterContainer && hasTemplate(menu, 'filter')) {
            const html = getRawTemplate(menu, 'filter');
            const wrapper = document.createElement('div');
            wrapper.innerHTML = html;
            const firstEl = wrapper.firstElementChild;
            if (firstEl && (!firstEl.id || !document.getElementById(firstEl.id))) {
                filterContainer.insertAdjacentHTML('beforeend', html);
            }
        }
        if (hasTemplate(menu, 'modal')) {
            const html = getRawTemplate(menu, 'modal');
            const wrapper = document.createElement('div');
            wrapper.innerHTML = html;
            Array.from(wrapper.children).forEach(child => {
                if (!child.id || !document.getElementById(child.id)) {
                    document.body.insertAdjacentHTML('beforeend', child.outerHTML);
                }
            });
        }
    });
}

export function renderTemplate(menuName, tplName, data = {}) {
    let out = getRawTemplate(menuName, tplName);
    if (!out) return '';

    const ifPattern = /\{\{#if\s+(!?[\w.]+)\}\}((?:(?!\{\{#if\b)[\s\S])*?)\{\{\/if\}\}/g;
    while (ifPattern.test(out)) {
        ifPattern.lastIndex = 0;
        out = out.replace(ifPattern, (_, rawExpr, blockBody) => {
            const negate = rawExpr.startsWith('!');
            const key = negate ? rawExpr.slice(1) : rawExpr;
            const cond = isTruthy(resolvePath(data, key));
            const pass = negate ? !cond : cond;
            const elseIdx = blockBody.indexOf('{{else}}');
            const trueBranch = elseIdx >= 0 ? blockBody.slice(0, elseIdx) : blockBody;
            const falseBranch = elseIdx >= 0 ? blockBody.slice(elseIdx + 8) : '';
            return pass ? trueBranch : falseBranch;
        });
    }

    return out.replace(/\{\{\{\s*([\w.]+)\s*\}\}\}|\{\{\s*([\w.]+)\s*\}\}/g, (_, rawKey, escKey) => {
        if (rawKey) {
            const val = resolvePath(data, rawKey);
            return val != null ? String(val) : '';
        }
        const val = resolvePath(data, escKey);
        return escapeHtml(val ?? '');
    });
}

export function renderList(menuName, itemTplName, items, mapFn = item => item, emptyTplName = null, emptyData = {}) {
    if (Array.isArray(items) && items.length > 0) {
        return items.map((item, idx) => renderTemplate(menuName, itemTplName, mapFn(item, idx))).join('');
    }
    return emptyTplName ? renderTemplate(menuName, emptyTplName, emptyData) : '';
}

export function fillForm(container, values = {}) {
    if (!container || !values) return;
    container.querySelectorAll('input[name], select[name], textarea[name]').forEach(el => {
        const key = el.name;
        if (!Object.prototype.hasOwnProperty.call(values, key)) return;
        if (el.type === 'password') return;
        if (el.type === 'checkbox') {
            el.checked = Boolean(values[key]);
        } else {
            el.value = values[key] ?? '';
        }
    });
}
