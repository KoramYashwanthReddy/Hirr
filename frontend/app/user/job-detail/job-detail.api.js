import { storage } from '/js/core/storage.js';

export const jobDetailApi = {
    async getJobDetail(jobId) {
        try {
            const token = storage.getToken();
            const headers = {
                'Authorization': `Bearer ${token}`,
                'Content-Type': 'application/json'
            };
            let response = await fetch(`/api/jobs/${jobId}/details`, { headers });
            if (!response.ok) {
                response = await fetch(`/api/jobs/${jobId}`, { headers });
            }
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
            const response = await fetch(`/api/jobs/${jobId}/match`, {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (!response.ok) {
                // Fallback to v1 endpoint
                const fb = await fetch(`/api/v1/recommendations/match/jobs/${jobId}`, {
                    headers: { 'Authorization': `Bearer ${token}`, 'Content-Type': 'application/json' }
                });
                if (!fb.ok) return null;
                const fbRes = await fb.json();
                return fbRes.data || fbRes;
            }
            const res = await response.json();
            return res.data || res;
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching job compatibility:', err);
            return null;
        }
    },

    async getJobSkillsGap(jobId) {
        try {
            const token = storage.getToken();
            const response = await fetch(`/api/jobs/${jobId}/skills-gap`, {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (!response.ok) {
                // Fallback to v1 endpoint
                const fb = await fetch(`/api/v1/recommendations/match/jobs/${jobId}/skills-gap`, {
                    headers: { 'Authorization': `Bearer ${token}`, 'Content-Type': 'application/json' }
                });
                if (!fb.ok) return null;
                const fbRes = await fb.json();
                return fbRes.data || fbRes;
            }
            const res = await response.json();
            return res.data || res;
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching skills gap:', err);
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
    async uploadResume(file, description = '', isPrimary = false) {
        const token = storage.getToken();
        const formData = new FormData();
        formData.append('file', file);
        if (description) formData.append('description', description);
        if (isPrimary) formData.append('isPrimary', 'true');

        const response = await fetch('/api/v1/candidates/me/resumes', {
            method: 'POST',
            headers: {
                'Authorization': `Bearer ${token}`
            },
            body: formData
        });
        const res = await response.json().catch(() => null);
        if (!response.ok) {
            throw new Error((res && res.message) ? res.message : `Failed to upload resume (${response.status})`);
        }
        return res.data || res;
    },

    async applyForJob(jobId, payload, idempotencyKey = null) {
        const token = storage.getToken();
        const headers = {
            'Authorization': `Bearer ${token}`,
            'Content-Type': 'application/json'
        };
        if (idempotencyKey) {
            headers['Idempotency-Key'] = idempotencyKey;
        }
        const response = await fetch(`/api/jobs/${jobId}/applications`, {
            method: 'POST',
            headers: headers,
            body: JSON.stringify(payload || {})
        });
        const res = await response.json().catch(() => null);
        if (!response.ok) {
            const msg = (res && res.message) ? res.message : `Failed to submit application (${response.status})`;
            throw new Error(msg);
        }
        return res.data || res;
    },

    async checkEligibility(jobId) {
        try {
            const token = storage.getToken();
            const response = await fetch(`/api/v1/applications/jobs/${jobId}/eligibility`, {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (!response.ok) {
                const fb = await fetch(`/api/jobs/${jobId}/eligibility`, {
                    headers: { 'Authorization': `Bearer ${token}`, 'Content-Type': 'application/json' }
                });
                if (!fb.ok) return null;
                const fbRes = await fb.json();
                return fbRes.data || fbRes;
            }
            const res = await response.json();
            return res.data || res;
        } catch (err) {
            console.warn('[JobDetailAPI] Error checking application eligibility:', err);
            return null;
        }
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
    },

    async toggleSaveJob(jobId, currentlySaved) {
        const token = storage.getToken();
        const url = `/api/jobs/${jobId}/star`;
        const method = currentlySaved ? 'DELETE' : 'PUT';
        const response = await fetch(url, {
            method: method,
            headers: {
                'Authorization': `Bearer ${token}`,
                'Content-Type': 'application/json'
            }
        });
        if (!response.ok) {
            throw new Error(`Failed to update saved job (${response.status})`);
        }
        return await response.json().catch(() => ({ success: true }));
    },

    async getStarStatus(jobId) {
        const token = storage.getToken();
        const response = await fetch(`/api/jobs/${jobId}/star-status`, {
            headers: {
                'Authorization': `Bearer ${token}`,
                'Content-Type': 'application/json'
            }
        });
        if (!response.ok) return { data: { starred: false, savedCount: 0 } };
        return await response.json();
    }
};
