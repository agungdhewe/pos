import { formatCell } from '../core/format.js';
import { bindPasswordChecklist } from '../core/passwordPolicy.js';
import { registerMenu } from '../core/registry.js';
import { renderList, renderTemplate } from '../core/template.js';
import { applyTheme } from '../core/ui.js';

let currentMinPasswordLength = 8;

function fmtTs(ts) {
    return ts ? String(ts).replace('T', ' ').slice(0, 19) : '-';
}

function openResetPasswordModal() {
    const modalEl = document.getElementById('profileResetPasswordModal');
    const formEl = document.getElementById('profileResetPasswordForm');
    const errBox = document.getElementById('profileResetErrorBox');
    const oldPwdEl = document.getElementById('profileOldPassword');
    const newPwdEl = document.getElementById('profileNewPassword');
    const confirmPwdEl = document.getElementById('profileConfirmPassword');
    const confirmFeedback = document.getElementById('profileConfirmFeedback');
    const submitBtn = document.getElementById('profileResetSubmitBtn');
    const checklistEl = document.getElementById('profilePasswordChecklist');

    if (!modalEl || !formEl) return;
    formEl.reset();
    errBox?.classList.add('d-none');
    confirmFeedback?.classList.add('d-none');

    const evaluatePolicy = bindPasswordChecklist(newPwdEl, checklistEl, currentMinPasswordLength);

    const syncConfirm = () => {
        const mismatch = confirmPwdEl.value.length > 0 && confirmPwdEl.value !== newPwdEl.value;
        confirmFeedback?.classList.toggle('d-none', !mismatch);
    };
    newPwdEl.oninput = () => {
        evaluatePolicy();
        syncConfirm();
    };
    confirmPwdEl.oninput = syncConfirm;

    formEl.onsubmit = async e => {
        e.preventDefault();
        errBox?.classList.add('d-none');

        const oldPassword = oldPwdEl.value;
        const newPassword = newPwdEl.value;
        const confirmPassword = confirmPwdEl.value;

        if (!oldPassword) {
            errBox.textContent = 'Password lama wajib diisi.';
            errBox.classList.remove('d-none');
            return;
        }
        if (!evaluatePolicy().valid) {
            errBox.textContent = 'Password baru belum memenuhi kebijakan keamanan.';
            errBox.classList.remove('d-none');
            return;
        }
        if (newPassword !== confirmPassword) {
            errBox.textContent = 'Konfirmasi password baru tidak cocok.';
            errBox.classList.remove('d-none');
            return;
        }
        if (oldPassword === newPassword) {
            errBox.textContent = 'Password baru tidak boleh sama dengan password lama.';
            errBox.classList.remove('d-none');
            return;
        }

        submitBtn.disabled = true;
        try {
            const res = await fetch('/api/admin/profile/reset-password', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ oldPassword, newPassword, confirmPassword })
            });
            if (!res.ok) {
                errBox.textContent = (await res.text()) || `HTTP ${res.status}`;
                errBox.classList.remove('d-none');
                return;
            }
            const data = await res.json();
            const targetUrl = data.redirectUrl || '/login.html?passwordChanged=success';
            bootstrap.Modal.getOrCreateInstance(modalEl).hide();

            const successModalEl = document.getElementById('profileResetSuccessModal');
            const redirectBtn = document.getElementById('profileResetRedirectBtn');
            const goLogin = () => {
                window.location.href = targetUrl;
            };
            if (successModalEl) {
                if (redirectBtn) redirectBtn.onclick = goLogin;
                bootstrap.Modal.getOrCreateInstance(successModalEl).show();
                setTimeout(goLogin, 2500);
            } else {
                goLogin();
            }
        } catch (_) {
            errBox.textContent = 'Gagal menghubungi server.';
            errBox.classList.remove('d-none');
        } finally {
            submitBtn.disabled = false;
        }
    };

    bootstrap.Modal.getOrCreateInstance(modalEl).show();
    setTimeout(() => oldPwdEl?.focus(), 200);
}

registerMenu('profile', {
    title: 'My Profile',
    url: '/api/admin/profile',
    renderCustom(content, profile) {
        currentMinPasswordLength = Number(profile?.minPasswordLength || 8);
        const units = Array.isArray(profile?.units) ? profile.units : [];
        const sites = Array.isArray(profile?.sites) ? profile.sites : [];
        const isManager = String(profile?.roleCode || '').toUpperCase() === 'MANAGER';

        const unitRowsHtml = renderList(
            'profile',
            'unit-row',
            isManager ? [] : units,
            u => ({ unitCode: u.unitCode, unitName: u.unitName }),
            'unit-empty'
        );

        const siteRowsHtml = renderList(
            'profile',
            'site-row',
            sites,
            s => ({ siteCode: s.siteCode, siteName: s.siteName }),
            'site-empty'
        );

        content.innerHTML = renderTemplate('profile', 'view', {
            fullName: profile?.fullName || '-',
            username: profile?.username || '-',
            emailText: profile?.email || 'Belum diatur',
            roleBadge: formatCell('roleLabel', null, profile),
            roleName: profile?.roleName || '-',
            hasPartner: Boolean(profile?.partnerId || profile?.partnerName),
            partnerName: profile?.partnerName || (profile?.partnerId ? `Partner #${profile.partnerId}` : '-'),
            lastLoginText: fmtTs(profile?.lastLoginAt),
            passwordChangedText: profile?.passwordChangedAt ? fmtTs(profile.passwordChangedAt) : 'Belum tercatat',
            unitBadgeText: (isManager || units.length === 0) ? 'Semua Unit' : `${units.length} Unit`,
            siteBadgeText: sites.length === 0 ? 'Semua Site' : `${sites.length} Site`,
            isDark: (localStorage.getItem('posadmin_theme') || 'light') === 'dark',
            unitRowsHtml,
            siteRowsHtml
        });

        document.getElementById('profileThemeSwitch')?.addEventListener('change', ev => {
            applyTheme(ev.target.checked ? 'dark' : 'light');
        });
        document.getElementById('profileOpenResetBtn')?.addEventListener('click', openResetPasswordModal);
    }
});
