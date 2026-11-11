/**
 * API client for Module 36 — Candidate Consent, Referral Disclosure & Employment Verification Evidence
 */
const ReferralConsentEvidenceApi = (() => {
    const CONSENT_URL = '/api/v1/referral/consent';
    const EVIDENCE_URL = '/api/v1/referral/evidence';
    const ADMIN_EVIDENCE_URL = '/api/v1/admin/referral/evidence';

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
        // Consent APIs
        captureConsent: (payload) =>
            request(`${CONSENT_URL}/capture`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        withdrawConsent: (consentId, payload = {}) =>
            request(`${CONSENT_URL}/${consentId}/withdraw`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        getConsent: (consentId) =>
            request(`${CONSENT_URL}/${consentId}`),

        getConsentsForCandidate: (candidateUserId) =>
            request(`${CONSENT_URL}/candidate/${candidateUserId}`),

        getConsentsForApplication: (applicationId) =>
            request(`${CONSENT_URL}/application/${applicationId}`),

        // Disclosure APIs
        acknowledgeDisclosure: (payload) =>
            request(`${CONSENT_URL}/disclosure/acknowledge`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        getDisclosureForApplication: (applicationId) =>
            request(`${CONSENT_URL}/disclosure/application/${applicationId}`),

        // Verification Evidence APIs
        submitEvidence: (payload) =>
            request(`${EVIDENCE_URL}/submit`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        reviewEvidence: (evidenceId, payload) =>
            request(`${EVIDENCE_URL}/${evidenceId}/review`, {
                method: 'POST',
                body: JSON.stringify(payload)
            }),

        getEvidence: (evidenceId, reason = 'Inspection') => {
            const params = new URLSearchParams({ reason });
            return request(`${EVIDENCE_URL}/${evidenceId}?${params.toString()}`);
        },

        getEvidenceForApplication: (applicationId) =>
            request(`${EVIDENCE_URL}/application/${applicationId}`),

        getComplianceSummary: (applicationId) =>
            request(`${EVIDENCE_URL}/application/${applicationId}/compliance-summary`),

        // Admin Evidence APIs
        listPendingReview: (page = 0, size = 20) => {
            const params = new URLSearchParams();
            params.append('page', page);
            params.append('size', size);
            return request(`${ADMIN_EVIDENCE_URL}/pending-review?${params.toString()}`);
        },

        getAuditTrail: (evidenceId) =>
            request(`${ADMIN_EVIDENCE_URL}/${evidenceId}/audit-trail`)
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { ReferralConsentEvidenceApi };
}

export default ReferralConsentEvidenceApi;
export { ReferralConsentEvidenceApi };

