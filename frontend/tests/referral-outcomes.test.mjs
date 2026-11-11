import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ReferralOutcomesApi } from '../app/user/referral-outcomes/referral-outcomes.api.js';

describe('Module 35 — Candidate Rejection, Withdrawal, Cancellation & Early Termination Frontend Tests', () => {

    describe('1. API Client Contracts', () => {

        it('rejectApplication sends POST to /api/v1/referral/outcomes/application/{applicationId}/reject', async () => {
            const mockOutcome = {
                id: 1,
                referralSubmissionId: 10,
                jobApplicationId: 101,
                targetEntityType: 'APPLICATION',
                outcomeCategory: 'RECRUITER_REJECTED',
                reasonCategory: 'SKILL_EXPERIENCE_MISALIGNMENT',
                referralPolicyImpact: 'TERMINATED',
                verificationStatus: 'VERIFIED'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/outcomes/application/101/reject'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.reasonCategory, 'SKILL_EXPERIENCE_MISALIGNMENT');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockOutcome })
                };
            };

            const res = await ReferralOutcomesApi.rejectApplication(101, {
                reasonCategory: 'SKILL_EXPERIENCE_MISALIGNMENT',
                rejectionReason: 'Does not meet experience requirements'
            });
            assert.deepStrictEqual(res, mockOutcome);
            assert.strictEqual(res.referralPolicyImpact, 'TERMINATED');
        });

        it('withdrawApplication sends POST to /api/v1/referral/outcomes/application/{applicationId}/withdraw', async () => {
            const mockOutcome = {
                id: 2,
                referralSubmissionId: 10,
                jobApplicationId: 101,
                targetEntityType: 'APPLICATION',
                outcomeCategory: 'CANDIDATE_WITHDREW',
                reasonCategory: 'ACCEPTED_ANOTHER_OFFER',
                referralPolicyImpact: 'TERMINATED',
                verificationStatus: 'VERIFIED'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/outcomes/application/101/withdraw'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.reasonCategory, 'ACCEPTED_ANOTHER_OFFER');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockOutcome })
                };
            };

            const res = await ReferralOutcomesApi.withdrawApplication(101, {
                reasonCategory: 'ACCEPTED_ANOTHER_OFFER',
                withdrawalReason: 'Accepted offer elsewhere'
            });
            assert.deepStrictEqual(res, mockOutcome);
        });

        it('cancelInterview sends POST to /api/v1/referral/outcomes/application/{applicationId}/interview/cancel', async () => {
            const mockOutcome = {
                id: 3,
                jobApplicationId: 101,
                targetEntityType: 'INTERVIEW',
                targetEntityId: 50,
                outcomeCategory: 'INTERVIEW_CANCELLED',
                referralPolicyImpact: 'PRESERVED'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/outcomes/application/101/interview/cancel'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.interviewId, 50);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockOutcome })
                };
            };

            const res = await ReferralOutcomesApi.cancelInterview(101, {
                interviewId: 50,
                cancellationReason: 'Interviewer emergency'
            });
            assert.strictEqual(res.referralPolicyImpact, 'PRESERVED');
        });

        it('recordInterviewNoShow sends POST to /api/v1/referral/outcomes/application/{applicationId}/interview/no-show', async () => {
            const mockOutcome = {
                id: 4,
                jobApplicationId: 101,
                targetEntityType: 'INTERVIEW',
                targetEntityId: 50,
                outcomeCategory: 'INTERVIEW_NO_SHOW',
                referralPolicyImpact: 'REQUIRES_REVIEW'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/outcomes/application/101/interview/no-show'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.interviewId, 50);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockOutcome })
                };
            };

            const res = await ReferralOutcomesApi.recordInterviewNoShow(101, {
                interviewId: 50,
                notes: 'Candidate did not attend'
            });
            assert.strictEqual(res.referralPolicyImpact, 'REQUIRES_REVIEW');
        });

        it('withdrawOffer sends POST to /api/v1/referral/outcomes/application/{applicationId}/offer/withdraw', async () => {
            const mockOutcome = {
                id: 5,
                jobApplicationId: 101,
                targetEntityType: 'OFFER',
                targetEntityId: 75,
                outcomeCategory: 'OFFER_WITHDRAWN',
                referralPolicyImpact: 'REWARD_REVOKED'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/outcomes/application/101/offer/withdraw'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.offerId, 75);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockOutcome })
                };
            };

            const res = await ReferralOutcomesApi.withdrawOffer(101, {
                offerId: 75,
                withdrawalReason: 'Pre-employment verification failure'
            });
            assert.strictEqual(res.referralPolicyImpact, 'REWARD_REVOKED');
        });

        it('cancelJob sends POST to /api/v1/referral/outcomes/job/{jobId}/cancel', async () => {
            const mockList = [
                { id: 10, jobApplicationId: 101, outcomeCategory: 'JOB_CANCELLED' },
                { id: 11, jobApplicationId: 102, outcomeCategory: 'JOB_CANCELLED' }
            ];

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/outcomes/job/20/cancel'));
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockList })
                };
            };

            const res = await ReferralOutcomesApi.cancelJob(20, {
                cancellationReason: 'Position closed due to budget'
            });
            assert.strictEqual(res.length, 2);
        });

        it('recordEarlyTermination sends POST to /api/v1/referral/outcomes/early-termination', async () => {
            const mockEarlyTerm = {
                id: 1,
                referralSubmissionId: 10,
                jobApplicationId: 101,
                joiningConfirmationId: 5,
                effectiveTerminationDate: '2026-11-05',
                daysEmployed: 45,
                requiredRetentionDays: 90,
                retentionMet: false,
                reviewRequired: true,
                status: 'REQUIRES_REVIEW'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/outcomes/early-termination'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.joiningConfirmationId, 5);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockEarlyTerm })
                };
            };

            const res = await ReferralOutcomesApi.recordEarlyTermination({
                joiningConfirmationId: 5,
                effectiveTerminationDate: '2026-11-05',
                terminationType: 'VOLUNTARY_RESIGNATION',
                requiredRetentionDays: 90
            });
            assert.strictEqual(res.retentionMet, false);
            assert.strictEqual(res.reviewRequired, true);
        });

        it('getPolicyExplanation sends GET to /api/v1/referral/outcomes/{outcomeId}/explanation', async () => {
            const mockExplanation = {
                outcomeId: 1,
                outcomeCategory: 'RECRUITER_REJECTED',
                referralPolicyImpact: 'TERMINATED',
                explanationSummary: 'Application rejected by recruiter.',
                auditChecklist: [
                    { checkName: 'Application Linked', passed: true, details: 'Linked to submission #10' },
                    { checkName: 'Other Active Applications', passed: false, details: 'No other active applications' }
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/outcomes/1/explanation'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockExplanation })
                };
            };

            const res = await ReferralOutcomesApi.getPolicyExplanation(1);
            assert.strictEqual(res.outcomeId, 1);
            assert.strictEqual(res.auditChecklist.length, 2);
        });

        it('listPendingEarlyTerminations sends GET to /api/v1/admin/referral/outcomes/early-termination/pending-review', async () => {
            const mockPage = {
                content: [{ id: 1, daysEmployed: 30, retentionMet: false }],
                totalElements: 1,
                totalPages: 1
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/referral/outcomes/early-termination/pending-review'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockPage })
                };
            };

            const res = await ReferralOutcomesApi.listPendingEarlyTerminations(null, 0, 20);
            assert.strictEqual(res.content.length, 1);
        });

        it('resolveEarlyTermination sends POST to /api/v1/admin/referral/outcomes/early-termination/{id}/resolve', async () => {
            const mockResolved = {
                id: 1,
                status: 'RESOLVED',
                resolutionDecision: 'RESOLVED'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/referral/outcomes/early-termination/1/resolve'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.decision, 'RESOLVED');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockResolved })
                };
            };

            const res = await ReferralOutcomesApi.resolveEarlyTermination(1, {
                decision: 'RESOLVED',
                resolutionNotes: 'Approved retention exception'
            });
            assert.strictEqual(res.status, 'RESOLVED');
        });
    });
});

