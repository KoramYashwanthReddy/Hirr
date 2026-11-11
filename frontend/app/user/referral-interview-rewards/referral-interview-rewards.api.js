/**
 * API client for Module 33 — Interview Scheduling Events & Conditional Micro-Reward Eligibility
 */
const ReferralInterviewRewardsApi = (() => {
    const BASE_URL = '/api/v1/referral/interview-rewards';
    const ADMIN_URL = '/api/v1/admin/referral/interview-rewards';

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
        getEligibilityForInterview: (interviewId) =>
            request(`${BASE_URL}/interview/${interviewId}`),

        getEligibilitiesForApplication: (applicationId) =>
            request(`${BASE_URL}/application/${applicationId}`),

        getEligibilitiesForReferral: (referralSubmissionId) =>
            request(`${BASE_URL}/referral/${referralSubmissionId}`),

        getEligibilityById: (eligibilityId) =>
            request(`${BASE_URL}/${eligibilityId}`),

        getDecisionExplanation: (eligibilityId) =>
            request(`${BASE_URL}/${eligibilityId}/explanation`),

        reevaluateEligibility: (eligibilityId) =>
            request(`${BASE_URL}/${eligibilityId}/re-evaluate`, {
                method: 'POST'
            }),

        listPendingReview: (companyId = null, page = 0, size = 20) => {
            const params = new URLSearchParams();
            if (companyId) {
                params.append('companyId', companyId);
            }
            params.append('page', page);
            params.append('size', size);
            return request(`${ADMIN_URL}/pending-review?${params.toString()}`);
        },

        resolvePendingEligibility: (eligibilityId, payload) =>
            request(`${ADMIN_URL}/${eligibilityId}/resolve`, {
                method: 'POST',
                body: JSON.stringify(payload)
            })
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { ReferralInterviewRewardsApi };
}

export default ReferralInterviewRewardsApi;
export { ReferralInterviewRewardsApi };
