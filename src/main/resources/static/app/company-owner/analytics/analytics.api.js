// ==================================================
// COMPANY OWNER ANALYTICS API
// Location: company-owner/analytics/analytics.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const analyticsApi = {
    /**
     * Get platform analytics overview
     */
    async getOverview() {
        try {
            return await apiClient.request('/api/analytics/overview', { method: 'GET' });
        } catch (e) {
            return null;
        }
    },

    /**
     * Get recruitment funnel data
     */
    async getFunnel() {
        try {
            return await apiClient.request('/api/analytics/funnel', { method: 'GET' });
        } catch (e) {
            return null;
        }
    },

    /**
     * Get application volume trend
     */
    async getTrend(period = '30d') {
        try {
            return await apiClient.request(`/api/analytics/applications/trend?period=${encodeURIComponent(period)}`, { method: 'GET' });
        } catch (e) {
            return null;
        }
    },

    /**
     * Get status distribution
     */
    async getStatus() {
        try {
            return await apiClient.request('/api/analytics/applications/status', { method: 'GET' });
        } catch (e) {
            return null;
        }
    },

    /**
     * Get job titles volume
     */
    async getJobTitles(limit = 10) {
        try {
            return await apiClient.request(`/api/analytics/applications/job-titles?limit=${limit}`, { method: 'GET' });
        } catch (e) {
            return null;
        }
    },

    /**
     * Get interview stage stats
     */
    async getInterviews() {
        try {
            return await apiClient.request('/api/analytics/interviews', { method: 'GET' });
        } catch (e) {
            return null;
        }
    },

    /**
     * Get time-to-stage metrics
     */
    async getTimeToStage() {
        try {
            return await apiClient.request('/api/analytics/time-to-stage', { method: 'GET' });
        } catch (e) {
            return null;
        }
    },

    /**
     * Get company profile health analytics
     */
    async getProfileHealth(companyId) {
        return await apiClient.request(`/api/v1/company/${encodeURIComponent(companyId)}/analytics/profile-health`, { method: 'GET' });
    }
};
