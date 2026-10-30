/**
 * Recommendation Modal API Service
 * File: src/main/resources/static/app/user/profile/recommendation-modal/recommendation-modal.api.js
 */

const API_BASE = '/api/v1/profile/recommendations';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const recommendationModalApi = {
    async requestRecommendation(recipientName, relationship, position, message) {
        try {
            const res = await fetch(`${API_BASE}/request`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify({ recipientName, relationship, position, message })
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Recommendation API] Request fallback:', err);
        }
        return { status: 'success', data: { recipientName, relationship, position, message } };
    },

    async writeRecommendation(recipientName, relationship, position, content) {
        try {
            const res = await fetch(`${API_BASE}/give`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify({ recipientName, relationship, position, content })
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Recommendation API] Give fallback:', err);
        }
        return { status: 'success', data: { recipientName, relationship, position, content } };
    }
};
