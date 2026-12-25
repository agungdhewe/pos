import { escapeHtml } from './format.js';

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

export function buildPaginationFooterHtml(meta, entityLabel) {
    const page = meta.page ?? 0;
    const size = meta.size ?? 25;
    const totalElements = meta.totalElements ?? 0;
    const totalPages = Math.max(meta.totalPages ?? 1, 1);
    const startItem = totalElements === 0 ? 0 : (page * size) + 1;
    const endItem = Math.min((page + 1) * size, totalElements);

    const pageItems = [];
    const pushPage = p => {
        pageItems.push(`<li class="page-item ${p === page ? 'active' : ''}">
            <button type="button" class="page-link table-page-btn" data-page="${p}">${p + 1}</button>
        </li>`);
    };
    const pushEllipsis = () => {
        pageItems.push('<li class="page-item disabled"><span class="page-link">&hellip;</span></li>');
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
        <div class="table-grid-pagination flex-shrink-0 border-top px-2 px-sm-3 py-2 d-flex flex-wrap justify-content-between align-items-center gap-2 bg-body rounded-bottom">
            <div class="d-flex flex-wrap align-items-center gap-2 small text-body-secondary">
                <span>Menampilkan <strong class="text-body">${startItem.toLocaleString('id-ID')}&ndash;${endItem.toLocaleString('id-ID')}</strong> dari <strong class="text-body">${totalElements.toLocaleString('id-ID')}</strong> ${entityLabel} <span class="ms-1">(Hal. ${page + 1} / ${totalPages.toLocaleString('id-ID')})</span></span>
                <select id="tablePageSizeSelect" class="form-select form-select-sm w-auto" aria-label="Jumlah baris per halaman">
                    ${sizeOptions}
                </select>
            </div>
            <nav aria-label="Navigasi halaman ${entityLabel}">
                <ul class="pagination pagination-sm mb-0">
                    <li class="page-item ${page <= 0 ? 'disabled' : ''}">
                        <button type="button" class="page-link table-page-btn" data-page="0" title="Halaman Pertama">&laquo;</button>
                    </li>
                    <li class="page-item ${page <= 0 ? 'disabled' : ''}">
                        <button type="button" class="page-link table-page-btn" data-page="${page - 1}" title="Sebelumnya">&lsaquo;</button>
                    </li>
                    ${pageItems.join('')}
                    <li class="page-item ${page >= totalPages - 1 ? 'disabled' : ''}">
                        <button type="button" class="page-link table-page-btn" data-page="${page + 1}" title="Berikutnya">&rsaquo;</button>
                    </li>
                    <li class="page-item ${page >= totalPages - 1 ? 'disabled' : ''}">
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
