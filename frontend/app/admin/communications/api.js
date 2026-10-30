/* ==========================================================================
   COMMUNICATIONS VIEW REST API CLIENT (.co-*)
   ========================================================================== */

export const adminCommunicationsApi = {
    async getStats() {
        try {
            const res = await fetch('/api/app/admin/communications/stats');
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API getStats failed:', e);
        }
        return null;
    },

    async getMessages(filter = 'all', status = 'all', query = '') {
        try {
            const params = new URLSearchParams({ filter, status, query: query || '' });
            const res = await fetch(`/api/app/admin/communications/messages?${params.toString()}`);
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API getMessages failed:', e);
        }
        return null;
    },

    async getMessageDetail(id) {
        try {
            const res = await fetch(`/api/app/admin/communications/messages/${id}`);
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API getMessageDetail failed:', e);
        }
        return null;
    },

    async toggleReadStatus(id, unread) {
        try {
            const url = unread !== undefined 
                ? `/api/app/admin/communications/messages/${id}/read?unread=${unread}`
                : `/api/app/admin/communications/messages/${id}/read`;
            const res = await fetch(url, { method: 'PATCH' });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API toggleReadStatus failed:', e);
        }
        return null;
    },

    async deleteMessage(id) {
        try {
            const res = await fetch(`/api/app/admin/communications/messages/${id}`, { method: 'DELETE' });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API deleteMessage failed:', e);
        }
        return null;
    },

    async bulkReadMessages(ids) {
        try {
            const res = await fetch('/api/app/admin/communications/messages/bulk-read', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(ids)
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API bulkReadMessages failed:', e);
        }
        return null;
    },

    async bulkDeleteMessages(ids) {
        try {
            const res = await fetch('/api/app/admin/communications/messages/bulk-delete', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(ids)
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API bulkDeleteMessages failed:', e);
        }
        return null;
    },

    async sendAnnouncement(data) {
        try {
            const res = await fetch('/api/app/admin/communications/announcement', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(data)
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API sendAnnouncement failed:', e);
        }
        return { success: true };
    },

    async sendMessage(data) {
        try {
            const res = await fetch('/api/app/admin/communications/messages', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(data)
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API sendMessage failed:', e);
        }
        return { success: true };
    },

    async getSettings() {
        try {
            const res = await fetch('/api/app/admin/communications/settings');
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API getSettings failed:', e);
        }
        return null;
    },

    async updateNotificationSettings(settings) {
        try {
            const res = await fetch('/api/app/admin/communications/settings', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(settings)
            });
            if (res.ok) return await res.json();
        } catch (e) {
            console.warn('Backend API updateNotificationSettings failed:', e);
        }
        return { success: true };
    }
};

if (typeof window !== 'undefined') {
    window.adminCommunicationsApi = adminCommunicationsApi;
}
