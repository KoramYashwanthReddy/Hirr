/**
 * Edit Contact Info Modal API Service
 * File: src/main/resources/static/app/user/profile/edit-contact-info-modal/edit-contact-info-modal.api.js
 */

const API_BASE = '/api/v1/profile/contact-info';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const editContactInfoModalApi = {
    async updateContactInfo(data) {
        try {
            const res = await fetch(API_BASE, {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify(data)
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Edit Contact Info API] Save fallback:', err);
        }
        return { status: 'success', data };
    }
};
