// ==================================================
// COMPANY OWNER TOPBAR API
// Location: company-owner/layout/topbar/topbar.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const topbarApi = {
    /**
     * Reads current user from storage
     */
    getUserFromStorage() {
        try {
            const userStr = storage.getUser();
            if (userStr) {
                const user = typeof userStr === 'string' ? JSON.parse(userStr) : userStr;
                const name = user.fullName || user.name || 'Company Owner';
                const initials = name
                    .split(' ')
                    .map(part => part[0])
                    .join('')
                    .substring(0, 2)
                    .toUpperCase() || 'CO';
                return {
                    name,
                    initials,
                    email: user.email || '',
                    role: user.role || 'COMPANY_OWNER'
                };
            }
        } catch (e) {
            // fallback gracefully
        }
        return {
            name: 'Company Owner',
            initials: 'CO',
            email: '',
            role: 'COMPANY_OWNER'
        };
    },

    /**
     * Query search suggestions when global search backend endpoint is enabled
     */
    async searchSuggestions(query, scope = 'all') {
        // Placeholder for future backend global search integration:
        // return await apiClient.request(`/api/search?q=${encodeURIComponent(query)}&scope=${scope}`, { method: 'GET' });
        return { success: true, data: [] };
    }
};
