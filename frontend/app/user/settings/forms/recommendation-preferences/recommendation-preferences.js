import { apiClient } from '/js/core/api-client.js';

let isDirty = false;

export function initRecommendationPreferencesForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-rec-prefs');
    const saveBtn = document.getElementById('btn-save-rec-prefs');
    const resetBtn = document.getElementById('btn-reset-rec-prefs');
    const slider = document.getElementById('rec-threshold-slider');
    const scoreVal = document.getElementById('rec-score-val');
    const alertBox = document.getElementById('rec-alert-box');
    const alertMsg = document.getElementById('rec-alert-message');
    const unsavedText = document.getElementById('rec-unsaved-text');
    const statusText = document.getElementById('rec-status-text');

    if (backBtn && onBackCallback) {
        backBtn.addEventListener('click', () => {
            if (isDirty) {
                if (!confirm('You have unsaved recommendation preference changes. Discard and go back?')) {
                    return;
                }
            }
            onBackCallback();
        });
    }

    // Slider real-time label update
    if (slider && scoreVal) {
        slider.addEventListener('input', () => {
            scoreVal.textContent = slider.value;
            markDirty();
        });
    }

    // Monitor changes on form inputs
    const trackChangeElements = [
        '#chk-cat-jobs', '#chk-cat-companies', '#chk-cat-people', '#chk-cat-skills', '#chk-cat-growth',
        '#chk-remote-outside', '#chk-notify-high-match', '#rec-locations-input'
    ];
    trackChangeElements.forEach(selector => {
        const el = document.querySelector(selector);
        if (el) {
            el.addEventListener('change', markDirty);
            if (el.tagName === 'INPUT' && el.type === 'text') {
                el.addEventListener('input', markDirty);
            }
        }
    });

    document.querySelectorAll('input[name="rec_discovery_pace"]').forEach(radio => {
        radio.addEventListener('change', markDirty);
    });

    document.querySelectorAll('#rec-job-types-container input[type="checkbox"]').forEach(chk => {
        chk.addEventListener('change', markDirty);
    });

    // Load initial preferences
    loadPreferences();

    // Bind save handler
    if (saveBtn) {
        saveBtn.addEventListener('click', async () => {
            await handleSavePreferences();
        });
    }

    // Bind reset handler
    if (resetBtn) {
        resetBtn.addEventListener('click', async () => {
            if (confirm('Reset your recommendation preferences to HirrApp enterprise defaults?')) {
                await handleResetPreferences();
            }
        });
    }

    function markDirty() {
        isDirty = true;
        if (unsavedText) unsavedText.style.display = 'inline';
        if (statusText) statusText.textContent = 'Modified';
    }

    function clearDirty() {
        isDirty = false;
        if (unsavedText) unsavedText.style.display = 'none';
        if (statusText) statusText.textContent = 'Synchronized';
    }

    function showAlert(msg, isSuccess) {
        if (!alertBox || !alertMsg) return;
        alertBox.className = 'rec-alert ' + (isSuccess ? 'success' : 'error');
        alertMsg.textContent = msg;
        alertBox.style.display = 'flex';
        setTimeout(() => {
            alertBox.style.display = 'none';
        }, 5000);
    }

    async function loadPreferences() {
        try {
            const res = await apiClient.request('/api/v1/recommendations/preferences', { method: 'GET' });
            const data = (res && res.data) ? res.data : res;
            populateForm(data);
            clearDirty();
        } catch (err) {
            console.error('[RecommendationPreferences] Failed to load preferences:', err);
            showAlert('Could not load current preferences. Using defaults.', false);
        }
    }

    function populateForm(data) {
        if (!data) return;

        // Categories
        const enabled = Array.isArray(data.enabledCategories) ? data.enabledCategories : [];
        const excluded = Array.isArray(data.excludedCategories) ? data.excludedCategories : [];

        setCheckbox('#chk-cat-jobs', isCategoryEnabled('JOBS', enabled, excluded));
        setCheckbox('#chk-cat-companies', isCategoryEnabled('COMPANIES', enabled, excluded));
        setCheckbox('#chk-cat-people', isCategoryEnabled('PEOPLE', enabled, excluded));
        setCheckbox('#chk-cat-skills', isCategoryEnabled('SKILLS', enabled, excluded));
        setCheckbox('#chk-cat-growth', isCategoryEnabled('CAREER_GROWTH', enabled, excluded));

        // Discovery Pace
        const pace = (data.discoveryPace || 'BALANCED').toUpperCase();
        const paceRadio = document.querySelector(`input[name="rec_discovery_pace"][value="${pace}"]`);
        if (paceRadio) paceRadio.checked = true;

        // Threshold Slider
        const score = data.minMatchScoreThreshold || 70;
        if (slider) slider.value = score;
        if (scoreVal) scoreVal.textContent = score;

        // Locations
        const locInput = document.getElementById('rec-locations-input');
        if (locInput) {
            locInput.value = Array.isArray(data.preferredLocations) ? data.preferredLocations.join(', ') : '';
        }

        // Job Types
        const prefTypes = Array.isArray(data.preferredJobTypes) ? data.preferredJobTypes : [];
        document.querySelectorAll('#rec-job-types-container input[type="checkbox"]').forEach(chk => {
            chk.checked = prefTypes.some(t => t.toLowerCase() === chk.value.toLowerCase());
        });

        // Remote outside & high confidence
        setCheckbox('#chk-remote-outside', Boolean(data.includeRemoteOutsideCountry));
        setCheckbox('#chk-notify-high-match', data.notifyOnHighConfidenceMatch !== false);

        // Update settings row summary label if present
        const summaryLabel = document.getElementById('val-rec-pace');
        if (summaryLabel) {
            summaryLabel.textContent = pace.charAt(0) + pace.slice(1).toLowerCase();
        }
    }

    function isCategoryEnabled(catName, enabledList, excludedList) {
        if (excludedList && excludedList.includes(catName)) {
            return false;
        }
        if (enabledList && enabledList.length > 0) {
            return enabledList.includes(catName);
        }
        return true;
    }

    function setCheckbox(selector, checked) {
        const el = document.querySelector(selector);
        if (el) el.checked = Boolean(checked);
    }

    async function handleSavePreferences() {
        const saveBtnText = document.querySelector('.rec-btn-text');
        const spinner = document.querySelector('.rec-btn-spinner');

        try {
            if (saveBtn) saveBtn.disabled = true;
            if (saveBtnText) saveBtnText.textContent = 'Saving...';
            if (spinner) spinner.style.display = 'inline-block';

            const enabledCategories = [];
            if (getCheckboxVal('#chk-cat-jobs')) enabledCategories.push('JOBS');
            if (getCheckboxVal('#chk-cat-companies')) enabledCategories.push('COMPANIES');
            if (getCheckboxVal('#chk-cat-people')) enabledCategories.push('PEOPLE');
            if (getCheckboxVal('#chk-cat-skills')) enabledCategories.push('SKILLS');
            if (getCheckboxVal('#chk-cat-growth')) enabledCategories.push('CAREER_GROWTH');

            const paceRadio = document.querySelector('input[name="rec_discovery_pace"]:checked');
            const discoveryPace = paceRadio ? paceRadio.value : 'BALANCED';

            const threshold = slider ? parseInt(slider.value, 10) : 70;

            const locInput = document.getElementById('rec-locations-input');
            const preferredLocations = locInput && locInput.value.trim()
                ? locInput.value.split(',').map(s => s.trim()).filter(Boolean)
                : [];

            const preferredJobTypes = [];
            document.querySelectorAll('#rec-job-types-container input[type="checkbox"]:checked').forEach(chk => {
                preferredJobTypes.push(chk.value);
            });

            const includeRemoteOutsideCountry = getCheckboxVal('#chk-remote-outside');
            const notifyOnHighConfidenceMatch = getCheckboxVal('#chk-notify-high-match');

            const payload = {
                enabledCategories,
                discoveryPace,
                minMatchScoreThreshold: threshold,
                preferredLocations,
                preferredJobTypes,
                includeRemoteOutsideCountry,
                notifyOnHighConfidenceMatch
            };

            const res = await apiClient.request('/api/v1/recommendations/preferences', {
                method: 'PUT',
                body: payload
            });

            showAlert('Recommendation preferences saved and synced across recommendation feeds.', true);
            clearDirty();

            // Update parent view if needed
            const summaryLabel = document.getElementById('val-rec-pace');
            if (summaryLabel) {
                summaryLabel.textContent = discoveryPace.charAt(0) + discoveryPace.slice(1).toLowerCase();
            }
        } catch (err) {
            console.error('[RecommendationPreferences] Save error:', err);
            showAlert('Failed to update recommendation preferences: ' + (err.message || 'Server error'), false);
        } finally {
            if (saveBtn) saveBtn.disabled = false;
            if (saveBtnText) saveBtnText.textContent = 'Save Preferences';
            if (spinner) spinner.style.display = 'none';
        }
    }

    async function handleResetPreferences() {
        try {
            await apiClient.request('/api/v1/recommendations/preferences', { method: 'DELETE' });
            showAlert('Recommendation preferences reset to enterprise defaults.', true);
            await loadPreferences();
        } catch (err) {
            console.error('[RecommendationPreferences] Reset error:', err);
            showAlert('Failed to reset preferences: ' + (err.message || 'Server error'), false);
        }
    }

    function getCheckboxVal(selector) {
        const el = document.querySelector(selector);
        return el ? Boolean(el.checked) : false;
    }
}
