import { settingsApi } from '../../settings.api.js';

export function initShowProfilePhotosForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-photos');
    const radioInputs = document.querySelectorAll('input[name="photos_opt"]');

    settingsApi.getPreferences().then(prefs => {
        if (prefs && prefs.profilePhotoVisibility) {
            radioInputs.forEach(input => {
                if (input.value === prefs.profilePhotoVisibility) {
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
                await settingsApi.updatePreferences({ profilePhotoVisibility: val });
            } catch (err) {
                console.warn('Failed to update photo visibility on backend:', err);
            }
        });
    });
}
