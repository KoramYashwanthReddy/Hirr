/**
 * HirrApp Module 118: Security, Performance, Reliability & Failure-Recovery Acceptance Testing API Client
 */

const BASE_URL = '/api/v1/support/acceptance-testing';

export async function fetchCatalog() {
    const res = await fetch(`${BASE_URL}/catalog`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch acceptance catalog: ${res.statusText}`);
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

export async function fetchCampaigns() {
    const res = await fetch(`${BASE_URL}/campaigns`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch acceptance campaigns: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchCampaign(campaignId) {
    const res = await fetch(`${BASE_URL}/campaigns/${encodeURIComponent(campaignId)}`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch campaign [${campaignId}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchCampaignExecutions(campaignId) {
    const res = await fetch(`${BASE_URL}/campaigns/${encodeURIComponent(campaignId)}/executions`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch executions for campaign [${campaignId}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchDefects() {
    const res = await fetch(`${BASE_URL}/defects`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch acceptance defects: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function triggerCampaign(data = {}) {
    const res = await fetch(`${BASE_URL}/campaigns/trigger`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) throw new Error(`Failed to trigger acceptance campaign: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchDimensionScorecards() {
    const res = await fetch(`${BASE_URL}/dimensions/scorecards`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch dimension scorecards: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function runBenchmark(workflow = 'OLTP_TICKET_LOOKUP', concurrency = 50, budgetMs = 250.0) {
    const params = new URLSearchParams({
        workflow,
        concurrency: String(concurrency),
        budgetMs: String(budgetMs)
    });
    const res = await fetch(`${BASE_URL}/benchmark/run?${params.toString()}`, {
        method: 'POST',
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to run performance benchmark: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchAuditEvents(campaignId = null) {
    const url = campaignId ? `${BASE_URL}/audit-events?campaignId=${encodeURIComponent(campaignId)}` : `${BASE_URL}/audit-events`;
    const res = await fetch(url, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch acceptance audit events: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

