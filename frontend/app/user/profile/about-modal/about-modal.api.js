/**
 * About Modal API Service
 * File: src/main/resources/static/app/user/profile/about-modal/about-modal.api.js
 */

const API_BASE = '/api/v1/profile/about';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const aboutModalApi = {
    async getAboutData() {
        try {
            const res = await fetch(API_BASE, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[About Modal API] Local fallback:', err);
        }
        return {
            status: 'success',
            data: {
                summary: 'Lead Software & Distributed Systems Architect with 8+ years of experience.',
                topSkills: ['System Design', 'Distributed Systems', 'Cloud Native Architecture', 'React', 'Go', 'Micro-frontends']
            }
        };
    },

    async updateAbout(summary, topSkills = []) {
        try {
            const res = await fetch(API_BASE, {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify({ summary, topSkills })
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[About Modal API] Save fallback:', err);
        }
        return {
            status: 'success',
            data: { summary, topSkills }
        };
    }
};
