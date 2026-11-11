/**
 * HirrApp Module 22: Disposable Email Detection & Suspicious Account Screening API Client
 */
(function (root, factory) {
    if (typeof define === 'function' && define.amd) {
        define([], factory);
    } else if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.emailScreeningApi = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {
    'use strict';

    const BASE_SECURITY_URL = '/api/v1/security';
    const BASE_ACCOUNTS_URL = '/api/v1/accounts';
    const BASE_CANDIDATES_URL = '/api/v1/candidates';
    const BASE_FINDINGS_URL = '/api/v1/screening-findings';
    const BASE_SCREENING_URL = '/api/v1/screening';
    const BASE_ADMIN_URL = '/api/v1/admin/email-domains';

    async function request(url, options = {}) {
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(options.headers || {})
        };

        const token = (typeof localStorage !== 'undefined' && localStorage.getItem('token')) ||
                      (typeof sessionStorage !== 'undefined' && sessionStorage.getItem('token'));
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
                // Non-JSON response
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
         * Check lightweight domain intelligence (email or domain string)
         */
        checkEmailDomain: function (payload) {
            return request(`${BASE_SECURITY_URL}/email-domain-checks`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Screen account by ID
         */
        screenAccount: function (accountId, payload = {}) {
            return request(`${BASE_ACCOUNTS_URL}/${accountId}/screenings`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Get historical screening cases for an account
         */
        getAccountScreenings: function (accountId, page = 0, size = 10) {
            return request(`${BASE_ACCOUNTS_URL}/${accountId}/screenings?page=${page}&size=${size}`);
        },

        /**
         * Screen candidate by ID
         */
        screenCandidate: function (candidateId, payload = {}) {
            return request(`${BASE_CANDIDATES_URL}/${candidateId}/screenings`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Get candidate screenings
         */
        getCandidateScreenings: function (candidateId, companyId = null, page = 0, size = 10) {
            let url = `${BASE_CANDIDATES_URL}/${candidateId}/screenings?page=${page}&size=${size}`;
            if (companyId) {
                url += `&companyId=${companyId}`;
            }
            return request(url);
        },

        /**
         * Get individual finding details
         */
        getFindingDetails: function (findingId) {
            return request(`${BASE_FINDINGS_URL}/${findingId}`);
        },

        /**
         * Get company screening overview metrics
         */
        getCompanyOverview: function (companyId) {
            return request(`${BASE_SCREENING_URL}/company/${companyId}/overview`);
        },

        /**
         * List domain intelligence classifications
         */
        getDomainClassifications: function (search = '', page = 0, size = 20) {
            let url = `${BASE_ADMIN_URL}?page=${page}&size=${size}`;
            if (search) {
                url += `&search=${encodeURIComponent(search)}`;
            }
            return request(url);
        },

        /**
         * Add a new domain classification (Admin)
         */
        createDomainClassification: function (payload) {
            return request(BASE_ADMIN_URL, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Update an existing domain classification (Admin)
         */
        updateDomainClassification: function (id, payload) {
            return request(`${BASE_ADMIN_URL}/${id}`, {
                method: 'PUT',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Delete a domain classification (Admin)
         */
        deleteDomainClassification: function (id) {
            return request(`${BASE_ADMIN_URL}/${id}`, {
                method: 'DELETE'
            });
        }
    };
}));

