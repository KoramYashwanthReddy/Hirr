/**
 * Resume Processing Operations, Monitoring & Observability API Client (Module 24)
 * Provides authenticated REST calls for administrative monitoring, telemetry, failure analysis, and retries.
 */

function getAuthHeaders() {
    const token = (typeof localStorage !== 'undefined' ? (
        localStorage.getItem('hyrrapp_token') ||
        localStorage.getItem('hyrr_access_token') ||
        localStorage.getItem('auth_token') ||
        localStorage.getItem('token') ||
        localStorage.getItem('jwt')
    ) : '') || '';

    const headers = {
        'Accept': 'application/json',
        'Content-Type': 'application/json'
    };

    if (token) {
        headers['Authorization'] = token.startsWith('Bearer ') ? token : `Bearer ${token}`;
    }

    return headers;
}

async function handleResponse(res) {
    if (res.status === 401) {
        if (typeof window !== 'undefined' && window.location) {
            window.location.replace('/auth/login/');
        }
        throw new Error('Unauthorized session. Please log in again.');
    }
    if (res.status === 403) {
        throw new Error('Access denied. Administrator or SRE privileges required.');
    }
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
        const errorMsg = data.message || data.error || (data.errors ? JSON.stringify(data.errors) : `HTTP ${res.status}`);
        const err = new Error(errorMsg);
        err.status = res.status;
        err.response = data;
        throw err;
    }
    return data.data !== undefined ? data.data : data;
}

export const ResumeMonitoringApi = {
    /**
     * Retrieve overview KPI operational metrics.
     */
    async getOverviewMetrics(timeWindowMinutes = 1440) {
        const url = `/api/v1/admin/resume-monitoring/overview?timeWindowMinutes=${encodeURIComponent(timeWindowMinutes)}`;
        const res = await fetch(url, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Retrieve filtered, paginated list of resume processing jobs.
     */
    async listProcessingJobs(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.status) queryParams.append('status', params.status);
        if (params.stage) queryParams.append('stage', params.stage);
        if (params.errorCategory) queryParams.append('errorCategory', params.errorCategory);
        if (params.search && params.search.trim()) queryParams.append('search', params.search.trim());
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);

        const url = `/api/v1/admin/resume-monitoring/jobs${queryParams.toString() ? '?' + queryParams.toString() : ''}`;
        const res = await fetch(url, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Retrieve detailed operational breakdown for a specific processing job.
     */
    async getJobDetail(jobId) {
        const res = await fetch(`/api/v1/admin/resume-monitoring/jobs/${encodeURIComponent(jobId)}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Retrieve diagnostic failure analysis and distributions.
     */
    async getFailureAnalysis() {
        const res = await fetch('/api/v1/admin/resume-monitoring/failures', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Execute an authorized administrative retry on a failed or cancelled processing job.
     */
    async retryJob(jobId, payload) {
        const res = await fetch(`/api/v1/admin/resume-monitoring/jobs/${encodeURIComponent(jobId)}/retry`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    },

    /**
     * Check real-time subsystem operational health and worker telemetry.
     */
    async getSubsystemHealth() {
        const res = await fetch('/api/v1/admin/resume-monitoring/health', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    /**
     * Retrieve recent operational activities and administrative actions.
     */
    async getRecentActivities(limit = 20) {
        const res = await fetch(`/api/v1/admin/resume-monitoring/activities?limit=${encodeURIComponent(limit)}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    }
};

// Expose globally for standard browser script tags
if (typeof window !== 'undefined') {
    window.ResumeMonitoringApi = ResumeMonitoringApi;
    window.resumeMonitoringApi = ResumeMonitoringApi;
}

