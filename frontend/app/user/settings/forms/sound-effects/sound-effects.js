import { settingsApi } from '../../settings.api.js';

export function initSoundEffectsForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-sound-effects');
    const chkInput = document.getElementById('chk-sound-effects');
    const stateText = document.getElementById('sound-effects-state');

    settingsApi.getPreferences().then(prefs => {
        if (prefs && typeof prefs.soundEffectsEnabled === 'boolean') {
            if (chkInput) chkInput.checked = prefs.soundEffectsEnabled;
            if (stateText) stateText.textContent = prefs.soundEffectsEnabled ? 'On' : 'Off';
        }
    });

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (chkInput && stateText) {
        chkInput.addEventListener('change', async () => {
            const isChecked = chkInput.checked;
            stateText.textContent = isChecked ? 'On' : 'Off';
            try {
                await settingsApi.updatePreferences({ soundEffectsEnabled: isChecked });
            } catch (err) {
                console.warn('Failed to update sound effects preference on backend:', err);
            }
        });
    }
}
