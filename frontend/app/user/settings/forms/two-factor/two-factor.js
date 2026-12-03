import { settingsApi } from '../../settings.api.js';
import { authManager } from '/js/api/auth-manager.js';

export function initTwoFactorForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-2fa');
    const checkbox = document.getElementById('chk-2fa-status');
    const stateText = document.getElementById('2fa-state-text');
    const status = document.getElementById('2fa-status-message');
    const passwordStep = document.getElementById('2fa-password-step');
    const enrollmentStep = document.getElementById('2fa-enrollment-step');
    const passwordInput = document.getElementById('2fa-password');
    const codeInput = document.getElementById('2fa-enrollment-code');
    const passwordButton = document.getElementById('btn-2fa-password-submit');
    const verifyButton = document.getElementById('btn-2fa-verify-enrollment');
    const cancelButton = document.getElementById('btn-2fa-cancel-enrollment');
    const emailText = document.getElementById('2fa-enrollment-email');
    const codeDescription = document.getElementById('2fa-code-description');

    if (!checkbox || !stateText || !status || !passwordStep || !enrollmentStep
        || !passwordInput || !codeInput || !passwordButton || !verifyButton) return;

    let enabled = false;
    let pendingAction = null;
    let busy = false;

    const setMessage = (message, kind = '') => {
        status.textContent = message;
        status.dataset.state = kind;
    };

    const clearPending = () => {
        pendingAction = null;
        passwordInput.value = '';
        codeInput.value = '';
        passwordStep.hidden = true;
        enrollmentStep.hidden = true;
        checkbox.checked = enabled;
        passwordButton.disabled = false;
        passwordButton.textContent = 'Continue';
        verifyButton.disabled = false;
    };

    const updateStatus = (isEnabled) => {
        enabled = Boolean(isEnabled);
        checkbox.checked = enabled;
        checkbox.disabled = false;
        stateText.textContent = enabled ? 'On' : 'Off';
        stateText.setAttribute('aria-live', 'polite');
    };

    async function loadStatus() {
        checkbox.disabled = true;
        setMessage('Loading your two-factor settings…');
        try {
            const response = await settingsApi.getTwoFactorStatus();
            const data = response?.data || response;
            updateStatus(data?.twoFactorEnabled);
            setMessage(enabled
                ? 'Sign-in codes are sent to your verified email address.'
                : 'Add an extra sign-in check using a code sent to your verified email address.');
        } catch (error) {
            checkbox.disabled = true;
            setMessage(error?.message || 'Could not load two-factor settings. Refresh the page to try again.', 'error');
        }
    }

    backBtn?.addEventListener('click', () => {
        clearPending();
        onBackCallback?.();
    });

    checkbox.addEventListener('change', () => {
        if (busy) return;
        pendingAction = checkbox.checked ? 'enable' : 'disable';
        passwordStep.hidden = false;
        enrollmentStep.hidden = true;
        passwordInput.value = '';
        codeInput.value = '';
        passwordInput.autocomplete = 'current-password';
        passwordButton.textContent = pendingAction === 'enable' ? 'Send enrollment code' : 'Send disable code';
        setMessage(pendingAction === 'enable'
            ? 'Confirm your password to receive an enrollment code by email.'
            : 'Confirm your password to receive a code before turning off two-factor authentication.');
        passwordInput.focus();
    });

    passwordButton.addEventListener('click', async () => {
        if (busy || !pendingAction) return;
        if (!passwordInput.value) {
            setMessage('Enter your current password to continue.', 'error');
            passwordInput.focus();
            return;
        }

        busy = true;
        checkbox.disabled = true;
        if (backBtn) backBtn.disabled = true;
        if (cancelButton) cancelButton.disabled = true;
        passwordButton.disabled = true;
        passwordButton.textContent = 'Sending…';
        try {
            const response = pendingAction === 'enable'
                ? await settingsApi.beginTwoFactorEnrollment(passwordInput.value)
                : await settingsApi.beginTwoFactorDisable(passwordInput.value);
            const data = response?.data || response;
            passwordInput.value = '';
            passwordStep.hidden = true;
            enrollmentStep.hidden = false;
            if (emailText) emailText.textContent = data?.maskedEmail || 'your verified email address';
            if (codeDescription) codeDescription.textContent = pendingAction === 'enable'
                ? 'Enter the six-digit enrollment code sent to'
                : 'Enter the six-digit code sent to confirm disabling two-factor authentication for';
            verifyButton.textContent = pendingAction === 'enable' ? 'Verify and enable' : 'Verify and disable';
            setMessage(response?.message || (pendingAction === 'enable'
                ? 'Enter the code sent to your email to finish enabling two-factor authentication.'
                : 'Enter the code sent to your email to confirm disabling two-factor authentication.'));
            codeInput.focus();
        } catch (error) {
            setMessage(error?.message || 'Unable to update two-factor authentication. Try again.', 'error');
            passwordInput.value = '';
            clearPending();
        } finally {
            busy = false;
            checkbox.disabled = false;
            if (backBtn) backBtn.disabled = false;
            if (cancelButton) cancelButton.disabled = false;
            passwordButton.disabled = false;
            if (pendingAction) passwordButton.textContent = pendingAction === 'enable'
                ? 'Send enrollment code'
                : 'Send disable code';
        }
    });

    codeInput.addEventListener('input', () => {
        codeInput.value = codeInput.value.replace(/\D/g, '').slice(0, 6);
    });

    verifyButton.addEventListener('click', async () => {
        if (busy) return;
        if (!/^\d{6}$/.test(codeInput.value)) {
            setMessage('Enter the six-digit code sent to your email.', 'error');
            codeInput.focus();
            return;
        }

        busy = true;
        checkbox.disabled = true;
        if (backBtn) backBtn.disabled = true;
        if (cancelButton) cancelButton.disabled = true;
        verifyButton.disabled = true;
        verifyButton.textContent = 'Verifying…';
        try {
            const disabling = pendingAction === 'disable';
            if (disabling) await settingsApi.confirmTwoFactorDisable(codeInput.value);
            else await settingsApi.confirmTwoFactorEnrollment(codeInput.value);
            updateStatus(!disabling);
            clearPending();
            setMessage(`Two-factor authentication is ${disabling ? 'disabled' : 'enabled'}. Your sessions were revoked; redirecting to sign in…`, 'success');
            authManager.handleSessionExpired('Two-factor settings changed; sign in again.');
            window.location.replace('/auth/login/');
        } catch (error) {
            setMessage(error?.message || 'That code could not be verified. Request a new code and try again.', 'error');
            codeInput.value = '';
            codeInput.focus();
        } finally {
            busy = false;
            checkbox.disabled = false;
            if (backBtn) backBtn.disabled = false;
            if (cancelButton) cancelButton.disabled = false;
            verifyButton.disabled = false;
            verifyButton.textContent = pendingAction === 'disable' ? 'Verify and disable' : 'Verify and enable';
        }
    });

    cancelButton?.addEventListener('click', () => {
        const cancellingDisable = pendingAction === 'disable';
        clearPending();
        setMessage(cancellingDisable
            ? 'Disable cancelled. Two-factor authentication is still on.'
            : enabled ? 'Two-factor authentication is on.' : 'Enrollment cancelled. Two-factor authentication is off.');
    });

    loadStatus();
}
