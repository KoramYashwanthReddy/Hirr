/**
 * HirrApp Calendar Integration & Synchronization API Client
 * Pure Vanilla JavaScript (ES6+) for Recruiter & Interviewer Workspaces
 */
const CalendarSyncApi = (() => {
    'use strict';

    function getAuthHeaders() {
        const token = sessionStorage.getItem('token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    async function handleResponse(res) {
        if (!res.ok) {
            let errorMsg = `HTTP Error ${res.status}: ${res.statusText}`;
            try {
                const body = await res.json();
                if (body && (body.message || body.error)) {
                    errorMsg = body.message || body.error;
                }
            } catch (e) {
                // not json
            }
            throw new Error(errorMsg);
        }
        return res.json();
    }

    return {
        /**
         * Fetch current user's connected calendar accounts.
         */
        async getConnections() {
            const res = await fetch('/api/calendar/connections', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        /**
         * Disconnect a linked calendar provider.
         */
        async disconnect(connectionId) {
            const res = await fetch(`/api/calendar/connections/${encodeURIComponent(connectionId)}`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        /**
         * Initiate OAuth connect flow for a provider ('GOOGLE' or 'MICROSOFT').
         */
        async initiateConnect(provider) {
            const res = await fetch(`/api/calendar/${encodeURIComponent(provider.toUpperCase())}/connect`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        /**
         * Query external calendar synchronization status for a specific interview.
         */
        async getInterviewSyncStatus(interviewId) {
            const res = await fetch(`/api/interviews/${encodeURIComponent(interviewId)}/calendar`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        /**
         * Manually synchronize an interview to the user's active calendar.
         */
        async syncInterview(interviewId) {
            const res = await fetch(`/api/interviews/${encodeURIComponent(interviewId)}/calendar/sync`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        /**
         * Retry all failed calendar synchronizations.
         */
        async retryFailedSyncs() {
            const res = await fetch('/api/calendar/sync/retry-failed', {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        /**
         * Generate download URL for interview .ics file.
         */
        getIcsDownloadUrl(interviewId) {
            return `/api/interviews/${encodeURIComponent(interviewId)}/calendar.ics`;
        }
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = CalendarSyncApi;
}

