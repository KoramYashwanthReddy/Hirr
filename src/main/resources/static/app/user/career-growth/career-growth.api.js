import { apiClient } from '../../../js/core/api-client.js';

/**
 * Career Growth & Skills Gap API client for candidate career development (Module 15).
 */
export const careerGrowthApi = {

    /**
     * Get comprehensive skills gap and readiness analysis for a target role
     * @param {string} [targetRole] Optional target role or career track
     */
    async getSkillGapAnalysis(targetRole = '') {
        try {
            const params = new URLSearchParams();
            if (targetRole && targetRole.trim()) {
                params.append('targetRole', targetRole.trim());
            }
            const queryStr = params.toString() ? `?${params.toString()}` : '';
            const res = await apiClient.request(`/api/v1/recommendations/skills/gap${queryStr}`, { method: 'GET' });
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[CareerGrowthAPI] Failed to get skill gap analysis:', err);
            return null;
        }
    },

    /**
     * Get prioritized skill recommendations with market demand scores
     * @param {string} [targetRole]
     * @param {number} [limit=10]
     */
    async getSkillRecommendations(targetRole = '', limit = 10) {
        try {
            const params = new URLSearchParams();
            if (targetRole && targetRole.trim()) params.append('targetRole', targetRole.trim());
            params.append('limit', limit);
            const res = await apiClient.request(`/api/v1/recommendations/skills/recommendations?${params.toString()}`, { method: 'GET' });
            const data = res && res.data ? res.data : res;
            return Array.isArray(data) ? data : [];
        } catch (err) {
            console.warn('[CareerGrowthAPI] Failed to get skill recommendations:', err);
            return [];
        }
    },

    /**
     * Get user's learning objectives
     */
    async getLearningObjectives() {
        try {
            const res = await apiClient.request('/api/v1/recommendations/skills/objectives', { method: 'GET' });
            const data = res && res.data ? res.data : res;
            return Array.isArray(data) ? data : [];
        } catch (err) {
            console.warn('[CareerGrowthAPI] Failed to get learning objectives:', err);
            return [];
        }
    },

    /**
     * Create a learning objective
     * @param {Object} payload { skillName, skillId, targetRole, status, priority, notes, targetCompletionDate }
     */
    async createLearningObjective(payload) {
        try {
            const res = await apiClient.request('/api/v1/recommendations/skills/objectives', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            return res && res.data ? res.data : res;
        } catch (err) {
            console.error('[CareerGrowthAPI] Failed to create learning objective:', err);
            throw err;
        }
    },

    /**
     * Update an existing learning objective
     * @param {number|string} id
     * @param {Object} payload { status, priority, notes, targetCompletionDate }
     */
    async updateLearningObjective(id, payload) {
        try {
            const res = await apiClient.request(`/api/v1/recommendations/skills/objectives/${id}`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            });
            return res && res.data ? res.data : res;
        } catch (err) {
            console.error('[CareerGrowthAPI] Failed to update learning objective:', err);
            throw err;
        }
    },

    /**
     * Delete a learning objective
     * @param {number|string} id
     */
    async deleteLearningObjective(id) {
        try {
            const res = await apiClient.request(`/api/v1/recommendations/skills/objectives/${id}`, {
                method: 'DELETE'
            });
            return res && res.data ? res.data : res;
        } catch (err) {
            console.error('[CareerGrowthAPI] Failed to delete learning objective:', err);
            throw err;
        }
    },

    /**
     * Get learning progress summary
     */
    async getLearningProgress() {
        try {
            const res = await apiClient.request('/api/v1/recommendations/skills/progress', { method: 'GET' });
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[CareerGrowthAPI] Failed to get learning progress:', err);
            return {
                totalObjectives: 0,
                plannedCount: 0,
                inProgressCount: 0,
                completedCount: 0,
                dismissedCount: 0,
                completionRate: 0.0
            };
        }
    }
};
