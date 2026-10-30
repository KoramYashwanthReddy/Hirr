/**
 * Module 27 — Pre-Hire Verification, Onboarding Prerequisites & Final Hiring Confirmation
 * Recruiter API Adapter (Vanilla JavaScript)
 */
(function (global) {
    'use strict';

    const BASE_URL = '/api/v1/recruitment/pre-hire';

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

    const PreHireVerificationApi = {
        /**
         * Initiate a pre-hire verification workflow for an accepted offer.
         */
        createWorkflow: async function (companyId, applicationId, targetStartDate, notes, customRequirementTemplateIds) {
            const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
            return request(`${BASE_URL}/workflows${query}`, {
                method: 'POST',
                body: JSON.stringify({
                    applicationId,
                    targetStartDate,
                    notes,
                    customRequirementTemplateIds: customRequirementTemplateIds || []
                })
            });
        },

        /**
         * Fetch a pre-hire workflow by its ID.
         */
        getWorkflowById: async function (companyId, workflowId) {
            const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
            return request(`${BASE_URL}/workflows/${encodeURIComponent(workflowId)}${query}`, {
                method: 'GET'
            });
        },

        /**
         * Fetch a pre-hire workflow for an application.
         */
        getWorkflowByApplicationId: async function (companyId, applicationId) {
            const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
            return request(`${BASE_URL}/workflows/application/${encodeURIComponent(applicationId)}${query}`, {
                method: 'GET'
            });
        },

        /**
         * Review a verification case (VERIFIED, FAILED, or ADDITIONAL_INFO_REQUIRED).
         */
        reviewCase: async function (companyId, caseId, status, reviewNotes, failureReason) {
            const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
            return request(`${BASE_URL}/cases/${encodeURIComponent(caseId)}/review${query}`, {
                method: 'POST',
                body: JSON.stringify({
                    status,
                    reviewNotes,
                    failureReason: status === 'FAILED' ? failureReason : null
                })
            });
        },

        /**
         * Record an explicit authorized waiver for a verification case.
         */
        waiveCase: async function (companyId, caseId, waiverReason) {
            const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
            return request(`${BASE_URL}/cases/${encodeURIComponent(caseId)}/waive${query}`, {
                method: 'POST',
                body: JSON.stringify({
                    waiverReason
                })
            });
        },

        /**
         * Authoritatively evaluate hiring readiness for a workflow on the backend.
         */
        evaluateReadiness: async function (companyId, workflowId) {
            const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
            return request(`${BASE_URL}/workflows/${encodeURIComponent(workflowId)}/readiness${query}`, {
                method: 'GET'
            });
        },

        /**
         * Confirm final hiring and advance application to HIRED status.
         */
        confirmFinalHiring: async function (companyId, workflowId, confirmationNotes, idempotencyKey) {
            const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
            return request(`${BASE_URL}/workflows/${encodeURIComponent(workflowId)}/confirm-hiring${query}`, {
                method: 'POST',
                body: JSON.stringify({
                    confirmationNotes,
                    idempotencyKey: idempotencyKey || ('CONFIRM-' + workflowId + '-' + Date.now())
                })
            });
        },

        /**
         * UI Helper: Render verification case status badge.
         */
        renderStatusBadge: function (status, isWaived) {
            if (isWaived || status === 'WAIVED') {
                return '<span class="badge badge-warning" style="background:#fef3c7;color:#92400e;padding:4px 8px;border-radius:4px;font-weight:600;">WAIVED</span>';
            }
            switch (status) {
                case 'VERIFIED':
                    return '<span class="badge badge-success" style="background:#d1fae5;color:#065f46;padding:4px 8px;border-radius:4px;font-weight:600;">VERIFIED</span>';
                case 'FAILED':
                    return '<span class="badge badge-danger" style="background:#fee2e2;color:#991b1b;padding:4px 8px;border-radius:4px;font-weight:600;">FAILED</span>';
                case 'ADDITIONAL_INFO_REQUIRED':
                    return '<span class="badge badge-info" style="background:#e0f2fe;color:#0369a1;padding:4px 8px;border-radius:4px;font-weight:600;">ADDITIONAL INFO NEEDED</span>';
                case 'SUBMITTED':
                case 'UNDER_REVIEW':
                    return '<span class="badge badge-primary" style="background:#ede9fe;color:#5b21b6;padding:4px 8px;border-radius:4px;font-weight:600;">UNDER REVIEW</span>';
                case 'AWAITING_CANDIDATE_INFO':
                default:
                    return '<span class="badge badge-secondary" style="background:#f3f4f6;color:#374151;padding:4px 8px;border-radius:4px;font-weight:600;">AWAITING SUBMISSION</span>';
            }
        },

        /**
         * UI Helper: Render hiring readiness alert box.
         */
        renderReadinessAlert: function (readiness) {
            if (!readiness) return '';
            if (readiness.isReadyForFinalConfirmation) {
                return `
                    <div class="alert alert-success" style="background:#ecfdf5;border:1px solid #10b981;border-radius:8px;padding:16px;margin-bottom:16px;">
                        <h4 style="color:#065f46;margin-top:0;font-weight:700;">Ready for Final Hiring Confirmation</h4>
                        <p style="color:#047857;margin-bottom:0;">All ${readiness.mandatoryCases} mandatory pre-hire prerequisites have been satisfied (${readiness.verifiedMandatoryCases} verified, ${readiness.waivedMandatoryCases} waived).</p>
                    </div>`;
            } else {
                const blockerList = (readiness.blockers || []).map(b => `<li>${b}</li>`).join('');
                return `
                    <div class="alert alert-warning" style="background:#fffbeb;border:1px solid #f59e0b;border-radius:8px;padding:16px;margin-bottom:16px;">
                        <h4 style="color:#92400e;margin-top:0;font-weight:700;">Hiring Blocked: Mandatory Prerequisites Pending</h4>
                        <ul style="color:#b45309;margin-bottom:0;padding-left:20px;">${blockerList}</ul>
                    </div>`;
            }
        }
    };

    global.PreHireVerificationApi = PreHireVerificationApi;
})(typeof window !== 'undefined' ? window : this);

