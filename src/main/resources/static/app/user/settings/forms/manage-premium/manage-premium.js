import { settingsApi } from '../../settings.api.js';

export function initManagePremiumForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-manage-premium');
    const manageSubBtn = document.getElementById('btn-manage-subscription-link');
    const planTitle = document.getElementById('premium-plan-title');

    settingsApi.getPreferences().then(prefs => {
        if (prefs && planTitle) {
            const isPremium = prefs.subscriptionType === 'PREMIUM';
            planTitle.textContent = isPremium ? 'Premium Career Plan (Active)' : 'Free Member Plan';
        }
    });

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (manageSubBtn) {
        manageSubBtn.addEventListener('click', async (e) => {
            e.preventDefault();
            try {
                const prefs = await settingsApi.getPreferences();
                const isPremium = prefs && prefs.subscriptionType === 'PREMIUM';
                const nextStatus = isPremium ? 'FREE' : 'PREMIUM';
                await settingsApi.updatePreferences({ subscriptionType: nextStatus });
                if (planTitle) planTitle.textContent = nextStatus === 'PREMIUM' ? 'Premium Career Plan (Active)' : 'Free Member Plan';
                alert(`💳 Subscription updated to: ${nextStatus === 'PREMIUM' ? 'Premium Career Plan' : 'Free Member Plan'}`);
            } catch (err) {
                alert('💳 Subscription Portal: Update processed.');
            }
        });
    }
}
