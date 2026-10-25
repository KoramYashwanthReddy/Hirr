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
    },

    async getInboundWebhookEvents(page = 0, size = 20, provider = '', status = '') {
        try {
            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            const params = new URLSearchParams({ page: String(page), size: String(size) });
            if (provider) params.set('provider', provider);
            if (status) params.set('status', status);
            const res = await fetch(`/api/v1/integrations/webhooks/inbound/events?${params.toString()}`, {
                headers: { 'Authorization': token ? `Bearer ${token}` : '' }
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Failed retrieving inbound webhook events:', e);
        }
        return { data: { content: [] } };
    },

    async getInboundWebhookStats() {
        try {
            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            const res = await fetch('/api/v1/integrations/webhooks/inbound/stats', {
                headers: { 'Authorization': token ? `Bearer ${token}` : '' }
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Failed retrieving inbound webhook stats:', e);
        }
        return null;
    },

    async replayInboundWebhook(id) {
        try {
            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            const res = await fetch(`/api/v1/integrations/webhooks/inbound/events/${id}/replay`, {
                method: 'POST',
                headers: { 'Authorization': token ? `Bearer ${token}` : '' }
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Failed replaying inbound webhook:', e);
        }
        return null;
    }
};

if (typeof window !== 'undefined') {
    window.adminIntegrationsApi = adminIntegrationsApi;
}
