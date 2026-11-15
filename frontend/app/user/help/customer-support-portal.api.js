/**
 * Customer Support Portal API Client
 * Module 26 — Customer Support Portal & Personalized Support Dashboard
 */

export async function fetchCustomerDashboard(companyId = null, recentLimit = 10) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const params = new URLSearchParams();
    if (companyId) params.append('companyId', companyId);
    if (recentLimit) params.append('recentLimit', recentLimit);

    const query = params.toString() ? `?${params.toString()}` : '';
    const res = await fetch(`/api/v1/support/customer/dashboard${query}`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });

    if (!res.ok) {
        throw new Error(`Failed to load customer dashboard: ${res.status}`);
    }
    return await res.json();
}

export async function fetchDashboardSummary(companyId = null) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
    const res = await fetch(`/api/v1/support/customer/dashboard/summary${query}`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });

    if (!res.ok) {
        throw new Error(`Failed to load dashboard summary: ${res.status}`);
    }
    return await res.json();
}

export async function fetchAttentionRequiredTickets(companyId = null) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
    const res = await fetch(`/api/v1/support/customer/dashboard/attention-required${query}`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });

    if (!res.ok) {
        throw new Error(`Failed to load attention tickets: ${res.status}`);
    }
    return await res.json();
}

export async function searchCustomerTickets(criteria = {}) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const params = new URLSearchParams();
    if (criteria.query) params.append('query', criteria.query);
    if (criteria.status) params.append('status', criteria.status);
    if (criteria.category) params.append('category', criteria.category);
    if (criteria.priority) params.append('priority', criteria.priority);
    if (criteria.companyId) params.append('companyId', criteria.companyId);
    if (criteria.dateFrom) params.append('dateFrom', criteria.dateFrom);
    if (criteria.dateTo) params.append('dateTo', criteria.dateTo);
    if (criteria.sortField) params.append('sortField', criteria.sortField);
    if (criteria.sortDirection) params.append('sortDirection', criteria.sortDirection);
    if (criteria.page !== undefined && criteria.page !== null) params.append('page', criteria.page);
    if (criteria.size !== undefined && criteria.size !== null) params.append('size', criteria.size);

    const qs = params.toString() ? `?${params.toString()}` : '';
    const res = await fetch(`/api/v1/support/customer/tickets/search${qs}`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });

    if (!res.ok) {
        throw new Error(`Failed to search customer tickets: ${res.status}`);
    }
    return await res.json();
}

export async function fetchTicketTimeline(reference) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/customer/tickets/${encodeURIComponent(reference)}/timeline`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });

    if (!res.ok) {
        throw new Error(`Failed to fetch ticket timeline: ${res.status}`);
    }
    return await res.json();
}

export async function createSupportTicket(ticketData) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch('/api/v1/support/tickets', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        },
        body: JSON.stringify(ticketData)
    });

    if (!res.ok) {
        const errorData = await res.json().catch(() => ({}));
        throw new Error(errorData.message || `Failed to submit ticket: ${res.status}`);
    }
    return await res.json();
}

/**
 * Module 29 Lifecycle Action Endpoints
 */
export async function fetchCustomerLifecycleOptions(reference) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/lifecycle-options`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });

    if (!res.ok) {
        throw new Error(`Failed to load lifecycle options: ${res.status}`);
    }
    return await res.json();
}

export async function reopenTicket(reference, data) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/reopen`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        },
        body: JSON.stringify(data)
    });

    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to reopen ticket: ${res.status}`);
    }
    return await res.json();
}

export async function cancelTicket(reference, data) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/cancel`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        },
        body: JSON.stringify(data)
    });

    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to cancel ticket: ${res.status}`);
    }
    return await res.json();
}

export async function submitTicketFollowUp(reference, data) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/follow-ups`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        },
        body: JSON.stringify(data)
    });

    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to submit follow-up: ${res.status}`);
    }
    return await res.json();
}

export async function submitResolutionConfirmation(reference, data) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/resolution-confirmations`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        },
        body: JSON.stringify(data)
    });

    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to confirm resolution: ${res.status}`);
    }
    return await res.json();
}



/**
 * Module 30 Customer Support Preferences & Feedback API Endpoints
 */
export async function fetchCustomerSupportPreferences() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch('/api/v1/support/preferences', {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });

    if (!res.ok) {
        throw new Error(`Failed to load support preferences: ${res.status}`);
    }
    return await res.json();
}

export async function updateCustomerSupportPreferences(data) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch('/api/v1/support/preferences', {
        method: 'PUT',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        },
        body: JSON.stringify(data)
    });

    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to update support preferences: ${res.status}`);
    }
    return await res.json();
}

export async function checkFeedbackEligibility(reference) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/feedback/eligibility`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });

    if (!res.ok) {
        throw new Error(`Failed to check feedback eligibility: ${res.status}`);
    }
    return await res.json();
}

export async function submitTicketFeedback(reference, data) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/feedback`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        },
        body: JSON.stringify(data)
    });

    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to submit feedback: ${res.status}`);
    }
    return await res.json();
}

export async function fetchTicketFeedback(reference) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/feedback`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });

    if (res.status === 204) {
        return null;
    }
    if (!res.ok) {
        throw new Error(`Failed to load ticket feedback: ${res.status}`);
    }
    return await res.json();
}


// ============================================================================
// MODULE 36: SUPPORT CONVERSATION & MESSAGE LIFECYCLE APIS
// ============================================================================

export async function fetchTicketConversation(reference) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/conversation`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });
    if (!res.ok) {
        throw new Error(`Failed to load conversation: ${res.status}`);
    }
    return await res.json();
}

export async function fetchTicketMessages(reference, page = 0, size = 20) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/conversation/messages?page=${page}&size=${size}`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });
    if (!res.ok) {
        throw new Error(`Failed to load conversation messages: ${res.status}`);
    }
    return await res.json();
}

export async function postTicketMessage(reference, content, clientIdempotencyKey = null) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const body = { content };
    if (clientIdempotencyKey) body.clientIdempotencyKey = clientIdempotencyKey;

    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/conversation/messages`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        },
        body: JSON.stringify(body)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to post message: ${res.status}`);
    }
    return await res.json();
}

export async function editTicketMessage(reference, messageId, content) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/conversation/messages/${encodeURIComponent(messageId)}`, {
        method: 'PATCH',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        },
        body: JSON.stringify({ content })
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to edit message: ${res.status}`);
    }
    return await res.json();
}

/**
 * Module 37: Secure Attachment Service, File Storage & Access-Controlled Downloads
 */
export async function fetchTicketAttachments(reference, messageId = null) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const query = messageId ? `?messageId=${encodeURIComponent(messageId)}` : '';
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments${query}`, {
        headers: {
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });
    if (!res.ok) {
        throw new Error(`Failed to load attachments: ${res.status}`);
    }
    return await res.json();
}

export async function uploadTicketAttachment(reference, file, messageId = null, noteId = null, visibility = 'PUBLIC') {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const formData = new FormData();
    formData.append('file', file);
    if (messageId) formData.append('messageId', messageId);
    if (noteId) formData.append('noteId', noteId);
    if (visibility) formData.append('visibility', visibility);

    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments`, {
        method: 'POST',
        headers: {
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        },
        body: formData
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to upload attachment: ${res.status}`);
    }
    return await res.json();
}

export async function downloadAttachmentBlob(attachmentId) {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    const res = await fetch(`/api/v1/support/attachments/${encodeURIComponent(attachmentId)}/download`, {
        headers: {
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        }
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to download attachment: ${res.status}`);
    }
    return await res.blob();
}
