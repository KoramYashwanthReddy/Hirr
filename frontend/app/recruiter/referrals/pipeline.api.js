/**
 * Referral Pipeline Monitoring API Client (Module 79)
 * Interacts with /api/v1/referrals/pipeline endpoints.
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

export const pipelineApi = {
    /**
     * Retrieves aggregated pipeline metrics for company.
     */
    async getPipelineSummary(companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const res = await fetch(`/api/v1/referrals/pipeline/summary${query}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch pipeline summary (${res.status})`);
        }
        const data = await res.json();
        return data.data;
    },

    /**
     * Lists referred candidates with server-side pagination, filters, and sorting.
     */
    async listPipeline(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.companyId) queryParams.set('companyId', params.companyId);
        if (params.search) queryParams.set('search', params.search);
        if (params.jobId) queryParams.set('jobId', params.jobId);
        if (params.campaignId) queryParams.set('campaignId', params.campaignId);
        if (params.stage && params.stage !== 'ALL') queryParams.set('stage', params.stage);
        if (params.attentionOnly) queryParams.set('attentionOnly', 'true');
        if (params.page !== undefined) queryParams.set('page', params.page);
        if (params.size !== undefined) queryParams.set('size', params.size);
        if (params.sortBy) queryParams.set('sortBy', params.sortBy);
        if (params.direction) queryParams.set('direction', params.direction);

        const res = await fetch(`/api/v1/referrals/pipeline?${queryParams.toString()}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch pipeline list (${res.status})`);
        }
        const data = await res.json();
        return data.data;
    },

    /**
     * Fetches detailed referral submission information including linked application.
     */
    async getPipelineDetail(submissionId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const res = await fetch(`/api/v1/referrals/pipeline/${encodeURIComponent(submissionId)}${query}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch pipeline detail (${res.status})`);
        }
        const data = await res.json();
        return data.data;
    },

    /**
     * Fetches unified chronological timeline for a referral.
     */
    async getPipelineTimeline(submissionId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const res = await fetch(`/api/v1/referrals/pipeline/${encodeURIComponent(submissionId)}/timeline${query}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch pipeline timeline (${res.status})`);
        }
        const data = await res.json();
        return data.data;
    }
};
