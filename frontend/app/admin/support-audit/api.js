/* ==========================================================================
   SUPPORT SYSTEM AUDIT REST API CLIENT (.ssa-*)
   ========================================================================== */

function getAuthHeaders() {
    const token = localStorage.getItem('token') || localStorage.getItem('jwt');
    const headers = {
        'Content-Type': 'application/json',
        'Accept': 'application/json'
    };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return headers;
}

export const adminSupportAuditApi = {

    /**
     * Fetch the latest Support Audit Run
     */
    async getLatestAuditRun() {
        const res = await fetch('/api/v1/support/audit/runs/latest', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            throw new Error(`Failed to fetch latest audit run: HTTP ${res.status}`);
        }
        const body = await res.json();
        return body.data;
    },

    /**
     * Fetch the summary metrics and verification checks
     */
    async getAuditSummary() {
        const res = await fetch('/api/v1/support/audit/summary', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            throw new Error(`Failed to fetch audit summary: HTTP ${res.status}`);
        }
        const body = await res.json();
        return body.data;
    },

    /**
     * List all audit runs
     */
    async listAuditRuns() {
        const res = await fetch('/api/v1/support/audit/runs', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            throw new Error(`Failed to list audit runs: HTTP ${res.status}`);
        }
        const body = await res.json();
        return body.data;
    },

    /**
     * Get specific audit run
     */
    async getAuditRun(runId) {
        const res = await fetch(`/api/v1/support/audit/runs/${encodeURIComponent(runId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            throw new Error(`Failed to get audit run ${runId}: HTTP ${res.status}`);
        }
        const body = await res.json();
        return body.data;
    },

    /**
     * Query findings with filtering & pagination
     */
    async searchFindings(runId, params = {}) {
        const q = new URLSearchParams();
        if (params.severity) q.append('severity', params.severity);
        if (params.category) q.append('category', params.category);
        if (params.verificationStatus) q.append('verificationStatus', params.verificationStatus);
        if (params.component) q.append('component', params.component);
        if (typeof params.page === 'number') q.append('page', params.page);
        if (typeof params.size === 'number') q.append('size', params.size);

        const targetRun = runId || 'latest';
        const url = `/api/v1/support/audit/runs/${encodeURIComponent(targetRun)}/findings?${q.toString()}`;
        const res = await fetch(url, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            throw new Error(`Failed to query findings: HTTP ${res.status}`);
        }
        const body = await res.json();
        return body.data;
    },

    /**
     * Get discovered repository architecture inventory
     */
    async getRepositoryInventory() {
        const res = await fetch('/api/v1/support/audit/inventory', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            throw new Error(`Failed to fetch inventory: HTTP ${res.status}`);
        }
        const body = await res.json();
        return body.data;
    },

    /**
     * Get architecture service overview and boundary matrix
     */
    async getArchitectureOverview() {
        const res = await fetch('/api/v1/support/audit/architecture', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            throw new Error(`Failed to fetch architecture overview: HTTP ${res.status}`);
        }
        const body = await res.json();
        return body.data;
    },

    /**
     * Trigger a new authorized audit run
     */
    async triggerAuditRun(payload = {}) {
        const res = await fetch('/api/v1/support/audit/runs', {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            throw new Error(`Failed to execute audit run: HTTP ${res.status}`);
        }
        const body = await res.json();
        return body.data;
    }
};

if (typeof window !== 'undefined') {
    window.adminSupportAuditApi = adminSupportAuditApi;
}

