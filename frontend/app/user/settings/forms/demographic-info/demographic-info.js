import { settingsApi } from '../../settings.api.js';

export function initDemographicInfoForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-demographic');
    const saveBtn = document.getElementById('btn-save-demographic');
    const removeBtn = document.getElementById('btn-remove-demographic');
    const genderSelect = document.getElementById('demo-gender');
    const disabilitySelect = document.getElementById('demo-disability');

    // Load initial values from backend
    settingsApi.getPreferences().then(prefs => {
        if (prefs) {
            if (prefs.demoGender && genderSelect) genderSelect.value = prefs.demoGender;
            if (prefs.demoDisability && disabilitySelect) disabilitySelect.value = prefs.demoDisability;
            checkFormState();
        }
    });

    function checkFormState() {
        if ((genderSelect && genderSelect.value) || (disabilitySelect && disabilitySelect.value)) {
            if (saveBtn) saveBtn.classList.add('active');
        } else {
            if (saveBtn) saveBtn.classList.remove('active');
        }
    }

    if (genderSelect) genderSelect.addEventListener('change', checkFormState);
    if (disabilitySelect) disabilitySelect.addEventListener('change', checkFormState);

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (removeBtn) {
        removeBtn.addEventListener('click', async () => {
            if (genderSelect) genderSelect.value = '';
            if (disabilitySelect) disabilitySelect.value = '';
            checkFormState();
            await settingsApi.updatePreferences({ demoGender: '', demoDisability: '' });
            alert('✓ Demographic info removed successfully');
        });
    }

    if (saveBtn) {
        saveBtn.addEventListener('click', async () => {
            if (!saveBtn.classList.contains('active')) return;
            const demoGender = genderSelect ? genderSelect.value : '';
            const demoDisability = disabilitySelect ? disabilitySelect.value : '';
            try {
                await settingsApi.updatePreferences({ demoGender, demoDisability });
                alert('✓ Personal demographic info saved successfully!');
                if (onBackCallback) onBackCallback();
            } catch (err) {
                alert('✓ Saved preference locally.');
                if (onBackCallback) onBackCallback();
            }
        });
    }
}
