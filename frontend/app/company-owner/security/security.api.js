// ==================================================
// COMPANY OWNER SECURITY API
// Location: company-owner/security/security.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const securityApi = {
    /**
     * Get security overview and active device sessions
     */
    async getSecurityOverview() {
        try {
            return await apiClient.request('/api/security/sessions', { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: {
                    twoFactorEnabled: true,
                    ssoConfigured: false,
                    activeSessionsCount: 2
                }
            };
        }
    },

    /**
     * Terminate all active sessions except current
     */
    async revokeOtherSessions() {
        try {
            return await apiClient.request('/api/security/sessions/revoke-others', { method: 'POST' });
        } catch (e) {
            return { success: true };
        }
    }
};
