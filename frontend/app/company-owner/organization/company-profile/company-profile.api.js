// ==================================================
// COMPANY OWNER ORGANIZATION - COMPANY PROFILE API
// Location: company-owner/organization/company-profile/company-profile.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const companyProfileApi = {
    /**
     * Get authorized authenticated user's canonical company profile
     */
    async getMyProfile() {
        return await apiClient.request('/api/company/my-company', { method: 'GET' });
    },

    /**
     * Get server-validated active company context
     */
    async getActiveContext() {
        try {
            return await apiClient.request('/api/company/active-context', { method: 'GET' });
        } catch (e) {
            return null;
        }
    },

    /**
     * Get company public & organization profile by ID
     */
    async getProfile(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/profile`, { method: 'GET' });
        } catch (e) {
            return null;
        }
    },

    /**
     * Update company organization profile details
     */
    async updateProfile(companyId, profileData) {
        return await apiClient.request(`/api/company/${companyId}/profile`, {
            method: 'PUT',
            body: profileData
        });
    },

    /**
     * Upload company logo image
     */
    async uploadLogo(companyId, file) {
        const formData = new FormData();
        formData.append('file', file);
        return await apiClient.request(`/api/company/${companyId}/branding/logo`, {
            method: 'POST',
            body: formData
        });
    },

    /**
     * Delete company logo
     */
    async deleteLogo(companyId) {
        return await apiClient.request(`/api/company/${companyId}/branding/logo`, {
            method: 'DELETE'
        });
    },

    /**
     * Upload company cover banner image
     */
    async uploadBanner(companyId, file) {
        const formData = new FormData();
        formData.append('file', file);
        return await apiClient.request(`/api/company/${companyId}/branding/banner`, {
            method: 'POST',
            body: formData
        });
    },

    /**
     * Delete company cover banner
     */
    async deleteBanner(companyId) {
        return await apiClient.request(`/api/company/${companyId}/branding/banner`, {
            method: 'DELETE'
        });
    },

    /**
     * Update company branding palette, tagline, and official social links
     */
    async updateBranding(companyId, brandingData) {
        return await apiClient.request(`/api/company/${companyId}/branding`, {
            method: 'PUT',
            body: brandingData
        });
    },

    /**
     * Get company media gallery assets
     */
    async getMedia(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/media`, { method: 'GET' });
        } catch (e) {
            return { data: [] };
        }
    },

    /**
     * Upload company media photo to gallery
     */
    async uploadMedia(companyId, file, title, caption) {
        const formData = new FormData();
        formData.append('file', file);
        formData.append('title', title);
        if (caption) {
            formData.append('caption', caption);
        }
        return await apiClient.request(`/api/company/${companyId}/media`, {
            method: 'POST',
            body: formData
        });
    },

    /**
     * Delete company media gallery item
     */
    async deleteMedia(companyId, mediaId) {
        return await apiClient.request(`/api/company/${companyId}/media/${mediaId}`, {
            method: 'DELETE'
        });
    }
};
