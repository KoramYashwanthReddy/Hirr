import { settingsApi } from '../../settings.api.js';

export function initPeopleUnfollowedForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-people-unfollowed');
    const container = document.getElementById('unfollowed-people-list');

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    settingsApi.getPreferences().then(prefs => {
        if (!container) return;
        const unfollowedStr = (prefs && prefs.unfollowedPeople) ? prefs.unfollowedPeople : '';
        const list = unfollowedStr ? unfollowedStr.split(',').map(s => s.trim()).filter(Boolean) : [];

        if (list.length === 0) {
            container.innerHTML = `
                <div style="text-align: center; padding: 40px 16px; color: #666;">
                    <p style="font-size: 0.95rem; font-weight: 600; margin-bottom: 4px;">You haven't unfollowed anyone</p>
                    <p style="font-size: 0.85rem;">Posts from people you unfollow will appear here if you decide to re-follow them.</p>
                </div>
            `;

            return;
        }

        container.innerHTML = list.map((person, idx) => `
            <div class="st-setting-row" style="padding: 12px 16px;">
                <span class="st-row-label">${person}</span>
                <button type="button" class="st-btn-outline-pill btn-refollow" data-person="${person}">Re-follow</button>
            </div>
        `).join('');

        container.querySelectorAll('.btn-refollow').forEach(btn => {
            btn.addEventListener('click', async () => {
                const targetPerson = btn.getAttribute('data-person');
                const newList = list.filter(p => p !== targetPerson);
                const newStr = newList.join(',');
                btn.textContent = 'Followed';
                btn.disabled = true;
                try {
                    await settingsApi.updatePreferences({ unfollowedPeople: newStr });
                } catch (err) {
                    console.warn('Failed to update unfollowed people on backend:', err);
                }
            });
        });
    });
}
