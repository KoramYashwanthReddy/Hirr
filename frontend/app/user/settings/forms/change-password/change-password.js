import { settingsApi } from '../../settings.api.js';
import { authManager } from '/js/api/auth-manager.js';

export function initChangePasswordForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-change-pwd');
    const form = document.getElementById('form-change-pwd-body');
    const currInput = document.getElementById('pwd-input-current');
    const newInput = document.getElementById('pwd-input-new');
    const retypeInput = document.getElementById('pwd-input-retype');
    const submitBtn = document.getElementById('btn-submit-save-pwd');
    const status = document.getElementById('change-password-status');
    const showCurrBtn = document.getElementById('btn-show-current-pwd');
    const showRetypeBtn = document.getElementById('btn-show-retype-pwd');

    if (!form || !currInput || !newInput || !retypeInput || !submitBtn || !status) return;

    const step = document.getElementById('password-step-code');
    const factors = settingsApi.getAuthenticators().then(result => {
        const active = (result.data || []).filter(item => item.status === 'ACTIVE');
        const key = active.some(item => item.factorType === 'WEBAUTHN');
        step.hidden = key || !active.length;
        return key;
    }).catch(() => false);

    async function proof() {
        if (!await factors) return { code: step.querySelector('input').value };
        const { data } = await settingsApi.stepOptions('password');
        const key = await navigator.credentials.get({
            publicKey: PublicKeyCredential.parseRequestOptionsFromJSON(data.publicKey)
        });
        if (!key) throw new Error('Verification cancelled.');
        return { id: data.id, credential: key.toJSON() };
    }

    backBtn?.addEventListener('click', () => onBackCallback?.());

    [[showCurrBtn, currInput], [showRetypeBtn, retypeInput]].forEach(([button, input]) => {
        button?.addEventListener('click', () => {
            const reveal = input.type === 'password';
            input.type = reveal ? 'text' : 'password';
            button.textContent = reveal ? 'Hide' : 'Show';
            button.setAttribute('aria-pressed', String(reveal));
        });
    });

    function updateFormState() {
        const length = Array.from(newInput.value).length;
        const ready = Boolean(currInput.value && retypeInput.value && length >= 15 && length <= 128);
        submitBtn.classList.toggle('active', ready);
        submitBtn.disabled = !ready;
    }

    [currInput, newInput, retypeInput].forEach(input => input.addEventListener('input', () => {
        status.textContent = '';
        delete status.dataset.state;
        updateFormState();
    }));

    form.addEventListener('submit', async event => {
        event.preventDefault();
        updateFormState();
        if (submitBtn.disabled) return;

        if (newInput.value !== retypeInput.value) {
            status.textContent = 'The new passwords do not match.';
            status.dataset.state = 'error';
            retypeInput.focus();
            return;
        }
        if (newInput.value === currInput.value) {
            status.textContent = 'Choose a new password that differs from your current password.';
            status.dataset.state = 'error';
            newInput.focus();
            return;
        }

        submitBtn.disabled = true;
        submitBtn.textContent = 'Updating…';
        status.textContent = '';
        try {
            await settingsApi.changePassword({
                proof: await proof(),
                currentPassword: currInput.value,
                newPassword: newInput.value
            });
            status.textContent = 'Password changed. All sessions and remembered devices were revoked. Redirecting to sign in…';
            status.dataset.state = 'success';
            form.reset();
            authManager.handleSessionExpired('Password changed; sign in again with your new password.');
            window.location.replace('/auth/login/');
        } catch (error) {
            status.textContent = error?.message || 'Unable to change your password. Please try again.';
            status.dataset.state = 'error';
            submitBtn.textContent = 'Save password';
            updateFormState();
        }
    });

    updateFormState();
}
