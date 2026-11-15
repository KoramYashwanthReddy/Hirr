/**
 * HirrApp Module 114: End-to-End Data Migration & Reconciliation API Client
 */

const BASE_URL = '/api/v1/support/data-migration';

export async function fetchCatalog() {
    const res = await fetch(`${BASE_URL}/catalog`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch migration catalog: ${res.statusText}`);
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

export async function fetchDefinitions() {
    const res = await fetch(`${BASE_URL}/definitions`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch definitions: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchDefinition(migrationId) {
    const res = await fetch(`${BASE_URL}/definitions/${encodeURIComponent(migrationId)}`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch definition [${migrationId}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function createDefinition(data) {
    const res = await fetch(`${BASE_URL}/definitions`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to create migration definition: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function executeMigration(migrationId, data = {}) {
    const res = await fetch(`${BASE_URL}/definitions/${encodeURIComponent(migrationId)}/execute`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to execute migration: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchBatches(migrationId) {
    const res = await fetch(`${BASE_URL}/definitions/${encodeURIComponent(migrationId)}/batches`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch batches: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchCheckpoint(migrationId) {
    const res = await fetch(`${BASE_URL}/definitions/${encodeURIComponent(migrationId)}/checkpoints`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch checkpoint: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchRecords(migrationId, status = '') {
    const url = status
        ? `${BASE_URL}/definitions/${encodeURIComponent(migrationId)}/records?status=${encodeURIComponent(status)}`
        : `${BASE_URL}/definitions/${encodeURIComponent(migrationId)}/records`;
    const res = await fetch(url, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch records: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchReconciliations() {
    const res = await fetch(`${BASE_URL}/reconciliations`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch reconciliations: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function triggerReconciliation(data) {
    const res = await fetch(`${BASE_URL}/reconciliations/trigger`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to trigger reconciliation: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function fetchCutovers() {
    const res = await fetch(`${BASE_URL}/cutovers`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch cutovers: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function verifyCutover(migrationId) {
    const res = await fetch(`${BASE_URL}/cutovers/verify/${encodeURIComponent(migrationId)}`, {
        method: 'POST',
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to verify cutover: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function approveCutover(cutoverId, data) {
    const res = await fetch(`${BASE_URL}/cutovers/${encodeURIComponent(cutoverId)}/approve`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to approve cutover: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

