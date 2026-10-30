/**
 * HirrApp External Integrations & Webhooks Adapter
 * Module 34 — Frontend API Migration and Compatibility Layer
 *
 * Integrates with Module 32 endpoints:
 * - /api/v1/webhooks/endpoints
 * - /api/v1/webhooks/deliveries
 * - /api/v1/webhooks/recovery/replay
 * - /api/v1/integrations/catalog
 */

import { httpClient } from '../http-client.js';

export const integrationsAdapter = {
    async getWebhookEndpoints() {
        return await httpClient.get('/api/v1/webhooks/endpoints');
    },

    async createWebhookEndpoint(data) {
        return await httpClient.post('/api/v1/webhooks/endpoints', data, {
            idempotent: false,
            retries: 0
        });
    },

    async updateWebhookEndpoint(endpointId, data) {
        return await httpClient.put(`/api/v1/webhooks/endpoints/${endpointId}`, data);
    },

    async deleteWebhookEndpoint(endpointId) {
        return await httpClient.delete(`/api/v1/webhooks/endpoints/${endpointId}`);
    },

    async getWebhookDeliveries(page = 0, size = 20, status = '') {
        const params = { page, size };
        if (status) params.status = status;
        return await httpClient.get('/api/v1/webhooks/deliveries', { params });
    },

    async replayWebhookDelivery(deliveryId) {
        return await httpClient.post(`/api/v1/webhooks/recovery/replay/${deliveryId}`, {}, {
            idempotent: false,
            retries: 0
        });
    },

    async getIntegrationCatalog() {
        return await httpClient.get('/api/v1/integrations/catalog');
    }
};
