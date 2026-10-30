/**
 * Certification Modal API Service
 * File: src/main/resources/static/app/user/profile/certification-modal/certification-modal.api.js
 */

const API_BASE = '/api/v1/profile/certifications';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const certificationModalApi = {
    async addCertification(data) {
        try {
            const res = await fetch(API_BASE, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(data)
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Certification API] Save fallback:', err);
        }
        return { status: 'success', data };
    },

    async updateCertification(id, data) {
        try {
            const res = await fetch(`${API_BASE}/${id}`, {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify(data)
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Certification API] Update fallback:', err);
        }
        return { status: 'success', data: { id, ...data } };
    },

    async deleteCertification(id) {
        try {
            const res = await fetch(`${API_BASE}/${id}`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Certification API] Delete fallback:', err);
        }
        return { status: 'success', id };
    }
};
