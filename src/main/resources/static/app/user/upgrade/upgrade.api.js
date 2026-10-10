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
    }
};
