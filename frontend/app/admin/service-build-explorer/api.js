/**
 * API client for HirrApp Service Build & Dependency Explorer (Module 6)
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.ServiceBuildApi = factory();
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
            var res = await fetch('/api/v1/support/build/summary', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getProjects: async function () {
            var res = await fetch('/api/v1/support/build/projects', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getProjectById: async function (id) {
            var res = await fetch('/api/v1/support/build/projects/' + encodeURIComponent(id), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getDependencies: async function () {
            var res = await fetch('/api/v1/support/build/dependencies', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getConventions: async function () {
            var res = await fetch('/api/v1/support/build/conventions', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getBoundaryRules: async function () {
            var res = await fetch('/api/v1/support/build/rules', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        validateGovernance: async function () {
            var res = await fetch('/api/v1/support/build/validate', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        }
    };
}));

