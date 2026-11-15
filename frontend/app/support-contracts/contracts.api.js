/**
 * HirrApp Module 113: API & Event Contract Testing & Backward Compatibility API Client
 */

const BASE_URL = '/api/v1/support/contract-governance';

export async function fetchCatalog() {
    const res = await fetch(`${BASE_URL}/catalog`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch contract catalog: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchDashboardSummary() {
    const res = await fetch(`${BASE_URL}/dashboard/summary`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch dashboard summary: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchApiContracts() {
    const res = await fetch(`${BASE_URL}/api-contracts`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch API contracts: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchApiContract(contractId) {
    const res = await fetch(`${BASE_URL}/api-contracts/${encodeURIComponent(contractId)}`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch API contract [${contractId}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function createApiContract(contractData) {
    const res = await fetch(`${BASE_URL}/api-contracts`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(contractData)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to create API contract: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchEventContracts() {
    const res = await fetch(`${BASE_URL}/event-contracts`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch event contracts: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchEventContract(contractId) {
    const res = await fetch(`${BASE_URL}/event-contracts/${encodeURIComponent(contractId)}`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch event contract [${contractId}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function createEventContract(contractData) {
    const res = await fetch(`${BASE_URL}/event-contracts`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(contractData)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to create event contract: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchVerifications() {
    const res = await fetch(`${BASE_URL}/verifications`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch verifications: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function triggerVerification(verificationData) {
    const res = await fetch(`${BASE_URL}/verifications/trigger`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(verificationData)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to trigger verification: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchBaselines() {
    const res = await fetch(`${BASE_URL}/baselines`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch baselines: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function approveBaseline(baselineId, approveData = {}) {
    const res = await fetch(`${BASE_URL}/baselines/${encodeURIComponent(baselineId)}/approve`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(approveData)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to approve baseline: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function analyzeCompatibility(analysisData) {
    const res = await fetch(`${BASE_URL}/compatibility/analyze`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(analysisData)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to analyze compatibility: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

