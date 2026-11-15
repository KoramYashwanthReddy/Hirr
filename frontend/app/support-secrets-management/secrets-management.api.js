/**
 * Secrets Management & Credential Rotation API Client (Module 123)
 */
export const SecretsApi = {
    baseUrl: '/api/v1/support/secrets-management',

    async getCatalog() {
        const res = await fetch(`${this.baseUrl}/catalog`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to fetch catalog: ${res.statusText}`);
        const body = await res.json();
        return body.data;
    },

    async getSummary() {
        const res = await fetch(`${this.baseUrl}/summary`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to fetch summary: ${res.statusText}`);
        const body = await res.json();
        return body.data;
    },

    async getSecrets() {
        const res = await fetch(`${this.baseUrl}/secrets`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to fetch secrets: ${res.statusText}`);
        const body = await res.json();
        return body.data;
    },

    async getSecretVersions(secretKey) {
        const res = await fetch(`${this.baseUrl}/secrets/${encodeURIComponent(secretKey)}/versions`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to fetch secret versions: ${res.statusText}`);
        const body = await res.json();
        return body.data;
    },

    async rotateCredential(payload) {
        const res = await fetch(`${this.baseUrl}/rotate`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to rotate credential: ${res.statusText}`);
        }
        const body = await res.json();
        return body.data;
    },

    async retireSecretVersion(payload) {
        const res = await fetch(`${this.baseUrl}/retire`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to retire version: ${res.statusText}`);
        }
        const body = await res.json();
        return body.data;
    },

    async validateConfiguration() {
        const res = await fetch(`${this.baseUrl}/validate-config`, {
            method: 'POST',
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to validate configuration: ${res.statusText}`);
        const body = await res.json();
        return body.data;
    },

    async getAuditLedger() {
        const res = await fetch(`${this.baseUrl}/audit-ledger`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to fetch audit ledger: ${res.statusText}`);
        const body = await res.json();
        return body.data;
    }
};

