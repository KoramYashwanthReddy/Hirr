/**
 * HirrApp Referral Data Integrity, Backward Compatibility & Migration Safety API Client (Module 09)
 */
import { referralFetch } from './referral-client.js';

const BASE_PATH = '/api/v1/referrals/integrity';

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

export const referralIntegrityApi = {
    /**
     * Retrieves Module 09 integrity telemetry, active database constraints, and quarantine stats.
     */
    async getOverview(companyId = null) {
        const qs = buildQuery({ companyId });
        return referralFetch(`${BASE_PATH}/overview${qs}`);
    },

    /**
     * Executes an on-demand data integrity audit sweep across referral submissions.
     */
    async runAuditSweep(companyId = null, autoRemediate = false) {
        const qs = buildQuery({ companyId, autoRemediate });
        return referralFetch(`${BASE_PATH}/audit-sweep${qs}`, {
            method: 'POST'
        });
    },

    /**
     * Retrieves paginated quarantined records.
     */
    async getQuarantineRecords(params = {}) {
        const qs = buildQuery(params);
        return referralFetch(`${BASE_PATH}/quarantine${qs}`);
    },

    /**
     * Retrieves details for a specific quarantined record.
     */
    async getQuarantineRecordByUuid(quarantineUuid) {
        return referralFetch(`${BASE_PATH}/quarantine/${encodeURIComponent(quarantineUuid)}`);
    },

    /**
     * Applies an administrative remediation action to a quarantined record.
     */
    async remediateQuarantinedRecord(quarantineUuid, payload) {
        return referralFetch(`${BASE_PATH}/quarantine/${encodeURIComponent(quarantineUuid)}/remediate`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    }
};

