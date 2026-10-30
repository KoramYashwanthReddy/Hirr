/**
 * Salary Transparency & Offer Comparison Workspace API Client
 * HirrApp Enterprise Recruitment Platform - Module 47
 * Pure Vanilla JavaScript (ECMAScript 2022) - No frameworks
 */
(function(window) {
    'use strict';

    const BASE_URL = '/api/v1/salary-transparency';

    function getAuthHeaders() {
        const token = localStorage.getItem('hyrr_access_token') ||
                      localStorage.getItem('auth_token') ||
                      localStorage.getItem('token') ||
                      sessionStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    async function handleResponse(response) {
        if (!response.ok) {
            let errorData;
            try {
                errorData = await response.json();
            } catch (e) {
                errorData = { message: response.statusText };
            }
            const err = new Error(errorData.message || 'Request failed with status ' + response.status);
            err.status = response.status;
            err.data = errorData;
            throw err;
        }
        return await response.json();
    }

    const SalaryComparisonApi = {
        /**
         * Fetch advertised salary breakdown for a job posting.
         */
        getAdvertisedSalary: async function(jobId) {
            const response = await fetch(`${BASE_URL}/job/${jobId}`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(response);
        },

        /**
         * Fetch personal offer compensation for candidate's own offer.
         */
        getOfferCompensation: async function(offerId) {
            const response = await fetch(`${BASE_URL}/offer/${offerId}`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(response);
        },

        /**
         * Compare selected jobs and/or personal offers.
         * items: [{ sourceType: 'JOB_ADVERTISEMENT'|'PERSONAL_OFFER', sourceId: number }]
         */
        compareCompensation: async function(items, title = 'Compensation Comparison', notes = null) {
            const url = new URL(`${BASE_URL}/compare`, window.location.origin);
            if (title) url.searchParams.append('title', title);
            if (notes) url.searchParams.append('notes', notes);

            const response = await fetch(url.toString(), {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(items)
            });
            return handleResponse(response);
        },

        /**
         * List candidate's saved comparisons.
         */
        getSavedComparisons: async function(page = 0, size = 10) {
            const response = await fetch(`${BASE_URL}/saved-comparisons?page=${page}&size=${size}`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(response);
        },

        /**
         * Get one saved comparison by ID.
         */
        getSavedComparison: async function(id) {
            const response = await fetch(`${BASE_URL}/saved-comparisons/${id}`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(response);
        },

        /**
         * Save a comparison workspace.
         */
        saveComparison: async function(payload) {
            const response = await fetch(`${BASE_URL}/saved-comparisons`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(response);
        },

        /**
         * Delete a saved comparison.
         */
        deleteSavedComparison: async function(id) {
            const response = await fetch(`${BASE_URL}/saved-comparisons/${id}`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            return handleResponse(response);
        }
    };

    window.SalaryComparisonApi = SalaryComparisonApi;

})(typeof window !== 'undefined' ? window : this);

