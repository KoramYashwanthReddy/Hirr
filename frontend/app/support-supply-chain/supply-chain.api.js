/**
 * Software Supply-Chain & Dependency Security API Client (Module 124)
 */
export const SupplyChainApi = {
    baseUrl: '/api/v1/support/supply-chain',

    async getCatalog() {
        const res = await fetch(`${this.baseUrl}/catalog`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to fetch supply chain catalog: ${res.statusText}`);
        const body = await res.json();
        return body.data;
    },

    async getSummary() {
        const res = await fetch(`${this.baseUrl}/summary`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to fetch summary metrics: ${res.statusText}`);
        const body = await res.json();
        return body.data;
    },

    async getDependencies(ecosystem, scope) {
        let url = `${this.baseUrl}/dependencies`;
        const params = new URLSearchParams();
        if (ecosystem) params.append('ecosystem', ecosystem);
        if (scope) params.append('scope', scope);
        if (params.toString()) url += `?${params.toString()}`;

        const res = await fetch(url, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to fetch dependencies: ${res.statusText}`);
        const body = await res.json();
        return body.data;
    },

    async getVulnerabilities(severity, status) {
        let url = `${this.baseUrl}/vulnerabilities`;
        const params = new URLSearchParams();
        if (severity) params.append('severity', severity);
        if (status) params.append('status', status);
        if (params.toString()) url += `?${params.toString()}`;

        const res = await fetch(url, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to fetch vulnerabilities: ${res.statusText}`);
        const body = await res.json();
        return body.data;
    },

    async triageVulnerability(payload) {
        const res = await fetch(`${this.baseUrl}/vulnerabilities/triage`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to triage vulnerability: ${res.statusText}`);
        }
        const body = await res.json();
        return body.data;
    },

    async registerException(payload) {
        const res = await fetch(`${this.baseUrl}/exceptions`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to approve exception: ${res.statusText}`);
        }
        const body = await res.json();
        return body.data;
    },

    async getSbom() {
        const res = await fetch(`${this.baseUrl}/sbom`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to fetch SBOM: ${res.statusText}`);
        const body = await res.json();
        return body.data;
    },

    async runScan() {
        const res = await fetch(`${this.baseUrl}/scan`, {
            method: 'POST',
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to run automated scan: ${res.statusText}`);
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

