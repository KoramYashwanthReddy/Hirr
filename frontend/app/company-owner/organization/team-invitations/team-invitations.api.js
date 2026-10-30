// ==================================================
// COMPANY OWNER ORGANIZATION - TEAM & INVITATIONS API
// Location: company-owner/organization/team-invitations/team-invitations.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const teamInvitationsApi = {
    /**
     * Resolve validated active company ID from backend active-context
     */
    async getMyCompanyId() {
        try {
            const contextRes = await apiClient.request('/api/company/active-context', { method: 'GET' });
            if (contextRes && contextRes.data && contextRes.data.hasEligibleMemberships && contextRes.data.companyId) {
                return contextRes.data.companyId;
            }
        } catch (e) {
            console.warn('Failed to fetch active company context:', e);
        }

        try {
            const res = await apiClient.request('/api/company/my-memberships', { method: 'GET' });
            if (res && res.data && Array.isArray(res.data) && res.data.length > 0) {
                const current = res.data.find(m => m.isCurrentContext) || res.data.find(m => m.isEligibleForWorkspace) || res.data[0];
                if (current && current.companyId) return current.companyId;
            }
        } catch (e) {
            console.warn('Failed to fetch my-memberships:', e);
        }

        return null;
    },

    /**
     * Get company team members
     */
    async getTeamMembers(companyId, params = {}) {
        const query = new URLSearchParams();
        if (params.search) query.append('search', params.search);
        if (params.role) query.append('role', params.role);
        if (params.department) query.append('department', params.department);
        const qs = query.toString();
        try {
            return await apiClient.request(`/api/company/${companyId}/team${qs ? '?' + qs : ''}`, { method: 'GET' });
        } catch (e) {
            return { success: false, data: [] };
        }
    },

    /**
     * Get team statistics
     */
    async getTeamStats(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/team/stats`, { method: 'GET' });
        } catch (e) {
            return null;
        }
    },

    /**
     * Get pending invitations
     */
    async getInvitations(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/invitations`, { method: 'GET' });
        } catch (e) {
            return { success: true, data: [] };
        }
    },

    /**
     * Get deleted/deactivated team members
     */
    async getDeletedMembers(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/team/deleted`, { method: 'GET' });
        } catch (e) {
            return { success: false, data: [] };
        }
    },

    /**
     * Send team member invitation
     */
    async inviteMember(companyId, inviteData) {
        return await apiClient.request(`/api/company/${companyId}/team/invite`, {
            method: 'POST',
            body: inviteData
        });
    },

    /**
     * Resend an invitation
     */
    async resendInvitation(companyId, invitationId) {
        return await apiClient.request(`/api/company/${companyId}/invitations/${invitationId}/resend`, {
            method: 'POST'
        });
    },

    /**
     * Revoke an invitation
     */
    async revokeInvitation(companyId, invitationId) {
        return await apiClient.request(`/api/company/${companyId}/invitations/${invitationId}`, {
            method: 'DELETE'
        });
    },

    /**
     * Remove/deactivate team member
     */
    async removeMember(companyId, memberId) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}`, {
            method: 'DELETE'
        });
    },

    /**
     * Update member details / role / department / access type
     */
    async updateMember(companyId, memberId, updateData) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}`, {
            method: 'PUT',
            body: updateData
        });
    },

    /**
     * Get team member detail by ID
     */
    async getTeamMemberDetail(companyId, memberId) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}`, {
            method: 'GET'
        });
    },

    /**
     * Restore team member
     */
    async restoreMember(companyId, memberId) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}/restore`, {
            method: 'POST'
        });
    },

    /**
     * Permanently delete team member from database
     */
    async permanentlyDeleteMember(companyId, memberId) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}/permanent`, {
            method: 'DELETE'
        });
    },

    /**
     * Send Security Check & MFA Reset
     */
    async sendSecurityReset(companyId, memberId) {
        return await apiClient.request(`/api/company/${companyId}/team/${memberId}/security-reset`, {
            method: 'POST'
        });
    },

    /**
     * Export Audit Log CSV
     */
    async exportAuditLogsCsv(companyId) {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const response = await fetch(`/api/company/${companyId}/activity/export-csv`, {
            method: 'GET',
            headers: {
                'Authorization': `Bearer ${token}`
            }
        });
        if (!response.ok) throw new Error('Failed to download CSV export');
        const blob = await response.blob();
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `company-audit-log-${new Date().toISOString().slice(0,10)}.csv`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        window.URL.revokeObjectURL(url);
    }
};
