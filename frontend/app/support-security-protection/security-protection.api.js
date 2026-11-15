/**
 * API Client for Module 104:
 * Secrets Management, Encryption, API Protection & Service Identity Security.
 */
const SecurityProtectionApi = {
    baseUrl: '/api/v1/support/security-protection',

    async getCatalog() {
        const response = await fetch(`${this.baseUrl}/catalog`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to load catalog: ${response.status}`);
        return response.json();
    },

    async getSecretHealth() {
        const response = await fetch(`${this.baseUrl}/secrets/health`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to fetch secret health: ${response.status}`);
        return response.json();
    },

    async listEncryptionKeys() {
        const response = await fetch(`${this.baseUrl}/encryption/keys`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to list encryption keys: ${response.status}`);
        return response.json();
    },

    async getActiveKey() {
        const response = await fetch(`${this.baseUrl}/encryption/keys/active`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to fetch active key: ${response.status}`);
        return response.json();
    },

    async rotateEncryptionKey(payload) {
        const response = await fetch(`${this.baseUrl}/encryption/keys/rotate`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`Failed to rotate encryption key: ${response.status}`);
        return response.json();
    },

    async getRotationStatus(rotationId) {
        const response = await fetch(`${this.baseUrl}/encryption/keys/rotation/${rotationId}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to fetch rotation status: ${response.status}`);
        return response.json();
    },

    async getRecentRotations() {
        const response = await fetch(`${this.baseUrl}/encryption/keys/rotations`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to list recent rotations: ${response.status}`);
        return response.json();
    },

    async encryptPayload(payload) {
        const response = await fetch(`${this.baseUrl}/encryption/encrypt`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`Encryption failed: ${response.status}`);
        return response.json();
    },

    async decryptPayload(payload) {
        const response = await fetch(`${this.baseUrl}/encryption/decrypt`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`Decryption failed: ${response.status}`);
        return response.json();
    },

    async listServiceIdentities(companyId) {
        const url = companyId ? `${this.baseUrl}/service-identities?companyId=${companyId}` : `${this.baseUrl}/service-identities`;
        const response = await fetch(url, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to list service identities: ${response.status}`);
        return response.json();
    },

    async createServiceIdentity(payload) {
        const response = await fetch(`${this.baseUrl}/service-identities`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`Failed to create service identity: ${response.status}`);
        return response.json();
    },

    async rotateServiceKey(serviceCode) {
        const response = await fetch(`${this.baseUrl}/service-identities/${serviceCode}/rotate`, {
            method: 'POST',
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to rotate service key: ${response.status}`);
        return response.json();
    },

    async revokeServiceIdentity(serviceCode, reason) {
        const url = reason ? `${this.baseUrl}/service-identities/${serviceCode}/revoke?reason=${encodeURIComponent(reason)}`
                           : `${this.baseUrl}/service-identities/${serviceCode}/revoke`;
        const response = await fetch(url, {
            method: 'POST',
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to revoke service identity: ${response.status}`);
        return response.json();
    },

    async verifyWebhookSignature(payload) {
        const response = await fetch(`${this.baseUrl}/webhooks/verify`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`Webhook verification request failed: ${response.status}`);
        return response.json();
    },

    async getJwtKeyStatus() {
        const response = await fetch(`${this.baseUrl}/jwt/key-status`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to fetch JWT key status: ${response.status}`);
        return response.json();
    }
};

window.SecurityProtectionApi = SecurityProtectionApi;

