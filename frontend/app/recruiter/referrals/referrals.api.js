import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

/**
 * API client module for Module 78:
 * Recruiter Referral Workspace & Campaign Management UI.
 */
export const recruiterReferralsApi = {

    getActiveCompanyId() {
        return (window.storage ? window.storage.getActiveCompanyId() : null)
            || storage.getActiveCompanyId()
            || localStorage.getItem('current_company_id')
            || localStorage.getItem('active_company_id')
            || localStorage.getItem('company_id')
            || null;
    },

    appendCompanyId(url, companyId) {
        const activeId = companyId || this.getActiveCompanyId();
        if (!activeId) return url;
        const separator = url.includes('?') ? '&' : '?';
        return `${url}${separator}companyId=${encodeURIComponent(activeId)}`;
    },

    async getWorkspaceSummary(companyId) {
        const url = this.appendCompanyId('/api/v1/referrals/campaigns/workspace-summary', companyId);
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || null;
    },

    async listCampaigns(params = {}, companyId) {
        const activeId = companyId || this.getActiveCompanyId();
        const queryParams = new URLSearchParams();
        if (activeId) queryParams.set('companyId', activeId);
        if (params.status && params.status !== 'ALL') queryParams.set('status', params.status);
        if (params.search) queryParams.set('search', params.search.trim());
        if (params.jobId) queryParams.set('jobId', params.jobId);
        if (params.page !== undefined) queryParams.set('page', params.page);
        if (params.size !== undefined) queryParams.set('size', params.size);
        if (params.sortBy) queryParams.set('sortBy', params.sortBy);
        if (params.direction) queryParams.set('direction', params.direction);

        const qs = queryParams.toString();
        const url = `/api/v1/referrals/campaigns${qs ? '?' + qs : ''}`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || { content: [], totalElements: 0, totalPages: 1 };
    },

    async getCampaignById(campaignId, companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}`, companyId);
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || null;
    },

    async createCampaign(data, companyId) {
        const url = this.appendCompanyId('/api/v1/referrals/campaigns', companyId);
        const res = await apiClient.request(url, {
            method: 'POST',
            body: data
        });
        return res?.data || null;
    },

    async updateCampaign(campaignId, data, companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}`, companyId);
        const res = await apiClient.request(url, {
            method: 'PUT',
            body: data
        });
        return res?.data || null;
    },

    async evaluateActivationReadiness(campaignId, companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/activation-readiness`, companyId);
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || null;
    },

    async getCampaignParticipation(campaignId, companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/participation`, companyId);
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || null;
    },

    async getCampaignLifecycleHistory(campaignId, page = 0, size = 15, companyId) {
        let url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/history`, companyId);
        const separator = url.includes('?') ? '&' : '?';
        url = `${url}${separator}page=${page}&size=${size}`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || { content: [], totalElements: 0, totalPages: 1 };
    },

    async activateCampaign(campaignId, companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/activate`, companyId);
        const res = await apiClient.request(url, { method: 'POST' });
        return res?.data || null;
    },

    async scheduleCampaign(campaignId, scheduledStartDate, scheduledEndDate, companyId) {
        let url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/schedule`, companyId);
        const separator = url.includes('?') ? '&' : '?';
        url = `${url}${separator}scheduledStartDate=${encodeURIComponent(scheduledStartDate)}`;
        if (scheduledEndDate) {
            url += `&scheduledEndDate=${encodeURIComponent(scheduledEndDate)}`;
        }
        const res = await apiClient.request(url, { method: 'POST' });
        return res?.data || null;
    },

    async pauseCampaign(campaignId, reason, companyId) {
        let url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/pause`, companyId);
        if (reason) {
            const separator = url.includes('?') ? '&' : '?';
            url += `${separator}reason=${encodeURIComponent(reason)}`;
        }
        const res = await apiClient.request(url, { method: 'POST' });
        return res?.data || null;
    },

    async resumeCampaign(campaignId, companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/resume`, companyId);
        const res = await apiClient.request(url, { method: 'POST' });
        return res?.data || null;
    },

    async closeCampaign(campaignId, reason, companyId) {
        let url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/close`, companyId);
        if (reason) {
            const separator = url.includes('?') ? '&' : '?';
            url += `${separator}reason=${encodeURIComponent(reason)}`;
        }
        const res = await apiClient.request(url, { method: 'POST' });
        return res?.data || null;
    },

    async cancelCampaign(campaignId, reason, companyId) {
        let url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/cancel`, companyId);
        const separator = url.includes('?') ? '&' : '?';
        url += `${separator}reason=${encodeURIComponent(reason || 'Cancelled by recruiter')}`;
        const res = await apiClient.request(url, { method: 'POST' });
        return res?.data || null;
    },

    async archiveCampaign(campaignId, companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/archive`, companyId);
        const res = await apiClient.request(url, { method: 'POST' });
        return res?.data || null;
    },

    // Job Association Endpoints (Module 11)
    async getAssociatedJobs(campaignId, status, companyId) {
        let url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/jobs`, companyId);
        if (status) {
            const separator = url.includes('?') ? '&' : '?';
            url += `${separator}status=${encodeURIComponent(status)}`;
        }
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || [];
    },

    async associateJob(campaignId, jobId, displayPriority = 0, customNotes = '', companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/jobs`, companyId);
        const res = await apiClient.request(url, {
            method: 'POST',
            body: { jobId, displayPriority, customNotes }
        });
        return res?.data || null;
    },

    async removeJobAssociation(campaignId, jobId, companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/jobs/${jobId}`, companyId);
        const res = await apiClient.request(url, { method: 'DELETE' });
        return res?.data || null;
    },

    async searchAvailableJobs(campaignId, query = '', page = 0, size = 15, companyId) {
        let url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/available-jobs`, companyId);
        const separator = url.includes('?') ? '&' : '?';
        url += `${separator}query=${encodeURIComponent(query)}&page=${page}&size=${size}`;
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || { content: [], totalElements: 0, totalPages: 1 };
    },

    // Referral Tokens & Link Distribution Endpoints (Module 13 & 15)
    async getCampaignTokens(campaignId, companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/tokens`, companyId);
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || [];
    },

    async generateCampaignToken(campaignId, payload = {}, companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/campaigns/${campaignId}/tokens`, companyId);
        const res = await apiClient.request(url, {
            method: 'POST',
            body: {
                jobId: payload.jobId || null,
                reuseExistingActive: payload.reuseExistingActive !== false,
                notes: payload.notes || 'Generated from Recruiter Workspace'
            }
        });
        return res?.data || null;
    },

    async revokeToken(tokenId, reason = 'Revoked by recruiter', companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/tokens/${tokenId}/revoke`, companyId);
        const res = await apiClient.request(url, {
            method: 'POST',
            body: { reason }
        });
        return res?.data || null;
    },

    async getSharingPayload(tokenId, companyId) {
        const url = this.appendCompanyId(`/api/v1/referrals/tokens/${tokenId}/sharing-payload`, companyId);
        const res = await apiClient.request(url, { method: 'GET' });
        return res?.data || null;
    }
};

