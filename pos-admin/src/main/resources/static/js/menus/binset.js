import { renderStandardDetailEditFooter } from '../core/crud.js';
import { formatCell } from '../core/format.js';
import { registerMenu } from '../core/registry.js';
import { loadTab } from '../core/router.js';
import { resetTabPage } from '../core/state.js';
import { fillForm, renderList, renderTemplate } from '../core/template.js';
import { showNotice } from '../core/ui.js';

const BIN_REGEX = /^[0-9]{4,8}$/;
let editingBinsList = [];

export async function showBinsetDetail(row) {
    document.getElementById('skuDetailTitle').textContent = `Detail BIN Set — ${row.binsetName}`;
    const body = document.getElementById('skuDetailBody');
    body.textContent = 'Memuat detail BIN Set...';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('skuDetailModal')).show();

    let detail = { ...row, bins: Array.isArray(row.bins) ? row.bins : [] };
    try {
        const res = await fetch(`/api/admin/binsets/${row.binsetId}`);
        if (res.ok) detail = await res.json();
    } catch (_) {}

    const binDetails = Array.isArray(detail.binDetails) && detail.binDetails.length
        ? detail.binDetails
        : (Array.isArray(detail.bins) ? detail.bins : []).map(b => ({ binNumber: b, binsetCount: 1, otherBinsetNames: [] }));
    const binRowsHtml = renderList(
        'binset',
        'detail-bin-row',
        binDetails,
        (item, idx) => {
            const others = Array.isArray(item.otherBinsetNames) ? item.otherBinsetNames : [];
            const cnt = Number(item.binsetCount ?? 1);
            return {
                seq: idx + 1,
                binNumber: item.binNumber,
                digitLen: String(item.binNumber).length,
                binsetCount: cnt,
                isShared: cnt > 1,
                otherNamesText: others.join(', ')
            };
        },
        'detail-bin-empty'
    );

    body.innerHTML = renderTemplate('binset', 'detail', {
        binsetId: detail.binsetId,
        binsetName: detail.binsetName,
        totalBinsText: Number(binDetails.length).toLocaleString('id-ID'),
        statusBadge: formatCell('isActive', detail.isActive),
        binRowsHtml
    });
    renderStandardDetailEditFooter('binset', detail, () => showBinsetDetail(row));
}

function tryAddBinsFromRawInput(rawText) {
    const tokens = String(rawText || '')
        .split(/[\s,;]+/)
        .map(s => s.trim())
        .filter(Boolean);
    if (!tokens.length) {
        return { ok: true, added: 0 };
    }
    const existingSet = new Set(editingBinsList);
    const pendingToAdd = [];
    for (const token of tokens) {
        if (!BIN_REGEX.test(token)) {
            showNotice(`Kode BIN "${token}" tidak valid. Kode BIN harus berupa 4 sampai 8 digit angka.`, 'warning');
            return { ok: false, added: 0 };
        }
        if (existingSet.has(token) || pendingToAdd.includes(token)) {
            showNotice(`Kode BIN "${token}" sudah ada di dalam BIN Set ini.`, 'warning');
            return { ok: false, added: 0 };
        }
        pendingToAdd.push(token);
    }
    editingBinsList.push(...pendingToAdd);
    editingBinsList.sort();
    return { ok: true, added: pendingToAdd.length };
}

registerMenu('binset', {
    title: 'BIN Set (Kartu Kredit/Debit)',
    url: '/api/admin/binsets',
    cols: ['rowNumber', 'binsetName', 'binsSummary', 'totalBins', 'isActive'],
    editable: true,
    paginatedLabel: 'BIN Set',
    filterBarId: 'binsetFilterBar',
    idField: 'binsetId',
    modalTitle: 'BIN Set',
    largeModal: true,
    formatCell(col, val, row) {
        if (col === 'binsetName' && row) {
            return renderTemplate('binset', 'col-binsetName', { binsetId: row.binsetId, binsetName: val || '-' });
        }
        return undefined;
    },
    buildParams(params) {
        const q = document.getElementById('binsetSearch')?.value.trim() || '';
        const isActive = document.getElementById('binsetActiveFilter')?.value ?? '';
        if (q) params.set('q', q);
        if (isActive !== '') params.set('isActive', isActive);
    },
    bindActions(container, rows) {
        container.querySelectorAll('.view-binset-link').forEach(link => {
            link.addEventListener('click', ev => {
                ev.preventDefault();
                const target = rows.find(r => Number(r.binsetId) === Number(link.dataset.bsId));
                if (target) showBinsetDetail(target);
            });
        });
    },
    renderForm(body, row, isEdit) {
        editingBinsList = Array.isArray(row?.bins) ? [...row.bins] : [];

        body.innerHTML = renderTemplate('binset', 'form', {
            isEdit,
            binsetId: row?.binsetId ?? ''
        });

        if (row) {
            fillForm(body, {
                binsetName: row.binsetName ?? '',
                isActive: row.isActive !== false
            });
        }

        const binInputEl = document.getElementById('crudBinInput');
        const addBinBtn = document.getElementById('crudAddBinBtn');
        const clearBinsBtn = document.getElementById('crudClearBinsBtn');
        const countBadgeEl = document.getElementById('crudBinCountBadge');
        const rowsBodyEl = document.getElementById('crudBinRowsBody');

        const renderFormBinsTable = () => {
            if (countBadgeEl) {
                countBadgeEl.textContent = String(editingBinsList.length);
            }
            if (!rowsBodyEl) return;
            rowsBodyEl.innerHTML = renderList(
                'binset',
                'form-bin-row',
                editingBinsList,
                (binNumber, idx) => ({
                    idx,
                    seq: idx + 1,
                    binNumber,
                    digitLen: String(binNumber).length
                }),
                'form-bin-empty'
            );
            rowsBodyEl.querySelectorAll('.del-form-bin-btn').forEach(btn => {
                btn.addEventListener('click', () => {
                    const idx = Number(btn.dataset.idx);
                    if (!Number.isNaN(idx)) {
                        editingBinsList.splice(idx, 1);
                        renderFormBinsTable();
                    }
                });
            });
        };

        const handleAddClick = () => {
            const raw = binInputEl?.value.trim() || '';
            if (!raw) {
                showNotice('Ketik kode BIN (4–8 digit angka) terlebih dahulu.', 'warning');
                binInputEl?.focus();
                return;
            }
            const res = tryAddBinsFromRawInput(raw);
            if (res.ok) {
                binInputEl.value = '';
                renderFormBinsTable();
                binInputEl.focus();
            }
        };

        addBinBtn?.addEventListener('click', handleAddClick);
        binInputEl?.addEventListener('keydown', ev => {
            if (ev.key === 'Enter') {
                ev.preventDefault();
                handleAddClick();
            }
        });
        clearBinsBtn?.addEventListener('click', () => {
            editingBinsList = [];
            renderFormBinsTable();
            binInputEl?.focus();
        });

        renderFormBinsTable();
    },
    buildPayload(payload, _form, isEdit) {
        const binInputEl = document.getElementById('crudBinInput');
        if (binInputEl && binInputEl.value.trim()) {
            const res = tryAddBinsFromRawInput(binInputEl.value.trim());
            if (!res.ok) {
                binInputEl.focus();
                return false;
            }
            binInputEl.value = '';
        }
        if (editingBinsList.length === 0) {
            showNotice('Minimal 1 kode BIN (4–8 digit angka) wajib ditambahkan pada BIN Set.', 'warning');
            binInputEl?.focus();
            return false;
        }
        payload.binsetId = isEdit && payload.binsetId ? Number(payload.binsetId) : null;
        payload.binsetName = payload.binsetName ? String(payload.binsetName).trim() : '';
        payload.bins = [...editingBinsList];
        return true;
    },
    describeForDelete(row) {
        return `BIN Set: ${row.binsetName} (#${row.binsetId}, ${row.totalBins ?? 0} BIN)`;
    },
    initEvents() {
        const searchBtn = document.getElementById('binsetSearchBtn');
        if (!searchBtn) return;
        searchBtn.addEventListener('click', () => {
            resetTabPage('binset');
            loadTab('binset');
        });
        document.getElementById('binsetActiveFilter').addEventListener('change', () => {
            resetTabPage('binset');
            loadTab('binset');
        });
        document.getElementById('binsetSearch').addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                resetTabPage('binset');
                loadTab('binset');
            }
        });
        document.getElementById('binsetResetBtn').addEventListener('click', () => {
            document.getElementById('binsetSearch').value = '';
            document.getElementById('binsetActiveFilter').value = '';
            resetTabPage('binset');
            loadTab('binset');
        });
    }
});
