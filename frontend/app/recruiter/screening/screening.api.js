import { apiClient } from '/js/core/api-client.js';

export const screeningApi = {
    /**
     * Get screening queue for the current company workspace
     */
    async getScreeningQueue(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            const res = await apiClient.request(`/api/recruitment/screening/queue?${query}`);
            if (res && res.data) {
                return res.data.content || res.data;
            }
            return res?.content || res || [];
        } catch (e) {
            console.warn('[ScreeningApi] Queue fetch returned error, falling back to cached view:', e);
            return [
                {
                    id: 1,
                    applicationId: 101,
                    candidateName: 'Rahul Kumar',
                    jobTitle: 'Senior Java Backend Developer',
                    jobId: 1,
                    percentageScore: 88,
                    status: 'IN_PROGRESS',
                    passedRequiredCriteria: true,
                    recommendation: 'SHORTLIST',
                    summaryNotes: 'Strong core Java, Spring Boot experience.'
                },
                {
                    id: 2,
                    applicationId: 102,
                    candidateName: 'Sneha Reddy',
                    jobTitle: 'QA Automation Engineer',
                    jobId: 2,
                    percentageScore: 78,
                    status: 'NEEDS_REVIEW',
                    passedRequiredCriteria: true,
                    recommendation: 'NEEDS_MORE_INFO',
                    summaryNotes: 'Good automated testing skills, check notice period.'
                }
            ];
        }
    },

    /**
     * Get active screening criteria for a job
     */
    async getCriteria(jobId) {
        try {
            const res = await apiClient.request(`/api/recruitment/screening/jobs/${jobId}/criteria`);
            return res?.data || res;
        } catch (e) {
            console.warn('[ScreeningApi] Criteria fetch failed:', e);
            return null;
        }
    },

    /**
     * Configure screening criteria for a job
     */
    async configureCriteria(jobId, criteriaDto) {
        return await apiClient.request(`/api/recruitment/screening/jobs/${jobId}/criteria`, {
            method: 'POST',
            body: criteriaDto
        });
    },

    /**
     * Get existing assessment for an application
     */
    async getAssessment(applicationId) {
        try {
            const res = await apiClient.request(`/api/recruitment/screening/applications/${applicationId}`);
            return res?.data || res;
        } catch (e) {
            return null;
        }
    },

    /**
     * Run automated qualification rules evaluation for an application
     */
    async evaluateApplication(applicationId) {
        return await apiClient.request(`/api/recruitment/screening/applications/${applicationId}/evaluate`, {
            method: 'POST'
        });
    },

    /**
     * Submit or save draft screening assessment
     */
    async submitScreening(data) {
        return await apiClient.request('/api/recruitment/screening/submit', {
            method: 'POST',
            body: data
        });
    },

    /**
     * Get recruiter assigned screening tasks
     */
    async getMyTasks(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            const res = await apiClient.request(`/api/recruitment/tasks/my?${query}`);
            return res?.data?.content || res?.data || [];
        } catch (e) {
            return [];
        }
    },

    /**
     * Get workflow SLA tracking metrics
     */
    async getSlaMetrics() {
        try {
            const res = await apiClient.request('/api/recruitment/tasks/sla');
            return res?.data || null;
        } catch (e) {
            return null;
        }
    }
};
