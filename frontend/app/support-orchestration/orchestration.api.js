/**
 * HirrApp Module 112: Container Orchestration & Environment Promotion API Client
 */

const BASE_URL = '/api/v1/support/orchestration';

export async function fetchCatalog() {
    const res = await fetch(`${BASE_URL}/catalog`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch orchestration catalog: ${res.statusText}`);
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

export async function fetchClusters() {
    const res = await fetch(`${BASE_URL}/clusters`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch clusters: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchServices(targetEnvironment) {
    const url = targetEnvironment ? `${BASE_URL}/services?targetEnvironment=${encodeURIComponent(targetEnvironment)}` : `${BASE_URL}/services`;
    const res = await fetch(url, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch services: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function createService(serviceData) {
    const res = await fetch(`${BASE_URL}/services`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(serviceData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to create service: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchNetworkPolicies() {
    const res = await fetch(`${BASE_URL}/network-policies`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch network policies: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function createNetworkPolicy(policyData) {
    const res = await fetch(`${BASE_URL}/network-policies`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(policyData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to create network policy: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchPromotions() {
    const res = await fetch(`${BASE_URL}/promotions`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch promotions: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function triggerPromotion(promotionData) {
    const res = await fetch(`${BASE_URL}/promotions/trigger`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(promotionData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to trigger promotion: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function approvePromotion(promotionId, approvalData) {
    const res = await fetch(`${BASE_URL}/promotions/${promotionId}/approve`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(approvalData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to record promotion approval: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function rollbackPromotion(targetEnvironment, reason) {
    let url = `${BASE_URL}/promotions/rollback?targetEnvironment=${encodeURIComponent(targetEnvironment)}`;
    if (reason) url += `&reason=${encodeURIComponent(reason)}`;

    const res = await fetch(url, {
        method: 'POST',
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to trigger rollback: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

