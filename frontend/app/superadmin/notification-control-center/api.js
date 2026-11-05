/**
 * Module 16: Super Admin Notification Control Center API Client
 * Location: /app/superadmin/notification-control-center/api.js
 *
 * Communicates with hyrrapp-notification-service via the API Gateway:
 * Primary route: /api/v1/admin/notification-control-center/*
 * Compatible fallback route: /api/v1/admin/notification-deliveries/control-center/*
 */
window.NotificationControlCenterApi = {
    BASE_PRIMARY: '/api/v1/admin/notification-control-center',
    BASE_FALLBACK: '/api/v1/admin/notification-deliveries/control-center',

    getAuthHeaders() {
        const token = localStorage.getItem('hyrr_access_token')
            || localStorage.getItem('auth_token')
            || localStorage.getItem('token');
        const headers = {
            'Accept': 'application/json',
            'Content-Type': 'application/json'
        };
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        return headers;
    },

    async requestWithFallback(subPath, queryParams = {}, abortSignal = null) {
        const qs = new URLSearchParams();
        Object.entries(queryParams).forEach(([k, v]) => {
            if (v !== undefined && v !== null && String(v).trim() !== '') {
                qs.append(k, String(v).trim());
            }
        });
        const suffix = qs.toString() ? `${subPath}?${qs.toString()}` : subPath;

        const fetchOptions = {
            method: 'GET',
            headers: this.getAuthHeaders(),
            signal: abortSignal
        };

        let response = await fetch(`${this.BASE_PRIMARY}${suffix}`, fetchOptions);
        if (response.status === 404) {
            response = await fetch(`${this.BASE_FALLBACK}${suffix}`, fetchOptions);
        }

        if (response.status === 401 || response.status === 403) {
            const err = new Error(
                response.status === 401
                    ? 'Authentication required (401). Please sign in with a Super Admin account.'
                    : 'Access denied (403). Super Admin role is required to view Notification Control Center.'
            );
            err.status = response.status;
            throw err;
        }

        const payload = await response.json().catch(() => null);
        if (!response.ok) {
            const msg = (payload && payload.message) ? payload.message : `API request failed with HTTP ${response.status}`;
            const err = new Error(msg);
            err.status = response.status;
            throw err;
        }

        return payload && payload.data !== undefined ? payload.data : payload;
    },

    fetchDashboard(windowKey = '24h', abortSignal = null) {
        return this.requestWithFallback('/dashboard', { window: windowKey }, abortSignal);
    },

    fetchInventory(abortSignal = null) {
        return this.requestWithFallback('/inventory', {}, abortSignal);
    },

    fetchRegistry(params = {}, abortSignal = null) {
        return this.requestWithFallback('/registry', params, abortSignal);
    },

    fetchFailures(params = {}, abortSignal = null) {
        return this.requestWithFallback('/failures', params, abortSignal);
    },

    // Module 24: Background Jobs & Distributed Scheduler API
    async fetchJobStats() {
        const res = await fetch('/api/v1/admin/background-jobs/stats', {
            headers: this.getAuthHeaders()
        });
        const json = await res.json().catch(() => null);
        return json && json.data ? json.data : json;
    },

    async fetchJobs(params = {}) {
        const qs = new URLSearchParams();
        Object.entries(params).forEach(([k, v]) => {
            if (v !== undefined && v !== null && String(v).trim() !== '') {
                qs.append(k, String(v).trim());
            }
        });
        const res = await fetch(`/api/v1/admin/background-jobs?${qs.toString()}`, {
            headers: this.getAuthHeaders()
        });
        const json = await res.json().catch(() => null);
        return json && json.data ? json.data : json;
    },

    async triggerJobSweep() {
        const res = await fetch('/api/v1/admin/background-jobs/trigger-sweep', {
            method: 'POST',
            headers: this.getAuthHeaders()
        });
        const json = await res.json().catch(() => null);
        return json && json.data ? json.data : json;
    },

    async triggerJobRecovery() {
        const res = await fetch('/api/v1/admin/background-jobs/trigger-recovery', {
            method: 'POST',
            headers: this.getAuthHeaders()
        });
        const json = await res.json().catch(() => null);
        return json && json.data ? json.data : json;
    },

    async cancelJob(id, reason) {
        const res = await fetch(`/api/v1/admin/background-jobs/${id}/cancel`, {
            method: 'POST',
            headers: this.getAuthHeaders(),
            body: JSON.stringify({ reason: reason || 'Cancelled by admin' })
        });
        const json = await res.json().catch(() => null);
        return json && json.data ? json.data : json;
    },

    async retryJob(id) {
        const res = await fetch(`/api/v1/admin/background-jobs/${id}/retry`, {
            method: 'POST',
            headers: this.getAuthHeaders()
        });
        const json = await res.json().catch(() => null);
        return json && json.data ? json.data : json;
    }
};

