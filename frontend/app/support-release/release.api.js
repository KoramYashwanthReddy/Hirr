/**
 * HirrApp Module 115: Deployment Safety, Rollback Procedures & Release Governance API Client
 */

const BASE_URL = '/api/v1/support/release-governance';

export async function fetchCatalog() {
    const res = await fetch(`${BASE_URL}/catalog`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch release catalog: ${res.statusText}`);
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

export async function fetchReleases() {
    const res = await fetch(`${BASE_URL}/releases`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch releases: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchRelease(releaseId) {
    const res = await fetch(`${BASE_URL}/releases/${encodeURIComponent(releaseId)}`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch release [${releaseId}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function createRelease(data) {
    const res = await fetch(`${BASE_URL}/releases`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to create release: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function evaluateReadiness(releaseId) {
    const res = await fetch(`${BASE_URL}/releases/${encodeURIComponent(releaseId)}/evaluate-readiness`, {
        method: 'POST',
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to evaluate release readiness: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function approveRelease(releaseId, data) {
    const res = await fetch(`${BASE_URL}/releases/${encodeURIComponent(releaseId)}/approve`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to approve release: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function executeDeployment(releaseId, data = {}) {
    const res = await fetch(`${BASE_URL}/releases/${encodeURIComponent(releaseId)}/deploy`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to execute deployment: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchDeployments(releaseId = 'ALL') {
    const res = await fetch(`${BASE_URL}/releases/${encodeURIComponent(releaseId)}/deployments`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch deployments: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function assessRollbackEligibility(releaseId) {
    const res = await fetch(`${BASE_URL}/releases/${encodeURIComponent(releaseId)}/assess-rollback`, {
        method: 'POST',
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to assess rollback eligibility: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function executeRollback(releaseId, data) {
    const res = await fetch(`${BASE_URL}/releases/${encodeURIComponent(releaseId)}/rollback`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to execute rollback: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchRollbacks(releaseId = 'ALL') {
    const res = await fetch(`${BASE_URL}/releases/${encodeURIComponent(releaseId)}/rollbacks`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch rollbacks: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchAuditEvents(releaseId = '') {
    const url = releaseId ? `${BASE_URL}/audit-events?releaseId=${encodeURIComponent(releaseId)}` : `${BASE_URL}/audit-events`;
    const res = await fetch(url, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch audit events: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

