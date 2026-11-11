/**
 * HirrApp Referral Risk Scoring & Explainable Fraud Assessment Engine API Client (Module 19)
 */
import { referralFetch } from './referral-client.js';

const BASE_PATH = '/api/v1/referrals';

function buildQuery(params = {}) {
    const searchParams = new URLSearchParams();
    Object.entries(params).forEach(([key, value]) => {
        if (value !== undefined && value !== null && String(value).trim() !== '') {
            searchParams.set(key, String(value).trim());
        }
    });
    const qs = searchParams.toString();
    return qs ? `?${qs}` : '';
}

export const referralRiskApi = {
    /**
     * Executes a deterministic fraud risk assessment for a specific referral.
     */
    async assessReferralRisk(referralId, request = {}, companyId = null) {
        const qs = buildQuery({ companyId });
        return referralFetch(`${BASE_PATH}/${referralId}/risk-assessments${qs}`, {
            method: 'POST',
            body: JSON.stringify(request)
        });
    },

    /**
     * Retrieves the latest completed risk assessment for a referral.
     */
    async getLatestAssessment(referralId, companyId = null) {
        const qs = buildQuery({ companyId });
        return referralFetch(`${BASE_PATH}/${referralId}/risk-assessments/latest${qs}`);
    },

    /**
     * Retrieves paginated risk assessment history for a referral.
     */
    async getAssessmentHistory(referralId, params = {}) {
        const qs = buildQuery(params);
        return referralFetch(`${BASE_PATH}/${referralId}/risk-assessments${qs}`);
    },

    /**
     * Retrieves full risk assessment details and explainable findings by assessment ID.
     */
    async getAssessmentDetails(assessmentId, companyId = null) {
        const qs = buildQuery({ companyId });
        return referralFetch(`/api/v1/referral-risk-assessments/${assessmentId}${qs}`);
    },

    /**
     * Retrieves company-level risk telemetry and category distributions.
     */
    async getCompanyRiskSummary(companyId) {
        return referralFetch(`/api/v1/companies/${companyId}/referral-risk/summary`);
    },

    /**
     * Lists configurable fraud risk rules (Admin).
     */
    async getRiskRules(params = {}) {
        const qs = buildQuery(params);
        return referralFetch(`/api/v1/admin/referral-risk/rules${qs}`);
    },

    /**
     * Updates risk rule weight, severity, or active state (Admin).
     */
    async updateRiskRule(ruleId, payload = {}) {
        return referralFetch(`/api/v1/admin/referral-risk/rules/${ruleId}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    }
};

