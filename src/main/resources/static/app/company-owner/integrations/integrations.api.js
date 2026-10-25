// ==================================================
// COMPANY OWNER INTEGRATIONS API
// Location: company-owner/integrations/integrations.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const integrationsApi = {
    /**
     * Get integration catalog of available external connectors
     */
    async getCatalog() {
        return await apiClient.request('/api/v1/integrations/catalog', { method: 'GET' });
    },

    /**
     * Get configured integration instances for the current tenant
     */
    async getInstances() {
        return await apiClient.request('/api/v1/integrations/instances', { method: 'GET' });
    },

    /**
     * Get details of a specific integration instance
     */
    async getInstance(instanceId) {
        return await apiClient.request(`/api/v1/integrations/instances/${instanceId}`, { method: 'GET' });
    },

    /**
     * Create/Configure a new integration instance
     */
    async createInstance(payload) {
        return await apiClient.request('/api/v1/integrations/instances', {
            method: 'POST',
            body: payload
        });
    },

    /**
     * Transition lifecycle state of an integration instance
     */
    async transitionStatus(instanceId, targetStatus) {
        return await apiClient.request(`/api/v1/integrations/instances/${instanceId}/status`, {
            method: 'POST',
            body: { targetStatus }
        });
    },

    /**
     * Test connection credentials against external provider API
     */
    async testConnection(providerId, configData) {
        return await apiClient.request(`/api/v1/integrations/adapters/${providerId}/test-connection`, {
            method: 'POST',
            body: configData
        });
    },

    /**
     * Outbound Webhook Subscriptions
     */
    async getWebhooks() {
        return await apiClient.request('/api/webhooks', { method: 'GET' });
    },

    async getWebhookEvents() {
        return await apiClient.request('/api/webhooks/events', { method: 'GET' });
    },

    async createWebhook(payload) {
        return await apiClient.request('/api/webhooks', {
            method: 'POST',
            body: payload
        });
    },

    async rotateWebhookSecret(webhookId) {
        return await apiClient.request(`/api/webhooks/${webhookId}/rotate-secret`, {
            method: 'POST'
        });
    },

    async deleteWebhook(webhookId) {
        return await apiClient.request(`/api/webhooks/${webhookId}`, {
            method: 'DELETE'
        });
    },

    /**
     * Webhook Dead-Letter & Failure Recovery
     */
    async getDeadLetters() {
        return await apiClient.request('/api/webhooks/recovery/dead-letters', { method: 'GET' });
    },

    async replayDeadLetter(deadLetterId) {
        return await apiClient.request(`/api/webhooks/recovery/dead-letters/${deadLetterId}/replay`, {
            method: 'POST'
        });
    },

    /**
     * ATS Data Synchronization Runs
     */
    async getSyncRuns(instanceId) {
        return await apiClient.request(`/api/v1/integrations/instances/${instanceId}/sync-runs`, { method: 'GET' });
    },

    async triggerSync(instanceId, syncType = 'INCREMENTAL') {
        return await apiClient.request(`/api/v1/integrations/instances/${instanceId}/sync-runs`, {
            method: 'POST',
            body: { syncType }
        });
    }
};
