/**
 * API client for HirrApp Architecture Governance, ADRs, NFRs & Acceptance Criteria
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.ArchitectureGovernanceApi = factory();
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
            var res = await fetch('/api/v1/support/governance/summary', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        listAdrs: async function (status, category) {
            var url = new URL('/api/v1/support/governance/adrs', window.location.origin);
            if (status) url.searchParams.set('status', status);
            if (category) url.searchParams.set('category', category);
            var res = await fetch(url.toString(), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        getAdrById: async function (adrId) {
            var res = await fetch('/api/v1/support/governance/adrs/' + encodeURIComponent(adrId), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        listNfrs: async function (qualityAttribute, priority, status) {
            var url = new URL('/api/v1/support/governance/nfrs', window.location.origin);
            if (qualityAttribute) url.searchParams.set('qualityAttribute', qualityAttribute);
            if (priority) url.searchParams.set('priority', priority);
            if (status) url.searchParams.set('status', status);
            var res = await fetch(url.toString(), {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        listAcceptanceCriteria: async function () {
            var res = await fetch('/api/v1/support/governance/acceptance-criteria', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        validateGovernance: async function () {
            var res = await fetch('/api/v1/support/governance/validate', {
                method: 'GET',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        }
    };
}));

