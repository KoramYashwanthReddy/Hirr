import { apiClient } from '/js/core/api-client.js';

export const pipelineApi = {
    async getPipeline(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            const res = await apiClient.request(`/api/recruiter/pipeline/board?${query}`);
            const data = (res && res.data) ? res.data : res;
            if (data && Array.isArray(data.stages)) {
                return data;
            }
            throw new Error('Invalid pipeline board format');
        } catch (e) {
            console.error('Failed to load recruitment pipeline board from server:', e);
            throw e;
        }
    },

    async moveCandidateStage(applicationId, newStage, reason = '', notes = '', expectedVersion = null) {
        try {
            const body = { applicationId, toStage: newStage, reason, notes };
            if (expectedVersion !== null && expectedVersion !== undefined && expectedVersion !== '') {
                body.expectedVersion = Number(expectedVersion);
            }
            return await apiClient.request(`/api/recruiter/pipeline/move`, {
                method: 'POST',
                body
            });
        } catch (e) {
            console.error('Error moving application stage:', e);
            throw e;
        }
    },

    async assignRecruiter(applicationId, recruiterUserId, notes = '') {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/assign`, {
                method: 'POST',
                body: { recruiterUserId, notes }
            });
        } catch (e) {
            console.error('Error assigning recruiter:', e);
            throw e;
        }
    },

    async assignHiringManager(applicationId, hiringManagerUserId, notes = '') {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/hiring-manager`, {
                method: 'POST',
                body: { hiringManagerUserId: Number(hiringManagerUserId), notes }
            });
        } catch (e) {
            console.error('Error assigning hiring manager:', e);
            throw e;
        }
    },

    async unassignHiringManager(applicationId, notes = '') {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/hiring-manager/unassign`, {
                method: 'POST',
                body: { notes }
            });
        } catch (e) {
            console.error('Error unassigning hiring manager:', e);
            throw e;
        }
    },

    async addComment(applicationId, commentText, visibility = 'TEAM') {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/comments`, {
                method: 'POST',
                body: { commentText, visibility }
            });
        } catch (e) {
            console.error('Error adding internal comment:', e);
            throw e;
        }
    },

    async getComments(applicationId) {
        try {
            const res = await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/comments`);
            return (res && res.data) ? res.data : (Array.isArray(res) ? res : []);
        } catch (e) {
            console.error('Error fetching comments:', e);
            return [];
        }
    },

    async deleteComment(applicationId, commentId) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/comments/${commentId}`, {
                method: 'DELETE'
            });
        } catch (e) {
            console.error('Error deleting comment:', e);
            throw e;
        }
    },

    async createTask(applicationId, taskData) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/tasks`, {
                method: 'POST',
                body: taskData
            });
        } catch (e) {
            console.error('Error creating follow-up task:', e);
            throw e;
        }
    },

    async getTasks(applicationId) {
        try {
            const res = await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/tasks`);
            return (res && res.data) ? res.data : (Array.isArray(res) ? res : []);
        } catch (e) {
            console.error('Error fetching tasks:', e);
            return [];
        }
    },

    async completeTask(applicationId, taskId) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/tasks/${taskId}/complete`, {
                method: 'POST'
            });
        } catch (e) {
            console.error('Error completing task:', e);
            throw e;
        }
    },

    async cancelTask(applicationId, taskId) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/tasks/${taskId}/cancel`, {
                method: 'POST'
            });
        } catch (e) {
            console.error('Error cancelling task:', e);
            throw e;
        }
    },

    async updateTags(applicationId, tags) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/tags`, {
                method: 'POST',
                body: { tags }
            });
        } catch (e) {
            console.error('Error updating candidate tags:', e);
            throw e;
        }
    },

    async updateNextAction(applicationId, nextAction, dueAt) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/next-action`, {
                method: 'POST',
                body: { nextAction, dueAt }
            });
        } catch (e) {
            console.error('Error updating next action:', e);
            throw e;
        }
    },

    async getTimeline(applicationId) {
        try {
            const res = await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/timeline`);
            return (res && res.data) ? res.data : (Array.isArray(res) ? res : []);
        } catch (e) {
            console.error('Error fetching timeline:', e);
            return [];
        }
    },

    async executeBulkAssignment(applicationIds, assigneeUserId, assigneeRole = 'RECRUITER', notes = '') {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/bulk/assign-collaborator`, {
                method: 'POST',
                body: { applicationIds, assigneeUserId: Number(assigneeUserId), assigneeRole, notes }
            });
        } catch (e) {
            console.error('Error executing bulk assignment:', e);
            throw e;
        }
    },

    async executeBulkTags(applicationIds, tags, action = 'ADD') {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/bulk/tags`, {
                method: 'POST',
                body: { applicationIds, tags, action }
            });
        } catch (e) {
            console.error('Error executing bulk tags:', e);
            throw e;
        }
    },

    async executeBulkTasks(applicationIds, taskData) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/bulk/tasks`, {
                method: 'POST',
                body: {
                    applicationIds,
                    title: taskData.title,
                    description: taskData.description,
                    assignedUserId: Number(taskData.assignedUserId),
                    priority: taskData.priority,
                    dueAt: taskData.dueAt
                }
            });
        } catch (e) {
            console.error('Error executing bulk tasks:', e);
            throw e;
        }
    },

    async getEvaluations(applicationId) {
        try {
            const res = await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/evaluations`);
            return (res && res.data) ? res.data : res;
        } catch (e) {
            return [];
        }
    },

    async addEvaluation(applicationId, evaluation) {
        try {
            return await apiClient.request(`/api/recruiter/pipeline/applications/${applicationId}/evaluations`, {
                method: 'POST',
                body: evaluation
            });
        } catch (e) {
            console.error('Error submitting candidate evaluation:', e);
            throw e;
        }
    }
};

if (typeof window !== 'undefined') {
    window.pipelineApi = pipelineApi;
}
