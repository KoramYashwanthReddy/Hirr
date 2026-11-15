/**
 * HirrApp Module 117: E2E API, UI, Database & Inter-Service Integration Testing API Client
 */

const BASE_URL = '/api/v1/support/integration-testing';

export async function fetchCatalog() {
    const res = await fetch(`${BASE_URL}/catalog`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch integration catalog: ${res.statusText}`);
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

export async function fetchSuites() {
    const res = await fetch(`${BASE_URL}/suites`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch integration test suites: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchSuite(suiteId) {
    const res = await fetch(`${BASE_URL}/suites/${encodeURIComponent(suiteId)}`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch suite [${suiteId}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchSuiteScenarios(suiteId) {
    const res = await fetch(`${BASE_URL}/suites/${encodeURIComponent(suiteId)}/scenarios`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch scenarios for suite [${suiteId}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function triggerSuite(data = {}) {
    const res = await fetch(`${BASE_URL}/suites/trigger`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) throw new Error(`Failed to trigger integration suite: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchBoundaryHealth() {
    const res = await fetch(`${BASE_URL}/boundaries/health`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch boundary health: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function executeBoundaryAssertion(boundaryKey, simulateFailure = false) {
    const params = new URLSearchParams({ boundaryKey, simulateFailure: String(simulateFailure) });
    const res = await fetch(`${BASE_URL}/boundaries/assert?${params.toString()}`, {
        method: 'POST',
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to execute boundary assertion on [${boundaryKey}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchAuditEvents(suiteId = null) {
    const url = suiteId ? `${BASE_URL}/audit-events?suiteId=${encodeURIComponent(suiteId)}` : `${BASE_URL}/audit-events`;
    const res = await fetch(url, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch integration audit events: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

