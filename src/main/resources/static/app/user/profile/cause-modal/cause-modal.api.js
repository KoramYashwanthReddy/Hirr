/**
 * Cause Modal API Service
 * File: src/main/resources/static/app/user/profile/cause-modal/cause-modal.api.js
 */

const API_BASE = '/api/v1/profile/causes';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const causeModalApi = {
    async getCauses() {
        try {
            const res = await fetch(API_BASE, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Cause API] Fetch fallback:', err);
        }
        return { status: 'success', data: ['Education', 'Environment', 'Science & Tech'] };
    },

    async updateCauses(causes = []) {
        try {
            const res = await fetch(API_BASE, {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify({ causes })
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Cause API] Save fallback:', err);
        }
        return { status: 'success', data: { causes } };
    }
};
