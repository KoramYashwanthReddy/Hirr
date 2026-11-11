/**
 * API client for Module 35 — Candidate Rejection, Withdrawal, Cancellation & Early Termination Handling
 */
const ReferralOutcomesApi = (() => {
    const BASE_URL = '/api/v1/referral/outcomes';
    const ADMIN_URL = '/api/v1/admin/referral/outcomes';

    async function request(url, options = {}) {
        let token = null;
        try {
            if (typeof localStorage !== 'undefined') {
                token = localStorage.getItem('token');
            } else if (typeof sessionStorage !== 'undefined') {
                token = sessionStorage.getItem('token');
            }
        } catch (_) {}

        const headers = {
            'Content-Type': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
            ...options.headers
        };

        const response = await fetch(url, {
            ...options,
            headers
        });

        if (!response.ok) {
            let errorMsg = `HTTP ${response.status}: ${response.statusText}`;
            try {
                const errData = await response.json();
                errorMsg = errData.message || errorMsg;
            } catch (_) {}
            throw new Error(errorMsg);
        }

        const json = await response.json();
        return json.data;
    }

    return {
        rejectApplication: (applicationId, payload) =>
            request(`${BASE_URL}/application/${applicationId}/reject`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        withdrawApplication: (applicationId, payload = {}) =>
            request(`${BASE_URL}/application/${applicationId}/withdraw`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        cancelInterview: (applicationId, payload) =>
            request(`${BASE_URL}/application/${applicationId}/interview/cancel`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        recordInterviewNoShow: (applicationId, payload) =>
            request(`${BASE_URL}/application/${applicationId}/interview/no-show`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        withdrawOffer: (applicationId, payload) =>
            request(`${BASE_URL}/application/${applicationId}/offer/withdraw`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        cancelJob: (jobId, payload) =>
            request(`${BASE_URL}/job/${jobId}/cancel`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        recordEarlyTermination: (payload) =>
            request(`${BASE_URL}/early-termination`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        getOutcomesByApplication: (applicationId) =>
            request(`${BASE_URL}/application/${applicationId}`),

        getOutcomesBySubmission: (referralSubmissionId) =>
            request(`${BASE_URL}/submission/${referralSubmissionId}`),

        getPolicyExplanation: (outcomeId) =>
            request(`${BASE_URL}/${outcomeId}/explanation`),

        listPendingEarlyTerminations: (companyId = null, page = 0, size = 20) => {
            const params = new URLSearchParams();
            if (companyId) {
                params.append('companyId', companyId);
            }
            params.append('page', page);
            params.append('size', size);
            return request(`${ADMIN_URL}/early-termination/pending-review?${params.toString()}`);
        },

        resolveEarlyTermination: (earlyTerminationId, payload) =>
            request(`${ADMIN_URL}/early-termination/${earlyTerminationId}/resolve`, {
                method: 'POST',
                body: JSON.stringify(payload)
            })
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { ReferralOutcomesApi };
}

export default ReferralOutcomesApi;
export { ReferralOutcomesApi };

