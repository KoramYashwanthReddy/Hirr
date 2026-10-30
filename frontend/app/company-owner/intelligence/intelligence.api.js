// ==================================================
// COMPANY OWNER & ADMIN HIRING INTELLIGENCE API (MODULE 35)
// Location: company-owner/intelligence/intelligence.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const intelligenceApi = {
    /**
     * Resolves authenticated user memberships to determine company context and authorized role
     */
    async getMyMemberships() {
        try {
            return await apiClient.request('/api/company/my-memberships', { method: 'GET' });
        } catch (error) {
            console.warn('Unable to load company memberships:', error);
            return null;
        }
    },

    /**
     * Retrieves composite hiring intelligence telemetry for Company Owner and Company Admin (Module 35)
     */
    async getCompanyIntelligence(companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        try {
            return await apiClient.request(`/api/v1/recommendations/unified/company/intelligence${query}`, { method: 'GET' });
        } catch (error) {
            console.error('Failed to load company hiring intelligence:', error);
            throw error;
        }
    },

    /**
     * Retrieves recommendation performance analytics for company's job postings
     */
    async getRecommendationMetrics(companyId, timeWindow = 'LAST_30_DAYS') {
        if (!companyId) return null;
        try {
            return await apiClient.request(`/api/v1/recommendations/analytics/company/${companyId}?timeWindow=${encodeURIComponent(timeWindow)}`, { method: 'GET' });
        } catch (error) {
            console.warn('Unable to load recommendation performance metrics:', error);
            return null;
        }
    },

    /**
     * Retrieves discovery context (company active job requisitions and departments)
     */
    async getDiscoveryContext() {
        try {
            return await apiClient.request('/api/v1/recommendations/candidates/context', { method: 'GET' });
        } catch (error) {
            console.warn('Unable to load discovery context:', error);
            return null;
        }
    },

    /**
     * Retrieves candidate recommendations matching search criteria and requisition filters
     */
    async getCandidateRecommendations(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.jobId) queryParams.append('jobId', params.jobId);
        if (params.query) queryParams.append('query', params.query);
        if (params.minExperience != null) queryParams.append('minExperience', params.minExperience);
        if (params.maxExperience != null) queryParams.append('maxExperience', params.maxExperience);
        if (params.minScore != null) queryParams.append('minScore', params.minScore);
        if (params.location) queryParams.append('location', params.location);
        if (params.sortBy) queryParams.append('sortBy', params.sortBy);
        if (params.sortDirection) queryParams.append('sortDirection', params.sortDirection);
        if (params.page != null) queryParams.append('page', params.page);
        if (params.size != null) queryParams.append('size', params.size);

        if (Array.isArray(params.skills)) {
            params.skills.forEach(s => queryParams.append('skills', s));
        }

        const endpoint = `/api/v1/recommendations/candidates?${queryParams.toString()}`;
        return await apiClient.request(endpoint, { method: 'GET' });
    },

    /**
     * Retrieves job-anchored candidate matching
     */
    async getJobMatches(jobId) {
        if (!jobId) return null;
        try {
            return await apiClient.request(`/api/v1/recommendations/match/jobs/${jobId}/candidates`, { method: 'GET' });
        } catch (error) {
            console.warn(`Unable to load job matches for job #${jobId}:`, error);
            return null;
        }
    },

    /**
     * Shortlists / bookmarks a recommended candidate
     */
    async saveCandidate(candidateId) {
        return await apiClient.request(`/api/v1/recommendations/candidates/${candidateId}/save`, { method: 'POST' });
    },

    /**
     * Removes candidate from shortlist
     */
    async unsaveCandidate(candidateId) {
        return await apiClient.request(`/api/v1/recommendations/candidates/${candidateId}/save`, { method: 'DELETE' });
    },

    /**
     * Dismisses a candidate recommendation
     */
    async dismissCandidate(candidateId, reason = 'NOT_RELEVANT') {
        return await apiClient.request(`/api/v1/recommendations/candidates/${candidateId}/dismiss`, {
            method: 'POST',
            body: { reason, notes: 'Dismissed from Company Hiring Intelligence' }
        });
    },

    /**
     * Dismisses a hiring action recommendation
     */
    async dismissHiringAction(actionId, reason = 'RESOLVED') {
        const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        return await apiClient.request(`/api/v1/recommendations/hiring-actions/${actionId}/dismiss${query}`, { method: 'POST' });
    },

    /**
     * Retrieves cached user details from local storage
     */
    getCurrentUser() {
        try {
            const user = storage.getUser();
            return typeof user === 'string' ? JSON.parse(user) : user;
        } catch (e) {
            return { name: 'Company Leader', role: 'COMPANY_OWNER' };
        }
    }
};
