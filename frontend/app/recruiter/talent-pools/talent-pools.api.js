/**
 * Recruiter Talent Pools, Candidate Rediscovery & Saved Cohorts API Client
 * HirrApp Module 54
 */
(function(window) {
    'use strict';

    const API_BASE = '/api/v1/recruiter';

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

    const TalentPoolsApi = {
        // Talent Pools
        async getPools(companyId) {
            const res = await fetch(`${API_BASE}/talent-pools?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getPoolDetail(companyId, poolId) {
            const res = await fetch(`${API_BASE}/talent-pools/${encodeURIComponent(poolId)}?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async createPool(companyId, poolData) {
            const res = await fetch(`${API_BASE}/talent-pools?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(poolData)
            });
            return handleResponse(res);
        },

        async updatePool(companyId, poolId, poolData) {
            const res = await fetch(`${API_BASE}/talent-pools/${encodeURIComponent(poolId)}?companyId=${encodeURIComponent(companyId)}`, {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify(poolData)
            });
            return handleResponse(res);
        },

        async archivePool(companyId, poolId) {
            const res = await fetch(`${API_BASE}/talent-pools/${encodeURIComponent(poolId)}?companyId=${encodeURIComponent(companyId)}`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        // Members
        async getMembers(companyId, poolId) {
            const res = await fetch(`${API_BASE}/talent-pools/${encodeURIComponent(poolId)}/members?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async addMember(companyId, poolId, memberData) {
            const res = await fetch(`${API_BASE}/talent-pools/${encodeURIComponent(poolId)}/members?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(memberData)
            });
            return handleResponse(res);
        },

        async removeMember(companyId, poolId, candidateUserId) {
            const res = await fetch(`${API_BASE}/talent-pools/${encodeURIComponent(poolId)}/members/${encodeURIComponent(candidateUserId)}?companyId=${encodeURIComponent(companyId)}`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        // Tags
        async addTag(companyId, poolId, memberId, tag) {
            const res = await fetch(`${API_BASE}/talent-pools/${encodeURIComponent(poolId)}/members/${encodeURIComponent(memberId)}/tags?companyId=${encodeURIComponent(companyId)}&tag=${encodeURIComponent(tag)}`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async removeTag(companyId, poolId, memberId, tag) {
            const res = await fetch(`${API_BASE}/talent-pools/${encodeURIComponent(poolId)}/members/${encodeURIComponent(memberId)}/tags?companyId=${encodeURIComponent(companyId)}&tag=${encodeURIComponent(tag)}`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        // Recruiter Notes
        async getNotes(companyId, candidateUserId) {
            const res = await fetch(`${API_BASE}/talent-pools/candidates/${encodeURIComponent(candidateUserId)}/notes?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async addNote(companyId, candidateUserId, noteData) {
            const res = await fetch(`${API_BASE}/talent-pools/candidates/${encodeURIComponent(candidateUserId)}/notes?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(noteData)
            });
            return handleResponse(res);
        },

        async deleteNote(companyId, noteId) {
            const res = await fetch(`${API_BASE}/talent-pools/notes/${encodeURIComponent(noteId)}?companyId=${encodeURIComponent(companyId)}`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        // Saved Cohorts
        async getCohorts(companyId) {
            const res = await fetch(`${API_BASE}/cohorts?companyId=${encodeURIComponent(companyId)}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async createCohort(companyId, cohortData) {
            const res = await fetch(`${API_BASE}/cohorts?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(cohortData)
            });
            return handleResponse(res);
        },

        async executeCohort(companyId, cohortId) {
            const res = await fetch(`${API_BASE}/cohorts/${encodeURIComponent(cohortId)}/execute?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async archiveCohort(companyId, cohortId) {
            const res = await fetch(`${API_BASE}/cohorts/${encodeURIComponent(cohortId)}?companyId=${encodeURIComponent(companyId)}`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        // Rediscovery
        async rediscoverCandidates(companyId, filterData) {
            const res = await fetch(`${API_BASE}/rediscovery/search?companyId=${encodeURIComponent(companyId)}`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(filterData || {})
            });
            return handleResponse(res);
        }
    };

    window.TalentPoolsApi = TalentPoolsApi;
})(typeof window !== 'undefined' ? window : globalThis);

