/**
 * API client for Module 29 — Resume Completeness Validation & Referral Eligibility Gate
 */
const ReferralResumeCompletenessApi = (() => {
    const BASE_URL = '/api/v1/referral/resume-completeness';
    const ADMIN_POLICY_URL = '/api/v1/admin/referral-resume-completeness-policies';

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
        evaluate: (evalRequest) => request(`${BASE_URL}/evaluate`, {
            method: 'POST',
            body: JSON.stringify(evalRequest)
        }),
        evaluateSubmission: (submissionId, triggerSource = 'CANDIDATE_RECHECK') =>
            request(`${BASE_URL}/submissions/${submissionId}/evaluate?triggerSource=${encodeURIComponent(triggerSource)}`, {
                method: 'POST'
            }),
        getCurrentValidation: (submissionId) => request(`${BASE_URL}/submissions/${submissionId}/current`),
        getValidationHistory: (submissionId) => request(`${BASE_URL}/submissions/${submissionId}/history`),
        getRemediation: (submissionId) => request(`${BASE_URL}/submissions/${submissionId}/remediation`),
        getValidationByReference: (reference) => request(`${BASE_URL}/validations/${encodeURIComponent(reference)}`),
        getEffectivePolicy: (companyId, jobId, campaignId) => {
            const params = new URLSearchParams();
            if (companyId) params.append('companyId', companyId);
            if (jobId) params.append('jobId', jobId);
            if (campaignId) params.append('campaignId', campaignId);
            return request(`${ADMIN_POLICY_URL}/effective?${params.toString()}`);
        }
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = ReferralResumeCompletenessApi;
}

export default ReferralResumeCompletenessApi;

