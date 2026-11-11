/**
 * API client for Module 34 — Verified Hiring, Offer Acceptance & Joining Confirmation
 */
const ReferralHiringApi = (() => {
    const BASE_URL = '/api/v1/referral/hiring';
    const ADMIN_URL = '/api/v1/admin/referral/hiring';
    const CREDITS_URL = '/api/v1/referral-credits-integration';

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
        verifyHiringOutcome: (applicationId, payload = {}) =>
            request(`${BASE_URL}/application/${applicationId}/verify`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        confirmJoining: (applicationId, payload) =>
            request(`${BASE_URL}/application/${applicationId}/confirm-joining`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        revokeJoiningConfirmation: (confirmationId, payload) =>
            request(`${BASE_URL}/joining/${confirmationId}/revoke`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        getVerificationByApplication: (applicationId) =>
            request(`${BASE_URL}/application/${applicationId}/verification`),

        getJoiningByApplication: (applicationId) =>
            request(`${BASE_URL}/application/${applicationId}/joining`),

        getRewardsByApplication: (applicationId) =>
            request(`${BASE_URL}/application/${applicationId}/rewards`),

        getRewardsBySubmission: (referralSubmissionId) =>
            request(`${BASE_URL}/submission/${referralSubmissionId}/rewards`),

        getDecisionExplanation: (eligibilityId) =>
            request(`${BASE_URL}/reward/${eligibilityId}/explanation`),

        listPendingReview: (companyId = null, page = 0, size = 20) => {
            const params = new URLSearchParams();
            if (companyId) {
                params.append('companyId', companyId);
            }
            params.append('page', page);
            params.append('size', size);
            return request(`${ADMIN_URL}/pending-review?${params.toString()}`);
        },

        resolvePendingReward: (eligibilityId, payload) =>
            request(`${ADMIN_URL}/reward/${eligibilityId}/resolve`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        getCreditAccountPosition: (userId) =>
            request(`${CREDITS_URL}/positions/individual/${encodeURIComponent(userId)}`),

        getCreditTransactions: (userId) =>
            request(`${CREDITS_URL}/transactions/individual/${encodeURIComponent(userId)}`),

        getCompanyCreditAwards: (companyId) =>
            request(`${CREDITS_URL}/awards/company/${encodeURIComponent(companyId)}`)
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { ReferralHiringApi };
}

export default ReferralHiringApi;
export { ReferralHiringApi };

