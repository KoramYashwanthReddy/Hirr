/**
 * API client for HirrApp Service Responsibility, Dependency & Ownership Matrix
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.ServiceMatrixApi = factory();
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
        getMasterInventory: async function () {
            var res = await fetch('/api/v1/support/matrix/inventory', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        listServices: async function (classification, status) {
            var url = new URL('/api/v1/support/matrix/services', window.location.origin);
            if (classification) url.searchParams.set('classification', classification);
            if (status) url.searchParams.set('status', status);
            var res = await fetch(url.toString(), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getServiceById: async function (serviceId) {
            var res = await fetch('/api/v1/support/matrix/services/' + encodeURIComponent(serviceId), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        listDependencies: async function (sourceService, targetService) {
            var url = new URL('/api/v1/support/matrix/dependencies', window.location.origin);
            if (sourceService) url.searchParams.set('sourceService', sourceService);
            if (targetService) url.searchParams.set('targetService', targetService);
            var res = await fetch(url.toString(), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        listContracts: async function () {
            var res = await fetch('/api/v1/support/matrix/contracts', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        validateMatrix: async function () {
            var res = await fetch('/api/v1/support/matrix/validate', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        }
    };
}));

