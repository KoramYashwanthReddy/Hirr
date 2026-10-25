import { apiClient } from '/js/core/api-client.js';

/**
 * Standardized Company Admin Jobs API Layer
 * Connects Company Admin workspace directly to /api/company/{companyId}/jobs backend contracts.
 */
export const jobsApi = {

    async getActiveCompanyId() {
        try {
            const res = await apiClient.request('/api/company/my-memberships', { method: 'GET' });
            const list = res?.data || res || [];
            if (Array.isArray(list) && list.length > 0) {
                return list[0].companyId || list[0].id || 1;
            }
        } catch (e) {
            console.warn('Failed to resolve company from my-memberships, using default context', e);
        }
        return 1;
    },

    async getJobsMetrics() {
        try {
            const companyId = await this.getActiveCompanyId();
            const res = await apiClient.request(`/api/company/${companyId}/jobs/stats`, { method: 'GET' });
            const data = res?.data || res || {};
            return {
                totalJobs: data.totalJobs || 0,
                totalJobsTrend: '↑ Active platform pipeline',
                activeJobs: data.activeJobs || 0,
                activeJobsTrend: 'Published & open',
                drafts: data.draftJobs || 0,
                draftsTrend: 'Unpublished drafts',
                pendingApproval: data.pendingApprovalJobs || 0,
                pendingTrend: 'Needs Review',
                closedJobs: data.closedJobs || 0,
                closedTrend: 'Archived positions',
                totalApplications: String(data.totalApplications || 0),
                totalApplicationsTrend: 'Talent submissions'
            };
        } catch (e) {
            return {
                totalJobs: 0,
                totalJobsTrend: '—',
                activeJobs: 0,
                activeJobsTrend: '—',
                drafts: 0,
                draftsTrend: '—',
                pendingApproval: 0,
                pendingTrend: '—',
                closedJobs: 0,
                closedTrend: '—',
                totalApplications: '0',
                totalApplicationsTrend: '—'
            };
        }
    },

    async getJobs(params = {}) {
        try {
            const companyId = await this.getActiveCompanyId();
            const query = new URLSearchParams(params).toString();
            const res = await apiClient.request(`/api/company/${companyId}/jobs${query ? '?' + query : ''}`, { method: 'GET' });
            const list = res?.data?.content || res?.data || (Array.isArray(res) ? res : []);

            const mapped = list.map(j => {
                const statusLower = (j.status || 'ACTIVE').toLowerCase();
                const statusClass = statusLower === 'active' || statusLower === 'published' ? 'active'
                        : statusLower === 'draft' ? 'draft' : 'closed';
                const statusLabel = j.status ? (j.status.charAt(0).toUpperCase() + j.status.slice(1).toLowerCase()) : 'Active';

                return {
                    id: j.id,
                    code: j.reqCode || `JOB-2026-${String(j.id).padStart(3, '0')}`,
                    title: j.title || 'Untitled Role',
                    department: j.department || 'General',
                    type: j.employmentType || 'Full-time',
                    mode: j.workMode || (j.location && j.location.toLowerCase().contains('remote') ? 'Remote' : 'On-site'),
                    location: j.location || 'Remote',
                    applications: j.applicationsCount || 0,
                    deadline: j.applicationDeadline || 'Rolling',
                    postedDate: j.createdOnFormatted || (j.createdAt ? String(j.createdAt).split('T')[0] : 'Recently'),
                    statusText: statusClass === 'active' ? 'Active hiring' : statusLabel,
                    statusClass: statusClass,
                    statusLabel: statusLabel,
                    progressPct: statusClass === 'active' ? 70 : statusClass === 'draft' ? 20 : 100,
                    progressColor: statusClass === 'active' ? '#10B981' : statusClass === 'draft' ? '#F59E0B' : '#64748B',
                    ownerAvatar: (j.postedBy || 'AC').substring(0, 2).toUpperCase(),
                    ownerName: j.postedBy || 'Company Admin',
                    ownerRole: 'Admin'
                };
            });

            return { jobs: mapped };
        } catch (e) {
            console.error('Failed to fetch real company jobs:', e);
            return { jobs: [] };
        }
    }
};
