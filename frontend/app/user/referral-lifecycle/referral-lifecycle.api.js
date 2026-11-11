/**
 * API client for Referral Lifecycle State Machine & Transition Validation
 */
const ReferralLifecycleApi = (() => {
    const BASE_URL = '/api/v1/referral/lifecycle';
    const ADMIN_URL = '/api/v1/admin/referral-lifecycle';

    async function request(url, options = {}) {
        let token = null;
        try {
            if (typeof localStorage !== 'undefined') {
                token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            } else if (typeof sessionStorage !== 'undefined') {
                token = sessionStorage.getItem('hyrr_access_token') || sessionStorage.getItem('auth_token') || sessionStorage.getItem('token');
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
        getLifecycleState: (submissionId) =>
            request(`${BASE_URL}/${submissionId}`),

        getAvailableTransitions: (submissionId) =>
            request(`${BASE_URL}/${submissionId}/available-transitions`),

        executeTransition: (submissionId, transitionRequest) =>
            request(`${BASE_URL}/${submissionId}/transition`, {
                method: 'POST',
                body: JSON.stringify(transitionRequest)
            }),

        getTransitionHistory: (submissionId, page = 0, size = 20) =>
            request(`${BASE_URL}/${submissionId}/history?page=${page}&size=${size}`),

        executeAdminOverride: (submissionId, overrideRequest) =>
            request(`${ADMIN_URL}/${submissionId}/override`, {
                method: 'POST',
                body: JSON.stringify(overrideRequest)
            }),

        getUserReferrals: (page = 0, size = 10) =>
            request(`/api/v1/referrals/candidate-center/progress?page=${page}&size=${size}`).catch(() => null)
    };
})();

if (typeof window !== 'undefined') {
    window.ReferralLifecycleApi = ReferralLifecycleApi;
}

if (typeof module !== 'undefined' && module.exports) {
    module.exports = ReferralLifecycleApi;
}

export default ReferralLifecycleApi;
