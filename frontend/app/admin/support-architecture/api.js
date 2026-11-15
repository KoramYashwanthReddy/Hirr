/**
 * API client for HirrApp Support Microservices Architecture & Bounded Contexts
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.SupportArchitectureApi = factory();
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
        getOverview: async function () {
            var res = await fetch('/api/v1/support/architecture/overview', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        listBoundedContexts: async function () {
            var res = await fetch('/api/v1/support/architecture/contexts', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getBoundedContext: async function (contextId) {
            var res = await fetch('/api/v1/support/architecture/contexts/' + encodeURIComponent(contextId), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        listCandidateServices: async function () {
            var res = await fetch('/api/v1/support/architecture/services', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        listDomainEvents: async function () {
            var res = await fetch('/api/v1/support/architecture/events', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        listDataOwnership: async function () {
            var res = await fetch('/api/v1/support/architecture/data-ownership', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        validateArchitecture: async function () {
            var res = await fetch('/api/v1/support/architecture/validate', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        }
    };
}));

