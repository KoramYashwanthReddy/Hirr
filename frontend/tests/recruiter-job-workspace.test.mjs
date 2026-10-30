import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 12 — Recruiter Job Management Workspace Frontend & Logic Suite', () => {

    describe('1. Dashboard Summary & KPI Calculations', () => {
        const computeRecruiterKpis = (apiMetrics = null) => {
            if (apiMetrics) {
                return {
                    totalJobs: apiMetrics.totalJobs || 0,
                    activeJobs: apiMetrics.activeJobs || 0,
                    assignedJobs: apiMetrics.assignedJobs || 0,
                    activeAssignedJobs: apiMetrics.activeAssignedJobs || 0,
                    draftJobs: apiMetrics.draftJobs || 0,
                    pendingApprovalJobs: apiMetrics.pendingApprovalJobs || 0,
                    pausedJobs: apiMetrics.pausedJobs || 0,
                    closedJobs: apiMetrics.closedJobs || 0,
                    totalApplications: Number(apiMetrics.totalApplications) || 0,
                    scheduledInterviews: Number(apiMetrics.scheduledInterviews) || 0
                };
            }
            return {
                totalJobs: 0,
                activeJobs: 0,
                assignedJobs: 0,
                activeAssignedJobs: 0,
                draftJobs: 0,
                pendingApprovalJobs: 0,
                pausedJobs: 0,
                closedJobs: 0,
                totalApplications: 0,
                scheduledInterviews: 0
            };
        };

        it('derives accurate recruitment KPIs from backend metrics payload', () => {
            const apiMetrics = {
                totalJobs: 15,
                activeJobs: 8,
                assignedJobs: 6,
                activeAssignedJobs: 4,
                draftJobs: 3,
                pendingApprovalJobs: 2,
                pausedJobs: 1,
                closedJobs: 1,
                totalApplications: 62,
                scheduledInterviews: 7
            };

            const kpis = computeRecruiterKpis(apiMetrics);
            assert.equal(kpis.totalJobs, 15);
            assert.equal(kpis.activeJobs, 8);
            assert.equal(kpis.assignedJobs, 6);
            assert.equal(kpis.activeAssignedJobs, 4);
            assert.equal(kpis.draftJobs, 3);
            assert.equal(kpis.pendingApprovalJobs, 2);
            assert.equal(kpis.pausedJobs, 1);
            assert.equal(kpis.closedJobs, 1);
            assert.equal(kpis.totalApplications, 62);
            assert.equal(kpis.scheduledInterviews, 7);
        });

        it('handles zero-state cleanly without fabricated metrics', () => {
            const kpis = computeRecruiterKpis(null);
            assert.equal(kpis.totalJobs, 0);
            assert.equal(kpis.assignedJobs, 0);
            assert.equal(kpis.activeAssignedJobs, 0);
            assert.equal(kpis.totalApplications, 0);
            assert.equal(kpis.scheduledInterviews, 0);
        });
    });

    describe('2. Workspace Search & Filtering Logic', () => {
        const buildFilterParams = ({ query, status, department, location, assignedOnly, currentUserId, page = 0, size = 10 }) => {
            const params = { page, size };
            if (query && query.trim()) params.query = query.trim();
            if (status && status !== 'ALL') params.status = status;
            if (department && department !== 'ALL') params.department = department;
            if (location && location !== 'ALL') params.location = location;
            if (assignedOnly) {
                params.assignedOnly = true;
                if (currentUserId) {
                    params.assignedRecruiterId = currentUserId;
                }
            }
            return params;
        };

        it('correctly maps assignedOnly toggle to recruiter ID filter', () => {
            const params = buildFilterParams({
                assignedOnly: true,
                currentUserId: 201,
                status: 'ACTIVE'
            });

            assert.equal(params.assignedOnly, true);
            assert.equal(params.assignedRecruiterId, 201);
            assert.equal(params.status, 'ACTIVE');
        });

        it('builds multi-dimensional search parameters without empty fields', () => {
            const params = buildFilterParams({
                query: '  Senior Java Engineer  ',
                status: 'ACTIVE',
                department: 'Engineering',
                location: 'Bangalore, KA',
                assignedOnly: false,
                currentUserId: 201
            });

            assert.equal(params.query, 'Senior Java Engineer');
            assert.equal(params.status, 'ACTIVE');
            assert.equal(params.department, 'Engineering');
            assert.equal(params.location, 'Bangalore, KA');
            assert.equal(params.assignedOnly, undefined);
            assert.equal(params.assignedRecruiterId, undefined);
        });

        it('normalizes status badge CSS classes accurately', () => {
            const getBadgeClass = (status) => {
                switch ((status || '').toUpperCase()) {
                    case 'ACTIVE':
                    case 'PUBLISHED':
                        return 'badge-active';
                    case 'DRAFT':
                        return 'badge-draft';
                    case 'PENDING_APPROVAL':
                        return 'badge-pending';
                    case 'PAUSED':
                        return 'badge-paused';
                    case 'CLOSED':
                    case 'EXPIRED':
                        return 'badge-closed';
                    default:
                        return 'badge-default';
                }
            };

            assert.equal(getBadgeClass('ACTIVE'), 'badge-active');
            assert.equal(getBadgeClass('published'), 'badge-active');
            assert.equal(getBadgeClass('DRAFT'), 'badge-draft');
            assert.equal(getBadgeClass('PENDING_APPROVAL'), 'badge-pending');
            assert.equal(getBadgeClass('PAUSED'), 'badge-paused');
            assert.equal(getBadgeClass('CLOSED'), 'badge-closed');
            assert.equal(getBadgeClass('EXPIRED'), 'badge-closed');
            assert.equal(getBadgeClass('UNKNOWN'), 'badge-default');
        });
    });

    describe('3. Lifecycle Actions & Role Boundaries', () => {
        const getAllowedActions = (job, userRole) => {
            const status = (job.status || '').toUpperCase();
            const isCompanyLeadership = ['ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN'].includes((userRole || '').toUpperCase());

            const actions = ['view', 'duplicate'];

            if (status === 'DRAFT') {
                actions.push('edit', 'submit_approval');
                if (isCompanyLeadership) {
                    actions.push('publish');
                }
            } else if (status === 'PENDING_APPROVAL') {
                if (isCompanyLeadership) {
                    actions.push('approve', 'reject');
                }
            } else if (status === 'ACTIVE' || status === 'PUBLISHED') {
                actions.push('pause', 'close');
            } else if (status === 'PAUSED') {
                actions.push('resume', 'close');
            } else if (status === 'CLOSED') {
                actions.push('reopen');
            }

            return actions;
        };

        it('prevents standard RECRUITER from approving or rejecting requisitions', () => {
            const pendingJob = { id: 1003, status: 'PENDING_APPROVAL' };
            const recruiterActions = getAllowedActions(pendingJob, 'RECRUITER');

            assert.equal(recruiterActions.includes('approve'), false);
            assert.equal(recruiterActions.includes('reject'), false);
            assert.equal(recruiterActions.includes('view'), true);
        });

        it('permits COMPANY_ADMIN to approve or reject requisitions in PENDING_APPROVAL', () => {
            const pendingJob = { id: 1003, status: 'PENDING_APPROVAL' };
            const adminActions = getAllowedActions(pendingJob, 'COMPANY_ADMIN');

            assert.equal(adminActions.includes('approve'), true);
            assert.equal(adminActions.includes('reject'), true);
        });

        it('allows RECRUITER to submit DRAFT jobs for approval', () => {
            const draftJob = { id: 1002, status: 'DRAFT' };
            const recruiterActions = getAllowedActions(draftJob, 'RECRUITER');

            assert.equal(recruiterActions.includes('submit_approval'), true);
            assert.equal(recruiterActions.includes('edit'), true);
            assert.equal(recruiterActions.includes('duplicate'), true);
        });

        it('allows RECRUITER to pause and close ACTIVE jobs', () => {
            const activeJob = { id: 1001, status: 'ACTIVE' };
            const recruiterActions = getAllowedActions(activeJob, 'RECRUITER');

            assert.equal(recruiterActions.includes('pause'), true);
            assert.equal(recruiterActions.includes('close'), true);
        });
    });

    describe('4. Clean Job Duplication Contract', () => {
        const createDuplicationPayload = (originalJob, currentUserId, currentUserName) => {
            return {
                companyId: originalJob.companyId,
                title: originalJob.title + ' (Copy)',
                subtitle: originalJob.subtitle,
                department: originalJob.department,
                location: originalJob.location,
                employmentType: originalJob.employmentType,
                experienceLevel: originalJob.experienceLevel,
                openingsCount: originalJob.openingsCount || 1,
                salaryRange: originalJob.salaryRange,
                description: originalJob.description,
                status: 'DRAFT',
                applicationsCount: 0,
                viewsCount: 0,
                assignedRecruiterId: currentUserId,
                assignedRecruiterName: currentUserName
            };
        };

        it('resets performance metrics and sets status to DRAFT with (Copy) appended', () => {
            const originalJob = {
                id: 1001,
                companyId: 10,
                title: 'Staff Platform Engineer',
                department: 'Platform',
                location: 'Remote',
                employmentType: 'Full-time',
                status: 'ACTIVE',
                applicationsCount: 42,
                viewsCount: 650
            };

            const dup = createDuplicationPayload(originalJob, 201, 'Jane Recruiter');

            assert.equal(dup.title, 'Staff Platform Engineer (Copy)');
            assert.equal(dup.status, 'DRAFT');
            assert.equal(dup.applicationsCount, 0);
            assert.equal(dup.viewsCount, 0);
            assert.equal(dup.assignedRecruiterId, 201);
            assert.equal(dup.assignedRecruiterName, 'Jane Recruiter');
        });
    });

    describe('5. Audit Timeline & Team Collaboration Formatting', () => {
        const formatActivityList = (rawActivities) => {
            if (!Array.isArray(rawActivities)) return [];
            return [...rawActivities].sort((a, b) => new Date(b.timestamp) - new Date(a.timestamp));
        };

        it('sorts activity events by descending timestamp', () => {
            const activities = [
                { id: 1, action: 'CREATED', timestamp: '2026-10-20T10:00:00' },
                { id: 3, action: 'PAUSED', timestamp: '2026-10-25T14:30:00' },
                { id: 2, action: 'PUBLISHED', timestamp: '2026-10-22T11:00:00' }
            ];

            const sorted = formatActivityList(activities);
            assert.equal(sorted[0].action, 'PAUSED');
            assert.equal(sorted[1].action, 'PUBLISHED');
            assert.equal(sorted[2].action, 'CREATED');
        });

        it('formats team members cleanly for recruiter collaboration', () => {
            const formatTeamMembers = (members) => {
                if (!Array.isArray(members)) return [];
                return members.map(m => ({
                    id: m.id,
                    displayName: m.name ? `${m.name} (${m.role})` : `${m.email} (${m.role})`
                }));
            };

            const rawMembers = [
                { id: 201, name: 'Jane Recruiter', email: 'jane@acme.com', role: 'RECRUITER' },
                { id: 101, name: 'Alex Admin', email: 'alex@acme.com', role: 'COMPANY_ADMIN' }
            ];

            const formatted = formatTeamMembers(rawMembers);
            assert.equal(formatted[0].displayName, 'Jane Recruiter (RECRUITER)');
            assert.equal(formatted[1].displayName, 'Alex Admin (COMPANY_ADMIN)');
        });
    });
});
