/**
 * HirrApp Support Service Health Monitoring & Alerting API Client (Module 107)
 */
export class HealthMonitoringApiClient {
    constructor(baseUrl = '/api/v1/support/health-monitoring') {
        this.baseUrl = baseUrl;
    }

    async getCatalog() {
        const res = await fetch(`${this.baseUrl}/catalog`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load catalog: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async getDashboardSummary() {
        const res = await fetch(`${this.baseUrl}/dashboard/summary`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load dashboard summary: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async getServices() {
        const res = await fetch(`${this.baseUrl}/services`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load services: ${res.status}`);
        const json = await res.json();
        return json.data || [];
    }

    async probeService(serviceId = 'hyrrapp-core') {
        const res = await fetch(`${this.baseUrl}/services/probe`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify({ serviceId })
        });
        if (!res.ok) throw new Error(`Failed to probe service: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async registerService(serviceData) {
        const res = await fetch(`${this.baseUrl}/services`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(serviceData)
        });
        if (!res.ok) throw new Error(`Failed to register service: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async getAlerts(status = '', severity = '') {
        const params = new URLSearchParams();
        if (status) params.append('status', status);
        if (severity) params.append('severity', severity);
        const query = params.toString() ? `?${params.toString()}` : '';

        const res = await fetch(`${this.baseUrl}/alerts${query}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load alerts: ${res.status}`);
        const json = await res.json();
        return json.data || [];
    }

    async getAlert(alertId) {
        const res = await fetch(`${this.baseUrl}/alerts/${alertId}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load alert: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async acknowledgeAlert(alertId, note = '') {
        const res = await fetch(`${this.baseUrl}/alerts/${alertId}/acknowledge`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify({ note })
        });
        if (!res.ok) throw new Error(`Failed to acknowledge alert: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async resolveAlert(alertId, reason = '') {
        const res = await fetch(`${this.baseUrl}/alerts/${alertId}/resolve`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify({ reason })
        });
        if (!res.ok) throw new Error(`Failed to resolve alert: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async suppressAlert(alertId, reason = '') {
        const res = await fetch(`${this.baseUrl}/alerts/${alertId}/suppress`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify({ reason })
        });
        if (!res.ok) throw new Error(`Failed to suppress alert: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async getAlertEvents(alertId) {
        const res = await fetch(`${this.baseUrl}/alerts/${alertId}/events`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load alert events: ${res.status}`);
        const json = await res.json();
        return json.data || [];
    }

    async getRules() {
        const res = await fetch(`${this.baseUrl}/rules`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) throw new Error(`Failed to load rules: ${res.status}`);
        const json = await res.json();
        return json.data || [];
    }

    async createRule(ruleData) {
        const res = await fetch(`${this.baseUrl}/rules`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(ruleData)
        });
        if (!res.ok) throw new Error(`Failed to create rule: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async updateRule(ruleId, ruleData) {
        const res = await fetch(`${this.baseUrl}/rules/${ruleId}`, {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(ruleData)
        });
        if (!res.ok) throw new Error(`Failed to update rule: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }

    async evaluateRule(ruleId, metricValue) {
        const res = await fetch(`${this.baseUrl}/rules/${ruleId}/evaluate`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify({ metricValue })
        });
        if (!res.ok) throw new Error(`Failed to evaluate rule: ${res.status}`);
        const json = await res.json();
        return json.data || json;
    }
}

