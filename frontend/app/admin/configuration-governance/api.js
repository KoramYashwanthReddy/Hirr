/**
 * API client for HirrApp Configuration Governance Center (Module 7)
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.ConfigurationGovernanceApi = factory();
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
            var res = await fetch('/api/v1/support/config/summary', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getProperties: async function () {
            var res = await fetch('/api/v1/support/config/properties', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getPropertyById: async function (id) {
            var res = await fetch('/api/v1/support/config/properties/' + encodeURIComponent(id), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getEnvironments: async function () {
            var res = await fetch('/api/v1/support/config/environments', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        compareEnvironments: async function () {
            var res = await fetch('/api/v1/support/config/environments/compare', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getSecrets: async function () {
            var res = await fetch('/api/v1/support/config/secrets', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        validateGovernance: async function () {
            var res = await fetch('/api/v1/support/config/validate', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        }
    };
}));

