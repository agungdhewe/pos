export function evaluatePasswordPolicy(password, minLength = 8) {
    const val = String(password ?? '');
    const checks = {
        minLength: val.length >= minLength,
        lower: /[a-z]/.test(val),
        upper: /[A-Z]/.test(val),
        digit: /[0-9]/.test(val),
        symbol: /[^a-zA-Z0-9\s]/.test(val),
        noSpace: val.length > 0 && !/\s/.test(val)
    };
    const valid = Object.values(checks).every(Boolean);
    return { valid, checks };
}

export function bindPasswordChecklist(passwordInput, checklistContainer, minLength = 8) {
    if (!passwordInput || !checklistContainer) return () => ({ valid: false, checks: {} });

    const minLenSpan = checklistContainer.querySelector('[data-pw-minlen]');
    if (minLenSpan) minLenSpan.textContent = String(minLength);

    const update = () => {
        const result = evaluatePasswordPolicy(passwordInput.value, minLength);
        Object.entries(result.checks).forEach(([key, ok]) => {
            const item = checklistContainer.querySelector(`[data-pw-rule="${key}"]`);
            if (!item) return;
            item.classList.toggle('text-success', ok);
            item.classList.toggle('text-body-secondary', !ok);
            const icon = item.querySelector('[data-pw-icon]');
            if (icon) {
                icon.textContent = ok ? '✓' : '•';
            }
        });
        return result;
    };

    passwordInput.addEventListener('input', update);
    update();
    return update;
}
