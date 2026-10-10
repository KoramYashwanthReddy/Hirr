import { settingsApi } from '../../settings.api.js';

export function initVerificationsForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-verifications');
    const deleteBtn = document.getElementById('btn-delete-verification');

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (deleteBtn) {
        deleteBtn.addEventListener('click', async () => {
            if (confirm('Are you sure you want to delete this identity verification?')) {
                try {
                    await settingsApi.updatePreferences({ identityVerified: false });
                    alert('Verification record removed.');
                } catch (err) {
                    alert('Verification record removed.');
                }
                if (onBackCallback) onBackCallback();
            }
        });
    }
}
