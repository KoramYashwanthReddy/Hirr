/**
 * API client for HirrApp Service Discovery & Communication Center (Module 8)
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.ServiceDiscoveryApi = factory();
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
            var res = await fetch('/api/v1/support/discovery/summary', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getServices: async function () {
            var res = await fetch('/api/v1/support/discovery/services', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getServiceById: async function (id) {
            var res = await fetch('/api/v1/support/discovery/services/' + encodeURIComponent(id), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getRelationships: async function () {
            var res = await fetch('/api/v1/support/discovery/relationships', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        resolveEndpoint: async function (id) {
            var res = await fetch('/api/v1/support/discovery/endpoints/' + encodeURIComponent(id), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getDiagnostics: async function () {
            var res = await fetch('/api/v1/support/discovery/diagnostics', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        validateGovernance: async function () {
            var res = await fetch('/api/v1/support/discovery/validate', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        }
    };
}));

