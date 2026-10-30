/**
 * Exceptions & Overrides API Client for Company Owner Portal
 */
const ExceptionsApi = (function() {
    function getAuthHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': 'Bearer ' + token
        };
    }

    return {
        getEffectiveAccess: async function(companyId) {
            const res = await fetch(`/api/v1/organizations/${companyId}/subscription-exceptions/effective-access`, {
                headers: getAuthHeaders()
            });
            if (!res.ok) throw new Error('Failed to load effective access: ' + res.statusText);
            return res.json();
        },

        listExceptions: async function(companyId, status) {
            let url = `/api/v1/organizations/${companyId}/subscription-exceptions?size=50`;
            if (status) url += `&status=${encodeURIComponent(status)}`;
            const res = await fetch(url, { headers: getAuthHeaders() });
            if (!res.ok) throw new Error('Failed to list exceptions: ' + res.statusText);
            return res.json();
        },

        requestException: async function(companyId, payload) {
            const res = await fetch(`/api/v1/organizations/${companyId}/subscription-exceptions`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            if (!res.ok) {
                const err = await res.json().catch(() => ({}));
                throw new Error(err.message || 'Failed to submit exception request');
            }
            return res.json();
        },

        cancelException: async function(companyId, exceptionId) {
            const res = await fetch(`/api/v1/organizations/${companyId}/subscription-exceptions/${exceptionId}/cancel`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            if (!res.ok) throw new Error('Failed to cancel exception');
            return res.json();
        }
    };
})();
