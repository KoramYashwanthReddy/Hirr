/**
 * HirrApp Company Profile & Organization Adapter
 * Module 34 — Frontend API Migration and Compatibility Layer
 */

import { httpClient } from '../http-client.js';

export const companyAdapter = {
    async getCompanyProfile(companyId) {
        return await httpClient.get(`/api/companies/${companyId}`);
    },

    async updateCompanyProfile(companyId, profileData) {
        return await httpClient.put(`/api/companies/${companyId}`, profileData);
    },

    async getVerificationStatus(companyId) {
        return await httpClient.get(`/api/companies/${companyId}/verification`);
    },

    async getDepartments(companyId) {
        return await httpClient.get(`/api/companies/${companyId}/departments`);
    },

    async getTeamMembers(companyId, page = 0, size = 20) {
        return await httpClient.get(`/api/companies/${companyId}/members`, {
            params: { page, size }
        });
    }
};
