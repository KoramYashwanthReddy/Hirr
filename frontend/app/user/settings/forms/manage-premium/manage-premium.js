import { settingsApi } from '../../settings.api.js';

export function initManagePremiumForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-manage-premium');
    const manageSubBtn = document.getElementById('btn-manage-subscription-link');
    const planTitle = document.getElementById('premium-plan-title');

    // Query authoritative lifecycle API
    fetch('/api/v1/billing/subscriptions/lifecycle/current', {
        headers: {
            'Authorization': `Bearer ${localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token')}`
        }
    })
    .then(r => r.ok ? r.json() : null)
    .then(data => {
        const sub = data?.data || data;
        if (sub && planTitle) {
            const isActive = sub.status === 'ACTIVE' || sub.status === 'TRIAL' || sub.status === 'CANCEL_SCHEDULED';
            planTitle.textContent = `${sub.planName || 'Plan'} (${sub.status || 'Active'})`;
        }
    })
    .catch(() => {
        settingsApi.getPreferences().then(prefs => {
            if (prefs && planTitle) {
                const isPremium = prefs.subscriptionType === 'PREMIUM';
                planTitle.textContent = isPremium ? 'Premium Career Plan (Active)' : 'Free Member Plan';
            }
        });
    });

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (manageSubBtn) {
        manageSubBtn.addEventListener('click', (e) => {
            e.preventDefault();
            window.location.href = '/app/user/subscription/index.html';
        });
    }
}
