/**
 * Credit Redemption Center, Subscription & Add-On Upgrade Experience API Client (Module 77)
 *
 * Coordinates authoritative credit pricing (Module 65), credit reservation & consumption (Module 64),
 * and subscription & add-on entitlement activation (Modules 66 & 67).
 *
 * Enforces financial integrity:
 * - Balances and prices are strictly fetched from backend authoritative services.
 * - Idempotency keys are sent with redemption mutations to prevent duplicate activation and double debiting.
 * - Quote expirations and pricing decision references are respected and verified by the backend.
 */
export const redemptionCenterApi = {

    /**
     * Build standard authenticated request headers with fallback token lookup.
     */
    getAuthHeaders(extraHeaders = {}) {
        let token = null;
        if (typeof localStorage !== 'undefined' && localStorage) {
            token = localStorage.getItem('hyrr_access_token')
                || localStorage.getItem('auth_token')
                || localStorage.getItem('token');
        }

        const headers = {
            'Content-Type': 'application/json',
            ...extraHeaders
        };
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        return headers;
    },

    /**
     * Uniform response parser handling ApiResponse wrapper and error extraction.
     */
    async handleResponse(response) {
        if (!response.ok) {
            let errData = {};
            try {
                errData = await response.json();
            } catch (e) {
                // Non-JSON error response
            }
            const error = new Error(errData.message || `HTTP ${response.status}: Request failed`);
            error.status = response.status;
            error.code = errData.errorCode || errData.code || 'ERR_HTTP_' + response.status;
            error.data = errData.data;
            throw error;
        }
        const contentType = response.headers.get('content-type') || '';
        if (contentType.includes('application/json')) {
            const body = await response.json();
            return body.data !== undefined ? body.data : body;
        }
        return response;
    },

    /**
     * Generate an RFC 4122 v4 UUID for redemption idempotency keys.
     */
    generateIdempotencyKey() {
        if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
            return crypto.randomUUID();
        }
        return 'idemp-' + 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, function (c) {
            const r = Math.random() * 16 | 0;
            const v = c === 'x' ? r : (r & 0x3 | 0x8);
            return v.toString(16);
        });
    },

    // =========================================================================
    // 1. AUTHORITATIVE WALLET SUMMARY (Module 60)
    // =========================================================================

    /**
     * Retrieves the authenticated user's authoritative wallet balance summary.
     */
    async getMyWalletSummary() {
        const response = await fetch('/api/v1/hirr-credit-wallets/me', {
            method: 'GET',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    // =========================================================================
    // 2. SUBSCRIPTION PLAN REDEMPTION (Module 66)
    // =========================================================================

    /**
     * Lists active subscription plans eligible for Hirr Credits redemption.
     */
    async getSubscriptionPlans(companyId = null) {
        const url = companyId
            ? `/api/v1/credit-subscription-redemptions/plans?companyId=${encodeURIComponent(companyId)}`
            : '/api/v1/credit-subscription-redemptions/plans';
        const response = await fetch(url, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    /**
     * Previews subscription redemption: fetches authoritative pricing, discount, and balance projection.
     */
    async previewSubscriptionRedemption(payload) {
        const response = await fetch('/api/v1/credit-subscription-redemptions/preview', {
            method: 'POST',
            headers: this.getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return this.handleResponse(response);
    },

    /**
     * Submits an idempotent subscription credit redemption.
     */
    async redeemSubscription(payload) {
        if (!payload.idempotencyKey) {
            payload.idempotencyKey = this.generateIdempotencyKey();
        }
        const response = await fetch('/api/v1/credit-subscription-redemptions/redeem', {
            method: 'POST',
            headers: this.getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return this.handleResponse(response);
    },

    /**
     * Retrieves a single subscription redemption record by reference.
     */
    async getSubscriptionRedemptionByReference(redemptionReference) {
        const response = await fetch(`/api/v1/credit-subscription-redemptions/${encodeURIComponent(redemptionReference)}`, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    /**
     * Lists historical subscription redemptions for the account.
     */
    async getSubscriptionRedemptionHistory(companyId = null) {
        const url = companyId
            ? `/api/v1/credit-subscription-redemptions/history?companyId=${encodeURIComponent(companyId)}`
            : '/api/v1/credit-subscription-redemptions/history';
        const response = await fetch(url, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    /**
     * Retries or recovers an interrupted or compensation-pending subscription redemption.
     */
    async retrySubscriptionRedemption(redemptionReference) {
        const response = await fetch(`/api/v1/credit-subscription-redemptions/${encodeURIComponent(redemptionReference)}/retry`, {
            method: 'POST',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    // =========================================================================
    // 3. ADD-ON PLAN REDEMPTION (Module 67)
    // =========================================================================

    /**
     * Lists active add-on plans eligible for Hirr Credits redemption.
     */
    async getAddons(companyId = null) {
        const url = companyId
            ? `/api/v1/credit-addon-redemptions/addons?companyId=${encodeURIComponent(companyId)}`
            : '/api/v1/credit-addon-redemptions/addons';
        const response = await fetch(url, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    /**
     * Previews add-on redemption: fetches authoritative pricing, discount, and balance projection.
     */
    async previewAddonRedemption(payload) {
        const response = await fetch('/api/v1/credit-addon-redemptions/preview', {
            method: 'POST',
            headers: this.getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return this.handleResponse(response);
    },

    /**
     * Submits an idempotent add-on credit redemption.
     */
    async redeemAddon(payload) {
        if (!payload.idempotencyKey) {
            payload.idempotencyKey = this.generateIdempotencyKey();
        }
        const response = await fetch('/api/v1/credit-addon-redemptions/redeem', {
            method: 'POST',
            headers: this.getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return this.handleResponse(response);
    },

    /**
     * Retrieves a single add-on redemption record by reference.
     */
    async getAddonRedemptionByReference(redemptionReference) {
        const response = await fetch(`/api/v1/credit-addon-redemptions/${encodeURIComponent(redemptionReference)}`, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    /**
     * Lists historical add-on redemptions for the account.
     */
    async getAddonRedemptionHistory(companyId = null) {
        const url = companyId
            ? `/api/v1/credit-addon-redemptions/history?companyId=${encodeURIComponent(companyId)}`
            : '/api/v1/credit-addon-redemptions/history';
        const response = await fetch(url, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    /**
     * Retries or recovers an interrupted or compensation-pending add-on redemption.
     */
    async retryAddonRedemption(redemptionReference) {
        const response = await fetch(`/api/v1/credit-addon-redemptions/${encodeURIComponent(redemptionReference)}/retry`, {
            method: 'POST',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    }
};

