import { storage } from '/js/core/storage.js';

/**
 * Resolves the active backend API base URL with strict precedence:
 * 1. window.HIRR_CONFIG.API_BASE_URL (runtime window injection)
 * 2. <meta name="hyrr-api-base-url" content="..."> (HTML head deployment tag)
 * 3. '' (empty string, relative origin for reverse proxy / same-origin builds)
 */
function getBaseUrl() {
    if (typeof window !== 'undefined' && window.HIRR_CONFIG && typeof window.HIRR_CONFIG.API_BASE_URL === 'string') {
        return window.HIRR_CONFIG.API_BASE_URL.replace(/\/+$/, '');
    }
    if (typeof document !== 'undefined' && document.querySelector) {
        const metaTag = document.querySelector('meta[name="hyrr-api-base-url"]');
        if (metaTag && metaTag.getAttribute('content')) {
            return metaTag.getAttribute('content').replace(/\/+$/, '');
        }
    }
    return '';
}

export const jobDetailApi = {
    getBaseUrl() {
        return getBaseUrl();
    },

    async getJobDetail(jobId) {
        try {
            const token = (typeof storage !== 'undefined' && storage.getToken) ? storage.getToken() : null;
            const headers = {
                'Content-Type': 'application/json'
            };
            if (token) {
                headers['Authorization'] = `Bearer ${token}`;
            }

            // Prioritize canonical modern endpoint: /api/v1/jobs/{jobId}
            let response = await fetch(`${getBaseUrl()}/api/v1/jobs/${jobId}`, { headers });
            if (!response.ok && response.status === 404) {
                // Fallback to legacy endpoint if v1 route not found
                try {
                    const legacy = await fetch(`${getBaseUrl()}/api/jobs/${jobId}/details`, { headers });
                    if (legacy.ok) response = legacy;
                } catch (_) {}
            }

            if (!response.ok) {
                const errData = await response.json().catch(() => null);
                const error = new Error((errData && errData.message) ? errData.message : `Failed to fetch job details (${response.status})`);
                error.status = response.status;
                error.data = errData;
                throw error;
            }

            const res = await response.json();
            return res.data || res;
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching job detail:', err);
            throw err;
        }
    },

    async getVerificationEvidence(jobId) {
        try {
            const token = (typeof storage !== 'undefined' && storage.getToken) ? storage.getToken() : null;
            const headers = { 'Content-Type': 'application/json' };
            if (token) headers['Authorization'] = `Bearer ${token}`;
            const response = await fetch(`${getBaseUrl()}/api/v1/jobs/${jobId}/verification-evidence`, { headers });
            if (!response.ok) return null;
            const res = await response.json();
            return res.data || res;
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching verification evidence:', err);
            return null;
        }
    },

    async getJobCompatibility(jobId) {
        try {
            const token = (typeof storage !== 'undefined' && storage.getToken) ? storage.getToken() : (typeof localStorage !== 'undefined' ? (localStorage.getItem('token') || localStorage.getItem('auth_token') || localStorage.getItem('hyrr_access_token')) : null);
            const headers = { 'Content-Type': 'application/json' };
            if (token) headers['Authorization'] = `Bearer ${token}`;

            // Priority: Module 23 canonical matching endpoint
            const canonicalRes = await fetch(`${getBaseUrl()}/api/v1/recommendations/match/jobs/${jobId}/canonical`, { headers });
            if (canonicalRes.ok) {
                const cJson = await canonicalRes.json();
                return cJson.data || cJson;
            }

            const response = await fetch(`${getBaseUrl()}/api/jobs/${jobId}/match`, { headers });
            if (!response.ok) {
                // Fallback to v1 endpoint
                const fb = await fetch(`${getBaseUrl()}/api/v1/recommendations/match/jobs/${jobId}`, { headers });
                if (!fb.ok) throw new Error(`Eligibility check failed (${fb.status})`);
                const fbRes = await fb.json();
                return fbRes.data || fbRes;
            }
            const res = await response.json();
            return res.data || res;
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching job compatibility:', err);
            throw err;
        }
    },

    async getCanonicalJobMatch(jobId) {
        try {
            const token = (typeof storage !== 'undefined' && storage.getToken) ? storage.getToken() : (typeof localStorage !== 'undefined' ? (localStorage.getItem('token') || localStorage.getItem('auth_token') || localStorage.getItem('hyrr_access_token')) : null);
            const headers = { 'Content-Type': 'application/json' };
            if (token) headers['Authorization'] = `Bearer ${token}`;
            const res = await fetch(`${getBaseUrl()}/api/v1/recommendations/match/jobs/${jobId}/canonical`, { headers });
            if (!res.ok) return null;
            const json = await res.json();
            return json.data || json;
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching canonical match:', err);
            return null;
        }
    },

    async getExplainableMatch(jobId) {
        try {
            const token = (typeof storage !== 'undefined' && storage.getToken) ? storage.getToken() : (typeof localStorage !== 'undefined' ? (localStorage.getItem('token') || localStorage.getItem('auth_token') || localStorage.getItem('hyrr_access_token')) : null);
            const headers = { 'Content-Type': 'application/json' };
            if (token) headers['Authorization'] = `Bearer ${token}`;
            const res = await fetch(`${getBaseUrl()}/api/v1/recommendations/match/jobs/${jobId}/explanation`, { headers });
            if (!res.ok) return null;
            const json = await res.json();
            return json.data || json;
        } catch (err) {
            console.warn('[JobDetailAPI] Error fetching explainable match:', err);
            return null;
        }
    },

    async recomputeMatch(jobId) {
        try {
            const token = (typeof storage !== 'undefined' && storage.getToken) ? storage.getToken() : (typeof localStorage !== 'undefined' ? (localStorage.getItem('token') || localStorage.getItem('auth_token') || localStorage.getItem('hyrr_access_token')) : null);
            const headers = { 'Content-Type': 'application/json' };
            if (token) headers['Authorization'] = `Bearer ${token}`;
            const res = await fetch(`${getBaseUrl()}/api/v1/recommendations/match/jobs/${jobId}/recompute`, {
                method: 'POST',
                headers
            });
            if (!res.ok) return null;
            const json = await res.json();
            return json.data || json;
        } catch (err) {
            console.warn('[JobDetailAPI] Error recomputing match:', err);
            return null;
        }
    },

    async getJobSkillsGap(jobId) {
        try {
            const token = (typeof storage !== 'undefined' && storage.getToken) ? storage.getToken() : (typeof localStorage !== 'undefined' ? (localStorage.getItem('token') || localStorage.getItem('auth_token') || localStorage.getItem('hyrr_access_token')) : null);
            const headers = { 'Content-Type': 'application/json' };
            if (token) headers['Authorization'] = `Bearer ${token}`;
            const response = await fetch(`${getBaseUrl()}/api/jobs/${jobId}/skills-gap`, { headers });
            if (!response.ok) {
                // Fallback to v1 endpoint
                const fb = await fetch(`${getBaseUrl()}/api/v1/recommendations/match/jobs/${jobId}/skills-gap`, { headers });
                if (!fb.ok) throw new Error(`Eligibility check failed (${fb.status})`);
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
        const token = storage.getToken();
        const response = await fetch(`${getBaseUrl()}/api/v1/jobs/manage/${jobId}/screening-questions`, {
            headers: {
                'Authorization': `Bearer ${token}`,
                'Content-Type': 'application/json'
            }
        });
        const res = await response.json().catch(() => null);
        if (!response.ok) {
            throw new Error((res && res.message) || `Failed to load application questions (${response.status})`);
        }
        const data = res && res.data;
        const fields = Array.isArray(data) ? data : (Array.isArray(data && data.fields) ? data.fields : []);
        return { id: data && !Array.isArray(data) ? data.id || null : null, fields };
    },

    async getMyResumes() {
        try {
            const token = storage.getToken();
            const response = await fetch(`${getBaseUrl()}/api/v1/candidates/me/resumes`, {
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

        const response = await fetch(`${getBaseUrl()}/api/v1/candidates/me/resumes`, {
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
        const response = await fetch(`${getBaseUrl()}/api/jobs/${jobId}/applications`, {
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
            const response = await fetch(`${getBaseUrl()}/api/v1/applications/jobs/${jobId}/eligibility`, {
                headers: {
                    'Authorization': `Bearer ${token}`,
                    'Content-Type': 'application/json'
                }
            });
            if (!response.ok) {
                const fb = await fetch(`${getBaseUrl()}/api/applications/jobs/${jobId}/eligibility`, {
                    headers: { 'Authorization': `Bearer ${token}`, 'Content-Type': 'application/json' }
                });
                if (!fb.ok) throw new Error(`Eligibility check failed (${fb.status})`);
                const fbRes = await fb.json();
                return fbRes.data || fbRes;
            }
            const res = await response.json();
            return res.data || res;
        } catch (err) {
            console.warn('[JobDetailAPI] Error checking application eligibility:', err);
            throw err;
        }
    },

    async checkExistingApplication(jobId) {
        try {
            const token = storage.getToken();
            const response = await fetch(`${getBaseUrl()}/api/applications?size=100`, {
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
        const url = `${getBaseUrl()}/api/jobs/${jobId}/star`;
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
        const response = await fetch(`${getBaseUrl()}/api/jobs/${jobId}/star-status`, {
            headers: {
                'Authorization': `Bearer ${token}`,
                'Content-Type': 'application/json'
            }
        });
        if (!response.ok) return { data: { starred: false, savedCount: 0 } };
        return await response.json();
    },

    async getFeatureCapabilities() {
        try {
            const response = await fetch(`${getBaseUrl()}/api/v1/jobs/features/capabilities`, {
                headers: { 'Content-Type': 'application/json' }
            });
            if (!response.ok) {
                return {
                    verificationBadges: true,
                    explainableMatch: true,
                    responseCommitments: true,
                    enhancedFilters: true
                };
            }
            const res = await response.json();
            return (res && res.data) ? res.data : (res || {});
        } catch (e) {
            return {
                verificationBadges: true,
                explainableMatch: true,
                responseCommitments: true,
                enhancedFilters: true
            };
        }
    }
};
