/**
 * HirrApp Enterprise Skill Taxonomy & Canonicalization Admin API Client
 * Enterprise Resume Intelligence & Profile Enrichment — Module 10
 */

export class SkillTaxonomyApi {
    constructor(baseUrl = '') {
        this.baseUrl = baseUrl;
    }

    getAuthHeaders() {
        const token = (typeof localStorage !== 'undefined')
            ? (localStorage.getItem('hyrr_access_token') ||
               localStorage.getItem('auth_token') ||
               localStorage.getItem('token') || '')
            : '';
        return token ? { 'Authorization': `Bearer ${token}` } : {};
    }

    async getSkills({ query = '', categoryId = null, activeOnly = false, page = 0, size = 20 } = {}) {
        const params = new URLSearchParams();
        if (query) params.append('q', query);
        if (categoryId) params.append('categoryId', categoryId);
        if (activeOnly) params.append('activeOnly', 'true');
        params.append('page', page);
        params.append('size', size);

        const response = await fetch(`${this.baseUrl}/api/super-admin/taxonomy/skills?${params.toString()}`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch skills (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getSkill(id) {
        const response = await fetch(`${this.baseUrl}/api/super-admin/taxonomy/skills/${id}`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch skill ${id} (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async createSkill(payload) {
        const response = await fetch(`${this.baseUrl}/api/super-admin/taxonomy/skills`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            },
            body: JSON.stringify(payload)
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create skill (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async updateSkill(id, payload) {
        const response = await fetch(`${this.baseUrl}/api/super-admin/taxonomy/skills/${id}`, {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            },
            body: JSON.stringify(payload)
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update skill ${id} (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async setSkillActive(id, active) {
        const response = await fetch(`${this.baseUrl}/api/super-admin/taxonomy/skills/${id}/status?active=${Boolean(active)}`, {
            method: 'PATCH',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update skill status (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async deprecateSkill(id, deprecated, replacementSkillId = null) {
        const params = new URLSearchParams();
        params.append('deprecated', String(deprecated));
        if (replacementSkillId) {
            params.append('replacementSkillId', String(replacementSkillId));
        }

        const response = await fetch(`${this.baseUrl}/api/super-admin/taxonomy/skills/${id}/deprecate?${params.toString()}`, {
            method: 'PATCH',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to deprecate skill (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async addAlias(id, alias) {
        const params = new URLSearchParams();
        params.append('alias', alias);

        const response = await fetch(`${this.baseUrl}/api/super-admin/taxonomy/skills/${id}/aliases?${params.toString()}`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add alias (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async removeAlias(skillId, aliasId) {
        const response = await fetch(`${this.baseUrl}/api/super-admin/taxonomy/skills/${skillId}/aliases/${aliasId}`, {
            method: 'DELETE',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to remove alias (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getCategories() {
        const response = await fetch(`${this.baseUrl}/api/v1/reference-data/categories?hierarchy=false&activeOnly=false`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            return [];
        }
        const json = await response.json();
        return json.data || [];
    }

    async getReviewItems({ status = null, type = null, page = 0, size = 20 } = {}) {
        const params = new URLSearchParams();
        if (status) params.append('status', status);
        if (type) params.append('type', type);
        params.append('page', page);
        params.append('size', size);

        const response = await fetch(`${this.baseUrl}/api/super-admin/taxonomy/review-items?${params.toString()}`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch review items (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async resolveReviewItem(id, payload) {
        const response = await fetch(`${this.baseUrl}/api/super-admin/taxonomy/review-items/${id}/resolve`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            },
            body: JSON.stringify(payload)
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to resolve review item (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async rejectReviewItem(id, payload = {}) {
        const response = await fetch(`${this.baseUrl}/api/super-admin/taxonomy/review-items/${id}/reject`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            },
            body: JSON.stringify(payload)
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to reject review item (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }
}

export const skillTaxonomyApi = new SkillTaxonomyApi();

