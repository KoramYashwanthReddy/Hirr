/**
 * HirrApp Referral Configuration Management & Feature Flag API Client (Module 08)
 * Wraps the canonical referralFetch client with typed methods for configuration discovery,
 * effective value resolution, single & atomic batch updates, override resets,
 * feature flag evaluation, and Module 07 audit history integration.
 */

import { referralFetch } from './referral-client.js';

const BASE_PATH = '/api/v1/referrals/configuration';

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

export const referralConfigApi = {
    /**
     * Retrieves Module 08 configuration & feature flag overview telemetry.
     */
    async getOverview(companyId = null) {
        const qs = buildQuery({ companyId });
        return referralFetch(`${BASE_PATH}/overview${qs}`);
    },

    /**
     * Lists all 17 canonical referral configuration and feature flag definitions.
     */
    async getDefinitions(category = null, featureFlagsOnly = null) {
        const qs = buildQuery({ category, featureFlagsOnly });
        return referralFetch(`${BASE_PATH}/definitions${qs}`);
    },

    /**
     * Retrieves a single configuration definition by key.
     */
    async getDefinitionByKey(configKey) {
        return referralFetch(`${BASE_PATH}/definitions/${encodeURIComponent(configKey)}`);
    },

    /**
     * Retrieves all resolved effective configurations for the platform or specified company.
     */
    async getEffectiveConfigurations(companyId = null, category = null) {
        const qs = buildQuery({ companyId, category });
        return referralFetch(`${BASE_PATH}/effective${qs}`);
    },

    /**
     * Retrieves a single resolved effective configuration by key.
     */
    async getEffectiveConfigurationByKey(configKey, companyId = null) {
        const qs = buildQuery({ companyId });
        return referralFetch(`${BASE_PATH}/effective/${encodeURIComponent(configKey)}${qs}`);
    },

    /**
     * Updates a single platform or company configuration value with optimistic locking.
     */
    async updateConfiguration(payload) {
        return referralFetch(`${BASE_PATH}/values`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    /**
     * Atomically validates and updates multiple related configuration settings.
     */
    async batchUpdateConfigurations(payload) {
        return referralFetch(`${BASE_PATH}/values/batch`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    /**
     * Resets a company-specific configuration override to inherit the platform default.
     */
    async resetCompanyOverride(configKey, companyId, changeReason = '') {
        const qs = buildQuery({ companyId, changeReason });
        return referralFetch(`${BASE_PATH}/overrides/${encodeURIComponent(configKey)}${qs}`, {
            method: 'DELETE'
        });
    },

    /**
     * Retrieves all evaluated referral feature flags for the platform or specified company.
     */
    async getFeatureFlags(companyId = null) {
        const qs = buildQuery({ companyId });
        return referralFetch(`${BASE_PATH}/feature-flags${qs}`);
    },

    /**
     * Evaluates a single referral feature flag for the platform or specified company.
     */
    async evaluateFeatureFlag(featureKey, companyId = null) {
        const qs = buildQuery({ companyId });
        return referralFetch(`${BASE_PATH}/feature-flags/${encodeURIComponent(featureKey)}/evaluate${qs}`);
    },

    /**
     * Retrieves paginated configuration change history from Module 07's append-only audit trail.
     */
    async getConfigurationHistory(params = {}) {
        const qs = buildQuery(params);
        return referralFetch(`${BASE_PATH}/history${qs}`);
    }
};

