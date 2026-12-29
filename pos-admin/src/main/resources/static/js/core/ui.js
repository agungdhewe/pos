import { escapeHtml } from './format.js';

let busyCursorCount = 0;

export function setBusyCursor(isBusy) {
    busyCursorCount = isBusy ? busyCursorCount + 1 : Math.max(0, busyCursorCount - 1);
    document.body?.classList.toggle('app-busy', busyCursorCount > 0);
}

export function applyTheme(theme) {
    const resolved = theme === 'dark' ? 'dark' : 'light';
    document.documentElement.setAttribute('data-bs-theme', resolved);
    localStorage.setItem('posadmin_theme', resolved);
    return resolved;
}

export function showNotice(message, variant = 'danger', title = null) {
    const container = document.getElementById('appToastContainer');
    if (!container) return;

    const metaMap = {
        danger: { icon: 'bi-exclamation-octagon-fill text-danger', defaultTitle: 'Terjadi Kesalahan', border: 'border-danger' },
        warning: { icon: 'bi-exclamation-triangle-fill text-warning', defaultTitle: 'Perhatian', border: 'border-warning' },
        success: { icon: 'bi-check-circle-fill text-success', defaultTitle: 'Berhasil', border: 'border-success' },
        info: { icon: 'bi-info-circle-fill text-info', defaultTitle: 'Informasi', border: 'border-info' }
    };
    const cfg = metaMap[variant] || metaMap.danger;
    const delay = (variant === 'success' || variant === 'info') ? 3500 : 6000;

    const toastEl = document.createElement('div');
    toastEl.className = `toast border-start border-4 ${cfg.border} bg-body shadow`;
    toastEl.setAttribute('role', 'alert');
    toastEl.setAttribute('aria-live', 'assertive');
    toastEl.setAttribute('aria-atomic', 'true');
    toastEl.innerHTML = `
        <div class="toast-header bg-body-tertiary">
            <i class="bi ${cfg.icon} me-2"></i>
            <strong class="me-auto">${escapeHtml(title || cfg.defaultTitle)}</strong>
            <button type="button" class="btn-close" data-bs-dismiss="toast" aria-label="Tutup"></button>
        </div>
        <div class="toast-body small">${escapeHtml(message)}</div>
    `;
    container.appendChild(toastEl);
    const toast = new bootstrap.Toast(toastEl, { delay });
    toastEl.addEventListener('hidden.bs.toast', () => toastEl.remove());
    toast.show();
}

export function showConfirmDialog({
    title = 'Konfirmasi Penghapusan',
    itemLabel = '',
    message = 'Apakah Anda yakin ingin menghapus data berikut?',
    subNote = 'Tindakan penghapusan ini tidak dapat dibatalkan.',
    confirmText = 'Ya, Hapus'
} = {}) {
    return new Promise(resolve => {
        const modalEl = document.getElementById('appConfirmModal');
        const titleEl = document.getElementById('appConfirmTitle');
        const bodyEl = document.getElementById('appConfirmBody');
        const okBtn = document.getElementById('appConfirmOkBtn');

        titleEl.innerHTML = `<i class="bi bi-exclamation-triangle-fill text-danger"></i><span>${escapeHtml(title)}</span>`;
        bodyEl.innerHTML = `
            <p class="mb-2 small">${escapeHtml(message)}</p>
            ${itemLabel ? `<div class="bg-body-tertiary border rounded-3 px-3 py-2 mb-2 fw-semibold small text-break">${escapeHtml(itemLabel)}</div>` : ''}
            ${subNote ? `<div class="text-body-secondary small">${escapeHtml(subNote)}</div>` : ''}
        `;
        okBtn.innerHTML = `<i class="bi bi-trash me-1"></i>${escapeHtml(confirmText)}`;

        const hadOpenModal = Boolean(document.querySelector('.modal.show'));
        let settled = false;

        const onOk = () => {
            settled = true;
            bootstrap.Modal.getOrCreateInstance(modalEl).hide();
        };

        const onShown = () => {
            const backdrops = document.querySelectorAll('.modal-backdrop');
            if (hadOpenModal && backdrops.length > 1) {
                backdrops[backdrops.length - 1].classList.add('confirm-backdrop');
            }
            okBtn.focus();
        };

        const onHidden = () => {
            okBtn.removeEventListener('click', onOk);
            modalEl.removeEventListener('shown.bs.modal', onShown);
            modalEl.removeEventListener('hidden.bs.modal', onHidden);
            if (document.querySelector('.modal.show')) {
                document.body.classList.add('modal-open');
            }
            resolve(settled);
        };

        okBtn.addEventListener('click', onOk);
        modalEl.addEventListener('shown.bs.modal', onShown);
        modalEl.addEventListener('hidden.bs.modal', onHidden);
        bootstrap.Modal.getOrCreateInstance(modalEl).show();
    });
}

export function showActionConfirmDialog({
    title = 'Konfirmasi Aksi',
    itemLabel = '',
    message = 'Apakah Anda yakin ingin melanjutkan tindakan ini?',
    subNote = '',
    confirmText = 'Ya, Lanjutkan',
    confirmBtnClass = 'btn-primary',
    iconClass = 'bi-question-circle-fill text-primary',
    confirmIconClass = 'bi-check-lg',
    showReasonInput = false,
    reasonLabel = 'Alasan / Catatan',
    reasonPlaceholder = 'Masukkan catatan...',
    reasonRequired = false
} = {}) {
    return new Promise(resolve => {
        const modalEl = document.getElementById('appConfirmModal');
        const titleEl = document.getElementById('appConfirmTitle');
        const bodyEl = document.getElementById('appConfirmBody');
        const okBtn = document.getElementById('appConfirmOkBtn');
        const origOkClass = okBtn.className;

        titleEl.innerHTML = `<i class="bi ${escapeHtml(iconClass)}"></i><span>${escapeHtml(title)}</span>`;
        bodyEl.innerHTML = `
            <p class="mb-2 small">${escapeHtml(message)}</p>
            ${itemLabel ? `<div class="bg-body-tertiary border rounded-3 px-3 py-2 mb-2 fw-semibold small text-break">${escapeHtml(itemLabel)}</div>` : ''}
            ${showReasonInput ? `
                <div class="mt-2">
                    <label class="form-label small fw-semibold mb-1" for="appConfirmReasonInput">${escapeHtml(reasonLabel)}${reasonRequired ? ' <span class="text-danger">*</span>' : ''}</label>
                    <textarea class="form-control form-control-sm" id="appConfirmReasonInput" rows="3" placeholder="${escapeHtml(reasonPlaceholder)}"></textarea>
                    <div class="invalid-feedback">Alasan wajib diisi.</div>
                </div>
            ` : ''}
            ${subNote ? `<div class="text-body-secondary small mt-2">${escapeHtml(subNote)}</div>` : ''}
        `;
        okBtn.className = `btn ${confirmBtnClass} btn-sm px-3`;
        okBtn.innerHTML = `<i class="bi ${escapeHtml(confirmIconClass)} me-1"></i>${escapeHtml(confirmText)}`;

        const hadOpenModal = Boolean(document.querySelector('.modal.show'));
        const reasonInput = showReasonInput ? document.getElementById('appConfirmReasonInput') : null;
        let settled = false;
        let reasonValue = '';

        const onOk = () => {
            if (reasonInput) {
                reasonValue = reasonInput.value.trim();
                if (reasonRequired && !reasonValue) {
                    reasonInput.classList.add('is-invalid');
                    reasonInput.focus();
                    return;
                }
                reasonInput.classList.remove('is-invalid');
            }
            settled = true;
            bootstrap.Modal.getOrCreateInstance(modalEl).hide();
        };

        const onShown = () => {
            const backdrops = document.querySelectorAll('.modal-backdrop');
            if (hadOpenModal && backdrops.length > 1) {
                backdrops[backdrops.length - 1].classList.add('confirm-backdrop');
            }
            if (reasonInput) {
                reasonInput.focus();
            } else {
                okBtn.focus();
            }
        };

        const onHidden = () => {
            okBtn.className = origOkClass;
            okBtn.removeEventListener('click', onOk);
            modalEl.removeEventListener('shown.bs.modal', onShown);
            modalEl.removeEventListener('hidden.bs.modal', onHidden);
            if (document.querySelector('.modal.show')) {
                document.body.classList.add('modal-open');
            }
            resolve({ confirmed: settled, reason: reasonValue });
        };

        okBtn.addEventListener('click', onOk);
        modalEl.addEventListener('shown.bs.modal', onShown);
        modalEl.addEventListener('hidden.bs.modal', onHidden);
        bootstrap.Modal.getOrCreateInstance(modalEl).show();
    });
}

function formatCompactTotal(total) {
    const n = Number(total ?? 0);
    if (n >= 1000000) {
        return `${(n / 1000000).toLocaleString('id-ID', { maximumFractionDigits: 1 })} jt`;
    }
    if (n >= 1000) {
        return `${(n / 1000).toLocaleString('id-ID', { maximumFractionDigits: 1 })} rb`;
    }
    return n.toLocaleString('id-ID');
}

export function buildPaginationFooterHtml(meta, entityLabel) {
    const page = meta.page ?? 0;
    const size = meta.size ?? 25;
    const totalElements = meta.totalElements ?? 0;
    const totalPages = Math.max(meta.totalPages ?? 1, 1);
    const startItem = totalElements === 0 ? 0 : (page * size) + 1;
    const endItem = Math.min((page + 1) * size, totalElements);
    const compactTotal = formatCompactTotal(totalElements);

    const pageItems = [];
    const pushPage = p => {
        pageItems.push(`<li class="page-item d-none d-md-block ${p === page ? 'active' : ''}">
            <button type="button" class="page-link table-page-btn" data-page="${p}">${p + 1}</button>
        </li>`);
    };
    const pushEllipsis = () => {
        pageItems.push('<li class="page-item d-none d-md-block disabled"><span class="page-link">&hellip;</span></li>');
    };

    if (totalPages <= 7) {
        for (let p = 0; p < totalPages; p++) pushPage(p);
    } else {
        pushPage(0);
        const startWin = Math.max(1, page - 2);
        const endWin = Math.min(totalPages - 2, page + 2);
        if (startWin > 1) pushEllipsis();
        for (let p = startWin; p <= endWin; p++) pushPage(p);
        if (endWin < totalPages - 2) pushEllipsis();
        pushPage(totalPages - 1);
    }

    const sizeOptions = [10, 15, 25, 50, 100]
        .map(s => `<option value="${s}" ${s === size ? 'selected' : ''}>${s} / hal</option>`)
        .join('');

    return `
        <div class="table-grid-pagination flex-shrink-0 border-top px-2 px-sm-3 py-2 d-flex flex-nowrap flex-md-wrap justify-content-between align-items-center gap-2 bg-body rounded-bottom">
            <div class="d-flex flex-nowrap flex-md-wrap align-items-center gap-2 small text-body-secondary min-w-0">
                <span class="d-none d-md-inline order-md-1">Menampilkan <strong class="text-body">${startItem.toLocaleString('id-ID')}&ndash;${endItem.toLocaleString('id-ID')}</strong> dari <strong class="text-body">${totalElements.toLocaleString('id-ID')}</strong> ${entityLabel} <span class="ms-1">(Hal. ${page + 1} / ${totalPages.toLocaleString('id-ID')})</span></span>
                <select id="tablePageSizeSelect" class="form-select form-select-sm w-auto order-1 order-md-2 flex-shrink-0" aria-label="Jumlah baris per halaman">
                    ${sizeOptions}
                </select>
                <span class="d-md-none order-2 text-nowrap text-truncate"><strong class="text-body">${startItem.toLocaleString('id-ID')}&ndash;${endItem.toLocaleString('id-ID')}</strong> / ${compactTotal}</span>
            </div>
            <nav aria-label="Navigasi halaman ${entityLabel}" class="flex-shrink-0">
                <ul class="pagination pagination-sm mb-0">
                    <li class="page-item d-none d-md-block ${page <= 0 ? 'disabled' : ''}">
                        <button type="button" class="page-link table-page-btn" data-page="0" title="Halaman Pertama">&laquo;</button>
                    </li>
                    <li class="page-item ${page <= 0 ? 'disabled' : ''}">
                        <button type="button" class="page-link table-page-btn" data-page="${page - 1}" title="Sebelumnya">&lsaquo;</button>
                    </li>
                    ${pageItems.join('')}
                    <li class="page-item ${page >= totalPages - 1 ? 'disabled' : ''}">
                        <button type="button" class="page-link table-page-btn" data-page="${page + 1}" title="Berikutnya">&rsaquo;</button>
                    </li>
                    <li class="page-item d-none d-md-block ${page >= totalPages - 1 ? 'disabled' : ''}">
                        <button type="button" class="page-link table-page-btn" data-page="${totalPages - 1}" title="Halaman Terakhir">&raquo;</button>
                    </li>
                </ul>
            </nav>
        </div>
    `;
}

function enhanceSingleModal(modalEl) {
    if (!modalEl || modalEl.dataset.resizableInit === '1') return;
    const dialog = modalEl.querySelector('.modal-dialog');
    const content = modalEl.querySelector('.modal-content');
    const header = modalEl.querySelector('.modal-header');
    if (!dialog || !content || !header) return;

    modalEl.dataset.resizableInit = '1';

    let tx = 0;
    let ty = 0;

    const setOffset = (nextX, nextY) => {
        tx = nextX;
        ty = nextY;
        dialog.classList.add('modal-positioned');
        dialog.style.setProperty('--modal-tx', `${Math.round(tx)}px`);
        dialog.style.setProperty('--modal-ty', `${Math.round(ty)}px`);
    };

    const resetModalGeometry = () => {
        tx = 0;
        ty = 0;
        dialog.classList.remove('modal-maximized', 'modal-user-resized', 'modal-positioned');
        dialog.style.removeProperty('width');
        dialog.style.removeProperty('max-width');
        dialog.style.removeProperty('--modal-tx');
        dialog.style.removeProperty('--modal-ty');
        content.style.removeProperty('height');
        content.style.removeProperty('max-height');
        updateMaxBtnIcon();
    };

    // Tambahkan tombol Maximize / Restore di sebelah tombol Close
    const closeBtn = header.querySelector('.btn-close');
    const actionsWrap = document.createElement('div');
    actionsWrap.className = 'modal-header-actions';

    const maxBtn = document.createElement('button');
    maxBtn.type = 'button';
    maxBtn.className = 'modal-maximize-btn';
    maxBtn.title = 'Perbesar / Kembalikan Ukuran';
    maxBtn.setAttribute('aria-label', 'Perbesar atau kembalikan ukuran dialog');
    const maxIcon = document.createElement('i');
    maxIcon.className = 'bi bi-arrows-fullscreen';
    maxBtn.appendChild(maxIcon);

    function updateMaxBtnIcon() {
        const isMax = dialog.classList.contains('modal-maximized');
        maxIcon.className = isMax ? 'bi bi-fullscreen-exit' : 'bi bi-arrows-fullscreen';
    }

    const toggleMaximize = () => {
        dialog.classList.toggle('modal-maximized');
        updateMaxBtnIcon();
    };

    maxBtn.addEventListener('click', toggleMaximize);
    header.addEventListener('dblclick', ev => {
        if (ev.target.closest('button, input, select, a')) return;
        toggleMaximize();
    });

    actionsWrap.appendChild(maxBtn);
    if (closeBtn) {
        header.insertBefore(actionsWrap, closeBtn);
        actionsWrap.appendChild(closeBtn);
    } else {
        header.appendChild(actionsWrap);
    }

    // Drag header untuk menggeser dialog (mouse & tablet touch)
    header.classList.add('modal-draggable-header');
    header.addEventListener('pointerdown', ev => {
        if (ev.button && ev.button !== 0) return;
        if (dialog.classList.contains('modal-maximized')) return;
        if (ev.target.closest('button, input, select, textarea, a')) return;

        const startX = ev.clientX;
        const startY = ev.clientY;
        const baseTx = tx;
        const baseTy = ty;
        const rect = content.getBoundingClientRect();
        const minVisible = 64;

        header.setPointerCapture(ev.pointerId);
        document.body.classList.add('modal-resizing');

        const onMove = moveEv => {
            const dx = moveEv.clientX - startX;
            const dy = moveEv.clientY - startY;
            const minDx = minVisible - rect.right;
            const maxDx = window.innerWidth - minVisible - rect.left;
            const minDy = -rect.top + 8;
            const maxDy = window.innerHeight - minVisible - rect.top;
            const clampedDx = Math.min(Math.max(dx, minDx), maxDx);
            const clampedDy = Math.min(Math.max(dy, minDy), maxDy);
            setOffset(baseTx + clampedDx, baseTy + clampedDy);
        };

        const onEnd = endEv => {
            if (header.hasPointerCapture(endEv.pointerId)) {
                header.releasePointerCapture(endEv.pointerId);
            }
            document.body.classList.remove('modal-resizing');
            header.removeEventListener('pointermove', onMove);
            header.removeEventListener('pointerup', onEnd);
            header.removeEventListener('pointercancel', onEnd);
        };

        header.addEventListener('pointermove', onMove);
        header.addEventListener('pointerup', onEnd);
        header.addEventListener('pointercancel', onEnd);
    });

    // Pasang handle resize di sisi kiri, kanan, bawah, dan kedua sudut bawah
    const directions = [
        { dir: 'e', cls: 'modal-resize-e' },
        { dir: 'w', cls: 'modal-resize-w' },
        { dir: 's', cls: 'modal-resize-s' },
        { dir: 'sw', cls: 'modal-resize-sw' },
        { dir: 'se', cls: 'modal-resize-se' }
    ];

    directions.forEach(({ dir, cls }) => {
        const handle = document.createElement('div');
        handle.className = `modal-resize-handle ${cls}`;
        if (dir === 'se') {
            handle.title = 'Tarik untuk mengubah ukuran dialog';
        }
        content.appendChild(handle);

        handle.addEventListener('pointerdown', ev => {
            if (ev.button && ev.button !== 0) return;
            if (dialog.classList.contains('modal-maximized')) return;
            ev.preventDefault();
            ev.stopPropagation();

            const startX = ev.clientX;
            const startY = ev.clientY;
            const dialogRect = dialog.getBoundingClientRect();
            const contentRect = content.getBoundingClientRect();
            const startW = dialogRect.width;
            const startH = contentRect.height;
            const baseTx = tx;
            const baseTy = ty;

            const minW = Math.min(340, window.innerWidth - 16);
            const maxWE = Math.max(startW, startW + (window.innerWidth - 8 - dialogRect.right));
            const maxWW = Math.max(startW, startW + (dialogRect.left - 8));
            const minH = Math.min(240, window.innerHeight - 24);
            const maxHS = Math.max(startH, startH + (window.innerHeight - 8 - contentRect.bottom));

            handle.setPointerCapture(ev.pointerId);
            content.classList.add('modal-interacting');
            document.body.classList.add('modal-resizing');

            const onMove = moveEv => {
                const rawDx = moveEv.clientX - startX;
                const rawDy = moveEv.clientY - startY;
                let nextTx = baseTx;
                let nextTy = baseTy;

                if (dir.includes('e')) {
                    const newW = Math.min(Math.max(startW + rawDx, minW), maxWE);
                    const appliedDx = newW - startW;
                    dialog.style.width = `${Math.round(newW)}px`;
                    dialog.style.maxWidth = 'none';
                    nextTx = baseTx + appliedDx / 2;
                } else if (dir.includes('w')) {
                    const newW = Math.min(Math.max(startW - rawDx, minW), maxWW);
                    const appliedDx = startW - newW;
                    dialog.style.width = `${Math.round(newW)}px`;
                    dialog.style.maxWidth = 'none';
                    nextTx = baseTx + appliedDx / 2;
                }

                if (dir.includes('s')) {
                    const newH = Math.min(Math.max(startH + rawDy, minH), maxHS);
                    const appliedDy = newH - startH;
                    content.style.height = `${Math.round(newH)}px`;
                    content.style.maxHeight = 'none';
                    nextTy = baseTy + appliedDy / 2;
                }

                dialog.classList.add('modal-user-resized');
                setOffset(nextTx, nextTy);
            };

            const onEnd = endEv => {
                if (handle.hasPointerCapture(endEv.pointerId)) {
                    handle.releasePointerCapture(endEv.pointerId);
                }
                content.classList.remove('modal-interacting');
                document.body.classList.remove('modal-resizing');
                handle.removeEventListener('pointermove', onMove);
                handle.removeEventListener('pointerup', onEnd);
                handle.removeEventListener('pointercancel', onEnd);
            };

            handle.addEventListener('pointermove', onMove);
            handle.addEventListener('pointerup', onEnd);
            handle.addEventListener('pointercancel', onEnd);
        });
    });

    modalEl.addEventListener('hidden.bs.modal', resetModalGeometry);
}

export function initResizableModals() {
    document.querySelectorAll('.modal').forEach(enhanceSingleModal);
}

let activeComboMenuCloser = null;

export function enhanceSearchableEntitySelect(selectEl, {
    getItems = () => [],
    getId = item => item?.id,
    formatTriggerLabel = item => String(item ?? ''),
    formatRowTitle = item => String(item ?? ''),
    getExtraBadges = () => [],
    matchesSearch = () => true,
    entityNoun = 'data',
    searchPlaceholder = 'Ketik untuk mencari...',
    emptyMessage = 'Tidak ada data yang cocok.',
    placeholderText = '-- Pilih --',
    isFilterBar = false
} = {}) {
    if (!selectEl) return;

    const fullCfg = {
        getItems,
        getId,
        formatTriggerLabel,
        formatRowTitle,
        getExtraBadges,
        matchesSearch,
        entityNoun,
        searchPlaceholder,
        emptyMessage,
        placeholderText,
        isFilterBar
    };

    if (selectEl._searchableCombo) {
        selectEl._searchableCombo.updateConfig(fullCfg);
        selectEl._searchableCombo.syncUi();
        return;
    }

    let cfg = fullCfg;
    const parent = selectEl.parentNode;
    if (!parent) return;

    const wrap = document.createElement('div');
    wrap.className = 'partner-combo-wrap position-relative';
    if (selectEl.style.width) {
        wrap.style.width = selectEl.style.width;
    }

    parent.insertBefore(wrap, selectEl);
    wrap.appendChild(selectEl);
    selectEl.classList.add('partner-combo-native');
    selectEl.tabIndex = -1;

    const toggleBtn = document.createElement('button');
    toggleBtn.type = 'button';
    toggleBtn.className = 'form-select form-select-sm text-start d-flex align-items-center justify-content-between gap-1 partner-combo-toggle w-100';

    const labelSpan = document.createElement('span');
    labelSpan.className = 'text-truncate flex-grow-1';

    const clearBtn = document.createElement('span');
    clearBtn.className = 'partner-combo-clear text-body-secondary px-1 d-none';
    clearBtn.setAttribute('role', 'button');
    clearBtn.title = 'Kosongkan pilihan';
    clearBtn.textContent = '\u00D7';

    toggleBtn.append(labelSpan, clearBtn);
    wrap.appendChild(toggleBtn);

    let menuEl = null;
    let onlyActive = !cfg.isFilterBar;
    let searchQuery = '';
    let renderedCount = 0;
    let filteredItems = [];
    let highlightedIdx = -1;
    const BATCH_SIZE = 60;

    const nativeValueDesc = Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, 'value');
    const nativeGetVal = () => (nativeValueDesc ? nativeValueDesc.get.call(selectEl) : selectEl.value);
    const nativeSetVal = v => {
        if (nativeValueDesc) nativeValueDesc.set.call(selectEl, v);
    };

    const findItemById = idStr => {
        if (!idStr) return null;
        return (cfg.getItems() || []).find(item => String(cfg.getId(item)) === String(idStr)) || null;
    };

    const syncUi = () => {
        const isDisabled = Boolean(selectEl.disabled);
        toggleBtn.disabled = isDisabled;
        toggleBtn.classList.toggle('disabled', isDisabled);
        if (isDisabled) {
            toggleBtn.classList.remove('is-invalid');
        }

        const val = nativeGetVal();
        const chosen = findItemById(val);
        if (chosen) {
            labelSpan.textContent = cfg.formatTriggerLabel(chosen);
            labelSpan.classList.remove('text-body-secondary');
            toggleBtn.classList.remove('is-invalid');
        } else {
            labelSpan.textContent = cfg.placeholderText || '-- Pilih --';
            labelSpan.classList.toggle('text-body-secondary', !cfg.isFilterBar);
        }

        const canClear = !isDisabled && !selectEl.required && Boolean(val);
        clearBtn.classList.toggle('d-none', !canClear);
    };

    if (nativeValueDesc) {
        Object.defineProperty(selectEl, 'value', {
            configurable: true,
            get() {
                return nativeValueDesc.get.call(this);
            },
            set(v) {
                nativeValueDesc.set.call(this, v);
                syncUi();
            }
        });
    }

    const attrObserver = new MutationObserver(() => syncUi());
    attrObserver.observe(selectEl, { attributes: true, attributeFilter: ['disabled', 'required'] });

    selectEl.addEventListener('invalid', () => {
        if (!selectEl.disabled) {
            toggleBtn.classList.add('is-invalid');
        }
    });

    const selectValue = nextVal => {
        const prev = nativeGetVal();
        nativeSetVal(nextVal);
        syncUi();
        closeMenu();
        toggleBtn.focus();
        if (String(prev) !== String(nextVal)) {
            selectEl.dispatchEvent(new Event('change', { bubbles: true }));
        }
    };

    clearBtn.addEventListener('click', ev => {
        ev.preventDefault();
        ev.stopPropagation();
        if (selectEl.disabled || selectEl.required) return;
        selectValue('');
    });

    function closeMenu() {
        if (!menuEl) return;
        menuEl.remove();
        menuEl = null;
        document.removeEventListener('pointerdown', onOutsidePointerDown, true);
        window.removeEventListener('resize', closeMenu);
        if (activeComboMenuCloser === closeMenu) {
            activeComboMenuCloser = null;
        }
    }

    function onOutsidePointerDown(ev) {
        if (!menuEl) return;
        if (menuEl.contains(ev.target) || wrap.contains(ev.target)) return;
        closeMenu();
    }

    function positionMenu() {
        if (!menuEl) return;
        const rect = toggleBtn.getBoundingClientRect();
        const width = Math.min(Math.max(rect.width, 300), Math.min(440, window.innerWidth - 16));
        const left = Math.min(Math.max(8, rect.left), window.innerWidth - width - 8);
        menuEl.style.width = `${Math.round(width)}px`;
        menuEl.style.left = `${Math.round(left)}px`;

        const spaceBelow = window.innerHeight - rect.bottom - 10;
        const spaceAbove = rect.top - 10;
        const menuHeight = menuEl.offsetHeight || 310;
        if (spaceBelow < 220 && spaceAbove > spaceBelow) {
            const topPos = Math.max(8, rect.top - Math.min(menuHeight, spaceAbove) - 4);
            menuEl.style.top = `${Math.round(topPos)}px`;
        } else {
            menuEl.style.top = `${Math.round(rect.bottom + 4)}px`;
        }
    }

    function openMenu() {
        if (selectEl.disabled) return;
        if (menuEl) {
            closeMenu();
            return;
        }
        if (activeComboMenuCloser) {
            activeComboMenuCloser();
        }
        activeComboMenuCloser = closeMenu;

        searchQuery = '';
        highlightedIdx = -1;
        menuEl = document.createElement('div');
        menuEl.className = 'partner-combo-menu';

        const headerDiv = document.createElement('div');
        headerDiv.className = 'p-2 border-bottom bg-body-tertiary';

        const inputGroup = document.createElement('div');
        inputGroup.className = 'input-group input-group-sm';
        const iconSpan = document.createElement('span');
        iconSpan.className = 'input-group-text';
        const searchIcon = document.createElement('i');
        searchIcon.className = 'bi bi-search';
        iconSpan.appendChild(searchIcon);

        const searchInp = document.createElement('input');
        searchInp.type = 'text';
        searchInp.className = 'form-control';
        searchInp.placeholder = cfg.searchPlaceholder;
        searchInp.autocomplete = 'off';
        inputGroup.append(iconSpan, searchInp);

        const metaRow = document.createElement('div');
        metaRow.className = 'd-flex justify-content-between align-items-center mt-1 small';

        const countSpan = document.createElement('span');
        countSpan.className = 'text-body-secondary';

        const chkWrap = document.createElement('label');
        chkWrap.className = 'd-inline-flex align-items-center gap-1 text-body-secondary mb-0';
        chkWrap.style.cursor = 'pointer';
        const activeChk = document.createElement('input');
        activeChk.type = 'checkbox';
        activeChk.className = 'form-check-input mt-0';
        activeChk.checked = onlyActive;
        const chkText = document.createElement('span');
        chkText.textContent = 'Hanya Aktif';
        chkWrap.append(activeChk, chkText);

        metaRow.append(countSpan, chkWrap);
        headerDiv.append(inputGroup, metaRow);

        const listDiv = document.createElement('div');
        listDiv.className = 'partner-combo-list';

        menuEl.append(headerDiv, listDiv);

        const hostModal = selectEl.closest('.modal');
        (hostModal || document.body).appendChild(menuEl);
        if (hostModal) {
            hostModal.addEventListener('hide.bs.modal', closeMenu, { once: true });
        }

        const buildRowBtn = (item, idx) => {
            const itemId = cfg.getId(item);
            const btn = document.createElement('button');
            btn.type = 'button';
            btn.dataset.pIdx = String(idx);
            const isSelected = String(nativeGetVal()) === String(itemId);
            btn.className = `partner-combo-item${isSelected ? ' is-selected' : ''}`;

            const leftSpan = document.createElement('span');
            leftSpan.className = 'text-truncate';
            leftSpan.textContent = cfg.formatRowTitle(item);

            const rightWrap = document.createElement('span');
            rightWrap.className = 'd-inline-flex align-items-center gap-1 flex-shrink-0';
            (cfg.getExtraBadges(item) || []).forEach(b => {
                const badgeEl = document.createElement('span');
                badgeEl.className = b.className;
                badgeEl.textContent = b.text;
                rightWrap.appendChild(badgeEl);
            });
            if (item.isActive === false) {
                const inactiveBadge = document.createElement('span');
                inactiveBadge.className = 'badge text-bg-secondary';
                inactiveBadge.textContent = 'Nonaktif';
                rightWrap.appendChild(inactiveBadge);
            }
            const idBadge = document.createElement('span');
            idBadge.className = 'badge bg-secondary-subtle text-secondary-emphasis border border-secondary-subtle';
            idBadge.textContent = `#${itemId}`;
            rightWrap.appendChild(idBadge);

            btn.append(leftSpan, rightWrap);
            btn.addEventListener('click', () => selectValue(String(itemId)));
            return btn;
        };

        const appendMoreBatch = () => {
            if (renderedCount >= filteredItems.length) return;
            const nextEnd = Math.min(renderedCount + BATCH_SIZE, filteredItems.length);
            const frag = document.createDocumentFragment();
            for (let i = renderedCount; i < nextEnd; i++) {
                frag.appendChild(buildRowBtn(filteredItems[i], i));
            }
            listDiv.appendChild(frag);
            renderedCount = nextEnd;
        };

        const refreshList = () => {
            const all = cfg.getItems() || [];
            const kw = searchQuery.trim().toLowerCase();
            const curVal = String(nativeGetVal() || '');

            filteredItems = all.filter(item => {
                const itemId = cfg.getId(item);
                const isCur = String(itemId) === curVal;
                if (onlyActive && item.isActive === false && !isCur) return false;
                if (!kw) return true;
                return cfg.matchesSearch(item, kw);
            });

            countSpan.textContent = kw
                ? `${filteredItems.length.toLocaleString('id-ID')} dari ${all.length.toLocaleString('id-ID')} ${cfg.entityNoun}`
                : `${filteredItems.length.toLocaleString('id-ID')} ${cfg.entityNoun}`;

            listDiv.replaceChildren();
            renderedCount = 0;
            highlightedIdx = -1;

            if (!selectEl.required && cfg.placeholderText && !kw) {
                const emptyBtn = document.createElement('button');
                emptyBtn.type = 'button';
                emptyBtn.className = `partner-combo-item border-bottom${curVal === '' ? ' is-selected' : ''}`;
                const txt = document.createElement('span');
                txt.textContent = cfg.placeholderText;
                emptyBtn.appendChild(txt);
                emptyBtn.addEventListener('click', () => selectValue(''));
                listDiv.appendChild(emptyBtn);
            }

            if (filteredItems.length === 0) {
                const emptyDiv = document.createElement('div');
                emptyDiv.className = 'text-center text-body-secondary small py-3 px-2';
                emptyDiv.textContent = cfg.emptyMessage;
                listDiv.appendChild(emptyDiv);
                return;
            }

            appendMoreBatch();
        };

        listDiv.addEventListener('scroll', () => {
            if (listDiv.scrollTop + listDiv.clientHeight >= listDiv.scrollHeight - 40) {
                appendMoreBatch();
            }
        });

        const updateHighlight = nextIdx => {
            if (!filteredItems.length) return;
            const clamped = Math.max(0, Math.min(nextIdx, filteredItems.length - 1));
            while (clamped >= renderedCount) {
                appendMoreBatch();
            }
            highlightedIdx = clamped;
            const buttons = listDiv.querySelectorAll('button[data-p-idx]');
            buttons.forEach(b => {
                const active = Number(b.dataset.pIdx) === highlightedIdx;
                b.classList.toggle('is-highlighted', active);
                if (active) b.scrollIntoView({ block: 'nearest' });
            });
        };

        searchInp.addEventListener('input', () => {
            searchQuery = searchInp.value;
            refreshList();
        });

        searchInp.addEventListener('keydown', ev => {
            if (ev.key === 'ArrowDown') {
                ev.preventDefault();
                updateHighlight(highlightedIdx + 1);
            } else if (ev.key === 'ArrowUp') {
                ev.preventDefault();
                updateHighlight(highlightedIdx <= 0 ? 0 : highlightedIdx - 1);
            } else if (ev.key === 'Enter') {
                ev.preventDefault();
                ev.stopPropagation();
                if (highlightedIdx >= 0 && filteredItems[highlightedIdx]) {
                    selectValue(String(cfg.getId(filteredItems[highlightedIdx])));
                } else if (filteredItems.length === 1) {
                    selectValue(String(cfg.getId(filteredItems[0])));
                }
            } else if (ev.key === 'Escape') {
                ev.preventDefault();
                ev.stopPropagation();
                closeMenu();
                toggleBtn.focus();
            }
        });

        activeChk.addEventListener('change', () => {
            onlyActive = activeChk.checked;
            refreshList();
            searchInp.focus();
        });

        refreshList();
        positionMenu();
        document.addEventListener('pointerdown', onOutsidePointerDown, true);
        window.addEventListener('resize', closeMenu);
        requestAnimationFrame(() => searchInp.focus());
    }

    toggleBtn.addEventListener('click', openMenu);

    selectEl._searchableCombo = {
        updateConfig(nextCfg) {
            cfg = { ...cfg, ...nextCfg };
        },
        syncUi
    };

    syncUi();
}

export function enhanceSearchablePartnerSelect(selectEl, {
    getPartners = () => [],
    placeholderText = '-- Pilih Partner --',
    isFilterBar = false
} = {}) {
    enhanceSearchableEntitySelect(selectEl, {
        getItems: getPartners,
        getId: p => p.partnerId,
        formatTriggerLabel: p => `${p.partnerName}${p.isActive ? '' : ' (Nonaktif)'} (#${p.partnerId})`,
        formatRowTitle: p => p.partnerName,
        matchesSearch: (p, kw) =>
            (p.partnerName || '').toLowerCase().includes(kw)
            || String(p.partnerId).includes(kw)
            || (`#${p.partnerId}`).includes(kw),
        entityNoun: 'partner',
        searchPlaceholder: 'Ketik nama atau #ID partner...',
        emptyMessage: 'Tidak ada partner yang cocok.',
        placeholderText,
        isFilterBar
    });
}

export function enhanceSearchableBrandSelect(selectEl, {
    getBrands = () => [],
    placeholderText = '-- Pilih Brand --',
    isFilterBar = false
} = {}) {
    enhanceSearchableEntitySelect(selectEl, {
        getItems: getBrands,
        getId: b => b.brandId,
        formatTriggerLabel: b => `${b.brandCode} — ${b.brandName}${b.isActive ? '' : ' (Nonaktif)'} (#${b.brandId})`,
        formatRowTitle: b => `${b.brandCode} — ${b.brandName}`,
        getExtraBadges: b => (b.isConsignment
            ? [{ className: 'badge bg-warning-subtle text-warning-emphasis border border-warning-subtle', text: 'Consignment' }]
            : []),
        matchesSearch: (b, kw) =>
            (b.brandCode || '').toLowerCase().includes(kw)
            || (b.brandName || '').toLowerCase().includes(kw)
            || (b.partnerName || '').toLowerCase().includes(kw)
            || String(b.brandId).includes(kw)
            || (`#${b.brandId}`).includes(kw),
        entityNoun: 'brand',
        searchPlaceholder: 'Ketik kode, nama, atau #ID brand...',
        emptyMessage: 'Tidak ada brand yang cocok.',
        placeholderText,
        isFilterBar
    });
}

let detailModalResetBound = false;

export function renderDetailFooterActions(actions = []) {
    const modalEl = document.getElementById('skuDetailModal');
    const footerEl = document.getElementById('skuDetailFooter');
    if (!footerEl) return;

    if (modalEl && !detailModalResetBound) {
        detailModalResetBound = true;
        modalEl.addEventListener('hidden.bs.modal', () => {
            footerEl.replaceChildren();
            footerEl.classList.add('d-none');
        });
    }

    footerEl.replaceChildren();
    const validActions = (Array.isArray(actions) ? actions : []).filter(a => a && a.label);
    if (validActions.length === 0) {
        footerEl.classList.add('d-none');
        return;
    }

    validActions.forEach(action => {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = `btn btn-sm ${action.btnClass || 'btn-primary'}`;
        if (action.title) btn.title = action.title;
        if (action.disabled) btn.disabled = true;

        if (action.icon) {
            const iconEl = document.createElement('i');
            iconEl.className = `bi ${action.icon} me-1`;
            btn.appendChild(iconEl);
        }
        btn.appendChild(document.createTextNode(action.label));

        if (typeof action.onClick === 'function') {
            btn.addEventListener('click', ev => action.onClick(btn, ev));
        }
        footerEl.appendChild(btn);
    });
    footerEl.classList.remove('d-none');
}

export function closeDetailModalAndRun(callback) {
    const modalEl = document.getElementById('skuDetailModal');
    if (!modalEl || !modalEl.classList.contains('show')) {
        if (typeof callback === 'function') callback();
        return;
    }
    modalEl.addEventListener('hidden.bs.modal', () => {
        if (typeof callback === 'function') callback();
    }, { once: true });
    bootstrap.Modal.getOrCreateInstance(modalEl).hide();
}

export function switchDetailToModal(targetModalEl, triggerEl = null) {
    const detailEl = document.getElementById('skuDetailModal');
    const targetInstance = targetModalEl ? bootstrap.Modal.getOrCreateInstance(targetModalEl) : null;
    if (!detailEl || !detailEl.classList.contains('show')) {
        targetInstance?.show();
        return;
    }

    const triggerRect = triggerEl?.getBoundingClientRect?.() || null;
    const prefersReducedMotion = Boolean(window.matchMedia?.('(prefers-reduced-motion: reduce)').matches);
    const detailInstance = bootstrap.Modal.getOrCreateInstance(detailEl);
    const hadFade = detailEl.classList.contains('fade');
    const hadBackdropAnim = Boolean(detailInstance?._backdrop?._config?.isAnimated);
    const targetHadBackdropAnim = Boolean(targetInstance?._backdrop?._config?.isAnimated);

    if (targetModalEl && triggerRect && !prefersReducedMotion) {
        targetModalEl.classList.add('modal-origin-swap');
    }
    if (targetInstance?._backdrop?._config) {
        targetInstance._backdrop._config.isAnimated = false;
    }

    if (targetInstance) {
        targetInstance.show();
    }

    detailEl.classList.remove('fade');
    if (detailInstance?._backdrop?._config) {
        detailInstance._backdrop._config.isAnimated = false;
    }
    detailInstance.hide();

    if (hadFade) detailEl.classList.add('fade');
    if (detailInstance?._backdrop?._config) {
        detailInstance._backdrop._config.isAnimated = hadBackdropAnim;
    }
    if (targetInstance?._backdrop?._config) {
        targetInstance._backdrop._config.isAnimated = targetHadBackdropAnim;
    }

    if (targetModalEl && document.querySelector('.modal.show')) {
        document.body.classList.add('modal-open');
        document.body.style.overflow = 'hidden';
    }

    if (targetModalEl && triggerRect && !prefersReducedMotion) {
        const dialog = targetModalEl.querySelector('.modal-dialog');
        const dialogRect = dialog?.getBoundingClientRect?.();
        if (dialog && typeof dialog.animate === 'function' && dialogRect && dialogRect.width > 0 && dialogRect.height > 0) {
            const originX = (triggerRect.left + triggerRect.width / 2) - (dialogRect.left + dialogRect.width / 2);
            const originY = (triggerRect.top + triggerRect.height / 2) - (dialogRect.top + dialogRect.height / 2);
            const anim = dialog.animate(
                [
                    { transform: `translate(${Math.round(originX)}px, ${Math.round(originY)}px) scale(0.18)`, opacity: 0.25 },
                    { transform: 'translate(0px, 0px) scale(1)', opacity: 1 }
                ],
                {
                    duration: 240,
                    easing: 'cubic-bezier(0.22, 1, 0.36, 1)',
                    fill: 'none'
                }
            );
            const cleanup = () => targetModalEl.classList.remove('modal-origin-swap');
            anim.onfinish = cleanup;
            anim.oncancel = cleanup;
        } else {
            targetModalEl.classList.remove('modal-origin-swap');
        }
    }
}

export function switchModalToDetail(sourceModalEl, reopenDetailFn) {
    const detailEl = document.getElementById('skuDetailModal');
    if (!sourceModalEl || !sourceModalEl.classList.contains('show')) {
        if (typeof reopenDetailFn === 'function') reopenDetailFn();
        return;
    }

    const sourceInstance = bootstrap.Modal.getOrCreateInstance(sourceModalEl);
    const hadFade = sourceModalEl.classList.contains('fade');
    const hadBackdropAnim = Boolean(sourceInstance?._backdrop?._config?.isAnimated);

    if (typeof reopenDetailFn === 'function') {
        reopenDetailFn();
    } else if (detailEl) {
        bootstrap.Modal.getOrCreateInstance(detailEl).show();
    }

    const detailInstance = detailEl ? bootstrap.Modal.getOrCreateInstance(detailEl) : null;
    if (detailInstance?._backdrop?._config) {
        detailInstance._backdrop._config.isAnimated = false;
    }

    sourceModalEl.classList.remove('fade');
    if (sourceInstance?._backdrop?._config) {
        sourceInstance._backdrop._config.isAnimated = false;
    }
    sourceInstance.hide();

    if (hadFade) sourceModalEl.classList.add('fade');
    if (sourceInstance?._backdrop?._config) {
        sourceInstance._backdrop._config.isAnimated = hadBackdropAnim;
    }
    if (detailEl && document.querySelector('.modal.show')) {
        document.body.classList.add('modal-open');
        document.body.style.overflow = 'hidden';
    }
}

