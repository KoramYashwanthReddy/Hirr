/**
 * HirrApp Module 21: Duplicate Candidate, Application & Resume Detection API Client
 */
(function (root, factory) {
    if (typeof define === 'function' && define.amd) {
        define([], factory);
    } else if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.referralDuplicatesApi = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {
    'use strict';

    const CANDIDATES_URL = '/api/v1/candidates';
    const APPLICATIONS_URL = '/api/v1/applications';
    const RESUMES_URL = '/api/v1/resumes';
    const FINDINGS_URL = '/api/v1/duplicate-findings';
    const COMPANIES_URL = '/api/v1/companies';
    const REFERRALS_URL = '/api/v1/referrals';

    async function request(url, options = {}) {
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(options.headers || {})
        };

        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }

        const config = {
            ...options,
            headers
        };

        const response = await fetch(url, config);

        if (!response.ok) {
            let errorBody = {};
            try {
                errorBody = await response.json();
            } catch (_) {
                // non-JSON error
            }
            const message = errorBody.message || `Request failed with status ${response.status}`;
            const error = new Error(message);
            error.status = response.status;
            error.details = errorBody;
            throw error;
        }

        const json = await response.json();
        return json.data !== undefined ? json.data : json;
    }

    return {
        /**
         * Evaluate a candidate for duplicate profiles and contact collisions.
         */
        async evaluateCandidateDuplicates(candidateId, payload = {}) {
            const url = `${CANDIDATES_URL}/${encodeURIComponent(candidateId)}/duplicate-checks`;
            return request(url, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Fetch paginated duplicate cases for a candidate.
         */
        async getCandidateDuplicateResults(candidateId, page = 0, size = 10) {
            const url = `${CANDIDATES_URL}/${encodeURIComponent(candidateId)}/duplicate-checks?page=${page}&size=${size}`;
            return request(url, { method: 'GET' });
        },

        /**
         * Evaluate active application duplicate and concurrency.
         */
        async evaluateApplicationDuplicates(payload) {
            const url = `${APPLICATIONS_URL}/duplicate-checks`;
            return request(url, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Evaluate resume cryptographic fingerprint collision and Jaccard similarity.
         */
        async evaluateResumeDuplicates(resumeId, payload = {}) {
            const url = `${RESUMES_URL}/${encodeURIComponent(resumeId)}/duplicate-checks`;
            return request(url, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Retrieve atomic duplicate finding details.
         */
        async getDuplicateFindingDetails(findingId) {
            const url = `${FINDINGS_URL}/${encodeURIComponent(findingId)}`;
            return request(url, { method: 'GET' });
        },

        /**
         * Retrieve aggregated company duplicate overview and cases.
         */
        async getCompanyDuplicateOverview(companyId, params = {}) {
            const query = new URLSearchParams();
            if (params.status) query.append('status', params.status);
            if (params.category) query.append('category', params.category);
            query.append('page', params.page || 0);
            query.append('size', params.size || 15);

            const url = `${COMPANIES_URL}/${encodeURIComponent(companyId)}/duplicate-detections?${query.toString()}`;
            return request(url, { method: 'GET' });
        },

        /**
         * Evaluate multi-signal duplicate candidate, application, and resume collisions for a referral.
         */
        async evaluateReferralDuplicates(referralId, companyId = null) {
            const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
            const url = `${REFERRALS_URL}/${encodeURIComponent(referralId)}/duplicate-checks${query}`;
            return request(url, { method: 'POST' });
        },

        /**
         * Get referral duplicate signals.
         */
        async getReferralDuplicates(referralId, companyId = null) {
            const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
            const url = `${REFERRALS_URL}/${encodeURIComponent(referralId)}/duplicate-checks${query}`;
            return request(url, { method: 'GET' });
        }
    };
}));

