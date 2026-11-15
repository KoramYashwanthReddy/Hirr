/**
 * HirrApp Support Resilience & Circuit Breaker API Client (Module 108)
 */
export class ResilienceApiClient {
    constructor(baseUrl = '/api/v1/support/resilience') {
        this.baseUrl = baseUrl;
    }

    async getCatalog() {
        const res = await fetch(`${this.baseUrl}/catalog`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load resilience catalog: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async getDashboardSummary() {
        const res = await fetch(`${this.baseUrl}/dashboard/summary`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load resilience dashboard summary: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async getCircuits() {
        const res = await fetch(`${this.baseUrl}/circuits`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load circuit breakers: ${res.status}`);
        const json = await res.json();
        return json.data || [];
    }

    async getCircuit(dependencyId) {
        const res = await fetch(`${this.baseUrl}/circuits/${dependencyId}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load circuit state: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async tripCircuit(dependencyId, reason = 'Operator manual trip') {
        const res = await fetch(`${this.baseUrl}/circuits/${dependencyId}/trip`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify({ reason })
        });
        if (!res.ok) throw new Error(`Failed to trip circuit: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async resetCircuit(dependencyId, reason = 'Operator manual reset') {
        const res = await fetch(`${this.baseUrl}/circuits/${dependencyId}/reset`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify({ reason })
        });
        if (!res.ok) throw new Error(`Failed to reset circuit: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async getPolicies() {
        const res = await fetch(`${this.baseUrl}/policies`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load resilience policies: ${res.status}`);
        const json = await res.json();
        return json.data || [];
    }

    async getPolicy(policyId) {
        const res = await fetch(`${this.baseUrl}/policies/${policyId}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load resilience policy: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async createPolicy(policyData) {
        const res = await fetch(`${this.baseUrl}/policies`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(policyData)
        });
        if (!res.ok) throw new Error(`Failed to create resilience policy: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async updatePolicy(policyId, policyData) {
        const res = await fetch(`${this.baseUrl}/policies/${policyId}`, {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(policyData)
        });
        if (!res.ok) throw new Error(`Failed to update resilience policy: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async getEvents(dependencyId = '') {
        const query = dependencyId ? `?dependencyId=${encodeURIComponent(dependencyId)}` : '';
        const res = await fetch(`${this.baseUrl}/events${query}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load resilience events: ${res.status}`);
        const json = await res.json();
        return json.data || [];
    }

    async simulateExecution(policyId, simulationData) {
        const res = await fetch(`${this.baseUrl}/policies/${policyId}/simulate`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(simulationData)
        });
        if (!res.ok) throw new Error(`Failed to simulate resilience execution: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }
}

