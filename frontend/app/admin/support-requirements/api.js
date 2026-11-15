/**
 * API client for HirrApp Support Requirements and Workflow Specifications
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.SupportRequirementsApi = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {

    function getAuthHeaders() {
        var token = null;
        try {
            token = localStorage.getItem('token') || sessionStorage.getItem('token');
        } catch (e) {
            token = null;
        }
        var headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        };
        if (token) {
            headers['Authorization'] = 'Bearer ' + token;
        }
        return headers;
    }

    async function handleResponse(res) {
        if (!res.ok) {
            var errMsg = 'HTTP ' + res.status + ' ' + res.statusText;
            try {
                var json = await res.json();
                if (json && (json.message || json.error)) {
                    errMsg = json.message || json.error;
                }
            } catch (ignored) {}
            var err = new Error(errMsg);
            err.status = res.status;
            throw err;
        }
        return await res.json();
    }

    return {
        getSummary: async function () {
            var res = await fetch('/api/v1/support/requirements/summary', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        searchRequirements: async function (params) {
            var url = new URL('/api/v1/support/requirements', window.location.origin);
            if (params) {
                Object.keys(params).forEach(function (key) {
                    if (params[key] !== undefined && params[key] !== null && params[key] !== '') {
                        url.searchParams.set(key, params[key]);
                    }
                });
            }
            var res = await fetch(url.toString(), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getRequirementById: async function (id) {
            var res = await fetch('/api/v1/support/requirements/' + encodeURIComponent(id), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getWorkflows: async function (category) {
            var url = new URL('/api/v1/support/requirements/workflows', window.location.origin);
            if (category) {
                url.searchParams.set('category', category);
            }
            var res = await fetch(url.toString(), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getWorkflowById: async function (workflowId) {
            var res = await fetch('/api/v1/support/requirements/workflows/' + encodeURIComponent(workflowId), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getRolePermissions: async function (roleCode, domain, state) {
            var url = new URL('/api/v1/support/requirements/role-permissions', window.location.origin);
            if (roleCode) url.searchParams.set('roleCode', roleCode);
            if (domain) url.searchParams.set('domain', domain);
            if (state) url.searchParams.set('state', state);
            var res = await fetch(url.toString(), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getTraceability: async function () {
            var res = await fetch('/api/v1/support/requirements/traceability', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getDecisions: async function (category, status) {
            var url = new URL('/api/v1/support/requirements/decisions', window.location.origin);
            if (category) url.searchParams.set('category', category);
            if (status) url.searchParams.set('status', status);
            var res = await fetch(url.toString(), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        updateStatus: async function (id, payload) {
            var res = await fetch('/api/v1/support/requirements/' + encodeURIComponent(id) + '/status', {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(res);
        }
    };
}));

