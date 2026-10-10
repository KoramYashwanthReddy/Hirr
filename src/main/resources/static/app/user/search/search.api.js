import { apiClient } from '/js/core/api-client.js';

export const searchApi = {
    async search(params = {}) {
        const queryParams = new URLSearchParams();
        Object.keys(params).forEach(key => {
            if (params[key] !== null && params[key] !== undefined && params[key] !== '') {
                queryParams.append(key, params[key]);
            }
        });
        const url = `/api/v1/search?${queryParams.toString()}`;
        return await apiClient.request(url);
    },

    async getSuggestions(query) {
        return await apiClient.request(`/api/v1/search/suggestions?q=${encodeURIComponent(query || '')}`);
    },

    async getRecentSearches() {
        return await apiClient.request('/api/v1/search/recent');
    },

    async saveRecentSearch(query, category = 'ALL') {
        return await apiClient.request('/api/v1/search/recent', {
            method: 'POST',
            body: { query, category }
        });
    },

    async clearRecentSearches() {
        return await apiClient.request('/api/v1/search/recent', {
            method: 'DELETE'
        });
    }
};
