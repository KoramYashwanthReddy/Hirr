/**
 * HirrApp Module 116: Complete Role-by-Role Support Workflow Verification API Client
 */

const BASE_URL = '/api/v1/support/workflow-verification';

export async function fetchCatalog() {
    const res = await fetch(`${BASE_URL}/catalog`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch workflow verification catalog: ${res.statusText}`);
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

export async function fetchRoleMatrix() {
    const res = await fetch(`${BASE_URL}/matrix`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch role matrix: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchRole(roleName) {
    const res = await fetch(`${BASE_URL}/matrix/${encodeURIComponent(roleName)}`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch role details for [${roleName}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchRuns() {
    const res = await fetch(`${BASE_URL}/runs`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch verification runs: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchRun(runId) {
    const res = await fetch(`${BASE_URL}/runs/${encodeURIComponent(runId)}`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch run [${runId}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchRunRecords(runId) {
    const res = await fetch(`${BASE_URL}/runs/${encodeURIComponent(runId)}/records`, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch records for run [${runId}]: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function triggerVerificationRun(data = {}) {
    const res = await fetch(`${BASE_URL}/runs/trigger`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({}));
        throw new Error(error.message || `Failed to trigger verification run: ${res.statusText}`);
    }
    const json = await res.json();
    return json.data;
}

export async function verifyRoleAccess(roleName, action) {
    const res = await fetch(`${BASE_URL}/verify/role-access?roleName=${encodeURIComponent(roleName)}&action=${encodeURIComponent(action)}`, {
        method: 'POST',
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to verify role access: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function verifyTicketLifecycle(fromStatus, toStatus, role = 'ROLE_SUPPORT_AGENT') {
    const res = await fetch(`${BASE_URL}/verify/ticket-lifecycle?fromStatus=${encodeURIComponent(fromStatus)}&toStatus=${encodeURIComponent(toStatus)}&role=${encodeURIComponent(role)}`, {
        method: 'POST',
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to verify ticket lifecycle transition: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

export async function fetchAuditEvents(runId = '') {
    const url = runId ? `${BASE_URL}/audit-events?runId=${encodeURIComponent(runId)}` : `${BASE_URL}/audit-events`;
    const res = await fetch(url, {
        headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) throw new Error(`Failed to fetch audit events: ${res.statusText}`);
    const json = await res.json();
    return json.data;
}

