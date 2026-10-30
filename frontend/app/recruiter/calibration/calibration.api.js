/**
 * Collaborative Hiring Calibration & Decision Consensus Workspace API Client
 * HirrApp Module 55
 */
(function(window) {
    'use strict';

    const API_BASE = '/api/v1/recruiter/calibration';

    function getAuthHeaders() {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    async function handleResponse(response) {
        if (!response.ok) {
            let errorMsg = `HTTP Error ${response.status}`;
            try {
                const errJson = await response.json();
                errorMsg = errJson.message || errJson.denialReason || errorMsg;
            } catch (e) {
                // Ignore parse failure
            }
            throw new Error(errorMsg);
        }
        const json = await response.json();
        return json.data !== undefined ? json.data : json;
    }

    const CalibrationApi = {
        // Workspace
        async getWorkspace(companyId, applicationId) {
            const res = await fetch(`${API_BASE}/workspaces?companyId=${encodeURIComponent(companyId)}&applicationId=${encodeURIComponent(applicationId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getWorkspaceById(companyId, workspaceId) {
            const res = await fetch(`${API_BASE}/workspaces/${encodeURIComponent(workspaceId)}?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        // Reviewers & Scorecard Comparison
        async getReviewers(companyId, workspaceId) {
            const res = await fetch(`${API_BASE}/workspaces/${encodeURIComponent(workspaceId)}/reviewers?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getScorecardMatrix(companyId, workspaceId) {
            const res = await fetch(`${API_BASE}/workspaces/${encodeURIComponent(workspaceId)}/scorecard-matrix?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        // Discussion Topics & Comments
        async getTopics(companyId, workspaceId) {
            const res = await fetch(`${API_BASE}/workspaces/${encodeURIComponent(workspaceId)}/topics?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async createTopic(companyId, workspaceId, topicData) {
            const res = await fetch(`${API_BASE}/workspaces/${encodeURIComponent(workspaceId)}/topics?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(topicData)
            });
            return handleResponse(res);
        },

        async resolveTopic(companyId, topicId, resolveData) {
            const res = await fetch(`${API_BASE}/topics/${encodeURIComponent(topicId)}/resolve?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(resolveData)
            });
            return handleResponse(res);
        },

        async addComment(companyId, topicId, commentData) {
            const res = await fetch(`${API_BASE}/topics/${encodeURIComponent(topicId)}/comments?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(commentData)
            });
            return handleResponse(res);
        },

        // Action Items
        async getActions(companyId, workspaceId) {
            const res = await fetch(`${API_BASE}/workspaces/${encodeURIComponent(workspaceId)}/actions?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async createAction(companyId, workspaceId, actionData) {
            const res = await fetch(`${API_BASE}/workspaces/${encodeURIComponent(workspaceId)}/actions?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(actionData)
            });
            return handleResponse(res);
        },

        async resolveAction(companyId, actionItemId, resolveData) {
            const res = await fetch(`${API_BASE}/actions/${encodeURIComponent(actionItemId)}/resolve?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(resolveData || {})
            });
            return handleResponse(res);
        },

        // Consensus & Readiness
        async recordConsensus(companyId, workspaceId, consensusData) {
            const res = await fetch(`${API_BASE}/workspaces/${encodeURIComponent(workspaceId)}/consensus?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(consensusData)
            });
            return handleResponse(res);
        },

        async getConsensusHistory(companyId, workspaceId) {
            const res = await fetch(`${API_BASE}/workspaces/${encodeURIComponent(workspaceId)}/consensus-history?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getReadiness(companyId, workspaceId) {
            const res = await fetch(`${API_BASE}/workspaces/${encodeURIComponent(workspaceId)}/readiness?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async submitOfficialDecision(companyId, workspaceId, decisionData) {
            const res = await fetch(`${API_BASE}/workspaces/${encodeURIComponent(workspaceId)}/official-decision?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(decisionData)
            });
            return handleResponse(res);
        }
    };

    window.CalibrationApi = CalibrationApi;
})(typeof window !== 'undefined' ? window : globalThis);
