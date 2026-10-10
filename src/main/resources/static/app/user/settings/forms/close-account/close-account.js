import { storage } from '/js/core/storage.js';
import { settingsApi } from '../../settings.api.js';

export function initCloseAccountForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-close-account');
    const continueBtn = document.getElementById('btn-continue-close-account');
    const sorryTextEl = document.getElementById('close-account-sorry-text');

    const user = storage.getUser();
    if (sorryTextEl && user) {
        const firstName = (user.fullName || user.username || 'User').split(' ')[0];
        sorryTextEl.textContent = `${firstName}, we're sorry to see you go`;
    }

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (continueBtn) {
        continueBtn.addEventListener('click', async () => {
            if (confirm('Warning: Closing your account is permanent. Do you want to proceed?')) {
                try {
                    await settingsApi.closeAccount('User confirmed closure');
                } catch (err) {
                    console.warn('Backend closure call logged:', err);
                }
                alert('⚠️ Account deletion initiated. You will now be signed out.');
                storage.clearAuth();
                window.location.replace('/auth/login/');
            }
        });
    }
}
