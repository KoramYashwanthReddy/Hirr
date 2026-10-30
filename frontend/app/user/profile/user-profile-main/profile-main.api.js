/**
 * User Profile Main API Service
 * Centralized API communication for core profile sections:
 * Analytics, About, Featured, Experience, Education, Projects, Certifications, Skills, Resume.
 *
 * File: src/main/resources/static/app/user/profile/user-profile-main/profile-main.api.js
 */

import { storage } from '/js/core/storage.js';

const API_BASE = '/api/v1/profile/main';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

export const profileMainApi = {
    /**
     * Get core profile main data
     */
    async getProfileMainData() {
        const res = await fetch('/api/profile', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            throw new Error(`Failed to load profile data: ${res.status}`);
        }
        return await res.json();
    },

    /**
     * Update About section
     */
    async updateAbout(aboutText, competencies = []) {
        const res = await fetch('/api/profile/about', {
            method: 'PUT',
            headers: getAuthHeaders(),
            body: JSON.stringify({ aboutSummary: aboutText })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update about summary: ${res.status}`);
        }
        return await res.json();
    },

    /**
     * Upload / Update Resume
     */
    async uploadResume(file) {
        const formData = new FormData();
        formData.append('file', file);
        formData.append('category', 'RESUME');
        formData.append('isPrimary', 'true');
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');

        const res = await fetch('/api/profile/documents', {
            method: 'POST',
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            },
            body: formData
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to upload resume: ${res.status}`);
        }
        return await res.json();
    }
};
