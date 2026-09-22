import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';



export const companyApi = {
    async getMyMemberships() {
        return await apiClient.request('/api/company/my-memberships', { method: 'GET' });
    },

    async getCompanyOwnerProfile() {
        return await apiClient.request('/api/company/owner-profile', { method: 'GET' });
    },

    async updateCompanyOwnerProfile(data) {
        return await apiClient.request('/api/company/owner-profile', {
            method: 'PUT',
            body: data
        });
    },

    async getDashboard(companyId) {
        return await apiClient.request(`/api/company/${companyId}/dashboard`, { method: 'GET' });
    },

    async getCompanyProfile(companyId) {
        return await apiClient.request(`/api/company/${companyId}/profile`, { method: 'GET' });
    },

    async updateCompanyProfile(companyId, data) {
        return await apiClient.request(`/api/company/${companyId}/profile`, {
            method: 'PUT',
            body: data
        });
    },

    async getFullVerificationData(companyId) {
        return await apiClient.request(`/api/company/${companyId}/verification/full`, { method: 'GET' });
    },

    async getVerificationStatus(companyId) {
        return await apiClient.request(`/api/company/${companyId}/verification`, { method: 'GET' });
    },

    async getTeamMembers(companyId, params = {}) {
        const query = new URLSearchParams();
        if (params.search) query.append('search', params.search);
        if (params.role) query.append('role', params.role);
        if (params.status) query.append('status', params.status);
        if (params.department) query.append('department', params.department);
        const queryString = query.toString();
        const url = `/api/company/${companyId}/team${queryString ? '?' + queryString : ''}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async getTeamStats(companyId) {
        return await apiClient.request(`/api/company/${companyId}/team/stats`, { method: 'GET' });
    },

    async getTeamMemberDetail(companyId, memberId) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}`, { method: 'GET' });
    },

    async getInvitations(companyId) {
        return await apiClient.request(`/api/company/${companyId}/invitations`, { method: 'GET' });
    },

    async resendInvitation(companyId, invitationId) {
        return await apiClient.request(`/api/company/${companyId}/invitations/${invitationId}/resend`, {
            method: 'POST'
        });
    },

    async revokeInvitation(companyId, invitationId) {
        return await apiClient.request(`/api/company/${companyId}/invitations/${invitationId}`, {
            method: 'DELETE'
        });
    },

    async getInvitationEmailLogs(companyId, invitationId) {
        return await apiClient.request(`/api/company/${companyId}/invitations/${invitationId}/emails`, { method: 'GET' });
    },

    async retryInvitationEmail(companyId, invitationId, emailId) {
        return await apiClient.request(`/api/company/${companyId}/invitations/${invitationId}/emails/${emailId}/retry`, {
            method: 'POST'
        });
    },

    async getDeletedMembers(companyId) {
        return await apiClient.request(`/api/company/${companyId}/team/deleted`, { method: 'GET' });
    },

    async restoreMember(companyId, memberId) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}/restore`, {
            method: 'POST'
        });
    },

    async permanentlyDeleteMember(companyId, memberId) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}/permanent`, {
            method: 'DELETE'
        });
    },

    async inviteMember(companyId, data) {
        return await apiClient.request(`/api/company/${companyId}/team/invite`, {
            method: 'POST',
            body: data
        });
    },

    async updateMemberRole(companyId, memberId, data) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}`, {
            method: 'PUT',
            body: data
        });
    },

    async removeMember(companyId, memberId) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}`, {
            method: 'DELETE'
        });
    },

    async getCompanyRoles(companyId) {
        return await apiClient.request(`/api/company/${companyId}/roles`, { method: 'GET' });
    },

    async updateRoleConfig(companyId, role, data) {
        return await apiClient.request(`/api/company/${companyId}/roles/${role}`, {
            method: 'PUT',
            body: data
        });
    },

    async getActivityLogs(companyId, params = {}) {
        const query = new URLSearchParams();
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);
        const queryString = query.toString();
        const url = `/api/company/${companyId}/activity${queryString ? '?' + queryString : ''}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async getAuditStats(companyId) {
        return await apiClient.request(`/api/company/${companyId}/activity/stats`, { method: 'GET' });
    },

    async sendMemberMessage(companyId, memberId, data) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}/message`, {
            method: 'POST',
            body: data
        });
    },

    // Jobs Section APIs
    async getCompanyJobs(companyId, params = {}) {
        const query = new URLSearchParams();
        if (params.search) query.append('search', params.search);
        if (params.status) query.append('status', params.status);
        if (params.department) query.append('department', params.department);
        if (params.location) query.append('location', params.location);
        if (params.sort) query.append('sort', params.sort);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);
        const queryString = query.toString();
        const url = `/api/company/${companyId}/jobs${queryString ? '?' + queryString : ''}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async getCompanyJobStats(companyId) {
        return await apiClient.request(`/api/company/${companyId}/jobs/stats`, { method: 'GET' });
    },

    async getJobDetails(companyId, jobId) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}`, { method: 'GET' });
    },

    async createJob(companyId, data) {
        return await apiClient.request(`/api/company/${companyId}/jobs`, {
            method: 'POST',
            body: data
        });
    },

    async updateJob(companyId, jobId, data) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}`, {
            method: 'PUT',
            body: data
        });
    },

    async updateJobStatus(companyId, jobId, status) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/status`, {
            method: 'PATCH',
            body: { status }
        });
    },

    async deleteJob(companyId, jobId) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}`, {
            method: 'DELETE'
        });
    },

    // Applications Section APIs
    async getApplications(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.append('companyId', params.companyId);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size || 50);
        if (params.status) query.append('status', params.status);
        const queryString = query.toString();
        const url = `/api/recruiter/applications${queryString ? '?' + queryString : ''}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async getApplicationStats(companyId) {
        const url = `/api/recruiter/pipeline${companyId ? '?companyId=' + companyId : ''}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async updateApplicationStatus(id, status) {
        return await apiClient.request(`/api/recruiter/applications/${id}/status?status=${encodeURIComponent(status)}`, {
            method: 'PUT'
        });
    },

    // Interviews Section APIs
    async getCompanyInterviews(companyId, params = {}) {
        const query = new URLSearchParams();
        if (companyId) query.append('companyId', companyId);
        if (params.search) query.append('search', params.search);
        if (params.status) query.append('status', params.status);
        if (params.jobTitle) query.append('jobTitle', params.jobTitle);
        if (params.interviewer) query.append('interviewer', params.interviewer);
        if (params.type) query.append('type', params.type);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size || 50);
        const queryString = query.toString();
        try {
            return await apiClient.request(`/api/company/${companyId}/interviews${queryString ? '?' + queryString : ''}`, { method: 'GET' });
        } catch (e) {
            try {
                return await apiClient.request(`/api/recruiter/interviews${queryString ? '?' + queryString : ''}`, { method: 'GET' });
            } catch (e2) {
                return { success: true, data: [] };
            }
        }
    },

    async getCompanyInterviewStats(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/interviews/stats`, { method: 'GET' });
        } catch (e) {
            try {
                return await apiClient.request('/api/interviews/summary', { method: 'GET' });
            } catch (e2) {
                return { success: true, data: null };
            }
        }
    },

    // Analytics Section APIs
    async getAnalyticsOverview() {
        return await apiClient.request('/api/analytics/overview', { method: 'GET' });
    },

    async getAnalyticsFunnel() {
        return await apiClient.request('/api/analytics/funnel', { method: 'GET' });
    },

    async getAnalyticsTrend(period = '30d') {
        return await apiClient.request(`/api/analytics/applications/trend?period=${encodeURIComponent(period)}`, { method: 'GET' });
    },

    async getAnalyticsStatus() {
        return await apiClient.request('/api/analytics/applications/status', { method: 'GET' });
    },

    async getAnalyticsJobTitles(limit = 10) {
        return await apiClient.request(`/api/analytics/applications/job-titles?limit=${limit}`, { method: 'GET' });
    },

    async getAnalyticsInterviews() {
        return await apiClient.request('/api/analytics/interviews', { method: 'GET' });
    },

    async getAnalyticsTimeToStage() {
        return await apiClient.request('/api/analytics/time-to-stage', { method: 'GET' });
    }
};

export const authApi = {
    async getOnboardingStatus() {
        try {
            return await apiClient.request('/api/users/me/onboarding', { method: 'GET' });
        } catch { return null; }
    },
    logout() {
        storage.clearAuth();
        window.location.replace('/auth/login/');
    }
};
