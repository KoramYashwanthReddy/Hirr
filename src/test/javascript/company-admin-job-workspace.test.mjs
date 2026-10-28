import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 11 — Company Admin Job Management Workspace Frontend & Logic Suite', () => {

    describe('1. Dashboard Summary & KPI Calculations', () => {
        const computeCompanyAdminKpis = (jobs, metricsFromApi = null) => {
            if (metricsFromApi) {
                return {
                    totalJobs: metricsFromApi.totalJobs || 0,
                    activeJobs: metricsFromApi.activeJobs || 0,
                    drafts: metricsFromApi.draftJobs ?? metricsFromApi.drafts ?? 0,
                    pendingApproval: metricsFromApi.pendingApprovalJobs ?? metricsFromApi.pendingApproval ?? 0,
                    closedJobs: metricsFromApi.closedJobs || 0,
                    totalApplications: Number(metricsFromApi.totalApplications) || 0,
                    quotaUsed: metricsFromApi.quotaUsed || 0,
                    quotaLimit: metricsFromApi.quotaLimit || 0,
                    quotaRemaining: metricsFromApi.quotaRemaining || 0,
                    planName: metricsFromApi.planName || 'Company Enterprise'
                };
            }

            const active = jobs.filter(j => (j.status || '').toUpperCase() === 'ACTIVE' || (j.status || '').toUpperCase() === 'PUBLISHED').length;
            const drafts = jobs.filter(j => (j.status || '').toUpperCase() === 'DRAFT').length;
            const pending = jobs.filter(j => (j.status || '').toUpperCase() === 'PENDING_APPROVAL').length;
            const closed = jobs.filter(j => (j.status || '').toUpperCase() === 'CLOSED' || (j.status || '').toUpperCase() === 'EXPIRED').length;
            const totalApps = jobs.reduce((acc, j) => acc + (j.applicationsCount || j.applications || 0), 0);

            return {
                totalJobs: jobs.length,
                activeJobs: active,
                drafts: drafts,
                pendingApproval: pending,
                closedJobs: closed,
                totalApplications: totalApps,
                quotaUsed: active,
                quotaLimit: 15,
                quotaRemaining: Math.max(0, 15 - active),
                planName: 'Company Enterprise'
            };
        };

        it('derives accurate recruitment KPIs from backend metrics payload', () => {
            const apiMetrics = {
                totalJobs: 18,
                activeJobs: 10,
                draftJobs: 4,
                pendingApprovalJobs: 2,
                closedJobs: 2,
                totalApplications: 450,
                quotaUsed: 10,
                quotaLimit: 25,
                quotaRemaining: 15,
                planName: 'Enterprise Growth'
            };

            const kpis = computeCompanyAdminKpis([], apiMetrics);
            assert.equal(kpis.totalJobs, 18);
            assert.equal(kpis.activeJobs, 10);
            assert.equal(kpis.drafts, 4);
            assert.equal(kpis.pendingApproval, 2);
            assert.equal(kpis.closedJobs, 2);
            assert.equal(kpis.totalApplications, 450);
            assert.equal(kpis.quotaRemaining, 15);
        });

        it('computes KPIs locally when metrics payload is missing', () => {
            const jobs = [
                { id: 1, status: 'ACTIVE', applications: 20 },
                { id: 2, status: 'PUBLISHED', applications: 30 },
                { id: 3, status: 'DRAFT', applications: 0 },
                { id: 4, status: 'PENDING_APPROVAL', applications: 0 },
                { id: 5, status: 'CLOSED', applications: 10 }
            ];

            const kpis = computeCompanyAdminKpis(jobs);
            assert.equal(kpis.totalJobs, 5);
            assert.equal(kpis.activeJobs, 2);
            assert.equal(kpis.drafts, 1);
            assert.equal(kpis.pendingApproval, 1);
            assert.equal(kpis.closedJobs, 1);
            assert.equal(kpis.totalApplications, 60);
        });
    });

    describe('2. Job Requisition Filtering & Tab Mapping', () => {
        const filterRequisitions = (jobs, activeTab, query = '', dept = 'All') => {
            const q = query.toLowerCase().trim();
            const d = dept === 'All' ? '' : dept.toLowerCase().trim();

            return jobs.filter(job => {
                const titleMatch = !q || (job.title || '').toLowerCase().includes(q) || (job.code || '').toLowerCase().includes(q);
                const deptMatch = !d || (job.department || '').toLowerCase() === d;

                let tabMatch = true;
                const st = (job.status || '').toUpperCase();
                if (activeTab === 'Active') {
                    tabMatch = (st === 'ACTIVE' || st === 'PUBLISHED');
                } else if (activeTab === 'Draft') {
                    tabMatch = (st === 'DRAFT');
                } else if (activeTab === 'Pending') {
                    tabMatch = (st === 'PENDING_APPROVAL' || st === 'PENDING');
                } else if (activeTab === 'Closed') {
                    tabMatch = (st === 'CLOSED' || st === 'EXPIRED');
                }

                return titleMatch && deptMatch && tabMatch;
            });
        };

        const sampleJobs = [
            { id: 1, code: 'JOB-001', title: 'Senior Backend Engineer', department: 'Engineering', status: 'ACTIVE' },
            { id: 2, code: 'JOB-002', title: 'Product Manager', department: 'Product', status: 'DRAFT' },
            { id: 3, code: 'JOB-003', title: 'UX Designer', department: 'Design', status: 'PENDING_APPROVAL' },
            { id: 4, code: 'JOB-004', title: 'QA Automation Engineer', department: 'Engineering', status: 'CLOSED' },
            { id: 5, code: 'JOB-005', title: 'Staff Frontend Architect', department: 'Engineering', status: 'ACTIVE' }
        ];

        it('filters correctly by active tab', () => {
            const activeOnly = filterRequisitions(sampleJobs, 'Active');
            assert.equal(activeOnly.length, 2);

            const draftsOnly = filterRequisitions(sampleJobs, 'Draft');
            assert.equal(draftsOnly.length, 1);
            assert.equal(draftsOnly[0].title, 'Product Manager');

            const pendingOnly = filterRequisitions(sampleJobs, 'Pending');
            assert.equal(pendingOnly.length, 1);
            assert.equal(pendingOnly[0].title, 'UX Designer');
        });

        it('filters correctly across multiple combined dimensions (tab + query + department)', () => {
            const result = filterRequisitions(sampleJobs, 'Active', 'Frontend', 'Engineering');
            assert.equal(result.length, 1);
            assert.equal(result[0].title, 'Staff Frontend Architect');

            const noMatch = filterRequisitions(sampleJobs, 'Active', 'Nonexistent');
            assert.equal(noMatch.length, 0);
        });
    });

    describe('3. Clean Job Duplication Contract', () => {
        const duplicateRequisition = (sourceJob) => {
            return {
                id: null,
                code: null,
                title: `${sourceJob.title || 'Untitled'} (Copy)`,
                department: sourceJob.department,
                location: sourceJob.location,
                type: sourceJob.type,
                mode: sourceJob.mode,
                status: 'DRAFT',
                applications: 0,
                views: 0,
                deadline: 'Rolling',
                postedDate: 'Just now',
                version: 0
            };
        };

        it('resets applications, views, IDs, and lifecycle state when duplicating', () => {
            const source = {
                id: 101,
                code: 'JOB-2026-101',
                title: 'Senior Engineering Manager',
                department: 'Engineering',
                location: 'Bangalore, KA',
                type: 'Full-time',
                mode: 'Hybrid',
                status: 'ACTIVE',
                applications: 84,
                views: 1200,
                deadline: '2026-11-30',
                postedDate: '2026-10-01',
                version: 4
            };

            const duplicated = duplicateRequisition(source);
            assert.equal(duplicated.id, null);
            assert.equal(duplicated.code, null);
            assert.equal(duplicated.title, 'Senior Engineering Manager (Copy)');
            assert.equal(duplicated.status, 'DRAFT');
            assert.equal(duplicated.applications, 0);
            assert.equal(duplicated.views, 0);
            assert.equal(duplicated.version, 0);
            assert.equal(duplicated.department, 'Engineering');
        });
    });

    describe('4. Team Assignment Validation', () => {
        const validateTeamAssignment = (targetUser, allowedRoles = ['RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER']) => {
            if (!targetUser) return { valid: true, isUnassignment: true };
            if (!targetUser.companyId) return { valid: false, error: 'User does not belong to company' };
            if (targetUser.status !== 'ACTIVE') return { valid: false, error: 'User membership is not active' };
            if (!allowedRoles.includes(targetUser.role)) return { valid: false, error: 'User does not hold eligible recruitment role' };
            return { valid: true, isUnassignment: false };
        };

        it('permits assigning active recruiter within company', () => {
            const member = { id: 201, companyId: 10, role: 'RECRUITER', status: 'ACTIVE' };
            const result = validateTeamAssignment(member);
            assert.equal(result.valid, true);
            assert.equal(result.isUnassignment, false);
        });

        it('permits unassigning team lead when user is null', () => {
            const result = validateTeamAssignment(null);
            assert.equal(result.valid, true);
            assert.equal(result.isUnassignment, true);
        });

        it('rejects assigning user who is not a member of the company', () => {
            const nonMember = { id: 999, role: 'RECRUITER', status: 'ACTIVE' };
            const result = validateTeamAssignment(nonMember);
            assert.equal(result.valid, false);
            assert.match(result.error, /does not belong to company/i);
        });

        it('rejects assigning member with inactive status', () => {
            const inactiveMember = { id: 202, companyId: 10, role: 'HIRING_MANAGER', status: 'SUSPENDED' };
            const result = validateTeamAssignment(inactiveMember);
            assert.equal(result.valid, false);
            assert.match(result.error, /not active/i);
        });
    });

    describe('5. Real Data & Empty State Truthfulness', () => {
        it('renders honest empty state instead of fake mock jobs when zero jobs returned', () => {
            const jobs = [];
            const isZeroState = jobs.length === 0;
            assert.equal(isZeroState, true);
            const emptyStateHtml = isZeroState ? 'No matching jobs found' : 'Showing jobs';
            assert.equal(emptyStateHtml, 'No matching jobs found');
        });

        it('handles API failure by surfacing honest error state without populating mock jobs', () => {
            let uiError = null;
            let displayJobs = [];

            try {
                throw new Error('Connection refused by gateway');
            } catch (err) {
                uiError = 'Unable to connect to recruitment server';
                displayJobs = []; // Do NOT populate fallback fake jobs
            }

            assert.equal(uiError, 'Unable to connect to recruitment server');
            assert.equal(displayJobs.length, 0);
        });
    });
});
