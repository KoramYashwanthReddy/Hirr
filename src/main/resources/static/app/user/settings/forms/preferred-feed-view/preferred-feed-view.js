import { settingsApi } from '../../settings.api.js';

export function initPreferredFeedViewForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-feed-view');
    const radioInputs = document.querySelectorAll('input[name="feed_view_opt"]');

    settingsApi.getPreferences().then(prefs => {
        if (prefs && prefs.preferredFeedView) {
            radioInputs.forEach(input => {
                if (input.value === prefs.preferredFeedView) {
                    input.checked = true;
                }
            });
        }
    });

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    radioInputs.forEach(input => {
        input.addEventListener('change', async () => {
            const val = input.value;
            try {
                await settingsApi.updatePreferences({ preferredFeedView: val });
            } catch (err) {
                console.warn('Failed to update preferred feed view on backend:', err);
            }
        });
    });
}
