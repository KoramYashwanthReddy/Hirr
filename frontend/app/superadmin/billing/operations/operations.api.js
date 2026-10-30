/**
 * Super Admin Subscription Operations Console — REST API Client SDK
 * Path: /app/superadmin/billing/operations/operations.api.js
 * Base Endpoint: /api/super-admin/billing/operations
 */
const OperationsAPI = (function() {
    const BASE_URL = '/api/super-admin/billing/operations';

    function getAuthToken() {
        return localStorage.getItem('hyrr_access_token') ||
               localStorage.getItem('auth_token') ||
               localStorage.getItem('token');
    }

    async function request(endpoint, options = {}) {
        const token = getAuthToken();
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(options.headers || {})
        };

        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }

        const url = `${BASE_URL}${endpoint}`;
        const response = await fetch(url, { ...options, headers });

        if (response.status === 401) {
            window.location.replace('/auth/login/');
            throw new Error('Authentication expired. Redirecting to login.');
        }

        if (response.status === 403) {
            throw new Error('Forbidden: Super Admin access required.');
        }

        const data = await response.json();
        if (!response.ok || (data && data.success === false)) {
            throw new Error(data.message || `Request failed with status ${response.status}`);
        }

        return data.data;
    }

    return {
        // 1. Overview KPI
        getOverview: () => request('/overview'),

        // 2. Subscriptions
        searchSubscriptions: (params = {}) => {
            const qs = new URLSearchParams(params).toString();
            return request(`/subscriptions?${qs}`);
        },
        getSubscriptionDetail: (id) => request(`/subscriptions/${id}`),

        // 3. Payment Transactions
        searchPayments: (params = {}) => {
            const qs = new URLSearchParams(params).toString();
            return request(`/payments?${qs}`);
        },

        // 4. Recovery (Dunning) Cases
        searchRecoveryCases: (params = {}) => {
            const qs = new URLSearchParams(params).toString();
            return request(`/recovery-cases?${qs}`);
        },

        // 5. Refunds
        searchRefunds: (params = {}) => {
            const qs = new URLSearchParams(params).toString();
            return request(`/refunds?${qs}`);
        },

        // 6. Invoices
        searchInvoices: (params = {}) => {
            const qs = new URLSearchParams(params).toString();
            return request(`/invoices?${qs}`);
        },

        // 7. Reconciliation Discrepancies
        searchReconciliation: (params = {}) => {
            const qs = new URLSearchParams(params).toString();
            return request(`/reconciliation?${qs}`);
        },

        // 8. Webhook Events
        searchWebhooks: (params = {}) => {
            const qs = new URLSearchParams(params).toString();
            return request(`/webhooks?${qs}`);
        },

        // 9. Background Jobs
        searchBackgroundJobs: (params = {}) => {
            const qs = new URLSearchParams(params).toString();
            return request(`/background-jobs?${qs}`);
        },

        // 10. Sensitive Administrative Action
        executeAction: (actionData) => request('/actions', {
            method: 'POST',
            body: JSON.stringify(actionData)
        }),
        executeAdminAction: (actionData) => request('/actions', {
            method: 'POST',
            body: JSON.stringify(actionData)
        })
    };
})();

window.OperationsAPI = OperationsAPI;
window.OperationsApi = OperationsAPI;

