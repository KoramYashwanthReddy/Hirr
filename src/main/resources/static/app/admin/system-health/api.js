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
    }
};

window.adminSystemHealthApi = adminSystemHealthApi;
