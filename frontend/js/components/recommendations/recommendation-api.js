/**
 * Module 26: Recommendation REST APIs & Backend Integration Layer.
 * Unified frontend API client for all recommendation domains across HirrApp.
 * Provides unified feed aggregation, role-based overviews, and authoritative API catalog inspection.
 */

import { storage } from '../../core/storage.js';
import { authManager } from '../../api/auth-manager.js';

const BASE_URL = '/api/v1/recommendations/unified';

export class RecommendationApiClient {

    /**
     * Retrieves unified composite recommendation feed for the authenticated user.
     * @param {Object} options
     * @param {string} [options.query]
     * @param {Array<string>} [options.categories]
     * @param {string} [options.location]
     * @param {number} [options.minScore]
     * @param {string} [options.sortBy]
     * @param {string} [options.sortDirection]
     * @param {boolean} [options.excludeApplied]
     * @param {boolean} [options.excludeDismissed]
     * @param {number} [options.page]
     * @param {number} [options.size]
     * @returns {Promise<Object>}
     */
    static async getUnifiedFeed(options = {}) {
        const queryParams = new URLSearchParams();
        if (options.query) queryParams.set('query', options.query);
        if (options.location) queryParams.set('location', options.location);
        if (options.minScore != null) queryParams.set('minScore', options.minScore);
        if (options.sortBy) queryParams.set('sortBy', options.sortBy);
        if (options.sortDirection) queryParams.set('sortDirection', options.sortDirection);
        if (options.excludeApplied != null) queryParams.set('excludeApplied', options.excludeApplied);
        if (options.excludeDismissed != null) queryParams.set('excludeDismissed', options.excludeDismissed);
        if (options.page != null) queryParams.set('page', options.page);
        if (options.size != null) queryParams.set('size', options.size);
        if (options.categories && options.categories.length > 0) {
            options.categories.forEach(cat => queryParams.append('categories', cat));
        }

        const url = `${BASE_URL}/feed${queryParams.toString() ? '?' + queryParams.toString() : ''}`;
        return this._fetchJson(url);
    }

    /**
     * Retrieves role-aware executive recommendation overview.
     * @returns {Promise<Object>}
     */
    static async getUnifiedOverview() {
        return this._fetchJson(`${BASE_URL}/overview`);
    }

    /**
     * Retrieves scoped hiring-manager candidates and interview dossiers for authorized requisitions.
     * @param {number} [companyId]
     * @param {number} [jobId]
     * @returns {Promise<Object>}
     */
    static async getHiringManagerOverview(companyId = null, jobId = null) {
        const params = new URLSearchParams();
        if (companyId) params.set('companyId', companyId);
        if (jobId) params.set('jobId', jobId);
        const qs = params.toString() ? '?' + params.toString() : '';
        return this._fetchJson(`${BASE_URL}/hiring-manager${qs}`);
    }

    /**
     * Retrieves assigned candidate dossiers and preparation rubrics for interviewers.
     * @returns {Promise<Object>}
     */
    static async getInterviewerOverview() {
        return this._fetchJson(`${BASE_URL}/interviewer`);
    }

    /**
     * Retrieves company-tenant isolated recommendation intelligence for company owners/admins.
     * @param {number} companyId
     * @returns {Promise<Object>}
     */
    static async getCompanyOverview(companyId) {
        if (!companyId) {
            throw new Error('companyId is required for company recommendation overview');
        }
        return this._fetchJson(`${BASE_URL}/company/${encodeURIComponent(companyId)}`);
    }

    /**
     * Retrieves the authoritative registry of all integrated recommendation API endpoints.
     * @returns {Promise<Object>}
     */
    static async getApiCatalog() {
        return this._fetchJson(`${BASE_URL}/catalog`);
    }

    /**
     * Internal authenticated fetch helper.
     * @private
     */
    static async _fetchJson(url, options = {}) {
        const headers = {
            'Accept': 'application/json',
            'Content-Type': 'application/json',
            ...(options.headers || {})
        };

        // Attach Authorization token if available in localStorage
        if (typeof window !== 'undefined' && window.localStorage) {
            const token = storage.getToken();
            if (token) {
                headers['Authorization'] = token.startsWith('Bearer ') ? token : `Bearer ${token}`;
            }
        }

        const response = await authManager.authenticatedFetch(url, {
            ...options,
            headers
        });

        if (!response.ok) {
            let errorBody;
            try {
                errorBody = await response.json();
            } catch (e) {
                errorBody = { message: response.statusText };
            }
            const err = new Error(errorBody.message || `HTTP error ${response.status}`);
            err.status = response.status;
            err.body = errorBody;
            throw err;
        }

        const data = await response.json();
        return data.data !== undefined ? data.data : data;
    }
}
import { storage } from '../../core/storage.js';
