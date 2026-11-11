/**
 * API client for Module 28 — Existing Resume Intelligence Engine Integration
 */
const ReferralResumeApi = (() => {
    const BASE_URL = '/api/v1/referral/resume-intelligence';

    async function request(endpoint, options = {}) {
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

        const response = await fetch(`${BASE_URL}${endpoint}`, {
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
        getStatus: (submissionId) => request(`/status/${submissionId}`),
        getProfile: (submissionId) => request(`/profile/${submissionId}`),
        getSkills: (submissionId) => request(`/skills/${submissionId}`),
        reprocess: (submissionId, reason) => request(`/reprocess/${submissionId}`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        }),
        linkResume: (submissionId, documentId, version) => request('/link', {
            method: 'POST',
            body: JSON.stringify({ submissionId, documentId, version })
        }),
        getCandidateResumes: () => request('/candidate/resumes')
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = ReferralResumeApi;
}

export default ReferralResumeApi;
