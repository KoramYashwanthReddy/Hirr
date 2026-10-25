import { storage } from '/js/core/storage.js';

export const jobDetailApi = {
    async getJobDetail(jobId) {
        try {
            const token = storage.getToken();
            const response = await fetch(`/api/user/jobs/${jobId}`, {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (!response.ok) return null;
            return await response.json();
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching job detail:', err);
            return null;
        }
    },

    async getJobCompatibility(jobId) {
        try {
            const token = storage.getToken();
            const response = await fetch(`/api/v1/recommendations/match/jobs/${jobId}`, {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (!response.ok) return null;
            const res = await response.json();
            return res.data || res;
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching job compatibility:', err);
            return null;
        }
    },

    async getJobForm(jobId) {
        try {
            const token = storage.getToken();
            const response = await fetch(`/api/jobs/${jobId}/application-form`, {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (!response.ok) return null;
            const res = await response.json();
            return res.data || null;
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching job form:', err);
            return null;
        }
    },

    async getMyResumes() {
        try {
            const token = storage.getToken();
            const response = await fetch('/api/v1/candidates/me/resumes', {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (!response.ok) return [];
            const res = await response.json();
            return res.data || [];
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching resumes:', err);
            return [];
        }
    },

    async applyForJob(jobId, payload) {
        const token = storage.getToken();
        const response = await fetch(`/api/jobs/${jobId}/apply`, {
            method: 'POST',
            headers: {
                'Authorization': `Bearer ${token}`,
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(payload || {})
        });
        const res = await response.json().catch(() => null);
        if (!response.ok) {
            const msg = (res && res.message) ? res.message : `Failed to submit application (${response.status})`;
            throw new Error(msg);
        }
        return res.data || res;
    },

    async checkExistingApplication(jobId) {
        try {
            const token = storage.getToken();
            const response = await fetch('/api/applications?size=100', {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (!response.ok) return null;
            const res = await response.json();
            const items = res?.data?.content || [];
            return items.find(app => String(app.jobId) === String(jobId) && app.status !== 'WITHDRAWN') || null;
        } catch (err) {
            return null;
        }
    }
};
