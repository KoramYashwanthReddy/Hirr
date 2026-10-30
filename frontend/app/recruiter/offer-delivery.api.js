/**
 * Recruiter Offer Delivery, Negotiation, and Expiration Management API Adapter
 * HirrApp Enterprise Recruitment Platform - Module 26
 * Pure Vanilla JavaScript (ECMAScript 2022) - No frameworks
 */
(function(window) {
    'use strict';

    const BASE_URL = '/api/v1/recruitment/offers';

    function getAuthHeaders() {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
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

    const OfferDeliveryApi = {
        /**
         * Dispatches an approved job offer to the candidate.
         */
        deliverOffer: async function(offerId, request, companyId) {
            const url = new URL(`${BASE_URL}/${offerId}/deliver`, window.location.origin);
            if (companyId) url.searchParams.append('companyId', companyId);

            const response = await fetch(url.toString(), {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(request)
            });
            return handleResponse(response);
        },

        /**
         * Re-dispatches an extended offer to candidate with idempotency protection.
         */
        resendOffer: async function(offerId, request, companyId) {
            const url = new URL(`${BASE_URL}/${offerId}/resend`, window.location.origin);
            if (companyId) url.searchParams.append('companyId', companyId);

            const response = await fetch(url.toString(), {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(request)
            });
            return handleResponse(response);
        },

        /**
         * Retrieves full delivery attempt audit log for an offer.
         */
        getDeliveryHistory: async function(offerId, companyId) {
            const url = new URL(`${BASE_URL}/${offerId}/delivery-history`, window.location.origin);
            if (companyId) url.searchParams.append('companyId', companyId);

            const response = await fetch(url.toString(), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(response);
        },

        /**
         * Retrieves all negotiation rounds and counterproposals for an offer.
         */
        getNegotiations: async function(offerId, companyId) {
            const url = new URL(`${BASE_URL}/${offerId}/negotiations`, window.location.origin);
            if (companyId) url.searchParams.append('companyId', companyId);

            const response = await fetch(url.toString(), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(response);
        },

        /**
         * Records employer response (ACCEPT, REJECT, COUNTER) to candidate counterproposal.
         */
        respondToCounterproposal: async function(proposalId, request, companyId) {
            const url = new URL(`${BASE_URL}/negotiations/${proposalId}/respond`, window.location.origin);
            if (companyId) url.searchParams.append('companyId', companyId);

            const response = await fetch(url.toString(), {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(request)
            });
            return handleResponse(response);
        },

        /**
         * Extends candidate offer response deadline with mandatory justification.
         */
        extendDeadline: async function(offerId, request, companyId) {
            const url = new URL(`${BASE_URL}/${offerId}/extend-deadline`, window.location.origin);
            if (companyId) url.searchParams.append('companyId', companyId);

            const response = await fetch(url.toString(), {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(request)
            });
            return handleResponse(response);
        },

        /**
         * Withdraws / rescinds an offer with audit notes.
         */
        withdrawOffer: async function(offerId, request, companyId) {
            const url = new URL(`${BASE_URL}/${offerId}/withdraw`, window.location.origin);
            if (companyId) url.searchParams.append('companyId', companyId);

            const response = await fetch(url.toString(), {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(request)
            });
            return handleResponse(response);
        }
    };

    window.OfferDeliveryApi = OfferDeliveryApi;
})(typeof window !== 'undefined' ? window : this);

