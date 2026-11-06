/**
 * HirrApp Resume Extraction Review & Approval API Client
 * Enterprise Resume Intelligence & Profile Enrichment — Module 15
 */
export class ResumeReviewApi {
    constructor(baseUrl = '') {
        this.baseUrl = baseUrl;
    }

    getAuthHeaders() {
        const token = (typeof localStorage !== 'undefined')
            ? (localStorage.getItem('hyrr_access_token') ||
               localStorage.getItem('auth_token') ||
               localStorage.getItem('token') || '')
            : '';
        return token ? { 'Authorization': `Bearer ${token}` } : {};
    }

    async createOrGetStaging(documentId) {
        const response = await fetch(`${this.baseUrl}/api/v1/resume-review/stages/create?documentId=${documentId}`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create or retrieve staging record (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getStagingById(stagingId) {
        const response = await fetch(`${this.baseUrl}/api/v1/resume-review/${stagingId}`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to load staging record (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getStagingByDocumentId(documentId) {
        const response = await fetch(`${this.baseUrl}/api/v1/resume-review/document/${documentId}`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to load staging for document (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getStagingByVersionId(versionId) {
        const response = await fetch(`${this.baseUrl}/api/v1/resume-review/version/${versionId}`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to load staging for version (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async listMyReviews() {
        const response = await fetch(`${this.baseUrl}/api/v1/resume-review/my-reviews`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to list staging reviews (${response.status})`);
        }
        const json = await response.json();
        return json.data || [];
    }

    async startReview(stagingId) {
        const response = await fetch(`${this.baseUrl}/api/v1/resume-review/${stagingId}/start`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to start review (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async saveDraft(stagingId, revisionNumber, editedData, notes = null) {
        const response = await fetch(`${this.baseUrl}/api/v1/resume-review/${stagingId}/draft`, {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            },
            body: JSON.stringify({
                revisionNumber,
                editedData,
                notes
            })
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to save review draft (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async submitReview(stagingId, revisionNumber, editedData, notes = null) {
        const response = await fetch(`${this.baseUrl}/api/v1/resume-review/${stagingId}/submit`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            },
            body: JSON.stringify({
                revisionNumber,
                editedData,
                notes
            })
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to submit review (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async approveReview(stagingId, approvedData = null, notes = null) {
        const response = await fetch(`${this.baseUrl}/api/v1/resume-review/${stagingId}/approve`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            },
            body: JSON.stringify({
                notes,
                approvedData
            })
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to approve review and publish profile (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async requestChanges(stagingId, reason) {
        const response = await fetch(`${this.baseUrl}/api/v1/resume-review/${stagingId}/request-changes`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            },
            body: JSON.stringify({
                reason
            })
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to request changes (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getReviewHistory(stagingId) {
        const response = await fetch(`${this.baseUrl}/api/v1/resume-review/${stagingId}/history`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to load review history (${response.status})`);
        }
        const json = await response.json();
        return json.data || [];
    }
}

