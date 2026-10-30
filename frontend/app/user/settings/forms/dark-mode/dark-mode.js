import { settingsApi } from '../../settings.api.js';
import { themeManager } from '/js/core/theme-manager.js';

export function initDarkModeForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-darkmode');
    const radioInputs = document.querySelectorAll('input[name="darkmode_opt"]');
    const valThemeLabel = document.getElementById('val-theme');

    // Sync radio with current active theme
    const currentThemeMode = themeManager.getTheme();
    radioInputs.forEach(input => {
        if (input.value === currentThemeMode) {
            input.checked = true;
        }
    });

    // Also fetch initial from backend if available
    settingsApi.getPreferences().then(prefs => {
        if (prefs && prefs.themeMode) {
            themeManager.setTheme(prefs.themeMode);
            radioInputs.forEach(input => {
                if (input.value === prefs.themeMode) {
                    input.checked = true;
                }
            });
            updateThemeLabel(prefs.themeMode);
        }
    });

    function updateThemeLabel(mode) {
        if (!valThemeLabel) return;
        if (mode === 'on') valThemeLabel.textContent = 'On';
        else if (mode === 'device') valThemeLabel.textContent = 'Device settings';
        else valThemeLabel.textContent = 'Off';
    }

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    radioInputs.forEach(input => {
        input.addEventListener('change', async () => {
            const val = input.value; // 'device' | 'on' | 'off'
            themeManager.setTheme(val);
            updateThemeLabel(val);

            try {
                await settingsApi.updatePreferences({ themeMode: val });
            } catch (err) {
                console.warn('Backend update failed, theme applied locally:', err);
            }
        });
    });
}
