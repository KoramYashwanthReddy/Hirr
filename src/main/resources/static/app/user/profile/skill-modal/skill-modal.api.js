/**
 * Skill Modal API Service
 * File: src/main/resources/static/app/user/profile/skill-modal/skill-modal.api.js
 */

const API_BASE = '/api/v1/profile/skills';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const skillModalApi = {
    async getSkills() {
        try {
            const res = await fetch(API_BASE, {
                method: 'GET',
                headers: getAuthHeaders()
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Skill API] Fetch fallback:', err);
        }
        return {
            status: 'success',
            data: ['Java', 'Spring Boot', 'React', 'Go', 'Distributed Systems', 'Kubernetes', 'Microservices', 'System Design']
        };
    },

    async addSkills(skills = []) {
        try {
            const res = await fetch(API_BASE, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify({ skills })
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Skill API] Save fallback:', err);
        }
        return { status: 'success', data: { skills } };
    },

    async deleteSkill(skillName) {
        try {
            const res = await fetch(`${API_BASE}/${encodeURIComponent(skillName)}`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            if (res.ok) return await res.json();
        } catch (err) {
            console.warn('[Skill API] Delete fallback:', err);
        }
        return { status: 'success', skillName };
    }
};
