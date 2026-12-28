import { bindPasswordChecklist } from './core/passwordPolicy.js';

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

const params = new URLSearchParams(window.location.search);
const token = params.get('token') || '';

const loadingBox = document.getElementById('loadingBox');
const errorBox = document.getElementById('errorBox');
const errorText = document.getElementById('errorText');
const inviteInfoBox = document.getElementById('inviteInfoBox');
const form = document.getElementById('onboardingForm');
const submitErrorBox = document.getElementById('submitErrorBox');
const fullNameInput = document.getElementById('fullName');
const usernameInput = document.getElementById('username');
const usernameFeedback = document.getElementById('usernameFeedback');
const passwordInput = document.getElementById('password');
const confirmInput = document.getElementById('confirmPassword');
const confirmFeedback = document.getElementById('confirmFeedback');
const submitBtn = document.getElementById('submitBtn');
const desktopSuccessBox = document.getElementById('desktopSuccessBox');
const desktopSuccessText = document.getElementById('desktopSuccessText');

let minLength = 8;
let evaluatePolicy = () => ({ valid: false });
let usernameAvailable = false;
let checkTimer = null;

function showFatalError(msg) {
    loadingBox.classList.add('d-none');
    inviteInfoBox.classList.add('d-none');
    form.classList.add('d-none');
    errorText.textContent = msg;
    errorBox.classList.remove('d-none');
}

async function init() {
    if (!token) {
        showFatalError('Token undangan tidak ditemukan pada URL.');
        return;
    }

    try {
        const res = await fetch(`/api/public/onboarding?token=${encodeURIComponent(token)}`);
        if (!res.ok) {
            const msg = await res.text();
            showFatalError(msg || 'Undangan tidak valid atau sudah kedaluwarsa.');
            return;
        }
        const info = await res.json();
        loadingBox.classList.add('d-none');

        document.getElementById('infoRole').textContent = info.roleName || info.roleCode || '-';
        if (info.partnerName) {
            document.getElementById('infoPartner').textContent = info.partnerName;
            document.getElementById('infoPartnerWrap').classList.remove('d-none');
        }
        document.getElementById('infoEmail').textContent = info.maskedEmail || '-';
        document.getElementById('infoExpires').textContent = info.expiresAt ? String(info.expiresAt).replace('T', ' ').slice(0, 16) : '-';
        minLength = Number(info.minPasswordLength || 8);

        inviteInfoBox.classList.remove('d-none');
        form.classList.remove('d-none');
        evaluatePolicy = bindPasswordChecklist(passwordInput, document.getElementById('passwordChecklist'), minLength);
        fullNameInput.focus();
    } catch (_) {
        showFatalError('Gagal menghubungi server. Silakan coba beberapa saat lagi.');
    }
}

usernameInput.addEventListener('input', () => {
    usernameAvailable = false;
    clearTimeout(checkTimer);
    const val = usernameInput.value.trim();
    if (!val) {
        usernameFeedback.textContent = '';
        usernameFeedback.className = 'form-text small';
        return;
    }
    usernameFeedback.textContent = 'Memeriksa ketersediaan username...';
    usernameFeedback.className = 'form-text small text-body-secondary';

    checkTimer = setTimeout(async () => {
        try {
            const res = await fetch(
                `/api/public/onboarding/check-username?token=${encodeURIComponent(token)}&username=${encodeURIComponent(val)}`
            );
            const data = await res.json();
            usernameAvailable = Boolean(data.available);
            usernameFeedback.textContent = data.message || '';
            usernameFeedback.className = usernameAvailable
                ? 'form-text small text-success'
                : 'form-text small text-danger';
        } catch (_) {
            usernameFeedback.textContent = 'Gagal memeriksa username.';
            usernameFeedback.className = 'form-text small text-danger';
        }
    }, 300);
});

const syncConfirmFeedback = () => {
    const mismatch = confirmInput.value.length > 0 && confirmInput.value !== passwordInput.value;
    confirmFeedback.classList.toggle('d-none', !mismatch);
};
passwordInput.addEventListener('input', syncConfirmFeedback);
confirmInput.addEventListener('input', syncConfirmFeedback);

form.addEventListener('submit', async e => {
    e.preventDefault();
    submitErrorBox.classList.add('d-none');

    const fullName = fullNameInput.value.trim();
    const username = usernameInput.value.trim();
    const password = passwordInput.value;
    const confirmPassword = confirmInput.value;

    if (!fullName) {
        submitErrorBox.textContent = 'Nama lengkap wajib diisi.';
        submitErrorBox.classList.remove('d-none');
        return;
    }
    if (!/^[A-Za-z0-9._-]{3,30}$/.test(username)) {
        submitErrorBox.textContent = 'Username harus 3–30 karakter (huruf, angka, titik, _, - tanpa spasi).';
        submitErrorBox.classList.remove('d-none');
        return;
    }
    if (!evaluatePolicy().valid) {
        submitErrorBox.textContent = 'Password belum memenuhi kebijakan keamanan.';
        submitErrorBox.classList.remove('d-none');
        return;
    }
    if (password !== confirmPassword) {
        submitErrorBox.textContent = 'Konfirmasi password tidak cocok.';
        submitErrorBox.classList.remove('d-none');
        return;
    }

    submitBtn.disabled = true;
    try {
        const res = await fetch('/api/public/onboarding/complete', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ token, fullName, username, password })
        });
        if (!res.ok) {
            const msg = await res.text();
            submitErrorBox.textContent = msg || 'Gagal mengaktifkan akun.';
            submitErrorBox.classList.remove('d-none');
            return;
        }
        const data = await res.json();
        if (data.allowWebLogin) {
            window.location.href = data.redirectUrl || '/';
            return;
        }
        form.classList.add('d-none');
        desktopSuccessText.textContent = data.message || 'Akun Anda sudah aktif dan dapat digunakan pada POS Desktop.';
        desktopSuccessBox.classList.remove('d-none');
    } catch (_) {
        submitErrorBox.textContent = 'Gagal menghubungi server.';
        submitErrorBox.classList.remove('d-none');
    } finally {
        submitBtn.disabled = false;
    }
});

init();
