/**
 * HirrApp Module 109: Performance & Scalability REST API Client
 */

const BASE_URL = '/api/v1/support/performance';

export async function fetchCatalog() {
    const res = await fetch(`${BASE_URL}/catalog`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch catalog: ${res.statusText}`);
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

export async function fetchSlos() {
    const res = await fetch(`${BASE_URL}/slos`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch SLOs: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function createSlo(sloData) {
    const res = await fetch(`${BASE_URL}/slos`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(sloData)
    });
    if (!res.ok) {
        const errorBody = await res.json().catch(() => ({}));
        throw new Error(errorBody.message || `Failed to create SLO: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function updateSlo(sloId, sloData) {
    const res = await fetch(`${BASE_URL}/slos/${sloId}`, {
        method: 'PUT',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(sloData)
    });
    if (!res.ok) {
        const errorBody = await res.json().catch(() => ({}));
        throw new Error(errorBody.message || `Failed to update SLO: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchBenchmarks() {
    const res = await fetch(`${BASE_URL}/benchmarks`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch benchmarks: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function runBenchmark(benchmarkRequest) {
    const res = await fetch(`${BASE_URL}/benchmarks/run`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(benchmarkRequest)
    });
    if (!res.ok) {
        const errorBody = await res.json().catch(() => ({}));
        throw new Error(errorBody.message || `Failed to run benchmark: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function simulateConcurrency(concurrencyRequest) {
    const res = await fetch(`${BASE_URL}/concurrency/simulate`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(concurrencyRequest)
    });
    if (!res.ok) {
        const errorBody = await res.json().catch(() => ({}));
        throw new Error(errorBody.message || `Failed to simulate concurrency: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchConcurrencyLocks() {
    const res = await fetch(`${BASE_URL}/concurrency/locks`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch concurrency locks: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

