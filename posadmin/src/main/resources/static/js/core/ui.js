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
        <div class="border-top px-3 py-2 d-flex flex-wrap justify-content-between align-items-center gap-2 bg-body">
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
