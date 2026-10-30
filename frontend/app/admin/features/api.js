import { apiClient } from '/js/core/api-client.js';

export const adminFeaturesApi = {
    async getFeatures() {
        return await apiClient.request('/api/app/admin/features', { method: 'GET' });
    },

    async getFeatureById(featureId) {
        return await apiClient.request(`/api/app/admin/features/${featureId}`, { method: 'GET' });
    },

    async createFeature(featureData) {
        return await apiClient.request('/api/app/admin/features', {
            method: 'POST',
            body: JSON.stringify(featureData)
        });
    },

    async updateFeature(featureId, featureData) {
        return await apiClient.request(`/api/app/admin/features/${featureId}`, {
            method: 'PUT',
            body: JSON.stringify(featureData)
        });
    },

    async toggleFeatureStatus(featureId, enabled) {
        return await apiClient.request(`/api/app/admin/features/${featureId}/toggle`, {
            method: 'POST',
            body: JSON.stringify({ enabled })
        });
    },

    async deleteFeature(featureId) {
        return await apiClient.request(`/api/app/admin/features/${featureId}`, {
            method: 'DELETE'
        });
    }
};

if (typeof window !== 'undefined') {
    window.adminFeaturesApi = adminFeaturesApi;
}
