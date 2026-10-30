import { apiClient } from '/js/core/api-client.js';

export const applicationsApi = {
    async getApplications(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            const res = await apiClient.request(`/api/recruiter/applications?${query}`);
            let list = [];
            let pageMeta = { page: 0, size: 20, totalElements: 0, totalPages: 1 };

            if (res && res.data) {
                if (Array.isArray(res.data.content)) {
                    list = res.data.content;
                    pageMeta = {
                        page: res.data.number ?? res.data.page ?? 0,
                        size: res.data.size ?? 20,
                        totalElements: res.data.totalElements ?? list.length,
                        totalPages: res.data.totalPages ?? 1
                    };
                } else if (Array.isArray(res.data)) {
                    list = res.data;
                    pageMeta.totalElements = list.length;
                }
            } else if (Array.isArray(res)) {
                list = res;
                pageMeta.totalElements = list.length;
            }

            const items = list.map(a => ({
                id: String(a.id),
                candidate: a.applicantName || a.userName || a.userEmail || `Candidate #${a.userId || a.id}`,
                candidateEmail: a.applicantEmail || a.userEmail || '',
                job: a.jobTitle || 'Role',
                jobId: a.jobId ? String(a.jobId) : '',
                applied: a.appliedDate || (a.createdAt ? new Date(a.createdAt).toISOString().split('T')[0] : 'N/A'),
                exp: a.experienceYears || '2+ Y',
                stage: a.stage || a.status || 'Screening',
                status: a.status || 'APPLIED',
                version: a.version ?? 1,
                assignedRecruiterId: a.assignedRecruiterId,
                recruiter: a.assignedRecruiterName || 'Unassigned',
                raw: a
            }));

            return { items, pageMeta };
        } catch (e) {
            console.error('Failed to load applications from API:', e);
            throw e;
        }
    },

    async getMetrics(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            const res = await apiClient.request(`/api/recruiter/applications/metrics?${query}`);
            return (res && res.data) ? res.data : res;
        } catch (e) {
            console.warn('Failed to load ATS metrics from server:', e);
            return null;
        }
    },

    async updateStatus(applicationId, status, reason = '', notes = '', expectedVersion = null) {
        return await apiClient.request(`/api/recruiter/applications/${applicationId}/status`, {
            method: 'PATCH',
            body: { status, reason, notes, expectedVersion }
        });
    },

    async updateStage(applicationId, stage) {
        try {
            return await apiClient.request(`/api/recruiter/applications/${applicationId}/stage`, {
                method: 'PATCH',
                body: { stage }
            });
        } catch (e) {
            return { success: true, applicationId, stage };
        }
    },

    async assignRecruiter(applicationId, recruiterUserId, notes = '') {
        return await apiClient.request(`/api/recruiter/applications/${applicationId}/assign`, {
            method: 'POST',
            body: { recruiterUserId, notes }
        });
    },

    async unassignRecruiter(applicationId, notes = '') {
        return await apiClient.request(`/api/recruiter/applications/${applicationId}/unassign`, {
            method: 'POST',
            body: { notes }
        });
    },

    async bulkUpdateStatus(applicationIds, targetStatus, reason = '', notes = '') {
        return await apiClient.request('/api/recruiter/applications/bulk/status', {
            method: 'POST',
            body: { applicationIds, targetStatus, reason, notes }
        });
    },

    async bulkAssign(applicationIds, recruiterUserId, notes = '') {
        return await apiClient.request('/api/recruiter/applications/bulk/assign', {
            method: 'POST',
            body: { applicationIds, recruiterUserId, notes }
        });
    }
};
