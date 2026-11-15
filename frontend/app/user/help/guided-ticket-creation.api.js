/**
 * Guided Ticket Creation API Client
 * Module 27 — Role-Aware Support Request Creation & Guided Issue Reporting
 */

export async function fetchGuidedTicketConfig() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch('/api/v1/support/ticket-requests/configuration', {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });

    if (!res.ok) {
        throw new Error(`Failed to load form configuration: ${res.status}`);
    }
    return await res.json();
}

export async function fetchDynamicCustomFields(categoryId, subcategoryId) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const params = new URLSearchParams();
    if (categoryId) params.append('categoryId', categoryId);
    if (subcategoryId) params.append('subcategoryId', subcategoryId);

    const query = params.toString() ? `?${params.toString()}` : '';
    const res = await fetch(`/api/v1/support/ticket-requests/custom-fields${query}`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });

    if (!res.ok) {
        return [];
    }
    return await res.json();
}

export async function submitGuidedTicketRequest(payload, idempotencyKey) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const headers = {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        ...(token ? { 'Authorization': `Bearer ${token}` } : {})
    };

    if (idempotencyKey) {
        headers['Idempotency-Key'] = idempotencyKey;
    }

    const res = await fetch('/api/v1/support/ticket-requests/guided-submit', {
        method: 'POST',
        headers: headers,
        body: JSON.stringify(payload)
    });

    if (!res.ok) {
        const errorData = await res.json().catch(() => ({}));
        throw new Error(errorData.message || `Failed to submit guided ticket: ${res.status}`);
    }

    return await res.json();
}

