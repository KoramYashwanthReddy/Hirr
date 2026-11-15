// =========================================================================
// Support Quality Management API Client (Zero-Mock Real Spring Boot Backend)
// =========================================================================
import { storage } from '../../js/core/storage.js';

export function getAuthToken() {
    return storage.getToken() ||
           localStorage.getItem('hyrr_access_token') ||
           localStorage.getItem('hyrr_auth_token') ||
           localStorage.getItem('auth_token') ||
           localStorage.getItem('token') ||
           sessionStorage.getItem('token') || '';
}

export function getAuthHeaders(extraHeaders = {}) {
    const token = getAuthToken();
    const headers = {
        'Accept': 'application/json',
        'Content-Type': 'application/json',
        ...extraHeaders
    };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return headers;
}

// 1. Dashboard Metrics
export async function getQualityDashboard() {
    const res = await fetch('/api/v1/support/quality/dashboard', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch quality dashboard metrics`);
    return await res.json();
}

// 2. Evaluation Forms & Versions
export async function listQualityForms() {
    const res = await fetch('/api/v1/support/quality/forms', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to list quality forms`);
    return await res.json();
}

export async function getQualityForm(formId) {
    const res = await fetch(`/api/v1/support/quality/forms/${encodeURIComponent(formId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch form ${formId}`);
    return await res.json();
}

export async function createQualityForm(data) {
    const res = await fetch('/api/v1/support/quality/forms', {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to create quality form`);
    }
    return await res.json();
}

export async function updateQualityForm(formId, data) {
    const res = await fetch(`/api/v1/support/quality/forms/${encodeURIComponent(formId)}`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to update quality form`);
    }
    return await res.json();
}

export async function publishQualityForm(formId) {
    const res = await fetch(`/api/v1/support/quality/forms/${encodeURIComponent(formId)}/publish`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to publish quality form`);
    }
    return await res.json();
}

export async function retireQualityForm(formId) {
    const res = await fetch(`/api/v1/support/quality/forms/${encodeURIComponent(formId)}/retire`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to retire quality form`);
    }
    return await res.json();
}

export async function getQualityFormVersions(formId) {
    const res = await fetch(`/api/v1/support/quality/forms/${encodeURIComponent(formId)}/versions`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch form versions`);
    return await res.json();
}

// 3. Quality Reviews & Execution
export async function searchQualityReviews(params = {}) {
    const query = new URLSearchParams();
    if (params.query) query.set('query', params.query);
    if (params.status && params.status !== 'ALL') query.set('status', params.status);
    if (params.agentId) query.set('agentId', params.agentId);
    if (params.reviewerId) query.set('reviewerId', params.reviewerId);
    if (params.accuracy && params.accuracy !== 'ALL') query.set('accuracy', params.accuracy);
    if (params.companyId) query.set('companyId', params.companyId);
    query.set('page', params.page || 0);
    query.set('size', params.size || 20);

    const res = await fetch(`/api/v1/support/quality/reviews?${query.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to search quality reviews`);
    return await res.json();
}

export async function getQualityReview(reviewId) {
    const res = await fetch(`/api/v1/support/quality/reviews/${encodeURIComponent(reviewId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch quality review ${reviewId}`);
    return await res.json();
}

export async function getTicketReviews(ticketRef) {
    const res = await fetch(`/api/v1/support/quality/reviews/ticket/${encodeURIComponent(ticketRef)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch ticket reviews`);
    return await res.json();
}

export async function assignQualityReview(data) {
    const res = await fetch('/api/v1/support/quality/reviews', {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to assign quality review`);
    }
    return await res.json();
}

export async function saveQualityReviewDraft(reviewId, data) {
    const res = await fetch(`/api/v1/support/quality/reviews/${encodeURIComponent(reviewId)}/draft`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to save review draft`);
    }
    return await res.json();
}

export async function submitQualityReview(reviewId, data) {
    const res = await fetch(`/api/v1/support/quality/reviews/${encodeURIComponent(reviewId)}/submit`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to submit quality review`);
    }
    return await res.json();
}

export async function approveQualityReview(reviewId, data = {}) {
    const res = await fetch(`/api/v1/support/quality/reviews/${encodeURIComponent(reviewId)}/approve`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to approve quality review`);
    }
    return await res.json();
}

export async function rejectQualityReview(reviewId, data) {
    const res = await fetch(`/api/v1/support/quality/reviews/${encodeURIComponent(reviewId)}/reject`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to reject quality review`);
    }
    return await res.json();
}

export async function getReviewResponses(reviewId) {
    const res = await fetch(`/api/v1/support/quality/reviews/${encodeURIComponent(reviewId)}/responses`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch criterion responses`);
    return await res.json();
}

// 4. Resolution Accuracy
export async function recordResolutionAccuracy(reviewId, data) {
    const res = await fetch(`/api/v1/support/quality/reviews/${encodeURIComponent(reviewId)}/accuracy`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to record resolution accuracy`);
    }
    return await res.json();
}

// 5. Review Disputes & Adjudication
export async function searchReviewDisputes(params = {}) {
    const query = new URLSearchParams();
    if (params.status && params.status !== 'ALL') query.set('status', params.status);
    if (params.agentId) query.set('agentId', params.agentId);
    query.set('page', params.page || 0);
    query.set('size', params.size || 20);

    const res = await fetch(`/api/v1/support/quality/disputes?${query.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to search review disputes`);
    return await res.json();
}

export async function getReviewDispute(disputeId) {
    const res = await fetch(`/api/v1/support/quality/disputes/${encodeURIComponent(disputeId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch review dispute`);
    return await res.json();
}

export async function submitReviewDispute(reviewId, data) {
    const res = await fetch(`/api/v1/support/quality/reviews/${encodeURIComponent(reviewId)}/disputes`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to submit review dispute`);
    }
    return await res.json();
}

export async function adjudicateReviewDispute(disputeId, data) {
    const res = await fetch(`/api/v1/support/quality/disputes/${encodeURIComponent(disputeId)}/adjudicate`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to adjudicate dispute`);
    }
    return await res.json();
}

// 6. Reviewer Calibration Sessions
export async function listCalibrationSessions(page = 0, size = 20) {
    const res = await fetch(`/api/v1/support/quality/calibration?page=${page}&size=${size}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to list calibration sessions`);
    return await res.json();
}

export async function getCalibrationSession(sessionId) {
    const res = await fetch(`/api/v1/support/quality/calibration/${encodeURIComponent(sessionId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch calibration session`);
    return await res.json();
}

export async function createCalibrationSession(data) {
    const res = await fetch('/api/v1/support/quality/calibration', {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to create calibration session`);
    }
    return await res.json();
}

export async function recordCalibrationComparisons(sessionId, data) {
    const res = await fetch(`/api/v1/support/quality/calibration/${encodeURIComponent(sessionId)}/comparisons`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to record calibration comparisons`);
    }
    return await res.json();
}

export async function completeCalibrationSession(sessionId) {
    const res = await fetch(`/api/v1/support/quality/calibration/${encodeURIComponent(sessionId)}/complete`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to complete calibration session`);
    }
    return await res.json();
}

// 7. Agent Scorecards
export async function getAgentScorecard(agentId, period = 'LAST_30_DAYS', startDate = null, endDate = null) {
    const query = new URLSearchParams();
    query.set('period', period);
    if (startDate) query.set('startDate', startDate);
    if (endDate) query.set('endDate', endDate);

    const res = await fetch(`/api/v1/support/quality/scorecards/agent/${encodeURIComponent(agentId)}?${query.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch agent scorecard for agent ${agentId}`);
    return await res.json();
}

// 8. Canonical Support Context Helper
export async function getTicketContext(ticketRef) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(ticketRef)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return null;
    return await res.json();
}

export default {
    getQualityDashboard,
    listQualityForms,
    getQualityForm,
    createQualityForm,
    updateQualityForm,
    publishQualityForm,
    retireQualityForm,
    getQualityFormVersions,
    searchQualityReviews,
    getQualityReview,
    getTicketReviews,
    assignQualityReview,
    saveQualityReviewDraft,
    submitQualityReview,
    approveQualityReview,
    rejectQualityReview,
    getReviewResponses,
    recordResolutionAccuracy,
    searchReviewDisputes,
    getReviewDispute,
    submitReviewDispute,
    adjudicateReviewDispute,
    listCalibrationSessions,
    getCalibrationSession,
    createCalibrationSession,
    recordCalibrationComparisons,
    completeCalibrationSession,
    getAgentScorecard,
    getTicketContext
};

