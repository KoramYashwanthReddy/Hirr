/**
 * API client for Module 30 — Candidate Application Attribution & Recruitment Record Linking
 */
const ReferralApplicationLinkingApi = (() => {
    const BASE_URL = '/api/v1/referral/application-linking';
    const ADMIN_URL = '/api/v1/admin/referral-application-linking';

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
        validateLinkage: (jobApplicationId, referralSubmissionId) =>
            request(`${BASE_URL}/validate`, {
                method: 'POST',
                body: JSON.stringify({ jobApplicationId, referralSubmissionId })
            }),

        linkReferralToApplication: (linkRequest) =>
            request(`${BASE_URL}/link`, {
                method: 'POST',
                body: JSON.stringify(linkRequest)
            }),

        getApplicationAttribution: (jobApplicationId) =>
            request(`${BASE_URL}/applications/${jobApplicationId}`),

        getReferralApplications: (referralSubmissionId) =>
            request(`${BASE_URL}/submissions/${referralSubmissionId}`),

        getPendingConflicts: (companyId) => {
            const params = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
            return request(`${ADMIN_URL}/conflicts${params}`);
        },

        resolveConflict: (conflictId, resolveRequest) =>
            request(`${ADMIN_URL}/conflicts/${conflictId}/resolve`, {
                method: 'POST',
                body: JSON.stringify(resolveRequest)
            }),

        getApplicationLinkageHistory: (jobApplicationId) =>
            request(`${ADMIN_URL}/applications/${jobApplicationId}/history`)
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = ReferralApplicationLinkingApi;
}

export default ReferralApplicationLinkingApi;

