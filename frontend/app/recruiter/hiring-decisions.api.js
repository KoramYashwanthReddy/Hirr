/**
 * HirrApp Hiring Decision, Approval Workflow & Decision Consistency Engine API Client Adapter
 * Module 24 - Vanilla JavaScript (Zero build step, fetch API)
 */
(function (global) {
    'use strict';

    const BASE_DECISION_URL = '/api/v1/recruitment/decisions';

    function getAuthHeaders(companyId) {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        };
        if (token) {
            headers['Authorization'] = 'Bearer ' + token;
        }
        if (companyId) {
            headers['X-Company-Id'] = companyId;
        }
        return headers;
    }

    async function handleResponse(response) {
        if (response.status === 204) {
            return null;
        }
        const data = await response.json();
        if (!response.ok) {
            const errorMsg = (data && data.message) ? data.message : `HTTP error ${response.status}`;
            const err = new Error(errorMsg);
            err.status = response.status;
            err.payload = data;
            throw err;
        }
        return data.data !== undefined ? data.data : data;
    }

    const HiringDecisionApi = {
        /**
         * Evaluate hiring decision eligibility, validation blockers, and interview evaluation status.
         */
        async evaluateEligibility(applicationId, companyId) {
            let url = `${BASE_DECISION_URL}/eligibility?applicationId=${applicationId}`;
            if (companyId) {
                url += `&companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Save a hiring decision draft without advancing application state.
         */
        async saveDraft(request, companyId) {
            let url = `${BASE_DECISION_URL}/draft`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'POST',
                headers: getAuthHeaders(companyId),
                body: JSON.stringify(request)
            });
            return handleResponse(res);
        },

        /**
         * Submit a hiring decision for formal approval and canonical lifecycle processing.
         */
        async submitDecision(request, companyId) {
            let url = BASE_DECISION_URL;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'POST',
                headers: getAuthHeaders(companyId),
                body: JSON.stringify(request)
            });
            return handleResponse(res);
        },

        /**
         * Approve a pending hiring decision and advance application to OFFER state.
         */
        async approveDecision(decisionId, approvalNotes, companyId) {
            let url = `${BASE_DECISION_URL}/${decisionId}/approve`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'POST',
                headers: getAuthHeaders(companyId),
                body: JSON.stringify({ approved: true, approvalNotes: approvalNotes || 'Approved' })
            });
            return handleResponse(res);
        },

        /**
         * Reject a decision request without auto-rejecting the candidate application.
         */
        async rejectDecisionRequest(decisionId, reason, companyId) {
            let url = `${BASE_DECISION_URL}/${decisionId}/reject`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'POST',
                headers: getAuthHeaders(companyId),
                body: JSON.stringify({ reason: reason || 'Decision request rejected by reviewer' })
            });
            return handleResponse(res);
        },

        /**
         * Return a hiring decision to the submitter for revision and additional evidence.
         */
        async returnForRevision(decisionId, reason, companyId) {
            let url = `${BASE_DECISION_URL}/${decisionId}/return`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'POST',
                headers: getAuthHeaders(companyId),
                body: JSON.stringify({ reason: reason })
            });
            return handleResponse(res);
        },

        /**
         * Supersede / revise a finalized or pending decision with a new revision record.
         */
        async supersedeDecision(decisionId, newRequest, companyId) {
            let url = `${BASE_DECISION_URL}/${decisionId}/supersede`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'POST',
                headers: getAuthHeaders(companyId),
                body: JSON.stringify(newRequest)
            });
            return handleResponse(res);
        },

        /**
         * Apply an executive override to a hiring decision with documented business justification.
         */
        async overrideDecision(decisionId, overrideRequest, companyId) {
            let url = `${BASE_DECISION_URL}/${decisionId}/override`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'POST',
                headers: getAuthHeaders(companyId),
                body: JSON.stringify(overrideRequest)
            });
            return handleResponse(res);
        },

        /**
         * Get a hiring decision by unique ID.
         */
        async getDecisionById(decisionId, companyId) {
            let url = `${BASE_DECISION_URL}/${decisionId}`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Retrieve the audit trail and action history for a hiring decision.
         */
        async getDecisionHistory(decisionId, companyId) {
            let url = `${BASE_DECISION_URL}/${decisionId}/history`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Get active un-superseded decision for an application.
         */
        async getActiveDecisionForApplication(applicationId, companyId) {
            let url = `${BASE_DECISION_URL}/applications/${applicationId}`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * List pending decisions awaiting approval (for approver dashboard).
         */
        async getPendingApprovals(page = 0, size = 10, companyId) {
            let url = `${BASE_DECISION_URL}/pending?page=${page}&size=${size}`;
            if (companyId) {
                url += `&companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Module 25 contract: Evaluate offer eligibility for an application.
         */
        async getOfferEligibility(applicationId, companyId) {
            let url = `${BASE_DECISION_URL}/offer-eligibility/${applicationId}`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        }
    };

    if (typeof module !== 'undefined' && module.exports) {
        module.exports = HiringDecisionApi;
    } else {
        global.HiringDecisionApi = HiringDecisionApi;
    }
})(typeof window !== 'undefined' ? window : this);

