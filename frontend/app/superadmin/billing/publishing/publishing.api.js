/**
 * Super Admin Controlled Plan Publishing & Billing Configuration API Client (Module 52)
 */
const PublishingApi = (function() {
    'use strict';

    function getAuthHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        };
    }

    async function request(url, options = {}) {
        const finalOptions = {
            ...options,
            headers: {
                ...getAuthHeaders(),
                ...(options.headers || {})
            }
        };

        const res = await fetch(url, finalOptions);
        const data = await res.json().catch(() => null);

        if (!res.ok) {
            const errorMsg = data && (data.message || data.error) ? (data.message || data.error) : `HTTP ${res.status}: ${res.statusText}`;
            const error = new Error(errorMsg);
            error.status = res.status;
            error.data = data;
            throw error;
        }

        return data ? (data.data !== undefined ? data.data : data) : null;
    }

    return {
        getOverview: () => request('/api/super-admin/billing/publishing/overview'),

        getPlans: () => request('/api/super-admin/billing/plans'),
        getPlanVersions: (planId) => request(`/api/super-admin/billing/plans/${planId}/versions`),
        getPlanVersion: (versionId) => request(`/api/super-admin/billing/plans/versions/${versionId}`),

        createDraftVersion: (planId, payload) => request(`/api/super-admin/billing/plans/${planId}/versions`, {
            method: 'POST',
            body: JSON.stringify(payload)
        }),

        updateDraftVersion: (versionId, payload) => request(`/api/super-admin/billing/plans/versions/${versionId}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        }),

        cloneVersionAsDraft: (versionId, changeSummary) => request(`/api/super-admin/billing/plans/versions/${versionId}/clone`, {
            method: 'POST',
            body: JSON.stringify({ changeSummary })
        }),

        validateDraft: (versionId) => request(`/api/super-admin/billing/publishing/plans/${versionId}/validate`, {
            method: 'POST'
        }),

        previewDiff: (draftVersionId) => request(`/api/super-admin/billing/publishing/plans/${draftVersionId}/diff`),

        submitForApproval: (versionId, notes) => request(`/api/super-admin/billing/publishing/plans/${versionId}/submit-approval`, {
            method: 'POST',
            body: JSON.stringify({ notes })
        }),

        approveVersion: (versionId, notes) => request(`/api/super-admin/billing/publishing/plans/${versionId}/approve`, {
            method: 'POST',
            body: JSON.stringify({ notes })
        }),

        rejectVersion: (versionId, reason) => request(`/api/super-admin/billing/publishing/plans/${versionId}/reject`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        }),

        schedulePublication: (versionId, scheduledPublishAt, notes) => request(`/api/super-admin/billing/publishing/plans/${versionId}/schedule`, {
            method: 'POST',
            body: JSON.stringify({ scheduledPublishAt, notes })
        }),

        cancelScheduledPublication: (versionId, reason) => request(`/api/super-admin/billing/publishing/plans/${versionId}/cancel-schedule`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        }),

        publishImmediately: (versionId) => request(`/api/super-admin/billing/publishing/plans/${versionId}/publish-now`, {
            method: 'POST'
        }),

        deprecateVersion: (versionId, reason) => request(`/api/super-admin/billing/publishing/plans/${versionId}/deprecate`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        }),

        retireVersion: (versionId, reason) => request(`/api/super-admin/billing/publishing/plans/${versionId}/retire`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        }),

        getRetirementImpact: (planId) => request(`/api/super-admin/billing/publishing/plans/retirement-impact/${planId}`),

        getConfiguration: () => request('/api/super-admin/billing/publishing/configuration'),

        updateConfiguration: (payload) => request('/api/super-admin/billing/publishing/configuration', {
            method: 'PUT',
            body: JSON.stringify(payload)
        }),

        executeDueScheduled: () => request('/api/super-admin/billing/publishing/scheduled-jobs/execute-due', {
            method: 'POST'
        })
    };
})();
