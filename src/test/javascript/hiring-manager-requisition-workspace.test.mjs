import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 13 — Hiring Manager Requisitions & Approval Workspace Logic Suite', () => {

    describe('1. Dashboard Summary & KPI Calculations', () => {
        const computeRequisitionKpis = (apiMetrics = null) => {
            if (apiMetrics) {
                return {
                    totalRequisitions: Number(apiMetrics.totalRequisitions) || 0,
                    myDrafts: Number(apiMetrics.myDrafts) || 0,
                    mySubmitted: Number(apiMetrics.mySubmitted) || 0,
                    awaitingApproval: Number(apiMetrics.awaitingApproval) || 0,
                    changesRequested: Number(apiMetrics.changesRequested) || 0,
                    approved: Number(apiMetrics.approved) || 0,
                    rejected: Number(apiMetrics.rejected) || 0,
                    cancelled: Number(apiMetrics.cancelled) || 0,
                    publishedJobs: Number(apiMetrics.publishedJobs) || 0,
                    totalApplicants: Number(apiMetrics.totalApplicants) || 0,
                    activeInterviews: Number(apiMetrics.activeInterviews) || 0,
                    avgTimeToHireDays: Number(apiMetrics.avgTimeToHireDays) || 18
                };
            }
            return {
                totalRequisitions: 0,
                myDrafts: 0,
                mySubmitted: 0,
                awaitingApproval: 0,
                changesRequested: 0,
                approved: 0,
                rejected: 0,
                cancelled: 0,
                publishedJobs: 0,
                totalApplicants: 0,
                activeInterviews: 0,
                avgTimeToHireDays: 18
            };
        };

        it('derives accurate requisition KPIs from backend metrics payload', () => {
            const apiMetrics = {
                totalRequisitions: 12,
                myDrafts: 3,
                mySubmitted: 2,
                awaitingApproval: 4,
                changesRequested: 1,
                approved: 4,
                rejected: 1,
                cancelled: 0,
                publishedJobs: 3,
                totalApplicants: 86,
                activeInterviews: 19,
                avgTimeToHireDays: 16
            };

            const kpis = computeRequisitionKpis(apiMetrics);
            assert.equal(kpis.totalRequisitions, 12);
            assert.equal(kpis.myDrafts, 3);
            assert.equal(kpis.mySubmitted, 2);
            assert.equal(kpis.awaitingApproval, 4);
            assert.equal(kpis.changesRequested, 1);
            assert.equal(kpis.approved, 4);
            assert.equal(kpis.rejected, 1);
            assert.equal(kpis.publishedJobs, 3);
            assert.equal(kpis.totalApplicants, 86);
            assert.equal(kpis.activeInterviews, 19);
            assert.equal(kpis.avgTimeToHireDays, 16);
        });

        it('handles zero-state cleanly without fabricated metrics', () => {
            const kpis = computeRequisitionKpis(null);
            assert.equal(kpis.totalRequisitions, 0);
            assert.equal(kpis.myDrafts, 0);
            assert.equal(kpis.awaitingApproval, 0);
            assert.equal(kpis.publishedJobs, 0);
            assert.equal(kpis.totalApplicants, 0);
            assert.equal(kpis.activeInterviews, 0);
        });
    });

    describe('2. Workspace Search & Tab Filter Generation', () => {
        const buildFilterParams = ({ tab, query, status, priority, department, myOnly, page = 0, size = 20 }) => {
            const params = { page, size };
            if (query && query.trim()) params.query = query.trim();
            if (status && status !== '') params.status = status;
            if (priority && priority !== '') params.priority = priority;
            if (department && department !== '') params.department = department;

            if (tab === 'my_requisitions' || myOnly) {
                params.myOnly = true;
            } else if (tab === 'awaiting_approval') {
                if (!params.status) params.status = 'SUBMITTED,UNDER_REVIEW';
            } else if (tab === 'changes_requested') {
                params.status = 'CHANGES_REQUESTED';
            } else if (tab === 'approved') {
                params.status = 'APPROVED';
            } else if (tab === 'closed') {
                params.status = 'REJECTED,CANCELLED';
            }
            return params;
        };

        it('builds correct filter params for all tab with custom query and priority', () => {
            const params = buildFilterParams({
                tab: 'all',
                query: 'Backend Engineer',
                priority: 'HIGH',
                department: 'Engineering'
            });

            assert.equal(params.query, 'Backend Engineer');
            assert.equal(params.priority, 'HIGH');
            assert.equal(params.department, 'Engineering');
            assert.equal(params.status, undefined);
            assert.equal(params.myOnly, undefined);
        });

        it('maps awaiting_approval tab to SUBMITTED,UNDER_REVIEW', () => {
            const params = buildFilterParams({ tab: 'awaiting_approval' });
            assert.equal(params.status, 'SUBMITTED,UNDER_REVIEW');
        });

        it('maps my_requisitions tab to myOnly=true', () => {
            const params = buildFilterParams({ tab: 'my_requisitions' });
            assert.equal(params.myOnly, true);
        });

        it('maps closed tab to REJECTED,CANCELLED', () => {
            const params = buildFilterParams({ tab: 'closed' });
            assert.equal(params.status, 'REJECTED,CANCELLED');
        });
    });

    describe('3. Separation of Duties & Allowed Actions Evaluation', () => {
        const computeAllowedActions = (req, currentUser, userRoles) => {
            const isOwnerOrAdmin = userRoles.some(r => ['COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN'].includes(r));
            const isCreator = currentUser && req.requestingManagerId === currentUser.id;

            const actions = {
                canEdit: false,
                canSubmit: false,
                canStartReview: false,
                canApprove: false,
                canRequestChanges: false,
                canReject: false,
                canCancel: false,
                canConvertToJob: false,
                canViewJob: false,
                canViewAudit: true
            };

            if (req.status === 'DRAFT') {
                actions.canEdit = isCreator || isOwnerOrAdmin;
                actions.canSubmit = isCreator || isOwnerOrAdmin;
                actions.canCancel = isCreator || isOwnerOrAdmin;
            } else if (req.status === 'SUBMITTED') {
                actions.canStartReview = isOwnerOrAdmin;
                actions.canCancel = isCreator || isOwnerOrAdmin;
            } else if (req.status === 'UNDER_REVIEW') {
                if (isOwnerOrAdmin) {
                    // Separation of duties: creator cannot self-approve even if admin
                    actions.canApprove = !isCreator;
                    actions.canRequestChanges = true;
                    actions.canReject = true;
                }
                actions.canCancel = isCreator || isOwnerOrAdmin;
            } else if (req.status === 'CHANGES_REQUESTED') {
                actions.canEdit = isCreator || isOwnerOrAdmin;
                actions.canSubmit = isCreator || isOwnerOrAdmin;
                actions.canCancel = isCreator || isOwnerOrAdmin;
            } else if (req.status === 'APPROVED') {
                if (req.jobPostingId) {
                    actions.canViewJob = true;
                } else {
                    actions.canConvertToJob = isOwnerOrAdmin || isCreator;
                }
            }

            return actions;
        };

        it('prevents standard Hiring Manager from self-approving their own requisition', () => {
            const req = {
                id: 10,
                status: 'UNDER_REVIEW',
                requestingManagerId: 50
            };
            const currentUser = { id: 50 };
            const userRoles = ['HIRING_MANAGER'];

            const actions = computeAllowedActions(req, currentUser, userRoles);
            assert.equal(actions.canApprove, false);
            assert.equal(actions.canReject, false);
            assert.equal(actions.canRequestChanges, false);
            assert.equal(actions.canCancel, true); // Creator can cancel
        });

        it('allows Company Admin to approve requisition submitted by another Hiring Manager', () => {
            const req = {
                id: 10,
                status: 'UNDER_REVIEW',
                requestingManagerId: 50
            };
            const currentUser = { id: 99 };
            const userRoles = ['COMPANY_ADMIN'];

            const actions = computeAllowedActions(req, currentUser, userRoles);
            assert.equal(actions.canApprove, true);
            assert.equal(actions.canRequestChanges, true);
            assert.equal(actions.canReject, true);
        });

        it('enforces separation of duties if Company Admin created the requisition', () => {
            const req = {
                id: 10,
                status: 'UNDER_REVIEW',
                requestingManagerId: 99
            };
            const currentUser = { id: 99 };
            const userRoles = ['COMPANY_ADMIN'];

            const actions = computeAllowedActions(req, currentUser, userRoles);
            assert.equal(actions.canApprove, false, 'Requester must not self-approve their own requisition');
        });

        it('enables canonical job conversion only on APPROVED requisitions without an existing job', () => {
            const unapproved = { status: 'UNDER_REVIEW', jobPostingId: null };
            const approvedUnconverted = { status: 'APPROVED', jobPostingId: null };
            const approvedConverted = { status: 'APPROVED', jobPostingId: 888 };

            const user = { id: 50 };
            const roles = ['COMPANY_ADMIN'];

            assert.equal(computeAllowedActions(unapproved, user, roles).canConvertToJob, false);
            assert.equal(computeAllowedActions(approvedUnconverted, user, roles).canConvertToJob, true);
            assert.equal(computeAllowedActions(approvedConverted, user, roles).canConvertToJob, false);
            assert.equal(computeAllowedActions(approvedConverted, user, roles).canViewJob, true);
        });
    });

    describe('4. State Machine Transition Rules', () => {
        const allowedTransitions = {
            DRAFT: ['SUBMITTED', 'CANCELLED'],
            SUBMITTED: ['UNDER_REVIEW', 'CANCELLED'],
            UNDER_REVIEW: ['APPROVED', 'CHANGES_REQUESTED', 'REJECTED', 'CANCELLED'],
            CHANGES_REQUESTED: ['SUBMITTED', 'CANCELLED'],
            APPROVED: [],
            REJECTED: [],
            CANCELLED: []
        };

        const isValidTransition = (from, to) => {
            return (allowedTransitions[from] || []).includes(to);
        };

        it('validates legitimate state transitions', () => {
            assert.equal(isValidTransition('DRAFT', 'SUBMITTED'), true);
            assert.equal(isValidTransition('SUBMITTED', 'UNDER_REVIEW'), true);
            assert.equal(isValidTransition('UNDER_REVIEW', 'APPROVED'), true);
            assert.equal(isValidTransition('UNDER_REVIEW', 'CHANGES_REQUESTED'), true);
            assert.equal(isValidTransition('CHANGES_REQUESTED', 'SUBMITTED'), true);
            assert.equal(isValidTransition('UNDER_REVIEW', 'REJECTED'), true);
            assert.equal(isValidTransition('DRAFT', 'CANCELLED'), true);
        });

        it('rejects illegal state jumps', () => {
            assert.equal(isValidTransition('DRAFT', 'APPROVED'), false, 'Cannot jump DRAFT -> APPROVED');
            assert.equal(isValidTransition('SUBMITTED', 'APPROVED'), false, 'Cannot jump SUBMITTED -> APPROVED without review');
            assert.equal(isValidTransition('REJECTED', 'APPROVED'), false, 'Cannot approve a rejected requisition');
            assert.equal(isValidTransition('CANCELLED', 'SUBMITTED'), false, 'Cannot submit a cancelled requisition');
            assert.equal(isValidTransition('APPROVED', 'UNDER_REVIEW'), false, 'Cannot regress approved requisition');
        });
    });

    describe('5. Form Input Validation Rules', () => {
        const validateRequisitionForm = ({ title, department, justification, openings }) => {
            const errors = {};
            if (!title || !title.trim()) errors.title = 'Job title is required';
            if (!department || !department.trim()) errors.department = 'Department is required';
            if (!justification || !justification.trim()) errors.justification = 'Hiring justification is required';
            if (openings === undefined || openings === null || openings < 1) errors.openings = 'Must have at least 1 opening';
            return {
                isValid: Object.keys(errors).length === 0,
                errors
            };
        };

        it('passes validation for complete requisition payload', () => {
            const res = validateRequisitionForm({
                title: 'Senior Frontend Engineer',
                department: 'Web Platform',
                justification: 'Critical need for design system rewrite',
                openings: 2
            });
            assert.equal(res.isValid, true);
        });

        it('fails validation for missing title or justification', () => {
            const res = validateRequisitionForm({
                title: '',
                department: 'Engineering',
                justification: '',
                openings: 0
            });
            assert.equal(res.isValid, false);
            assert.equal(res.errors.title, 'Job title is required');
            assert.equal(res.errors.justification, 'Hiring justification is required');
            assert.equal(res.errors.openings, 'Must have at least 1 opening');
        });
    });

    describe('6. Requisition Audit Timeline Sorting', () => {
        it('orders audit records chronologically', () => {
            const audits = [
                { id: 3, action: 'APPROVED', createdAt: '2026-10-26T03:30:00Z' },
                { id: 1, action: 'CREATED', createdAt: '2026-10-26T01:00:00Z' },
                { id: 2, action: 'SUBMITTED', createdAt: '2026-10-26T02:15:00Z' }
            ];

            const sorted = [...audits].sort((a, b) => new Date(a.createdAt) - new Date(b.createdAt));
            assert.equal(sorted[0].action, 'CREATED');
            assert.equal(sorted[1].action, 'SUBMITTED');
            assert.equal(sorted[2].action, 'APPROVED');
        });
    });
});
