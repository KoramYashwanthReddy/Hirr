/**
 * Candidate Offer Review, Negotiation, and Acceptance Workspace API Adapter
 * HirrApp Enterprise Recruitment Platform - Module 26
 * Pure Vanilla JavaScript (ECMAScript 2022) - No frameworks
 */
(function(window) {
    'use strict';

    const BASE_URL = '/api/v1/candidate/offers';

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

    const CandidateOffersApi = {
        /**
         * Fetches all job offers extended to the authenticated candidate.
         */
        getMyOffers: async function(page = 0, size = 10) {
            const url = new URL(BASE_URL, window.location.origin);
            url.searchParams.append('page', page);
            url.searchParams.append('size', size);

            const response = await fetch(url.toString(), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(response);
        },

        /**
         * Fetches full offer details (and records candidate view timestamp).
         */
        getOfferDetail: async function(offerId) {
            const response = await fetch(`${BASE_URL}/${offerId}`, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(response);
        },

        /**
         * Explicitly acknowledges viewing the offer.
         */
        recordView: async function(offerId) {
            const response = await fetch(`${BASE_URL}/${offerId}/viewed`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(response);
        },

        /**
         * Downloads generated and signed offer letter PDF.
         */
        downloadOfferLetter: async function(offerId) {
            const token = localStorage.getItem('token') || sessionStorage.getItem('token');
            const response = await fetch(`${BASE_URL}/${offerId}/document`, {
                method: 'GET',
                headers: {
                    'Authorization': token ? `Bearer ${token}` : ''
                }
            });

            if (!response.ok) {
                throw new Error('Failed to download offer letter: status ' + response.status);
            }

            const blob = await response.blob();
            const downloadUrl = window.URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = downloadUrl;
            a.download = `Offer-Letter-${offerId}.pdf`;
            document.body.appendChild(a);
            a.click();
            a.remove();
            window.URL.revokeObjectURL(downloadUrl);
        },

        /**
         * Submits structured counterproposal on compensation or start date.
         */
        submitCounterproposal: async function(offerId, counterRequest) {
            const response = await fetch(`${BASE_URL}/${offerId}/counterproposal`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(counterRequest)
            });
            return handleResponse(response);
        },

        /**
         * Formally accepts the job offer, transitioning application lifecycle to HIRED.
         */
        acceptOffer: async function(offerId, responseRequest = {}) {
            const payload = {
                accepted: true,
                termsAcknowledged: true,
                ...responseRequest
            };
            const response = await fetch(`${BASE_URL}/${offerId}/accept`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(response);
        },

        /**
         * Declines the job offer with optional reasons.
         */
        declineOffer: async function(offerId, declineReason = '') {
            const payload = {
                accepted: false,
                declineReason: declineReason,
                termsAcknowledged: false
            };
            const response = await fetch(`${BASE_URL}/${offerId}/decline`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(response);
        }
    };

    window.CandidateOffersApi = CandidateOffersApi;
})(typeof window !== 'undefined' ? window : this);

