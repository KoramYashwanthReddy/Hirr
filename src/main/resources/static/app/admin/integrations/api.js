/* ==========================================================================
   INTEGRATIONS VIEW REST API CLIENT (.it-*)
   ========================================================================== */

export const adminIntegrationsApi = {
    async getIntegrations() {
        try {
            const res = await fetch('/api/app/admin/integrations');
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable, using local integrations data:', e);
        }
        return null;
    },

    async connectIntegration(id) {
        try {
            const res = await fetch(`/api/app/admin/integrations/${id}/connect`, { method: 'POST' });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable:', e);
        }
        return { success: true };
    },

    async disconnectIntegration(id) {
        try {
            const res = await fetch(`/api/app/admin/integrations/${id}/disconnect`, { method: 'POST' });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable:', e);
        }
        return { success: true };
    },

    async getApiKeys() {
        try {
            const res = await fetch('/api/app/admin/integrations/api-keys');
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable:', e);
        }
        return [];
    }
};

if (typeof window !== 'undefined') {
    window.adminIntegrationsApi = adminIntegrationsApi;
}
