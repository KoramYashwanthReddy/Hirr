/* ==========================================================================
   HELP & SUPPORT VIEW REST API CLIENT (.hs-*)
   ========================================================================== */

export const adminSupportApi = {
    async getSupportTickets() {
        try {
            const res = await fetch('/api/app/admin/support/tickets');
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable, using local support data:', e);
        }
        return null;
    },

    async createSupportTicket(ticketData) {
        try {
            const res = await fetch('/api/app/admin/support/tickets', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(ticketData)
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable:', e);
        }
        return { success: true };
    },

    async replyToTicket(ticketId, message) {
        try {
            const res = await fetch(`/api/app/admin/support/tickets/${ticketId}/reply`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ message })
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable:', e);
        }
        return { success: true };
    },

    async getKnowledgeBaseArticles() {
        try {
            const res = await fetch('/api/app/admin/support/kb/articles');
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable:', e);
        }
        return null;
    },

    async getSystemServicesStatus() {
        try {
            const res = await fetch('/api/app/admin/support/system-status');
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API unavailable:', e);
        }
        return null;
    }
};

if (typeof window !== 'undefined') {
    window.adminSupportApi = adminSupportApi;
}
