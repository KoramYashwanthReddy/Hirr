/**
 * Module 27 — Pre-Hire Verification, Onboarding Prerequisites & Final Hiring Confirmation
 * Candidate Portal API Adapter (Vanilla JavaScript)
 */
(function (global) {
    'use strict';

    const BASE_URL = '/api/v1/candidate/pre-hire';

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

    const CandidatePreHireApi = {
        /**
         * Fetch current active pre-hire onboarding workflow for candidate.
         */
        getMyWorkflow: async function () {
            return request(`${BASE_URL}/my-workflow`, {
                method: 'GET'
            });
        },

        /**
         * Submit evidence for a verification prerequisite check.
         */
        submitEvidence: async function (caseId, documentId, documentName, documentType, candidateNotes) {
            return request(`${BASE_URL}/cases/${encodeURIComponent(caseId)}/submit-evidence`, {
                method: 'POST',
                body: JSON.stringify({
                    documentId,
                    documentName,
                    documentType,
                    candidateNotes
                })
            });
        },

        /**
         * Get all evidence submissions for a verification case.
         */
        getCaseEvidence: async function (caseId) {
            return request(`${BASE_URL}/cases/${encodeURIComponent(caseId)}/evidence`, {
                method: 'GET'
            });
        },

        /**
         * UI Helper: Render checklist item card for candidate onboarding view.
         */
        renderChecklistCard: function (vCase) {
            const isDone = vCase.status === 'VERIFIED' || vCase.isWaived || vCase.status === 'WAIVED';
            const isActionRequired = vCase.status === 'ADDITIONAL_INFO_REQUIRED' || vCase.status === 'AWAITING_CANDIDATE_INFO';
            const borderCol = isDone ? '#10b981' : (isActionRequired ? '#f59e0b' : '#e5e7eb');

            return `
                <div class="card verification-card" style="border:1px solid ${borderCol};border-radius:8px;padding:16px;margin-bottom:12px;background:#ffffff;">
                    <div style="display:flex;justify-content:space-between;align-items:flex-start;">
                        <div>
                            <h4 style="margin:0 0 6px 0;font-size:16px;color:#111827;">
                                ${vCase.requirementName}
                                ${vCase.isMandatory ? '<span style="color:#ef4444;font-size:12px;margin-left:6px;">* Mandatory</span>' : '<span style="color:#6b7280;font-size:12px;margin-left:6px;">(Optional)</span>'}
                            </h4>
                            <p style="margin:0 0 8px 0;font-size:14px;color:#4b5563;">${vCase.description || ''}</p>
                            ${vCase.reviewNotes ? `<p style="margin:0;font-size:13px;color:#92400e;background:#fef3c7;padding:6px 10px;border-radius:4px;"><strong>Reviewer Feedback:</strong> ${vCase.reviewNotes}</p>` : ''}
                        </div>
                        <div>
                            ${this.renderStatusPill(vCase.status, vCase.isWaived)}
                        </div>
                    </div>
                </div>`;
        },

        renderStatusPill: function (status, isWaived) {
            if (isWaived || status === 'WAIVED') {
                return '<span style="background:#fef3c7;color:#92400e;padding:4px 8px;border-radius:4px;font-size:12px;font-weight:600;">WAIVED</span>';
            }
            switch (status) {
                case 'VERIFIED':
                    return '<span style="background:#d1fae5;color:#065f46;padding:4px 8px;border-radius:4px;font-size:12px;font-weight:600;">VERIFIED</span>';
                case 'FAILED':
                    return '<span style="background:#fee2e2;color:#991b1b;padding:4px 8px;border-radius:4px;font-size:12px;font-weight:600;">FAILED</span>';
                case 'ADDITIONAL_INFO_REQUIRED':
                    return '<span style="background:#fef3c7;color:#b45309;padding:4px 8px;border-radius:4px;font-size:12px;font-weight:600;">ACTION NEEDED</span>';
                case 'SUBMITTED':
                case 'UNDER_REVIEW':
                    return '<span style="background:#ede9fe;color:#5b21b6;padding:4px 8px;border-radius:4px;font-size:12px;font-weight:600;">UNDER REVIEW</span>';
                case 'AWAITING_CANDIDATE_INFO':
                default:
                    return '<span style="background:#f3f4f6;color:#374151;padding:4px 8px;border-radius:4px;font-size:12px;font-weight:600;">AWAITING UPLOAD</span>';
            }
        }
    };

    global.CandidatePreHireApi = CandidatePreHireApi;
})(typeof window !== 'undefined' ? window : this);

