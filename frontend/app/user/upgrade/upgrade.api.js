import { fetchWithAuth } from '/js/core/api.js';

async function readAuthoritativeResponse(response, fallbackMessage) {
    const payload = await response.json().catch(() => null);
    if (response.ok && payload) return payload;

    return {
        success: false,
        status: response.status,
        message: payload?.message || fallbackMessage
    };
}

export const upgradeApi = {
    async getSubscriptionStatus() {
        try {
            const res = await fetchWithAuth('/api/v1/subscriptions/current');
            return await readAuthoritativeResponse(res, 'Unable to retrieve subscription status.');
        } catch (e) {
            console.warn('[UpgradeApi] Subscription status fetch error:', e);
            return { success: false, message: 'Network error while retrieving subscription status.' };
        }
    },

    async subscribePlan(planKey, billingCycle, promoCode = '') {
        try {
            const res = await fetchWithAuth('/api/v1/subscription/subscribe', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ planKey, billingCycle, promoCode })
            });
            return await readAuthoritativeResponse(res, 'Subscription could not be created.');
        } catch (e) {
            console.warn('[UpgradeApi] Subscription creation error:', e);
            return { success: false, message: 'Network error while creating subscription.' };
        }
    },

    async getAvailablePlans(audience = 'INDIVIDUAL_USER') {
        try {
            const cleanAud = audience === 'COMPANY' ? 'COMPANY' : 'INDIVIDUAL_USER';
            const res = await fetchWithAuth(`/api/v1/plans?audience=${encodeURIComponent(cleanAud)}`);
            if (res && res.ok) {
                const json = await res.json();
                if (json && json.data && Array.isArray(json.data) && json.data.length > 0) {
                    return json.data;
                }
            }
        } catch (e) {
            console.warn('[UpgradeApi] Get available plans fetch error:', e);
        }
        return [];
    },

    async getBillingAccountOptions() {
        try {
            const res = await fetchWithAuth('/api/v1/billing/account/options');
            if (res.ok) {
                const json = await res.json();
                return json.data || [];
            }
        } catch (e) {
            console.warn('[UpgradeApi] Billing accounts options fetch error:', e);
        }
        return [];
    },

    async previewCheckout(planIdOrPayload, billingInterval = 'MONTHLY', couponCode = '', billingAccountId = null, seatQuantity = 1) {
        try {
            let payload;
            if (typeof planIdOrPayload === 'object' && planIdOrPayload !== null) {
                payload = {
                    planId: planIdOrPayload.planId,
                    planVersionId: planIdOrPayload.planVersionId || null,
                    billingInterval: planIdOrPayload.billingInterval || 'MONTHLY',
                    couponCode: planIdOrPayload.couponCode ? planIdOrPayload.couponCode.trim().toUpperCase() : null,
                    billingAccountId: planIdOrPayload.billingAccountId || null,
                    seatQuantity: planIdOrPayload.seatQuantity || 1,
                    currency: planIdOrPayload.currency || 'INR'
                };
            } else {
                payload = {
                    planId: planIdOrPayload,
                    billingInterval,
                    couponCode: couponCode ? couponCode.trim().toUpperCase() : null,
                    billingAccountId,
                    seatQuantity: seatQuantity || 1
                };
            }

            const res = await fetchWithAuth('/api/v1/billing/checkouts/preview', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            return await readAuthoritativeResponse(res, 'Checkout preview is unavailable.');
        } catch (e) {
            console.warn('[UpgradeApi] Checkout preview error:', e);
            return { success: false, message: e.message || 'Checkout preview unavailable' };
        }
    },

    async createCheckoutSession(planIdOrPayload, billingInterval = 'MONTHLY', couponCode = '', idempotencyKey = null, billingAccountId = null, seatQuantity = 1) {
        try {
            let payload;
            if (typeof planIdOrPayload === 'object' && planIdOrPayload !== null) {
                payload = {
                    planId: planIdOrPayload.planId,
                    planVersionId: planIdOrPayload.planVersionId || null,
                    billingInterval: planIdOrPayload.billingInterval || 'MONTHLY',
                    couponCode: planIdOrPayload.couponCode ? planIdOrPayload.couponCode.trim().toUpperCase() : null,
                    billingAccountId: planIdOrPayload.billingAccountId || null,
                    seatQuantity: planIdOrPayload.seatQuantity || 1,
                    provider: planIdOrPayload.provider || 'RAZORPAY',
                    idempotencyKey: planIdOrPayload.idempotencyKey || ('chk_' + Date.now())
                };
            } else {
                payload = {
                    planId: planIdOrPayload,
                    billingInterval,
                    couponCode: couponCode ? couponCode.trim().toUpperCase() : null,
                    billingAccountId,
                    seatQuantity: seatQuantity || 1,
                    idempotencyKey: idempotencyKey || ('chk_' + Date.now())
                };
            }

            const res = await fetchWithAuth('/api/v1/billing/checkouts', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            return await readAuthoritativeResponse(res, 'Checkout session could not be created.');
        } catch (e) {
            console.warn('[UpgradeApi] Checkout session error:', e);
            return { success: false, message: e.message || 'Checkout session service error' };
        }
    },

    async getCheckoutConfirmation(checkoutRef) {
        try {
            const res = await fetchWithAuth(`/api/v1/billing/checkouts/${checkoutRef}/confirmation`);
            if (res.ok) {
                const json = await res.json();
                return json;
            }
        } catch (e) {
            console.warn('[UpgradeApi] Get checkout confirmation error:', e);
        }
        return null;
    },

    async initiateCheckoutPayment(checkoutRef) {
        try {
            const res = await fetchWithAuth(`/api/v1/billing/checkouts/${checkoutRef}/payment`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' }
            });
            return await readAuthoritativeResponse(res, 'Payment initiation was rejected.');
        } catch (e) {
            console.warn('[UpgradeApi] Initiate payment error:', e);
            return { success: false, message: e.message || 'Payment initiation error' };
        }
    },

    async completeCheckoutSession(checkoutRef, providerOrderId, providerPaymentId, providerSignature) {
        try {
            const res = await fetchWithAuth(`/api/v1/billing/checkouts/${checkoutRef}/complete`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    providerOrderId,
                    providerPaymentId,
                    providerSignature,
                    // Server-side signature verification is necessary but not
                    // sufficient: activate only after provider-status validation.
                    verifyProviderStatus: true
                })
            });
            return await readAuthoritativeResponse(res, 'Checkout completion was rejected.');
        } catch (e) {
            console.warn('[UpgradeApi] Complete checkout error:', e);
            return { success: false, message: e.message || 'Checkout completion error' };
        }
    },

    async cancelCheckoutSession(checkoutRef, reason = 'User cancelled') {
        try {
            const res = await fetchWithAuth(`/api/v1/billing/checkouts/${checkoutRef}/cancel`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ reason })
            });
            return await readAuthoritativeResponse(res, 'Checkout cancellation was rejected.');
        } catch (e) {
            console.warn('[UpgradeApi] Cancel checkout error:', e);
            return { success: false, message: e.message || 'Cancel checkout error' };
        }
    },

    async getCheckoutSession(checkoutRef) {
        try {
            const res = await fetchWithAuth(`/api/v1/billing/checkouts/${checkoutRef}`);
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('[UpgradeApi] Get checkout error:', e);
        }
        return null;
    },

    async createCheckoutOrder(planId, billingInterval = 'MONTHLY', couponCode = '', idempotencyKey = null) {
        try {
            const res = await fetchWithAuth('/api/v1/billing/checkout/payment-order', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    planId,
                    billingInterval,
                    couponCode: couponCode ? couponCode.trim().toUpperCase() : null,
                    idempotencyKey: idempotencyKey || ('chk_' + Date.now())
                })
            });
            if (res.ok) {
                return await res.json();
            }
            const errJson = await res.json().catch(() => null);
            return { success: false, message: (errJson && errJson.message) || 'Failed to create payment order' };
        } catch (e) {
            console.warn('[UpgradeApi] Checkout order creation error:', e);
            return { success: false, message: e.message || 'Payment service error' };
        }
    },

    async verifyPayment(providerOrderId, providerPaymentId, providerSignature) {
        try {
            const res = await fetchWithAuth('/api/v1/billing/checkout/verify', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    providerOrderId,
                    providerPaymentId,
                    providerSignature
                })
            });
            if (res.ok) {
                return await res.json();
            }
            const errJson = await res.json().catch(() => null);
            return { success: false, message: (errJson && errJson.message) || 'Payment verification failed' };
        } catch (e) {
            console.warn('[UpgradeApi] Payment verification error:', e);
            return { success: false, message: e.message || 'Verification service error' };
        }
    },

    async getPaymentStatus(transactionId) {
        try {
            const res = await fetchWithAuth(`/api/v1/billing/checkout/payments/${transactionId}`);
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('[UpgradeApi] Payment status error:', e);
        }
        return null;
    },

    async retryCheckout(transactionId) {
        try {
            const res = await fetchWithAuth(`/api/v1/billing/checkout/payments/${transactionId}/retry`, {
                method: 'POST'
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('[UpgradeApi] Retry checkout error:', e);
        }
        return null;
    },

    async validatePromoCode(code, planId = null, amount = null, interval = null) {
        if (!code) return { valid: false, message: 'Please enter a code' };
        try {
            const res = await fetchWithAuth('/api/v1/billing/coupons/validate', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    couponCode: code.trim().toUpperCase(),
                    planId: planId,
                    purchaseAmount: amount,
                    billingInterval: interval
                })
            });
            const json = await res.json();
            if (res.ok && json.data && json.data.eligible) {
                const data = json.data;
                return {
                    valid: true,
                    data: data,
                    discountAmount: data.discountAmount,
                    finalAmount: data.finalAmount,
                    message: `Coupon ${data.couponCode} applied! You save ₹${data.discountAmount}`
                };
            } else {
                return {
                    valid: false,
                    message: (json.data && json.data.rejectionReason) || json.message || 'Invalid or expired coupon code.'
                };
            }
        } catch (e) {
            console.warn('[UpgradeApi] Promo code validation error:', e);
            return { valid: false, message: 'Unable to validate coupon code at this time.' };
        }
    },

    async getAvailablePlans(audience = 'INDIVIDUAL_USER') {
        try {
            const url = audience ? `/api/v1/plans?audience=${encodeURIComponent(audience)}` : '/api/v1/plans';
            const res = await fetchWithAuth(url);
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
                const filtered = audience ? parsed.filter(p => (p.audience === audience || (audience === 'INDIVIDUAL_USER' && p.planType === 'user') || (audience === 'COMPANY' && p.planType === 'company'))) : parsed;
                if (filtered.length > 0) return filtered;
            }
        } catch (e) { }

        return null;
    },

    async getMyEntitlements() {
        try {
            const res = await fetchWithAuth('/api/v1/billing/entitlements/me');
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Entitlements fetch error:', e);
        }
        return { success: false, data: null };
    },

    async checkFeature(featureCode) {
        try {
            const res = await fetchWithAuth(`/api/v1/billing/entitlements/check?feature=${encodeURIComponent(featureCode)}`);
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Check feature error:', e);
        }
        return { success: false, data: { enabled: false } };
    },

    async resolveEntitlements(companyId, audience) {
        try {
            const params = new URLSearchParams();
            if (companyId) params.append('companyId', companyId);
            if (audience) params.append('audience', audience);
            const query = params.toString() ? `?${params.toString()}` : '';
            const res = await fetchWithAuth(`/api/v1/billing/entitlements/resolution${query}`);
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Resolve entitlements error:', e);
        }
        return { success: false, data: null };
    },

    async getRenewalSummary() {
        try {
            const res = await fetchWithAuth('/api/v1/billing/renewals/summary');
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Renewal summary error:', e);
        }
        return { success: false, data: null };
    },

    async toggleAutoRenew(enabled) {
        try {
            const res = await fetchWithAuth(`/api/v1/billing/renewals/auto-renew/toggle?enabled=${enabled}`, {
                method: 'POST'
            });
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Toggle auto-renew error:', e);
        }
        return { success: false, message: 'Failed to update auto-renewal' };
    },

    async getActiveRecoveryCase() {
        try {
            const res = await fetchWithAuth('/api/v1/billing/recovery/cases/active');
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Active recovery case error:', e);
        }
        return { success: false, data: null };
    },

    async retryRecoveryCase(caseId, paymentMethodToken) {
        try {
            const body = paymentMethodToken ? JSON.stringify({ paymentMethodToken }) : null;
            const res = await fetchWithAuth(`/api/v1/billing/recovery/cases/${caseId}/retry`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body
            });
            const data = await res.json();
            if (!res.ok) throw new Error(data.message || 'Payment retry failed');
            return data;
        } catch (e) {
            console.warn('[UpgradeApi] Retry recovery error:', e);
            throw e;
        }
    },

    async updateRecoveryPaymentMethod(caseId, paymentMethodToken) {
        try {
            const res = await fetchWithAuth(`/api/v1/billing/recovery/cases/${caseId}/payment-method`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ paymentMethodToken })
            });
            const data = await res.json();
            if (!res.ok) throw new Error(data.message || 'Failed to update payment method');
            return data;
        } catch (e) {
            console.warn('[UpgradeApi] Update recovery payment method error:', e);
            throw e;
        }
    },

    async getSubscriptionLifecycle() {
        try {
            const res = await fetchWithAuth('/api/v1/billing/subscriptions/lifecycle/current');
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Get subscription lifecycle error:', e);
        }
        return { success: false, data: null };
    },

    async cancelSubscription(immediate = false, reason = 'Customer request', feedback = '') {
        try {
            const res = await fetchWithAuth('/api/v1/billing/subscriptions/lifecycle/cancel', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ immediate, reason, feedback })
            });
            const data = await res.json();
            if (!res.ok) throw new Error(data.message || 'Failed to cancel subscription');
            return data;
        } catch (e) {
            console.warn('[UpgradeApi] Cancel subscription error:', e);
            throw e;
        }
    },

    async getFeatureMatrix() {
        try {
            const res = await fetchWithAuth('/api/v1/billing/matrix');
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Get feature matrix error:', e);
        }
        return { success: false, data: [] };
    },

    async getRoleFeatureMatrix(role, companyRole = null, plan = 'free') {
        try {
            let url = `/api/v1/billing/matrix/role/${encodeURIComponent(role)}?plan=${encodeURIComponent(plan)}`;
            if (companyRole) {
                url += `&companyRole=${encodeURIComponent(companyRole)}`;
            }
            const res = await fetchWithAuth(url);
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Get role feature matrix error:', e);
        }
        return { success: false, data: [] };
    },

    async evaluateFeatureAccess(featureCode, companyId = null, resourceOwnerId = null) {
        try {
            let url = `/api/v1/billing/matrix/evaluate?featureCode=${encodeURIComponent(featureCode)}`;
            if (companyId) url += `&companyId=${encodeURIComponent(companyId)}`;
            if (resourceOwnerId) url += `&resourceOwnerId=${encodeURIComponent(resourceOwnerId)}`;
            const res = await fetchWithAuth(url);
            if (res.ok) {
                return await res.json();
            }
        } catch (e) {
            console.warn('[UpgradeApi] Evaluate feature access error:', e);
        }
        return { success: false, data: { overallAllowed: false, errorCode: 'EVALUATION_ERROR' } };
    }
};

