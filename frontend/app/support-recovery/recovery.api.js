/**
 * HirrApp Module 110: Backup, Disaster Recovery & Verification REST API Client
 */

const BASE_URL = '/api/v1/support/recovery';

export async function fetchCatalog() {
    const res = await fetch(`${BASE_URL}/catalog`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch recovery catalog: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchReadinessSummary() {
    const res = await fetch(`${BASE_URL}/readiness/summary`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch readiness summary: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchPolicies() {
    const res = await fetch(`${BASE_URL}/policies`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch policies: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function createPolicy(policyData) {
    const res = await fetch(`${BASE_URL}/policies`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(policyData)
    });
    if (!res.ok) {
        const errorBody = await res.json().catch(() => ({}));
        throw new Error(errorBody.message || `Failed to create policy: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchExecutions() {
    const res = await fetch(`${BASE_URL}/executions`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch executions: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function triggerBackup(triggerData) {
    const res = await fetch(`${BASE_URL}/executions/trigger`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(triggerData)
    });
    if (!res.ok) {
        const errorBody = await res.json().catch(() => ({}));
        throw new Error(errorBody.message || `Failed to trigger backup: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchObjectives() {
    const res = await fetch(`${BASE_URL}/objectives`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch recovery objectives: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchRecoveryPlans() {
    const res = await fetch(`${BASE_URL}/plans`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch recovery plans: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function createRecoveryPlan(planData) {
    const res = await fetch(`${BASE_URL}/plans`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(planData)
    });
    if (!res.ok) {
        const errorBody = await res.json().catch(() => ({}));
        throw new Error(errorBody.message || `Failed to create recovery plan: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function approveRecoveryPlan(planId, approvalData) {
    const res = await fetch(`${BASE_URL}/plans/${planId}/approve`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(approvalData)
    });
    if (!res.ok) {
        const errorBody = await res.json().catch(() => ({}));
        throw new Error(errorBody.message || `Failed to record approval: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchRecoveryDrills() {
    const res = await fetch(`${BASE_URL}/drills`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch recovery drills: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function executeRecoveryDrill(drillData) {
    const res = await fetch(`${BASE_URL}/drills/execute`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(drillData)
    });
    if (!res.ok) {
        const errorBody = await res.json().catch(() => ({}));
        throw new Error(errorBody.message || `Failed to execute recovery drill: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

