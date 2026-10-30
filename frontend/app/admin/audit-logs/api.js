/* ==========================================================================
   AUDIT LOGS API MODULE
   ========================================================================== */

export const adminAuditLogsApi = {
    /**
     * Fetch Audit Logs with filter and pagination parameters
     */
    async getAuditLogs(page = 0, size = 100, query = '', action = '', type = '', actor = '') {
        try {
            let url = `/api/app/admin/audit-logs?page=${page}&size=${size}`;
            if (query) url += `&query=${encodeURIComponent(query)}`;
            if (action && action !== 'ALL') url += `&action=${encodeURIComponent(action)}`;
            if (type && type !== 'ALL') url += `&type=${encodeURIComponent(type)}`;
            if (actor && actor !== 'ALL') url += `&actor=${encodeURIComponent(actor)}`;

            const response = await fetch(url);
            if (!response.ok) throw new Error('Failed to fetch audit logs');
            return await response.json();
        } catch (error) {
            console.warn('[AuditLogsAPI] getAuditLogs error:', error);
            throw error;
        }
    },

    /**
     * Fetch Audit Log KPI Statistics
     */
    async getAuditLogStats() {
        try {
            const response = await fetch('/api/app/admin/audit-logs/stats');
            if (!response.ok) throw new Error('Failed to fetch audit log stats');
            return await response.json();
        } catch (error) {
            console.warn('[AuditLogsAPI] getAuditLogStats error:', error);
            return null;
        }
    }
};

window.adminAuditLogsApi = adminAuditLogsApi;

export const adminApi = adminAuditLogsApi;
