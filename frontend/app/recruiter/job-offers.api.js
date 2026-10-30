/**
 * HirrApp Offer Generation, Compensation Rules & Approval Management API Client Adapter
 * Module 25 - Vanilla JavaScript (Zero build step, fetch API)
 */
(function (global) {
    'use strict';

    const BASE_OFFERS_URL = '/api/v1/recruitment/offers';

    function getAuthHeaders(companyId, acceptType) {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        const headers = {
            'Accept': acceptType || 'application/json'
        };
        if (token) {
            headers['Authorization'] = 'Bearer ' + token;
        }
        if (companyId) {
            headers['X-Company-Id'] = companyId;
        }
        return headers;
    }

    async function handleResponse(response) {
        if (response.status === 204) {
            return null;
        }
        const data = await response.json();
        if (!response.ok) {
            const errorMsg = (data && data.message) ? data.message : `HTTP error ${response.status}`;
            const err = new Error(errorMsg);
            err.status = response.status;
            err.payload = data;
            throw err;
        }
        return data.data !== undefined ? data.data : data;
    }

    const JobOffersApi = {
        /**
         * Validates proposed compensation package against job posting salary ranges and policies.
         */
        async validateCompensation(request, companyId) {
            let url = `${BASE_OFFERS_URL}/validate`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const headers = getAuthHeaders(companyId);
            headers['Content-Type'] = 'application/json';
            const res = await fetch(url, {
                method: 'POST',
                headers: headers,
                body: JSON.stringify(request)
            });
            return handleResponse(res);
        },

        /**
         * Saves or updates a draft offer without submitting it for formal approval.
         */
        async saveDraft(request, companyId) {
            let url = `${BASE_OFFERS_URL}/draft`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const headers = getAuthHeaders(companyId);
            headers['Content-Type'] = 'application/json';
            const res = await fetch(url, {
                method: 'POST',
                headers: headers,
                body: JSON.stringify(request)
            });
            return handleResponse(res);
        },

        /**
         * Submits an offer for formal review and approval.
         */
        async submitOffer(request, companyId) {
            let url = BASE_OFFERS_URL;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const headers = getAuthHeaders(companyId);
            headers['Content-Type'] = 'application/json';
            const res = await fetch(url, {
                method: 'POST',
                headers: headers,
                body: JSON.stringify(request)
            });
            return handleResponse(res);
        },

        /**
         * Approves a pending job offer (requires approver authority, anti-self-approval enforced).
         */
        async approveOffer(id, approvalRequest, companyId) {
            let url = `${BASE_OFFERS_URL}/${id}/approve`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const headers = getAuthHeaders(companyId);
            headers['Content-Type'] = 'application/json';
            const res = await fetch(url, {
                method: 'POST',
                headers: headers,
                body: JSON.stringify(approvalRequest || {})
            });
            return handleResponse(res);
        },

        /**
         * Rejects a pending job offer.
         */
        async rejectOffer(id, reason, companyId) {
            let url = `${BASE_OFFERS_URL}/${id}/reject`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const headers = getAuthHeaders(companyId);
            headers['Content-Type'] = 'application/json';
            const res = await fetch(url, {
                method: 'POST',
                headers: headers,
                body: JSON.stringify({ reason: reason || 'Offer rejected by reviewer' })
            });
            return handleResponse(res);
        },

        /**
         * Returns an offer for compensation revision.
         */
        async returnForRevision(id, reason, companyId) {
            let url = `${BASE_OFFERS_URL}/${id}/return`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const headers = getAuthHeaders(companyId);
            headers['Content-Type'] = 'application/json';
            const res = await fetch(url, {
                method: 'POST',
                headers: headers,
                body: JSON.stringify({ reason: reason || 'Returned for compensation revision' })
            });
            return handleResponse(res);
        },

        /**
         * Supersedes an existing offer with revised compensation parameters.
         */
        async supersedeOffer(id, request, companyId) {
            let url = `${BASE_OFFERS_URL}/${id}/supersede`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const headers = getAuthHeaders(companyId);
            headers['Content-Type'] = 'application/json';
            const res = await fetch(url, {
                method: 'POST',
                headers: headers,
                body: JSON.stringify(request)
            });
            return handleResponse(res);
        },

        /**
         * Generates official offer letter PDF document and links it to document store.
         */
        async generateOfferDocument(id, companyId) {
            let url = `${BASE_OFFERS_URL}/${id}/document`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'POST',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Downloads the official offer letter PDF document.
         */
        async downloadOfferDocument(id, companyId) {
            let url = `${BASE_OFFERS_URL}/${id}/document`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId, 'application/pdf')
            });
            if (!res.ok) {
                throw new Error(`Failed to download offer document: HTTP ${res.status}`);
            }
            const blob = await res.blob();
            const disposition = res.headers.get('content-disposition');
            let filename = `offer_${id}.pdf`;
            if (disposition && disposition.indexOf('filename=') !== -1) {
                const match = disposition.match(/filename="?([^"]+)"?/);
                if (match && match[1]) filename = match[1];
            }
            const downloadUrl = window.URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = downloadUrl;
            a.download = filename;
            document.body.appendChild(a);
            a.click();
            window.URL.revokeObjectURL(downloadUrl);
            a.remove();
            return { filename, size: blob.size };
        },

        /**
         * Retrieves an offer by ID.
         */
        async getOfferById(id, companyId) {
            let url = `${BASE_OFFERS_URL}/${id}`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Retrieves full audit trail action history for an offer.
         */
        async getOfferHistory(id, companyId) {
            let url = `${BASE_OFFERS_URL}/${id}/history`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Retrieves active, non-superseded offer for an application.
         */
        async getActiveOfferForApplication(applicationId, companyId) {
            let url = `${BASE_OFFERS_URL}/applications/${applicationId}`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Retrieves pending offer approvals awaiting reviewer action.
         */
        async getPendingApprovals(params, companyId) {
            const query = new URLSearchParams();
            if (params && params.page !== undefined) query.set('page', params.page);
            if (params && params.size !== undefined) query.set('size', params.size);
            if (companyId) query.set('companyId', companyId);

            const queryString = query.toString();
            const url = `${BASE_OFFERS_URL}/pending${queryString ? '?' + queryString : ''}`;
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Evaluates delivery eligibility contract for downstream Module 26.
         */
        async checkDeliveryEligibility(id, companyId) {
            let url = `${BASE_OFFERS_URL}/${id}/delivery-eligibility`;
            if (companyId) {
                url += `?companyId=${companyId}`;
            }
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        },

        /**
         * Lists offers with optional status filter and pagination.
         */
        async getOffers(params, companyId) {
            const query = new URLSearchParams();
            if (params && params.page !== undefined) query.set('page', params.page);
            if (params && params.size !== undefined) query.set('size', params.size);
            if (params && params.status) query.set('status', params.status);
            if (companyId) query.set('companyId', companyId);

            const queryString = query.toString();
            const url = `${BASE_OFFERS_URL}${queryString ? '?' + queryString : ''}`;
            const res = await fetch(url, {
                method: 'GET',
                headers: getAuthHeaders(companyId)
            });
            return handleResponse(res);
        }
    };

    if (typeof module !== 'undefined' && module.exports) {
        module.exports = JobOffersApi;
    } else {
        global.JobOffersApi = JobOffersApi;
    }
})(typeof window !== 'undefined' ? window : this);

