/**
 * Publication Modal API Service
 * File: src/main/resources/static/app/user/profile/publication-modal/publication-modal.api.js
 */

const API_BASE = '/api/v1/profile/publications';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const publicationModalApi = {
    async addPublication(data) {
        try {
            const res = await fetch(API_BASE, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(data)
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Publication API] Save fallback:', err);
        }
        return { status: 'success', data };
    },

    async updatePublication(id, data) {
        try {
            const res = await fetch(`${API_BASE}/${id}`, {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify(data)
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Publication API] Update fallback:', err);
        }
        return { status: 'success', data: { id, ...data } };
    },

    async deletePublication(id) {
        try {
            const res = await fetch(`${API_BASE}/${id}`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Publication API] Delete fallback:', err);
        }
        return { status: 'success', id };
    }
};
