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
const form = document.getElementById('resetForm');
const submitErrorBox = document.getElementById('submitErrorBox');
const newPasswordInput = document.getElementById('newPassword');
const confirmInput = document.getElementById('confirmPassword');
const confirmFeedback = document.getElementById('confirmFeedback');
const submitBtn = document.getElementById('submitBtn');
const successBox = document.getElementById('successBox');

let evaluatePolicy = () => ({ valid: false });

function showFatalError(msg) {
    loadingBox.classList.add('d-none');
    form.classList.add('d-none');
    errorText.textContent = msg;
    errorBox.classList.remove('d-none');
}

async function init() {
    if (!token) {
        showFatalError('Token reset password tidak ditemukan pada URL.');
        return;
    }

    try {
        const res = await fetch(`/api/public/password-reset/validate?token=${encodeURIComponent(token)}`);
        if (!res.ok) {
            const msg = await res.text();
            showFatalError(msg || 'Link reset password tidak valid atau sudah kedaluwarsa.');
            return;
        }
        const data = await res.json();
        loadingBox.classList.add('d-none');
        form.classList.remove('d-none');
        evaluatePolicy = bindPasswordChecklist(
            newPasswordInput,
            document.getElementById('passwordChecklist'),
            Number(data.minPasswordLength || 8)
        );
        newPasswordInput.focus();
    } catch (_) {
        showFatalError('Gagal menghubungi server.');
    }
}

const syncConfirmFeedback = () => {
    const mismatch = confirmInput.value.length > 0 && confirmInput.value !== newPasswordInput.value;
    confirmFeedback.classList.toggle('d-none', !mismatch);
};
newPasswordInput.addEventListener('input', syncConfirmFeedback);
confirmInput.addEventListener('input', syncConfirmFeedback);

form.addEventListener('submit', async e => {
    e.preventDefault();
    submitErrorBox.classList.add('d-none');

    const newPassword = newPasswordInput.value;
    const confirmPassword = confirmInput.value;

    if (!evaluatePolicy().valid) {
        submitErrorBox.textContent = 'Password baru belum memenuhi kebijakan keamanan.';
        submitErrorBox.classList.remove('d-none');
        return;
    }
    if (newPassword !== confirmPassword) {
        submitErrorBox.textContent = 'Konfirmasi password tidak cocok.';
        submitErrorBox.classList.remove('d-none');
        return;
    }

    submitBtn.disabled = true;
    try {
        const res = await fetch('/api/public/password-reset/confirm', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ token, newPassword, confirmPassword })
        });
        if (!res.ok) {
            const msg = await res.text();
            submitErrorBox.textContent = msg || 'Gagal memperbarui password.';
            submitErrorBox.classList.remove('d-none');
            return;
        }
        form.classList.add('d-none');
        successBox.classList.remove('d-none');
    } catch (_) {
        submitErrorBox.textContent = 'Gagal menghubungi server.';
        submitErrorBox.classList.remove('d-none');
    } finally {
        submitBtn.disabled = false;
    }
});

init();
