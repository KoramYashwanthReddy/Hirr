// Support Roadmap Closure API Client (Module 120)
const BASE_URL = '/api/v1/support/roadmap-closure';

function getAuthHeaders() {
    const token = localStorage.getItem('token') || sessionStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

const RoadmapClosureApi = {
    async getCatalog() {
        const response = await fetch(`${BASE_URL}/catalog`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch catalog`);
        const json = await response.json();
        return json.data;
    },

    async getScorecard() {
        const response = await fetch(`${BASE_URL}/scorecard`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch scorecard`);
        const json = await response.json();
        return json.data;
    },

    async getRoadmapStatus() {
        const response = await fetch(`${BASE_URL}/roadmap-status`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch roadmap status`);
        const json = await response.json();
        return json.data;
    },

    async getReleaseGates() {
        const response = await fetch(`${BASE_URL}/release-gates`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch release gates`);
        const json = await response.json();
        return json.data;
    },

    async evaluateReleaseGate(gateId, passed, evidence) {
        const response = await fetch(`${BASE_URL}/release-gates/evaluate`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({ gateId, passed, evidence })
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to evaluate release gate`);
        const json = await response.json();
        return json.data;
    },

    async getReleaseDecisions() {
        const response = await fetch(`${BASE_URL}/release-decisions`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch release decisions`);
        const json = await response.json();
        return json.data;
    },

    async submitReleaseDecision(releaseVersion, outcome, rationale, forceOverride = false) {
        const response = await fetch(`${BASE_URL}/release-decisions`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({ releaseVersion, outcome, rationale, forceOverride })
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to submit release decision`);
        const json = await response.json();
        return json.data;
    },

    async getClosureSummary() {
        const response = await fetch(`${BASE_URL}/closure-summary`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch closure summary`);
        const json = await response.json();
        return json.data;
    },

    async certifyRoadmapClosure(summary) {
        const params = summary ? `?summary=${encodeURIComponent(summary)}` : '';
        const response = await fetch(`${BASE_URL}/certify-closure${params}`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to certify roadmap closure`);
        const json = await response.json();
        return json.data;
    },

    async getAudits() {
        const response = await fetch(`${BASE_URL}/audits`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch audit events`);
        const json = await response.json();
        return json.data;
    }
};

window.RoadmapClosureApi = RoadmapClosureApi;

