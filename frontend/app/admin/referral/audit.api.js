/**
 * Referral Audit Logging & Administrative Action History API Client (Module 07)
 * Connects to /api/v1/referrals/audit-history and /api/v1/referrals/{referralId}/audit-history endpoints.
 */

import { referralClient } from './referral-client.js';

function buildQueryString(params = {}) {
    const searchParams = new URLSearchParams();
    Object.entries(params).forEach(([key, value]) => {
        if (value !== undefined && value !== null && String(value).trim() !== '' && value !== 'ALL') {
            searchParams.append(key, String(value).trim());
        }
    });
    const qs = searchParams.toString();
    return qs ? `?${qs}` : '';
}

export const referralAuditApi = {
    async getOverview(companyId = null) {
        const qs = buildQueryString({ companyId });
        return referralClient.get(`/api/v1/referrals/audit-history/overview${qs}`, {
            companyId: companyId || undefined
        });
    },

    async getCatalogue(category = null) {
        const qs = buildQueryString({ category });
        return referralClient.get(`/api/v1/referrals/audit-history/catalogue${qs}`);
    },

    async searchAuditHistory(filters = {}) {
        const qs = buildQueryString(filters);
        return referralClient.get(`/api/v1/referrals/audit-history${qs}`, {
            companyId: filters.companyId || undefined
        });
    },

    async getReferralHistory(referralId, { companyId = null, page = 0, size = 20 } = {}) {
        const qs = buildQueryString({ companyId, page, size });
        return referralClient.get(`/api/v1/referrals/${encodeURIComponent(referralId)}/audit-history${qs}`, {
            companyId: companyId || undefined
        });
    },

    async getReferralAuditEvent(referralId, auditId, companyId = null) {
        const qs = buildQueryString({ companyId });
        return referralClient.get(
            `/api/v1/referrals/${encodeURIComponent(referralId)}/audit-history/${encodeURIComponent(auditId)}${qs}`,
            { companyId: companyId || undefined }
        );
    },

    async executeAuditedAction(referralId, actionPayload) {
        return referralClient.post(
            `/api/v1/referrals/${encodeURIComponent(referralId)}/audit-actions`,
            actionPayload,
            { companyId: actionPayload && actionPayload.companyId ? actionPayload.companyId : undefined }
        );
    },

    async attemptForbiddenUpdate(auditId) {
        return referralClient.put(`/api/v1/referrals/audit-history/${encodeURIComponent(auditId)}`, {});
    },

    async attemptForbiddenDelete(auditId) {
        return referralClient.delete(`/api/v1/referrals/audit-history/${encodeURIComponent(auditId)}`);
    }
};

if (typeof window !== 'undefined') {
    window.referralAuditApi = referralAuditApi;
}

