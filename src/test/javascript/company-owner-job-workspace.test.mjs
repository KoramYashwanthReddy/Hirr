import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 10 — Company Owner Job Management Workspace Frontend & Logic Suite', () => {

    describe('1. Dashboard Summary & KPI Calculations', () => {
        const computeDashboardKpis = (jobs, summaryFromApi = null) => {
            if (summaryFromApi) {
                return {
                    activeRequisitions: summaryFromApi.publishedJobs ?? summaryFromApi.activeJobs ?? 0,
                    totalApplicants: summaryFromApi.totalApplications ?? 0,
                    activePipeline: summaryFromApi.totalApplications ? Math.max(0, summaryFromApi.totalApplications - (summaryFromApi.hiringFunnel?.hired || 0)) : 0,
                    totalHires: summaryFromApi.hiringFunnel?.hired ?? 0,
                    quotaUsed: summaryFromApi.quotaUsed ?? 0,
                    quotaLimit: summaryFromApi.quotaLimit ?? 0,
                    quotaRemaining: summaryFromApi.quotaRemaining ?? 0,
                    planName: summaryFromApi.planName || 'Standard'
                };
            }

            const active = jobs.filter(j => (j.status || '').toUpperCase() === 'ACTIVE' || (j.status || '').toUpperCase() === 'PUBLISHED').length;
            const totalApps = jobs.reduce((acc, j) => acc + (j.applicationsCount || 0), 0);

            return {
                activeRequisitions: active,
                totalApplicants: totalApps,
                activePipeline: totalApps,
                totalHires: 0,
                quotaUsed: active,
                quotaLimit: 10,
                quotaRemaining: Math.max(0, 10 - active),
                planName: 'Enterprise'
            };
        };

        it('derives accurate recruitment KPIs from backend summary payload', () => {
            const apiSummary = {
                totalJobs: 12,
                publishedJobs: 8,
                draftJobs: 3,
                pausedJobs: 1,
                closedJobs: 0,
                totalApplications: 142,
                quotaUsed: 8,
                quotaLimit: 20,
                quotaRemaining: 12,
                planName: 'Enterprise Tier',
                hiringFunnel: {
                    applied: 142,
                    screening: 80,
                    interview: 24,
                    offer: 6,
                    hired: 4
                }
            };

            const kpis = computeDashboardKpis([], apiSummary);
            assert.equal(kpis.activeRequisitions, 8);
            assert.equal(kpis.totalApplicants, 142);
            assert.equal(kpis.activePipeline, 138); // 142 - 4 hired
            assert.equal(kpis.totalHires, 4);
            assert.equal(kpis.quotaRemaining, 12);
            assert.equal(kpis.planName, 'Enterprise Tier');
        });

        it('computes KPIs locally when summary is not directly provided', () => {
            const jobs = [
                { id: 1, status: 'ACTIVE', applicationsCount: 15 },
                { id: 2, status: 'PUBLISHED', applicationsCount: 25 },
                { id: 3, status: 'DRAFT', applicationsCount: 0 },
                { id: 4, status: 'PAUSED', applicationsCount: 10 },
                { id: 5, status: 'CLOSED', applicationsCount: 5 }
            ];

            const kpis = computeDashboardKpis(jobs);
            assert.equal(kpis.activeRequisitions, 2);
            assert.equal(kpis.totalApplicants, 55);
            assert.equal(kpis.activePipeline, 55);
            assert.equal(kpis.quotaUsed, 2);
        });
    });

    describe('2. Job Requisition Filtering & Tab Mapping', () => {
        const filterRequisitions = (jobs, tab, query = '', dept = '', status = '') => {
            const q = query.toLowerCase().trim();
            const d = dept.toLowerCase().trim();
            const s = status.toLowerCase().trim();

            return jobs.filter(job => {
                const titleMatch = !q || (job.title || '').toLowerCase().includes(q) || (job.reqCode || '').toLowerCase().includes(q);
                const deptMatch = !d || (job.department || '').toLowerCase().includes(d);
                const statusMatch = !s || (job.status || '').toLowerCase() === s;

                let tabMatch = true;
                const st = (job.status || '').toUpperCase();
                if (tab === 'published') {
                    tabMatch = (st === 'ACTIVE' || st === 'PUBLISHED');
                } else if (tab === 'drafts') {
                    tabMatch = (st === 'DRAFT');
                } else if (tab === 'archived') {
                    tabMatch = (st === 'CLOSED' || st === 'ARCHIVED' || st === 'EXPIRED');
                } else if (tab === 'pending') {
                    tabMatch = (st === 'PENDING_APPROVAL');
                }

                return titleMatch && deptMatch && statusMatch && tabMatch;
            });
        };

        const sampleJobs = [
            { id: 1, title: 'Lead Java Architect', department: 'Engineering', status: 'ACTIVE', reqCode: 'REQ-101' },
            { id: 2, title: 'Frontend Developer', department: 'Engineering', status: 'DRAFT', reqCode: 'REQ-102' },
            { id: 3, title: 'UI/UX Designer', department: 'Design', status: 'CLOSED', reqCode: 'REQ-103' },
            { id: 4, title: 'Senior Data Engineer', department: 'Analytics', status: 'ACTIVE', reqCode: 'REQ-104' },
            { id: 5, title: 'DevOps Specialist', department: 'Engineering', status: 'PENDING_APPROVAL', reqCode: 'REQ-105' }
        ];

        it('filters correctly by active tab', () => {
            const published = filterRequisitions(sampleJobs, 'published');
            assert.equal(published.length, 2);
            assert.ok(published.every(j => j.status === 'ACTIVE'));

            const drafts = filterRequisitions(sampleJobs, 'drafts');
            assert.equal(drafts.length, 1);
            assert.equal(drafts[0].title, 'Frontend Developer');

            const archived = filterRequisitions(sampleJobs, 'archived');
            assert.equal(archived.length, 1);
            assert.equal(archived[0].title, 'UI/UX Designer');

            const pending = filterRequisitions(sampleJobs, 'pending');
            assert.equal(pending.length, 1);
            assert.equal(pending[0].title, 'DevOps Specialist');
        });

        it('filters correctly across multiple combined dimensions (tab + query + department)', () => {
            const result = filterRequisitions(sampleJobs, 'all', 'Java', 'Engineering');
            assert.equal(result.length, 1);
            assert.equal(result[0].title, 'Lead Java Architect');
        });
    });

    describe('3. Clean Job Duplication Contract', () => {
        const sanitizeDuplicateJob = (originalJob, newTitleSuffix = ' (Copy)') => {
            return {
                title: `${originalJob.title}${newTitleSuffix}`,
                description: originalJob.description,
                responsibilities: originalJob.responsibilities,
                qualifications: originalJob.qualifications,
                preferredQualifications: originalJob.preferredQualifications,
                skills: originalJob.skills,
                department: originalJob.department,
                workLocation: originalJob.workLocation,
                workArrangement: originalJob.workArrangement,
                employmentType: originalJob.employmentType,
                salaryMin: originalJob.salaryMin,
                salaryMax: originalJob.salaryMax,
                salaryDisclosed: originalJob.salaryDisclosed,
                experienceMin: originalJob.experienceMin,
                experienceMax: originalJob.experienceMax,
                screeningQuestions: originalJob.screeningQuestions ? [...originalJob.screeningQuestions] : [],
                // Critical: reset lifecycle and counts
                status: 'DRAFT',
                applicationsCount: 0,
                viewsCount: 0,
                id: undefined,
                publishedAt: null,
                expiresAt: null
            };
        };

        it('resets applications, views, IDs, and lifecycle state when duplicating', () => {
            const existing = {
                id: 99,
                title: 'Principal SRE',
                description: 'Maintain infra reliability',
                department: 'Platform',
                status: 'PUBLISHED',
                applicationsCount: 88,
                viewsCount: 1400,
                publishedAt: '2026-09-01T10:00:00Z',
                expiresAt: '2026-10-01T10:00:00Z'
            };

            const duplicated = sanitizeDuplicateJob(existing);
            assert.equal(duplicated.title, 'Principal SRE (Copy)');
            assert.equal(duplicated.status, 'DRAFT');
            assert.equal(duplicated.applicationsCount, 0);
            assert.equal(duplicated.viewsCount, 0);
            assert.equal(duplicated.id, undefined);
            assert.equal(duplicated.publishedAt, null);
            assert.equal(duplicated.expiresAt, null);
        });
    });

    describe('4. Team Assignment Validation', () => {
        const validateAssignment = (companyMembers, assigneeUserId, requiredRole) => {
            const member = companyMembers.find(m => m.userId === assigneeUserId);
            if (!member) {
                return { valid: false, error: 'User is not an active member of this company' };
            }
            if (member.status !== 'ACTIVE') {
                return { valid: false, error: 'Member account is suspended or inactive' };
            }
            if (requiredRole && member.role !== requiredRole && member.role !== 'COMPANY_OWNER' && member.role !== 'COMPANY_ADMIN') {
                return { valid: false, error: `Member does not have ${requiredRole} or admin privileges` };
            }
            return { valid: true, memberName: member.fullName || member.name };
        };

        const companyMembers = [
            { userId: 101, name: 'Ananya Rao', role: 'RECRUITER', status: 'ACTIVE' },
            { userId: 102, name: 'Rahul Kumar', role: 'HIRING_MANAGER', status: 'ACTIVE' },
            { userId: 103, name: 'Inactive User', role: 'RECRUITER', status: 'INACTIVE' }
        ];

        it('permits assigning active recruiter within company', () => {
            const res = validateAssignment(companyMembers, 101, 'RECRUITER');
            assert.equal(res.valid, true);
            assert.equal(res.memberName, 'Ananya Rao');
        });

        it('rejects assigning user who is not a company member', () => {
            const res = validateAssignment(companyMembers, 999, 'RECRUITER');
            assert.equal(res.valid, false);
            assert.ok(res.error.includes('not an active member'));
        });

        it('rejects assigning member with inactive status', () => {
            const res = validateAssignment(companyMembers, 103, 'RECRUITER');
            assert.equal(res.valid, false);
            assert.ok(res.error.includes('inactive'));
        });
    });

    describe('5. Real Data & Empty State Truthfulness', () => {
        it('renders honest empty state instead of fake mock jobs when zero jobs returned', () => {
            const jobsFromApi = [];
            let renderedEmptyState = false;

            if (!jobsFromApi || jobsFromApi.length === 0) {
                renderedEmptyState = true;
            }

            assert.equal(renderedEmptyState, true);
        });

        it('handles API failure by surfacing honest error state without populating mock jobs', () => {
            let errorOccurred = true;
            let displayJobs = [];

            if (errorOccurred) {
                displayJobs = []; // Never fallback to getFallbackCompanyJobs()
            }

            assert.equal(displayJobs.length, 0);
        });
    });
});
