/**
 * Integration Platform Core API Client (Module 02)
 * Connects directly to backend endpoints under /api/v1/integrations/
 */
export const IntegrationCoreApi = {
    getBaseUrl() {
        return window.location.origin;
    },

    getAuthToken() {
        return localStorage.getItem('hyrr_access_token') ||
               localStorage.getItem('auth_token') ||
               localStorage.getItem('token') ||
               localStorage.getItem('careertrack_token') || '';
    },

    getHeaders() {
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        };
        const token = this.getAuthToken();
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        return headers;
    },

    async request(endpoint, options = {}) {
        const url = `${this.getBaseUrl()}${endpoint}`;
        const config = {
            ...options,
            headers: {
                ...this.getHeaders(),
                ...(options.headers || {})
            }
        };

        const response = await fetch(url, config);

        if (response.status === 401) {
            window.location.replace('/auth/login/');
            throw new Error('Authentication required');
        }

        const data = await response.json().catch(() => null);

        if (!response.ok) {
            const errorMsg = data?.message || `Request failed with status ${response.status}`;
            const err = new Error(errorMsg);
            err.status = response.status;
            err.data = data;
            throw err;
        }

        return data?.data ?? data;
    },

    // 1. Providers Catalog & Registry (Module 05)
    async listProviders(filters = {}) {
        const params = new URLSearchParams();
        if (filters.category) params.append('category', filters.category);
        if (filters.scope) params.append('scope', filters.scope);
        const query = params.toString() ? `?${params.toString()}` : '';
        return this.request(`/api/v1/integrations/providers${query}`);
    },

    async getProvider(providerId) {
        return this.request(`/api/v1/integrations/providers/${encodeURIComponent(providerId)}`);
    },

    async getCatalog(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.search) queryParams.append('search', params.search);
        if (params.category) queryParams.append('category', params.category);
        if (params.providerType) queryParams.append('providerType', params.providerType);
        if (params.lifecycleStatus) queryParams.append('lifecycleStatus', params.lifecycleStatus);
        if (params.authenticationMethod) queryParams.append('authenticationMethod', params.authenticationMethod);
        if (params.capability) queryParams.append('capability', params.capability);
        if (params.supportedScope) queryParams.append('supportedScope', params.supportedScope);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        if (params.sortBy) queryParams.append('sortBy', params.sortBy);
        if (params.sortDir) queryParams.append('sortDir', params.sortDir);

        const query = queryParams.toString() ? `?${queryParams.toString()}` : '';
        return this.request(`/api/v1/integrations/catalog${query}`);
    },

    async getCatalogProviderDetails(providerKey) {
        return this.request(`/api/v1/integrations/catalog/${encodeURIComponent(providerKey)}`);
    },

    async getCatalogCategories() {
        return this.request('/api/v1/integrations/catalog/categories');
    },

    async createCatalogProvider(payload) {
        return this.request('/api/v1/integrations/catalog', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async updateCatalogProvider(providerKey, payload) {
        return this.request(`/api/v1/integrations/catalog/${encodeURIComponent(providerKey)}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async changeProviderLifecycle(providerKey, payload) {
        return this.request(`/api/v1/integrations/catalog/${encodeURIComponent(providerKey)}/status`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    // 2. Integration Instances
    async listInstances(filters = {}) {
        const params = new URLSearchParams();
        if (filters.scope) params.append('scope', filters.scope);
        if (filters.companyId) params.append('companyId', filters.companyId);
        if (filters.providerId) params.append('providerId', filters.providerId);
        if (filters.status) params.append('status', filters.status);
        const query = params.toString() ? `?${params.toString()}` : '';
        return this.request(`/api/v1/integrations/instances${query}`);
    },

    async getInstance(id) {
        return this.request(`/api/v1/integrations/instances/${id}`);
    },

    async createInstance(payload) {
        return this.request('/api/v1/integrations/instances', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async updateInstance(id, payload) {
        return this.request(`/api/v1/integrations/instances/${id}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async changeStatus(id, targetStatus, reason) {
        return this.request(`/api/v1/integrations/instances/${id}/status`, {
            method: 'POST',
            body: JSON.stringify({ targetStatus, reason })
        });
    },

    async deleteInstance(id) {
        return this.request(`/api/v1/integrations/instances/${id}`, {
            method: 'DELETE'
        });
    },

    async validateInstance(id) {
        return this.request(`/api/v1/integrations/instances/${id}/validate`, {
            method: 'POST'
        });
    },

    async disconnectInstance(id, payload = {}) {
        return this.request(`/api/v1/integrations/instances/${id}/disconnect`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async enableInstance(id) {
        return this.request(`/api/v1/integrations/instances/${id}/enable`, {
            method: 'POST'
        });
    },

    async disableInstance(id, reason = '') {
        const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        return this.request(`/api/v1/integrations/instances/${id}/disable${query}`, {
            method: 'POST'
        });
    },

    async decommissionInstance(id, reason) {
        return this.request(`/api/v1/integrations/instances/${id}/decommission`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        });
    },

    async getInstanceActivity(id) {
        return this.request(`/api/v1/integrations/instances/${id}/activity`);
    },

    // Module 16A: provider-neutral synchronization run lifecycle.
    async createSyncRun(instanceId, operation) {
        return this.request(`/api/v1/integrations/instances/${encodeURIComponent(instanceId)}/sync-runs`, {
            method: 'POST', body: JSON.stringify({ operation })
        });
    },

    async listSyncRuns(instanceId, page = 0, size = 10) {
        return this.request(`/api/v1/integrations/instances/${encodeURIComponent(instanceId)}/sync-runs?page=${page}&size=${size}`);
    },

    async getSyncRun(instanceId, runId) {
        return this.request(`/api/v1/integrations/instances/${encodeURIComponent(instanceId)}/sync-runs/${encodeURIComponent(runId)}`);
    },

    async retrySyncRun(instanceId, runId) {
        return this.request(`/api/v1/integrations/instances/${encodeURIComponent(instanceId)}/sync-runs/${encodeURIComponent(runId)}/retry`, { method: 'POST' });
    },

    async cancelSyncRun(instanceId, runId) {
        return this.request(`/api/v1/integrations/instances/${encodeURIComponent(instanceId)}/sync-runs/${encodeURIComponent(runId)}/cancel`, { method: 'POST' });
    },

    async listImportItems(instanceId, runId, page = 0, size = 25) {
        return this.request(`/api/v1/integrations/instances/${encodeURIComponent(instanceId)}/sync-runs/${encodeURIComponent(runId)}/import-items?page=${page}&size=${size}`);
    },

    async getSlackWorkspace(instanceId) {
        return this.request(`/api/v1/integrations/instances/${encodeURIComponent(instanceId)}/productivity/slack/workspace`);
    },

    async listSlackChannels(instanceId, cursor = '') {
        const query = cursor ? `?cursor=${encodeURIComponent(cursor)}` : '';
        return this.request(`/api/v1/integrations/instances/${encodeURIComponent(instanceId)}/productivity/slack/channels${query}`);
    },

    async runAiScreening(instanceId, prompt) {
        return this.request(`/api/v1/integrations/instances/${encodeURIComponent(instanceId)}/ai/screen`, {
            method: 'POST', body: JSON.stringify({ prompt })
        });
    },

    // Module 15: email and communication delivery history. Responses are deliberately
    // limited to safe delivery metadata by the backend.
    async sendTestEmail(instanceId, recipient) {
        return this.request(`/api/v1/integrations/instances/${instanceId}/deliveries/test-email`, {
            method: 'POST', body: JSON.stringify({ recipient })
        });
    },

    async sendTestMessage(instanceId, channel) {
        return this.request(`/api/v1/integrations/instances/${instanceId}/deliveries/test-message`, {
            method: 'POST', body: JSON.stringify({ channel })
        });
    },

    async getDeliveryHistory(instanceId, page = 0, size = 10) {
        return this.request(`/api/v1/integrations/instances/${instanceId}/deliveries?page=${page}&size=${size}`);
    },

    async getDelivery(instanceId, deliveryId) {
        return this.request(`/api/v1/integrations/instances/${instanceId}/deliveries/${deliveryId}`);
    },

    // 3. Ownership & Tenant Boundaries (Module 03)
    async getOwnership(id) {
        return this.request(`/api/v1/integrations/instances/${id}/ownership`);
    },

    async transferOwnership(id, payload) {
        return this.request(`/api/v1/integrations/instances/${id}/transfer-ownership`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async verifyOwnership(id) {
        return this.request(`/api/v1/integrations/instances/${id}/verify-ownership`, {
            method: 'POST'
        });
    },

    // 4. Universal Add Integration Wizard (Module 06)
    async createWizardSession() {
        return this.request('/api/v1/integrations/wizard/sessions', {
            method: 'POST'
        });
    },

    async getWizardSession(sessionId) {
        return this.request(`/api/v1/integrations/wizard/sessions/${encodeURIComponent(sessionId)}`);
    },

    async selectWizardProvider(sessionId, providerId) {
        return this.request(`/api/v1/integrations/wizard/sessions/${encodeURIComponent(sessionId)}/provider`, {
            method: 'PUT',
            body: JSON.stringify({ providerId })
        });
    },

    async selectWizardScope(sessionId, scope, companyId = null) {
        const payload = { scope };
        if (companyId) payload.companyId = companyId;
        return this.request(`/api/v1/integrations/wizard/sessions/${encodeURIComponent(sessionId)}/scope`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async getWizardRequirements(sessionId) {
        return this.request(`/api/v1/integrations/wizard/sessions/${encodeURIComponent(sessionId)}/requirements`);
    },

    async submitWizardConfiguration(sessionId, configuration, instanceName) {
        return this.request(`/api/v1/integrations/wizard/sessions/${encodeURIComponent(sessionId)}/configuration`, {
            method: 'PUT',
            body: JSON.stringify({ configuration, instanceName })
        });
    },

    async authorizeWizardProvider(sessionId, credentials = null, callbackUrl = null) {
        const payload = {};
        if (credentials) payload.credentials = credentials;
        if (callbackUrl) payload.callbackUrl = callbackUrl;
        return this.request(`/api/v1/integrations/wizard/sessions/${encodeURIComponent(sessionId)}/authorize`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async validateWizardConnection(sessionId) {
        return this.request(`/api/v1/integrations/wizard/sessions/${encodeURIComponent(sessionId)}/validate`, {
            method: 'POST'
        });
    },

    async completeWizardSetup(sessionId, instanceName, confirmed = true) {
        return this.request(`/api/v1/integrations/wizard/sessions/${encodeURIComponent(sessionId)}/complete`, {
            method: 'POST',
            body: JSON.stringify({ instanceName, confirmed })
        });
    },

    async cancelWizardSession(sessionId) {
        return this.request(`/api/v1/integrations/wizard/sessions/${encodeURIComponent(sessionId)}`, {
            method: 'DELETE'
        });
    },

    // 5. Provider Adapter Framework (Module 08)
    async getAdapters() {
        return this.request('/api/v1/integrations/adapters');
    },

    async getAdapterMetadata(providerId) {
        return this.request(`/api/v1/integrations/adapters/${encodeURIComponent(providerId)}`);
    },

    async validateAdapterConfig(providerId, configuration) {
        return this.request(`/api/v1/integrations/adapters/${encodeURIComponent(providerId)}/validate-config`, {
            method: 'POST',
            body: JSON.stringify(configuration)
        });
    },

    async testAdapterConnectivity(providerId, payload = {}) {
        return this.request(`/api/v1/integrations/adapters/${encodeURIComponent(providerId)}/test-connectivity`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    // 6. Secure Credential Vault (Module 09)
    async getCredentialMetadata(instanceId) {
        return this.request(`/api/v1/integrations/instances/${instanceId}/credentials`);
    },

    async storeCredential(instanceId, credentialType, credentials, expiresAt = null) {
        return this.request(`/api/v1/integrations/instances/${instanceId}/credentials`, {
            method: 'POST',
            body: JSON.stringify({ credentialType, credentials, expiresAt })
        });
    },

    async rotateCredential(instanceId, newCredentials, credentialType = null, reason = null) {
        const payload = { newCredentials };
        if (credentialType) payload.credentialType = credentialType;
        if (reason) payload.reason = reason;
        return this.request(`/api/v1/integrations/instances/${instanceId}/credentials/rotate`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async revokeCredential(instanceId, reason = null) {
        return this.request(`/api/v1/integrations/instances/${instanceId}/credentials/revoke`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        });
    },

    async deleteCredential(instanceId) {
        return this.request(`/api/v1/integrations/instances/${instanceId}/credentials`, {
            method: 'DELETE'
        });
    },

    async reEncryptCredential(instanceId) {
        return this.request(`/api/v1/integrations/instances/${instanceId}/credentials/re-encrypt`, {
            method: 'POST'
        });
    },

    // Module 10: OAuth 2.0 & External Account Connections API
    async initiateOAuth(payload) {
        return this.request('/api/v1/integrations/oauth/initiate', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async handleOAuthCallback(payload) {
        return this.request('/api/v1/integrations/oauth/callback', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async getOAuthAccount(instanceId) {
        return this.request(`/api/v1/integrations/oauth/instances/${instanceId}/account`);
    },

    async refreshOAuthTokens(instanceId) {
        return this.request(`/api/v1/integrations/oauth/instances/${instanceId}/refresh`, {
            method: 'POST'
        });
    },

    async reauthorizeOAuth(instanceId) {
        return this.request(`/api/v1/integrations/oauth/instances/${instanceId}/reauthorize`, {
            method: 'POST'
        });
    },

    async disconnectOAuthAccount(instanceId, reason = null) {
        const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        return this.request(`/api/v1/integrations/oauth/instances/${instanceId}/disconnect${query}`, {
            method: 'POST'
        });
    },

    // Module 11: Platform API Key Management
    async createApiKey(payload) {
        return this.request('/api/v1/integrations/api-keys', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async listApiKeys(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.scope) queryParams.append('scope', params.scope);
        if (params.companyId) queryParams.append('companyId', params.companyId);
        if (params.status) queryParams.append('status', params.status);
        if (params.search) queryParams.append('search', params.search);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);

        const qs = queryParams.toString();
        const url = `/api/v1/integrations/api-keys${qs ? '?' + qs : ''}`;
        return this.request(url);
    },

    async getApiKey(id) {
        return this.request(`/api/v1/integrations/api-keys/${id}`);
    },

    async updateApiKey(id, payload) {
        return this.request(`/api/v1/integrations/api-keys/${id}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async rotateApiKey(id, payload = {}) {
        return this.request(`/api/v1/integrations/api-keys/${id}/rotate`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async revokeApiKey(id, payload = {}) {
        return this.request(`/api/v1/integrations/api-keys/${id}/revoke`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    // Module 12: Role-Based Integration Permissions API
    async getPermissionDefinitions() {
        return this.request('/api/v1/integrations/permissions/definitions');
    },

    async getRoleIntegrationPermissions(companyId = null) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        return this.request(`/api/v1/integrations/permissions/roles${query}`);
    },

    async updateRoleIntegrationPermissions(arg1, arg2 = null) {
        let payload;
        let companyId;
        if (typeof arg1 === 'object' && arg1 !== null && !Array.isArray(arg1) && (arg1.role || arg1.permissions)) {
            payload = arg1;
            companyId = arg2;
        } else {
            companyId = arg1;
            payload = arg2;
        }
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        return this.request(`/api/v1/integrations/permissions/roles${query}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    // Module 13: Integration Consent & Authorization Management API
    async createConsentRequest(payload) {
        return this.request('/api/v1/integrations/consents/requests', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async listConsentRequests(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.scope) queryParams.append('scope', params.scope);
        if (params.companyId) queryParams.append('companyId', params.companyId);
        if (params.status) queryParams.append('status', params.status);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);

        const qs = queryParams.toString();
        const url = `/api/v1/integrations/consents/requests${qs ? '?' + qs : ''}`;
        return this.request(url);
    },

    async getConsentRequest(consentId) {
        return this.request(`/api/v1/integrations/consents/requests/${encodeURIComponent(consentId)}`);
    },

    async approveConsent(consentId, payload = {}) {
        return this.request(`/api/v1/integrations/consents/requests/${encodeURIComponent(consentId)}/approve`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async rejectConsent(consentId, payload) {
        return this.request(`/api/v1/integrations/consents/requests/${encodeURIComponent(consentId)}/reject`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async revokeConsent(consentId, payload) {
        return this.request(`/api/v1/integrations/consents/requests/${encodeURIComponent(consentId)}/revoke`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async renewConsent(consentId, payload = {}) {
        return this.request(`/api/v1/integrations/consents/requests/${encodeURIComponent(consentId)}/renew`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async getConsentHistory(consentId) {
        return this.request(`/api/v1/integrations/consents/requests/${encodeURIComponent(consentId)}/history`);
    },

    async getInstanceConsentStatus(instanceId) {
        return this.request(`/api/v1/integrations/consents/instances/${encodeURIComponent(instanceId)}/status`);
    }
};


