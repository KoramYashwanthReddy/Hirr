/**
 * API client for Module 44: Campaign Suspension, Cancellation & Unused Budget Recovery
 */
const BASE_URL = '/api/v1/companies';

export const CampaignRecoveryApi = {
    /**
     * Administratively suspend an active campaign
     */
    async suspendCampaign(companyId, campaignId, payload) {
        const res = await fetch(`${BASE_URL}/${companyId}/referral-campaigns/${campaignId}/suspend`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${sessionStorage.getItem('token') || ''}`
            },
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to suspend campaign');
        }
        return res.json();
    },

    /**
     * Resume a suspended or paused campaign
     */
    async resumeCampaign(companyId, campaignId, payload) {
        const res = await fetch(`${BASE_URL}/${companyId}/referral-campaigns/${campaignId}/resume`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${sessionStorage.getItem('token') || ''}`
            },
            body: JSON.stringify(payload || {})
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to resume campaign');
        }
        return res.json();
    },

    /**
     * Permanently cancel a campaign and disposition uncommitted reservations
     */
    async cancelCampaign(companyId, campaignId, payload) {
        const res = await fetch(`${BASE_URL}/${companyId}/referral-campaigns/${campaignId}/cancel`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${sessionStorage.getItem('token') || ''}`
            },
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to cancel campaign');
        }
        return res.json();
    },

    /**
     * Retrieve campaign cancellation status & financial metrics
     */
    async getCancellationStatus(companyId, campaignId) {
        const res = await fetch(`${BASE_URL}/${companyId}/referral-campaigns/${campaignId}/cancellation-status`, {
            method: 'GET',
            headers: {
                'Authorization': `Bearer ${sessionStorage.getItem('token') || ''}`
            }
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to retrieve cancellation status');
        }
        return res.json();
    },

    /**
     * Retrieve recoverable unused budget breakdown
     */
    async getRecoverableBudget(companyId, campaignId) {
        const res = await fetch(`${BASE_URL}/${companyId}/referral-campaigns/${campaignId}/recoverable-budget`, {
            method: 'GET',
            headers: {
                'Authorization': `Bearer ${sessionStorage.getItem('token') || ''}`
            }
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to retrieve recoverable budget');
        }
        return res.json();
    },

    /**
     * Recover unused budget back to company funding account
     */
    async recoverUnusedBudget(companyId, campaignId, payload) {
        const res = await fetch(`${BASE_URL}/${companyId}/referral-campaigns/${campaignId}/budget-recovery`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${sessionStorage.getItem('token') || ''}`
            },
            body: JSON.stringify(payload || {})
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to recover unused budget');
        }
        return res.json();
    },

    /**
     * List historical budget recoveries
     */
    async listRecoveries(companyId, campaignId, page = 0, size = 20) {
        const res = await fetch(`${BASE_URL}/${companyId}/referral-campaigns/${campaignId}/budget-recoveries?page=${page}&size=${size}`, {
            method: 'GET',
            headers: {
                'Authorization': `Bearer ${sessionStorage.getItem('token') || ''}`
            }
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to retrieve recovery history');
        }
        return res.json();
    }
};

