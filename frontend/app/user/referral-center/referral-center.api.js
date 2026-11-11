/**
 * Candidate Referral Center API client (Modules 73, 74 & 75)
 */
export const candidateReferralCenterApi = {
    getAuthHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const headers = { 'Content-Type': 'application/json' };
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        return headers;
    },

    async handleResponse(response) {
        if (!response.ok) {
            const errData = await response.json().catch(() => ({}));
            const error = new Error(errData.message || `HTTP ${response.status}`);
            error.status = response.status;
            throw error;
        }
        const body = await response.json();
        return body.data;
    },

    /**
     * Module 73: Retrieve personalized referral metrics & activity.
     */
    async getCandidateDashboard({ fromDate = null, toDate = null } = {}) {
        const params = new URLSearchParams();
        if (fromDate) params.append('fromDate', fromDate);
        if (toDate) params.append('toDate', toDate);

        const query = params.toString() ? `?${params.toString()}` : '';
        const response = await fetch(`/api/v1/referrals/candidate-center/dashboard${query}`, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });

        return this.handleResponse(response);
    },

    /**
     * Module 74: Browse & Search Active Referral Campaigns.
     */
    async discoverCampaigns({ search = '', companyId = null, page = 0, size = 10 } = {}) {
        const params = new URLSearchParams();
        if (search) params.append('search', search);
        if (companyId) params.append('companyId', companyId);
        params.append('page', page);
        params.append('size', size);

        const response = await fetch(`/api/v1/referrals/candidate-center/campaigns/discover?${params.toString()}`, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });

        return this.handleResponse(response);
    },

    /**
     * Module 74: Create or Idempotently Retrieve Referral Link.
     */
    async createOrGetReferralLink({ campaignId, jobId = null, channelHint = null }) {
        const response = await fetch('/api/v1/referrals/candidate-center/links', {
            method: 'POST',
            headers: this.getAuthHeaders(),
            body: JSON.stringify({ campaignId, jobId, channelHint })
        });

        return this.handleResponse(response);
    },

    /**
     * Module 74: Retrieve Formatted Sharing Drawer Content for Campaign.
     */
    async getSharingDetails(campaignId, jobId = null) {
        const params = new URLSearchParams();
        if (jobId) params.append('jobId', jobId);
        const query = params.toString() ? `?${params.toString()}` : '';

        const response = await fetch(`/api/v1/referrals/candidate-center/campaigns/${campaignId}/share-details${query}`, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });

        return this.handleResponse(response);
    },

    /**
     * Module 75: Retrieve Referral Progress Summary Metrics.
     */
    async getProgressSummary() {
        const response = await fetch('/api/v1/referrals/candidate-center/progress/summary', {
            method: 'GET',
            headers: this.getAuthHeaders()
        });

        return this.handleResponse(response);
    },

    /**
     * Module 75: Retrieve Paginated Referral Progress List.
     */
    async getReferralProgressList({ stage = 'ALL', page = 0, size = 10 } = {}) {
        const params = new URLSearchParams();
        if (stage && stage !== 'ALL') params.append('stage', stage);
        params.append('page', page);
        params.append('size', size);

        const response = await fetch(`/api/v1/referrals/candidate-center/progress?${params.toString()}`, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });

        return this.handleResponse(response);
    },

    /**
     * Module 75: Retrieve Detailed Referral Progression & Milestone Timeline.
     */
    async getReferralProgressDetail(submissionId) {
        const response = await fetch(`/api/v1/referrals/candidate-center/progress/${submissionId}`, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });

        return this.handleResponse(response);
    }
};
