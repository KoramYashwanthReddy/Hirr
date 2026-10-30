// ==================================================
// COMPANY OWNER PROFILE MENU API
// Location: company-owner/layout/profile-menu/profile-menu.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const profileMenuApi = {
    /**
     * Reads authenticated user info from storage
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
                    email: user.email || 'owner@company.com',
                    role: user.role || 'COMPANY_OWNER'
                };
            }
        } catch (e) {
            // fallback gracefully
        }
        return {
            name: 'Company Owner',
            initials: 'CO',
            email: 'owner@company.com',
            role: 'COMPANY_OWNER'
        };
    },

    /**
     * Clear auth and redirect to login
     */
    logout() {
        try {
            storage.clearAuth();
        } catch (e) {
            // clear tokens manually if storage method fails
            localStorage.removeItem('hyrr_access_token');
            localStorage.removeItem('auth_token');
            localStorage.removeItem('token');
        }
        window.location.replace('/auth/login/');
    }
};
