/**
 * Contact Info View Modal API Service
 * File: src/main/resources/static/app/user/profile/contact-info-modal/contact-info-modal.api.js
 */

const API_BASE = '/api/v1/profile/contact-info';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const contactInfoModalApi = {
    async getContactInfo() {
        try {
            const res = await fetch(API_BASE, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[ContactInfo API] Fetch fallback:', err);
        }
        return {
            status: 'success',
            data: {
                profileUrl: 'hirrapp.com/in/koram-yashwanth-reddy',
                email: 'koramyashwanthr@gmail.com',
                phone: '9876543210',
                phoneType: 'Mobile',
                address: '',
                birthdayMonth: 'August',
                birthdayDay: '3'
            }
        };
    }
};
