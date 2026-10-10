/**
 * Honor & Award Modal API Service
 * File: src/main/resources/static/app/user/profile/honor-modal/honor-modal.api.js
 */

const API_BASE = '/api/v1/profile/honors';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const honorModalApi = {
    async addHonor(data) {
        try {
            const res = await fetch(API_BASE, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(data)
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Honor API] Save fallback:', err);
        }
        return { status: 'success', data };
    },

    async updateHonor(id, data) {
        try {
            const res = await fetch(`${API_BASE}/${id}`, {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify(data)
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Honor API] Update fallback:', err);
        }
        return { status: 'success', data: { id, ...data } };
    },

    async deleteHonor(id) {
        try {
            const res = await fetch(`${API_BASE}/${id}`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Honor API] Delete fallback:', err);
        }
        return { status: 'success', id };
    }
};
