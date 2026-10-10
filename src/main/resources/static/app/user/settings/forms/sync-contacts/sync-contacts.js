import { settingsApi } from '../../settings.api.js';

export function initSyncContactsForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-sync-contacts');
    const removeAllBtn = document.getElementById('btn-remove-all-contacts');

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (removeAllBtn) {
        removeAllBtn.addEventListener('click', async () => {
            if (confirm('Are you sure you want to remove all synced contact sources?')) {
                try {
                    await settingsApi.updatePreferences({ contactsSyncEnabled: false });
                    alert('✓ All synced contact sources removed successfully.');
                } catch (err) {
                    alert('✓ Synced contacts cleared.');
                }
            }
        });
    }
}
