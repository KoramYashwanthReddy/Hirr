/**
 * HirrApp Module 80 — Post-Incident Reviews, Root Cause Reports & Preventive Action Management
 * Dashboard API Client
 */

const API_BASE = '/api/v1/support';

async function request(url, options = {}) {
    const defaultHeaders = {
        'Content-Type': 'application/json',
        'Accept': 'application/json'
    };

    const config = {
        ...options,
        headers: {
            ...defaultHeaders,
            ...options.headers
        }
    };

    const response = await fetch(url, config);

    if (response.status === 204) {
        return null;
    }

    if (!response.ok) {
        let errorMessage = `HTTP ${response.status} ${response.statusText}`;
        try {
            const errorBody = await response.json();
            errorMessage = errorBody.message || errorBody.error || JSON.stringify(errorBody);
        } catch (e) {
            // ignore JSON parse error
        }
        const error = new Error(errorMessage);
        error.status = response.status;
        throw error;
    }

    return response.json();
}

export const PostIncidentReviewApi = {
    // Reviews
    async fetchReviews({ status, incidentId, search, page = 0, size = 20 } = {}) {
        const params = new URLSearchParams();
        if (status) params.append('status', status);
        if (incidentId) params.append('incidentId', incidentId);
        if (search) params.append('search', search);
        params.append('page', page);
        params.append('size', size);
        return request(`${API_BASE}/incident-reviews?${params.toString()}`);
    },

    async fetchReviewById(id) {
        return request(`${API_BASE}/incident-reviews/${id}`);
    },

    async fetchReviewByReference(reference) {
        return request(`${API_BASE}/incident-reviews/reference/${encodeURIComponent(reference)}`);
    },

    async fetchReviewByIncidentId(incidentId) {
        return request(`${API_BASE}/incident-reviews/incident/${incidentId}`);
    },

    async createReview(payload) {
        return request(`${API_BASE}/incident-reviews`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async updateReview(id, payload) {
        return request(`${API_BASE}/incident-reviews/${id}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async assignReviewLead(id, payload) {
        return request(`${API_BASE}/incident-reviews/${id}/lead`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async updateReviewStatus(id, status, reason) {
        const params = new URLSearchParams();
        params.append('status', status);
        if (reason) params.append('reason', reason);
        return request(`${API_BASE}/incident-reviews/${id}/status?${params.toString()}`, {
            method: 'PUT'
        });
    },

    async closeReview(id, payload = {}) {
        return request(`${API_BASE}/incident-reviews/${id}/close`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async fetchClosureEligibility(id) {
        return request(`${API_BASE}/incident-reviews/${id}/closure-eligibility`);
    },

    async fetchWorkspaceMetrics() {
        return request(`${API_BASE}/incident-reviews/metrics`);
    },

    // Participants
    async fetchParticipants(reviewId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/participants`);
    },

    async addParticipant(reviewId, payload) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/participants`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async removeParticipant(reviewId, participantId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/participants/${participantId}`, {
            method: 'DELETE'
        });
    },

    // Findings
    async fetchFindings(reviewId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/findings`);
    },

    async fetchFindingById(reviewId, findingId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/findings/${findingId}`);
    },

    async createFinding(reviewId, payload) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/findings`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async updateFinding(reviewId, findingId, payload) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/findings/${findingId}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async deleteFinding(reviewId, findingId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/findings/${findingId}`, {
            method: 'DELETE'
        });
    },

    // Timeline & Evidence
    async fetchTimeline(reviewId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/timeline`);
    },

    async addTimelineAnnotation(reviewId, payload) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/timeline/annotations`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async deleteTimelineAnnotation(reviewId, annotationId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/timeline/annotations/${annotationId}`, {
            method: 'DELETE'
        });
    },

    async fetchEvidence(reviewId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/timeline/evidence`);
    },

    async attachEvidence(reviewId, payload) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/timeline/evidence`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async removeEvidence(reviewId, evidenceId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/timeline/evidence/${evidenceId}`, {
            method: 'DELETE'
        });
    },

    // Report
    async fetchLatestReport(reviewId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/reports/latest`);
    },

    async fetchReportHistory(reviewId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/reports/history`);
    },

    async fetchReportByVersion(reviewId, versionNumber) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/reports/version/${versionNumber}`);
    },

    async saveReportDraft(reviewId, payload) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/reports/draft`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async submitReportForApproval(reviewId, payload = {}) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/reports/submit`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async processReportApproval(reviewId, payload) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/reports/approval`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    // Corrective & Preventive Actions (CAPA)
    async fetchActionsForReview(reviewId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/actions`);
    },

    async createAction(reviewId, payload) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/actions`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async fetchAllActions({ status, priority, ownerUserId, reviewId, page = 0, size = 20 } = {}) {
        const params = new URLSearchParams();
        if (status) params.append('status', status);
        if (priority) params.append('priority', priority);
        if (ownerUserId) params.append('ownerUserId', ownerUserId);
        if (reviewId) params.append('reviewId', reviewId);
        params.append('page', page);
        params.append('size', size);
        return request(`${API_BASE}/corrective-actions?${params.toString()}`);
    },

    async fetchActionById(actionId) {
        return request(`${API_BASE}/corrective-actions/${actionId}`);
    },

    async updateAction(actionId, payload) {
        return request(`${API_BASE}/corrective-actions/${actionId}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async submitActionForVerification(actionId, payload) {
        return request(`${API_BASE}/corrective-actions/${actionId}/submit-verification`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async verifyAction(actionId, payload) {
        return request(`${API_BASE}/corrective-actions/${actionId}/verify`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async deleteAction(actionId) {
        return request(`${API_BASE}/corrective-actions/${actionId}`, {
            method: 'DELETE'
        });
    },

    // Audit logs
    async fetchAuditLogs(reviewId) {
        return request(`${API_BASE}/incident-reviews/${reviewId}/audit-logs`);
    }
};

export default PostIncidentReviewApi;

