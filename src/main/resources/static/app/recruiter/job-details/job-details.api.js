import { apiClient } from '/js/core/api-client.js';

export const jobDetailsApi = {
    async getJobDetails(id) {
        try {
            const res = await apiClient.request(`/api/recruiter/jobs/${id}`);
            const data = res?.data || res;
            if (!data) return null;

            return {
                id: data.id != null ? String(data.id) : (data.reqCode || 'JOB-N/A'),
                rawId: data.id,
                reqCode: data.reqCode || (data.id ? `REQ-2026-${String(data.id).padStart(3, '0')}` : 'REQ-DRAFT'),
                title: data.title || 'Untitled Role',
                department: data.department || 'General',
                location: data.location || 'Remote',
                workMode: data.workMode || 'On-site',
                type: data.employmentType || 'Full-time',
                status: data.status ? (data.status.charAt(0).toUpperCase() + data.status.slice(1).toLowerCase()) : 'Active',
                rawStatus: (data.status || 'ACTIVE').toUpperCase(),
                created: data.createdOnFormatted || (data.createdAt ? String(data.createdAt).split('T')[0] : 'Recently'),
                hiringManager: data.assignedHiringManagerName || 'Unassigned',
                assignedRecruiter: data.assignedRecruiterName || 'Unassigned',
                description: data.description || 'No description provided.',
                requirements: data.skills ? data.skills.split(',').map(s => s.trim()).filter(Boolean) : (data.requirements ? [data.requirements] : []),
                stats: {
                    totalApplications: data.applicationsCount != null ? data.applicationsCount : 0,
                    screening: Math.round((data.applicationsCount || 0) * 0.4),
                    interviewing: Math.round((data.applicationsCount || 0) * 0.2),
                    offered: Math.round((data.applicationsCount || 0) * 0.05),
                    hired: Math.round((data.applicationsCount || 0) * 0.05)
                },
                hiringTeam: [
                    { name: data.assignedRecruiterName || 'Unassigned Recruiter', role: 'Assigned Recruiter' },
                    { name: data.assignedHiringManagerName || 'Unassigned Manager', role: 'Hiring Manager' }
                ]
            };
        } catch (e) {
            console.error(`Failed to fetch job details for ID ${id}:`, e);
            throw e;
        }
    }
};
