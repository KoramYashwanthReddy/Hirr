// Support Auditor API Client (Read-Only Compliance & Integrity Endpoints)
const AUDIT_BASE_URL = '/api/v1/support';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_token') || sessionStorage.getItem('hyrr_token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export async function fetchAuditRuns() {
    const res = await fetch(`${AUDIT_BASE_URL}/audit/runs`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to fetch audit runs (${res.status})`);
    }
    return res.json();
}

export async function fetchLatestAuditRun() {
    const res = await fetch(`${AUDIT_BASE_URL}/audit/runs/latest`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to fetch latest audit run (${res.status})`);
    }
    return res.json();
}

export async function fetchAuditFindings(runId, params = {}) {
    const query = new URLSearchParams(params).toString();
    const res = await fetch(`${AUDIT_BASE_URL}/audit/runs/${encodeURIComponent(runId)}/findings?${query}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to fetch audit findings (${res.status})`);
    }
    return res.json();
}

export async function fetchTicketAudits(reference = '') {
    const query = reference ? `?ticketReference=${encodeURIComponent(reference)}` : '';
    const res = await fetch(`${AUDIT_BASE_URL}/audits${query}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to fetch ticket audits (${res.status})`);
    }
    return res.json();
}

export async function verifyAttachmentIntegrity(attachmentId) {
    const res = await fetch(`${AUDIT_BASE_URL}/attachments/${encodeURIComponent(attachmentId)}/integrity/verify`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to verify integrity (${res.status})`);
    }
    return res.json();
}

