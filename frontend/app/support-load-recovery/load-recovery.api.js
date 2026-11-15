/**
 * HirrApp Module 119: Enterprise Load Testing, Chaos Injection & Disaster Recovery API Client
 */

const BASE_URL = '/api/v1/support/load-recovery';

export async function fetchCatalog() {
    const res = await fetch(`${BASE_URL}/catalog`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch load-recovery catalog: ${res.statusText}`);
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

export async function fetchExperiments() {
    const res = await fetch(`${BASE_URL}/experiments`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch load experiments: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchExperiment(experimentId) {
    const res = await fetch(`${BASE_URL}/experiments/${encodeURIComponent(experimentId)}`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch experiment [${experimentId}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function triggerExperiment(data = {}) {
    const res = await fetch(`${BASE_URL}/experiments/trigger`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) throw new Error(`Failed to trigger load experiment: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchChaosInjections() {
    const res = await fetch(`${BASE_URL}/chaos/injections`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch chaos injections: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function injectChaos(data = {}) {
    const res = await fetch(`${BASE_URL}/chaos/inject`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) throw new Error(`Failed to inject chaos: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchDrills() {
    const res = await fetch(`${BASE_URL}/dr/drills`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch DR drills: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function triggerDrill(data = {}) {
    const res = await fetch(`${BASE_URL}/dr/trigger`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) throw new Error(`Failed to trigger DR drill: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchProfileScorecards() {
    const res = await fetch(`${BASE_URL}/profiles/scorecards`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch workload profile scorecards: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchAuditEvents(experimentId = null) {
    const url = experimentId ? `${BASE_URL}/audit-events?experimentId=${encodeURIComponent(experimentId)}` : `${BASE_URL}/audit-events`;
    const res = await fetch(url, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch audit events: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

