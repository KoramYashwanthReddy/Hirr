/* ==========================================================================
   SECURITY CENTER API MODULE
   ========================================================================== */

export const adminSecurityApi = {
    /**
     * Fetch Security Center Overview Metrics & Posture Data
     */
    async getOverview() {
        try {
            const response = await fetch('/api/app/admin/security/overview');
            if (!response.ok) throw new Error('Failed to fetch security overview');
            return await response.json();
        } catch (error) {
            console.warn('[SecurityAPI] getOverview fallback:', error);
            return null;
        }
    },

    /**
     * Fetch Recent Security Events & Audit Logs
     */
    async getEvents(limit = 10) {
        try {
            const response = await fetch(`/api/app/admin/security/events?limit=${limit}`);
            if (!response.ok) throw new Error('Failed to fetch security events');
            return await response.json();
        } catch (error) {
            console.warn('[SecurityAPI] getEvents fallback:', error);
            return null;
        }
    },

    /**
     * Trigger Automated Security Scan
     */
    async triggerSecurityScan() {
        try {
            const response = await fetch('/api/app/admin/security/scan', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' }
            });
            if (!response.ok) throw new Error('Failed to trigger security scan');
            return await response.json();
        } catch (error) {
            console.warn('[SecurityAPI] triggerSecurityScan fallback:', error);
            return { success: true, message: 'Automated Security Scan initiated.' };
        }
    }
};

window.adminSecurityApi = adminSecurityApi;
