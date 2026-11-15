// Support Notification Governance API Client
const API_BASE = '/api/v1/support/notifications';

class NotificationApi {
    static async request(path, options = {}) {
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(options.headers || {})
        };
        const response = await fetch(`${API_BASE}${path}`, {
            ...options,
            headers
        });
        if (!response.ok) {
            let errorMsg = `HTTP Error ${response.status}`;
            try {
                const errData = await response.json();
                errorMsg = errData.message || errData.error || errorMsg;
            } catch (e) {}
            throw new Error(errorMsg);
        }
        if (response.status === 204) return null;
        return response.json();
    }

    static async getDashboard() {
        return this.request('/dashboard');
    }

    static async getTemplates(category, status) {
        const params = new URLSearchParams();
        if (category) params.append('category', category);
        if (status) params.append('status', status);
        const query = params.toString() ? `?${params.toString()}` : '';
        return this.request(`/templates${query}`);
    }

    static async getTemplateById(templateId) {
        return this.request(`/templates/${templateId}`);
    }

    static async createTemplate(data) {
        return this.request('/templates', {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async updateTemplate(templateId, data) {
        return this.request(`/templates/${templateId}`, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
    }

    static async publishTemplate(templateId, data = {}) {
        return this.request(`/templates/${templateId}/publish`, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async previewTemplate(data) {
        return this.request('/templates/preview', {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async getPreferences() {
        return this.request('/preferences');
    }

    static async updatePreference(data) {
        return this.request('/preferences', {
            method: 'PUT',
            body: JSON.stringify(data)
        });
    }

    static async getPolicies() {
        return this.request('/policies');
    }

    static async dispatchNotification(data) {
        return this.request('/dispatch', {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async getDeliveries(page = 0, size = 20) {
        return this.request(`/deliveries?page=${page}&size=${size}`);
    }

    static async getInbox(unreadOnly = false, page = 0, size = 20) {
        return this.request(`/inbox?unreadOnly=${unreadOnly}&page=${page}&size=${size}`);
    }

    static async getUnreadCount() {
        return this.request('/inbox/unread-count');
    }

    static async markAsRead(recordId) {
        return this.request(`/inbox/${recordId}/read`, {
            method: 'PUT'
        });
    }

    static async markAllAsRead() {
        return this.request('/inbox/read-all', {
            method: 'PUT'
        });
    }
}

if (typeof window !== 'undefined') {
    window.NotificationApi = NotificationApi;
}
if (typeof module !== 'undefined' && module.exports) {
    module.exports = NotificationApi;
}

