/**
 * Company Referral Budget, Bounty & Campaign Analytics API Client (Module 80)
 * Interacts with /api/v1/referrals/budget-analytics endpoints.
 */

function getAuthHeaders() {
    let token = '';
    if (typeof localStorage !== 'undefined') {
        token = localStorage.getItem('hyrr_access_token') ||
                localStorage.getItem('auth_token') ||
                localStorage.getItem('token') || '';
    }
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const budgetAnalyticsApi = {
    /**
     * Retrieves company-level referral credit budget and reward liability overview.
     */
    async getBudgetOverview(companyId, currency = 'USD') {
        const queryParams = new URLSearchParams();
        if (companyId) queryParams.set('companyId', companyId);
        if (currency) queryParams.set('currency', currency);

        const res = await fetch(`/api/v1/referrals/budget-analytics/overview?${queryParams.toString()}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch budget overview (${res.status})`);
        }
        const data = await res.json();
        return data.data;
    },

    async getCompanyBudgetOverview(companyId, currency = 'USD') {
        return this.getBudgetOverview(companyId, currency);
    },

    /**
     * Lists campaign performance, recruitment funnel, and budget metrics.
     */
    async listCampaignsPerformance(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.companyId) queryParams.set('companyId', params.companyId);
        if (params.search) queryParams.set('search', params.search);
        if (params.status && params.status !== 'ALL') queryParams.set('status', params.status);
        if (params.startDate) queryParams.set('startDate', params.startDate);
        if (params.endDate) queryParams.set('endDate', params.endDate);
        if (params.page !== undefined) queryParams.set('page', params.page);
        if (params.size !== undefined) queryParams.set('size', params.size);
        if (params.sortBy) queryParams.set('sortBy', params.sortBy);
        if (params.direction) queryParams.set('direction', params.direction);

        const res = await fetch(`/api/v1/referrals/budget-analytics/campaigns?${queryParams.toString()}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch campaigns performance (${res.status})`);
        }
        const data = await res.json();
        return data.data;
    },

    /**
     * Retrieves detailed performance metrics for a specific campaign.
     */
    async getCampaignPerformance(campaignId, companyId, startDate, endDate) {
        const queryParams = new URLSearchParams();
        if (companyId) queryParams.set('companyId', companyId);
        if (startDate) queryParams.set('startDate', startDate);
        if (endDate) queryParams.set('endDate', endDate);

        const query = queryParams.toString() ? `?${queryParams.toString()}` : '';
        const res = await fetch(`/api/v1/referrals/budget-analytics/campaigns/${encodeURIComponent(campaignId)}${query}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch campaign performance (${res.status})`);
        }
        const data = await res.json();
        return data.data;
    },

    /**
     * Retrieves allocation history for a campaign.
     */
    async getCampaignAllocations(campaignId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const res = await fetch(`/api/v1/referrals/budget-analytics/campaigns/${encodeURIComponent(campaignId)}/allocations${query}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch campaign allocations (${res.status})`);
        }
        const data = await res.json();
        return data.data;
    },

    /**
     * Allocates or increases budget for a campaign.
     */
    async allocateCampaignBudget(campaignId, companyId, allocationData) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const res = await fetch(`/api/v1/referrals/budget-analytics/campaigns/${encodeURIComponent(campaignId)}/allocate${query}`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(allocationData)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to allocate campaign budget (${res.status})`);
        }
        const data = await res.json();
        return data.data;
    },

    /**
     * Updates default credit reward and bounty config for an active/draft campaign before referrals are attributed.
     */
    async updateRewardConfig(campaignId, companyId, configData) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const res = await fetch(`/api/v1/referrals/budget-analytics/campaigns/${encodeURIComponent(campaignId)}/reward-config${query}`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(configData)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update reward configuration (${res.status})`);
        }
        const data = await res.json();
        return data.data;
    },

    async updateCampaignRewardConfig(campaignId, companyId, configData) {
        return this.updateRewardConfig(campaignId, companyId, configData);
    },

    /**
     * Compares selected campaigns side-by-side.
     */
    async compareCampaigns(companyId, campaignIds = []) {
        const queryParams = new URLSearchParams();
        if (companyId) queryParams.set('companyId', companyId);
        if (campaignIds && campaignIds.length > 0) {
            queryParams.set('campaignIds', campaignIds.join(','));
        }

        const query = queryParams.toString() ? `?${queryParams.toString()}` : '';
        const res = await fetch(`/api/v1/referrals/budget-analytics/comparison${query}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to compare campaigns (${res.status})`);
        }
        const data = await res.json();
        return data.data;
    }
};
