// ============================================================
// COMPANY ADMIN PROFILE API SERVICE
// Connects to canonical company endpoints for authorized Company Admin
// ============================================================

import { apiClient } from '/js/core/api-client.js';

export const profileApi = {
    /**
     * Resolves the authoritative active company ID for the authenticated admin
     */
    async getCompanyId() {
        try {
            const contextRes = await apiClient.request('/api/company/active-context', { method: 'GET' });
            if (contextRes && contextRes.data && contextRes.data.hasEligibleMemberships && contextRes.data.companyId) {
                return contextRes.data.companyId;
            }
        } catch (e) {
            console.warn('Failed to resolve active company context:', e);
        }

        try {
            const myCompanyRes = await apiClient.request('/api/company/my-company', { method: 'GET' });
            if (myCompanyRes && myCompanyRes.data && myCompanyRes.data.companyId) {
                return myCompanyRes.data.companyId;
            }
        } catch (e) {
            console.warn('Failed to resolve company from my-company endpoint:', e);
        }

        try {
            const res = await apiClient.request('/api/company/my-memberships', { method: 'GET' });
            if (res && res.data && Array.isArray(res.data) && res.data.length > 0) {
                const current = res.data.find(m => m.isCurrentContext) || res.data.find(m => m.isEligibleForWorkspace) || res.data[0];
                if (current && current.companyId) return current.companyId;
            }
        } catch (e) {
            console.warn('Failed to resolve companyId from memberships:', e);
        }

        return null;
    },

    /**
     * Retrieves the authoritative canonical company profile
     */
    async getProfile() {
        try {
            const myRes = await apiClient.request('/api/company/my-company', { method: 'GET' });
            if (myRes && myRes.data) return myRes.data;
        } catch (e) {
            console.warn('Direct my-company fetch failed, trying by resolved companyId:', e);
        }

        const companyId = await this.getCompanyId();
        if (!companyId) {
            throw new Error('No active company membership found for the authenticated user');
        }

        const res = await apiClient.request(`/api/company/${companyId}/canonical-profile`, { method: 'GET' });
        return res && res.data ? res.data : res;
    },

    /**
     * Persists permitted canonical company profile updates
     */
    async saveProfile(data) {
        const companyId = data.companyId || await this.getCompanyId();
        if (!companyId) {
            throw new Error('Cannot update company profile: active company context could not be resolved');
        }

        return await apiClient.request(`/api/company/${companyId}/canonical-profile`, {
            method: 'PUT',
            body: data
        });
    }
};

