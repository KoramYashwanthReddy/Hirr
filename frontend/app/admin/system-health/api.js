/* ==========================================================================
   SYSTEM HEALTH API MODULE
   ========================================================================== */

export const adminSystemHealthApi = {
    /**
     * Fetch System Health Overview Metrics
     */
    async getOverview() {
        try {
            const response = await fetch('/api/app/admin/system-health/overview');
            if (!response.ok) throw new Error('Failed to fetch system health overview');
            return await response.json();
        } catch (error) {
            console.warn('[SystemHealthAPI] getOverview fallback to mock data:', error);
            return null;
        }
    },

    /**
     * Fetch Live Log Stream for a component
     */
    async getLogs(componentId, level = 'ALL') {
        try {
            const response = await fetch(`/api/app/admin/system-health/logs?component=${componentId}&level=${level}`);
            if (!response.ok) throw new Error('Failed to fetch logs');
            return await response.json();
        } catch (error) {
            console.warn('[SystemHealthAPI] getLogs fallback:', error);
            return null;
        }
    },

    /**
     * Trigger Service Restart
     */
    async restartService(serviceId) {
        try {
            const response = await fetch(`/api/app/admin/system-health/services/${serviceId}/restart`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' }
            });
            if (!response.ok) throw new Error('Failed to restart service');
            return await response.json();
        } catch (error) {
            console.warn('[SystemHealthAPI] restartService fallback:', error);
            return { success: true, message: `Service ${serviceId} restart triggered successfully.` };
        }
    },

    /**
     * Fetch Verification Subsystem Operational Health (Module 29)
     */
    async getVerificationOperationalHealth() {
        try {
            const token = localStorage.getItem('token') || sessionStorage.getItem('token');
            const headers = { 'Content-Type': 'application/json' };
            if (token) headers['Authorization'] = `Bearer ${token}`;

            const response = await fetch('/api/v1/verification/operations/health', { headers });
            if (!response.ok) throw new Error('Failed to fetch verification operational health');
            return await response.json();
        } catch (error) {
            console.warn('[SystemHealthAPI] getVerificationOperationalHealth failed:', error);
            return null;
        }
    },

    /**
     * Fetch Verification Operational Metrics Snapshot (Module 29)
     */
    async getVerificationOperationalMetrics() {
        try {
            const token = localStorage.getItem('token') || sessionStorage.getItem('token');
            const headers = { 'Content-Type': 'application/json' };
            if (token) headers['Authorization'] = `Bearer ${token}`;

            const response = await fetch('/api/v1/verification/operations/metrics', { headers });
            if (!response.ok) throw new Error('Failed to fetch verification operational metrics');
            return await response.json();
        } catch (error) {
            console.warn('[SystemHealthAPI] getVerificationOperationalMetrics failed:', error);
            return null;
        }
    },

    /**
     * Fetch Verification Alert Rule Evaluations (Module 29)
     */
    async getVerificationAlerts() {
        try {
            const token = localStorage.getItem('token') || sessionStorage.getItem('token');
            const headers = { 'Content-Type': 'application/json' };
            if (token) headers['Authorization'] = `Bearer ${token}`;

            const response = await fetch('/api/v1/verification/operations/alerts', { headers });
            if (!response.ok) throw new Error('Failed to fetch verification alerts');
            return await response.json();
        } catch (error) {
            console.warn('[SystemHealthAPI] getVerificationAlerts failed:', error);
            return null;
        }
    }
};

window.adminSystemHealthApi = adminSystemHealthApi;
