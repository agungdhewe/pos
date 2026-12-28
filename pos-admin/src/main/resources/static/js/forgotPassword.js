function initTheme() {
    const apply = theme => {
        document.documentElement.setAttribute('data-bs-theme', theme);
        localStorage.setItem('posadmin_theme', theme);
        const btn = document.getElementById('themeToggle');
        if (btn) btn.textContent = theme === 'dark' ? 'Light' : 'Dark';
    };
    apply(localStorage.getItem('posadmin_theme') || 'light');
    document.getElementById('themeToggle')?.addEventListener('click', () => {
        const next = document.documentElement.getAttribute('data-bs-theme') === 'dark' ? 'light' : 'dark';
        apply(next);
    });
}

initTheme();

const alertBox = document.getElementById('alertBox');
const lookupForm = document.getElementById('lookupForm');
const requestForm = document.getElementById('requestForm');
const sentBox = document.getElementById('sentBox');
const usernameInput = document.getElementById('username');
const emailInput = document.getElementById('emailInput');
const lookupBtn = document.getElementById('lookupBtn');
const requestBtn = document.getElementById('requestBtn');

let activeUsername = '';

function showAlert(msg, variant = 'danger') {
    alertBox.textContent = msg;
    alertBox.className = `alert alert-${variant} py-2 small`;
}

function hideAlert() {
    alertBox.classList.add('d-none');
}

lookupForm.addEventListener('submit', async e => {
    e.preventDefault();
    hideAlert();
    const username = usernameInput.value.trim();
    if (!username) {
        showAlert('Username wajib diisi.');
        return;
    }
    lookupBtn.disabled = true;
    try {
        const res = await fetch('/api/public/password-reset/lookup', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ username })
        });
        if (!res.ok) {
            showAlert((await res.text()) || 'Akun tidak ditemukan.');
            return;
        }
        const data = await res.json();
        activeUsername = data.username || username;
        document.getElementById('confirmedUsername').textContent = activeUsername;
        document.getElementById('maskedEmail').textContent = data.maskedEmail || '-';
        lookupForm.classList.add('d-none');
        requestForm.classList.remove('d-none');
        emailInput.value = '';
        emailInput.focus();
    } catch (_) {
        showAlert('Gagal menghubungi server.');
    } finally {
        lookupBtn.disabled = false;
    }
});

document.getElementById('backStepBtn').addEventListener('click', () => {
    hideAlert();
    requestForm.classList.add('d-none');
    lookupForm.classList.remove('d-none');
    usernameInput.focus();
});

function showEmailSendingPopup() {
    const modalEl = document.getElementById('emailSendingModal');
    const spinnerEl = document.getElementById('emailSendingSpinner');
    const iconEl = document.getElementById('emailSendingStatusIcon');
    const titleEl = document.getElementById('emailSendingTitle');
    const msgEl = document.getElementById('emailSendingMessage');
    const closeBtn = document.getElementById('emailSendingCloseBtn');

    spinnerEl?.classList.remove('d-none');
    iconEl?.classList.add('d-none');
    closeBtn?.classList.add('d-none');
    if (titleEl) titleEl.textContent = 'Sedang Mengirimkan Email...';
    if (msgEl) msgEl.textContent = 'Mohon tunggu, jangan tutup window atau halaman ini sampai proses selesai.';

    const modal = bootstrap.Modal.getOrCreateInstance(modalEl);
    modal.show();

    return {
        success(message) {
            spinnerEl?.classList.add('d-none');
            if (iconEl) {
                iconEl.textContent = '✓';
                iconEl.className = 'mb-3 fs-1 fw-bold text-success';
            }
            if (titleEl) titleEl.textContent = 'Email Berhasil Terkirim';
            if (msgEl) msgEl.textContent = message;
            closeBtn?.classList.remove('d-none');
        },
        error(message) {
            spinnerEl?.classList.add('d-none');
            if (iconEl) {
                iconEl.textContent = '!';
                iconEl.className = 'mb-3 fs-1 fw-bold text-danger';
            }
            if (titleEl) titleEl.textContent = 'Gagal Mengirim Email';
            if (msgEl) msgEl.textContent = message;
            closeBtn?.classList.remove('d-none');
        }
    };
}

requestForm.addEventListener('submit', async e => {
    e.preventDefault();
    hideAlert();
    const email = emailInput.value.trim();
    if (!email) {
        showAlert('Alamat email wajib diisi.');
        return;
    }
    requestBtn.disabled = true;
    const popup = showEmailSendingPopup();
    try {
        const res = await fetch('/api/public/password-reset/request', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ username: activeUsername, email })
        });
        if (!res.ok) {
            const errMsg = (await res.text()) || 'Gagal memproses permintaan reset password.';
            popup.error(errMsg);
            return;
        }
        const data = await res.json();
        const successMsg = data.message || 'Link reset password telah dikirim ke email Anda.';
        popup.success(successMsg);
        requestForm.classList.add('d-none');
        document.getElementById('sentMessage').textContent = successMsg;
        sentBox.classList.remove('d-none');
    } catch (_) {
        popup.error('Gagal menghubungi server.');
    } finally {
        requestBtn.disabled = false;
    }
});

usernameInput.focus();
