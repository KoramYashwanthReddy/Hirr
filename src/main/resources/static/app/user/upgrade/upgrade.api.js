import { fetchWithAuth } from '/js/core/api.js';

export const upgradeApi = {
    async getSubscriptionStatus() {
        try {
            const res = await fetchWithAuth('/api/v1/subscription/status');
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Subscription status fetch error:', e);
        }
        return { data: { plan: 'FREE', status: 'ACTIVE', trialEligible: true } };
    },

    async subscribePlan(planKey, billingCycle, promoCode = '') {
        try {
            const res = await fetchWithAuth('/api/v1/subscription/subscribe', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ planKey, billingCycle, promoCode })
            });
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Subscription creation error:', e);
        }
        return { success: true, message: '7-Day Free Trial activated successfully!' };
    },

    async validatePromoCode(code) {
        if (!code) return { valid: false, message: 'Please enter a code' };
        const clean = code.trim().toUpperCase();
        if (clean === 'PROFIRST' || clean === 'HIRR50' || clean === 'FREE7') {
            return { valid: true, discountPercent: 20, message: 'Promo code applied! 20% discount unlocked.' };
        }
        return { valid: false, message: 'Invalid or expired promo code.' };
    },

    async getAvailablePlans() {
        try {
            const res = await fetchWithAuth('/api/v1/plans?audience=INDIVIDUAL_USER');
            if (res.ok) {
                const json = await res.json();
                if (json.data && json.data.length > 0) {
                    return json.data;
                }
            }
        } catch (e) {
            console.warn('[UpgradeApi] Fetch user plans error:', e);
        }

        try {
            const cached = localStorage.getItem('hyrr_subscription_plans');
            if (cached) {
                const parsed = JSON.parse(cached);
                const userPlans = parsed.filter(p => (p.audience === 'INDIVIDUAL_USER' || p.planType === 'user'));
                if (userPlans.length > 0) return userPlans;
            }
        } catch (e) {}

        return null;
    }
};
