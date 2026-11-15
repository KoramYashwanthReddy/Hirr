/**
 * Enterprise Single Sign-On & Directory Provisioning API Client (Module 133)
 */
class SsoApiClient {
    constructor(baseUrl = '') {
        this.baseUrl = baseUrl;
    }

    async request(url, options = {}) {
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(options.headers || {})
        };

        const config = {
            ...options,
            headers
        };

        try {
            const res = await fetch(this.baseUrl + url, config);
            const contentType = res.headers.get('content-type') || '';
            const data = contentType.includes('application/json') ? await res.json() : await res.text();

            if (!res.ok) {
                const message = (data && data.message) ? data.message : `HTTP ${res.status}: ${res.statusText}`;
                throw new Error(message);
            }

            return data;
        } catch (err) {
            console.error(`SsoApiClient Error [${options.method || 'GET'} ${url}]:`, err);
            throw err;
        }
    }

    async getCatalog(companyId = 1) {
        return this.request(`/api/v1/company/${companyId}/sso/catalog`);
    }

    async getSummary(companyId = 1) {
        return this.request(`/api/v1/company/${companyId}/sso/summary`);
    }

    async getConfig(companyId = 1) {
        return this.request(`/api/v1/company/${companyId}/sso/config`);
    }

    async createConfig(companyId, configData) {
        return this.request(`/api/v1/company/${companyId}/sso/config`, {
            method: 'POST',
            body: JSON.stringify(configData)
        });
    }

    async updateConfig(companyId, configId, configData) {
        return this.request(`/api/v1/company/${companyId}/sso/config/${configId}`, {
            method: 'PUT',
            body: JSON.stringify(configData)
        });
    }

    async validateConfig(companyId, configId) {
        return this.request(`/api/v1/company/${companyId}/sso/config/${configId}/validate`, {
            method: 'POST'
        });
    }

    async activateConfig(companyId, configId) {
        return this.request(`/api/v1/company/${companyId}/sso/config/${configId}/activate`, {
            method: 'POST'
        });
    }

    async updateEnforcement(companyId, configId, mode) {
        return this.request(`/api/v1/company/${companyId}/sso/config/${configId}/enforce?mode=${encodeURIComponent(mode)}`, {
            method: 'POST'
        });
    }

    async initiateSso(domain, companyId) {
        return this.request(`/api/v1/sso/initiate?domain=${encodeURIComponent(domain)}&companyId=${companyId}`);
    }

    async processCallback(payload) {
        return this.request(`/api/v1/sso/callback`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    }

    async listIdentities(companyId = 1) {
        return this.request(`/api/v1/company/${companyId}/sso/identities`);
    }

    async unlinkIdentity(companyId, identityId) {
        return this.request(`/api/v1/company/${companyId}/sso/identities/${identityId}/unlink`, {
            method: 'POST'
        });
    }

    async listRoleMappings(companyId = 1) {
        return this.request(`/api/v1/company/${companyId}/sso/role-mappings`);
    }

    async createRoleMapping(companyId, mappingData) {
        return this.request(`/api/v1/company/${companyId}/sso/role-mappings`, {
            method: 'POST',
            body: JSON.stringify(mappingData)
        });
    }

    async deleteRoleMapping(companyId, mappingId) {
        return this.request(`/api/v1/company/${companyId}/sso/role-mappings/${mappingId}`, {
            method: 'DELETE'
        });
    }

    async listScimCredentials(companyId = 1) {
        return this.request(`/api/v1/company/${companyId}/sso/scim-credentials`);
    }

    async generateScimCredential(companyId, requestData) {
        return this.request(`/api/v1/company/${companyId}/sso/scim-credentials`, {
            method: 'POST',
            body: JSON.stringify(requestData)
        });
    }

    async revokeScimCredential(companyId, credentialId) {
        return this.request(`/api/v1/company/${companyId}/sso/scim-credentials/${credentialId}/revoke`, {
            method: 'POST'
        });
    }

    async getAuditLedger(companyId = 1) {
        return this.request(`/api/v1/company/${companyId}/sso/audit-ledger`);
    }
}

if (typeof window !== 'undefined') {
    window.SsoApi = new SsoApiClient();
}
if (typeof module !== 'undefined' && module.exports) {
    module.exports = { SsoApiClient };
}

