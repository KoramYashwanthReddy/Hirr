// HirrApp Module 94: External Integrations, Webhooks & Contract Governance API Client
const API_BASE = '/api/v1/support/integrations';

class ExternalIntegrationsApi {
    static async request(path, options = {}) {
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(options.headers || {})
        };
        const response = await fetch(`${API_BASE}${path}`, {
            ...options,
            headers
        });
        if (!response.ok) {
            let errorMsg = `HTTP Error ${response.status}`;
            try {
                const errData = await response.json();
                errorMsg = errData.message || errData.error || errorMsg;
            } catch (e) {}
            throw new Error(errorMsg);
        }
        if (response.status === 204) return null;
        return response.json();
    }

    static async getDashboard(tenantId) {
        const query = tenantId ? `?tenantId=${tenantId}` : '';
        return this.request(`/dashboard${query}`);
    }

    static async getIntegrations(params = {}) {
        const search = new URLSearchParams();
        if (params.tenantId) search.append('tenantId', params.tenantId);
        if (params.status) search.append('status', params.status);
        if (params.page !== undefined) search.append('page', params.page);
        if (params.size !== undefined) search.append('size', params.size);
        const query = search.toString() ? `?${search.toString()}` : '';
        return this.request(query);
    }

    static async getIntegrationById(id) {
        return this.request(`/${id}`);
    }

    static async createIntegration(data) {
        return this.request('', {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async updateIntegration(id, data) {
        return this.request(`/${id}`, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
    }

    static async rotateSecret(id) {
        return this.request(`/${id}/rotate-secret`, {
            method: 'POST'
        });
    }

    static async revokeIntegration(id, reason = 'Manual administrative revocation') {
        return this.request(`/${id}/revoke?reason=${encodeURIComponent(reason)}`, {
            method: 'POST'
        });
    }

    static async getSubscriptions(integrationId) {
        return this.request(`/${integrationId}/subscriptions`);
    }

    static async getSubscriptionById(subscriptionId) {
        return this.request(`/subscriptions/${subscriptionId}`);
    }

    static async createSubscription(integrationId, data) {
        return this.request(`/${integrationId}/subscriptions`, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async updateSubscription(subscriptionId, data) {
        return this.request(`/subscriptions/${subscriptionId}`, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
    }

    static async pauseSubscription(subscriptionId, reason) {
        const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        return this.request(`/subscriptions/${subscriptionId}/pause${query}`, {
            method: 'POST'
        });
    }

    static async resumeSubscription(subscriptionId) {
        return this.request(`/subscriptions/${subscriptionId}/resume`, {
            method: 'POST'
        });
    }

    static async deleteSubscription(subscriptionId) {
        return this.request(`/subscriptions/${subscriptionId}`, {
            method: 'DELETE'
        });
    }

    static async getDeliveries(params = {}) {
        const search = new URLSearchParams();
        if (params.integrationId) search.append('integrationId', params.integrationId);
        if (params.eventType) search.append('eventType', params.eventType);
        if (params.status) search.append('status', params.status);
        if (params.page !== undefined) search.append('page', params.page);
        if (params.size !== undefined) search.append('size', params.size);
        const query = search.toString() ? `?${search.toString()}` : '';
        return this.request(`/deliveries${query}`);
    }

    static async getDeliveryById(deliveryId) {
        return this.request(`/deliveries/${deliveryId}`);
    }

    static async replayDelivery(deliveryId, reason = 'Manual replay requested') {
        return this.request(`/deliveries/${deliveryId}/replay`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        });
    }

    static async getEventContracts() {
        return this.request('/contracts');
    }

    static async previewPayload(data) {
        return this.request('/contracts/preview', {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async getInboundRecords(integrationId, params = {}) {
        const search = new URLSearchParams();
        if (params.page !== undefined) search.append('page', params.page);
        if (params.size !== undefined) search.append('size', params.size);
        const query = search.toString() ? `?${search.toString()}` : '';
        return this.request(`/${integrationId}/inbound-records${query}`);
    }
}

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { ExternalIntegrationsApi };
}

