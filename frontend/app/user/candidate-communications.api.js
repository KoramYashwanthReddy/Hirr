/**
 * Module 28 — Candidate, Recruiter & Interview Communication Management
 * Candidate Portal API Adapter (Vanilla JavaScript)
 */
(function (global) {
    'use strict';

    const BASE_URL = '/api/v1/candidate/communications';

    async function request(url, options = {}) {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        const headers = {
            'Content-Type': 'application/json',
            ...(options.headers || {})
        };
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        const response = await fetch(url, { ...options, headers });
        const data = await response.json().catch(() => ({}));
        if (!response.ok) {
            const error = new Error(data.message || `HTTP error ${response.status}`);
            error.status = response.status;
            error.data = data;
            throw error;
        }
        return data;
    }

    const CandidateCommunicationsApi = {
        /**
         * Fetch all communications for the authenticated candidate.
         */
        getMyCommunications: async function () {
            return request(`${BASE_URL}/my`, {
                method: 'GET'
            });
        },

        /**
         * Mark a communication as read by candidate.
         */
        markAsRead: async function (communicationId) {
            return request(`${BASE_URL}/${encodeURIComponent(communicationId)}/read`, {
                method: 'POST'
            });
        },

        /**
         * Submit a candidate reply to a recruiter communication.
         */
        reply: async function (communicationId, message) {
            return request(`${BASE_URL}/${encodeURIComponent(communicationId)}/reply`, {
                method: 'POST',
                body: JSON.stringify({ message })
            });
        }
    };

    if (typeof module !== 'undefined' && module.exports) {
        module.exports = CandidateCommunicationsApi;
    } else {
        global.CandidateCommunicationsApi = CandidateCommunicationsApi;
    }
})(typeof window !== 'undefined' ? window : globalThis);

