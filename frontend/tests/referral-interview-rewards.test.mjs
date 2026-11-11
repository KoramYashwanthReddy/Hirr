import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ReferralInterviewRewardsApi } from '../app/user/referral-interview-rewards/referral-interview-rewards.api.js';
import { ReferralInterviewRewardsApp } from '../app/user/referral-interview-rewards/referral-interview-rewards.js';

describe('Module 33 — Interview Scheduling Events & Conditional Micro-Reward Eligibility Frontend Tests', () => {

    describe('1. API Client Contracts', () => {

        it('getEligibilityForInterview sends GET to /api/v1/referral/interview-rewards/interview/{interviewId}', async () => {
            const mockRecord = {
                id: 10,
                interviewId: 101,
                referralSubmissionId: 50,
                status: 'ELIGIBLE',
                qualifyingMilestone: 'INTERVIEW_SCHEDULED',
                rewardAmount: 25.00,
                currency: 'USD'
            };

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/referral/interview-rewards/interview/101'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockRecord })
                };
            };

            const res = await ReferralInterviewRewardsApi.getEligibilityForInterview(101);
            assert.deepStrictEqual(res, mockRecord);
        });

        it('getDecisionExplanation sends GET to /api/v1/referral/interview-rewards/{id}/explanation', async () => {
            const mockExplanation = {
                eligibilityId: 10,
                finalStatus: 'ELIGIBLE',
                overallRationale: 'All eligibility checks passed',
                checklist: [
                    { checkName: 'Referral Attribution Verification', passed: true, details: 'Active linkage found' },
                    { checkName: 'Fraud & Self-Referral Clearance', passed: true, details: 'Clear' }
                ]
            };

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/referral/interview-rewards/10/explanation'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockExplanation })
                };
            };

            const res = await ReferralInterviewRewardsApi.getDecisionExplanation(10);
            assert.deepStrictEqual(res, mockExplanation);
            assert.strictEqual(res.checklist.length, 2);
        });

        it('reevaluateEligibility sends POST to /api/v1/referral/interview-rewards/{id}/re-evaluate', async () => {
            const updatedRecord = {
                id: 10,
                status: 'ELIGIBLE',
                decisionReason: 'Milestone validated'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/interview-rewards/10/re-evaluate'));
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: updatedRecord })
                };
            };

            const res = await ReferralInterviewRewardsApi.reevaluateEligibility(10);
            assert.strictEqual(res.status, 'ELIGIBLE');
        });

        it('listPendingReview sends GET to admin pending-review endpoint', async () => {
            const mockPage = {
                content: [{ id: 12, status: 'REQUIRES_REVIEW' }],
                totalElements: 1
            };

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/admin/referral/interview-rewards/pending-review'));
                assert.ok(url.includes('page=0'));
                assert.ok(url.includes('size=20'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockPage })
                };
            };

            const res = await ReferralInterviewRewardsApi.listPendingReview(null, 0, 20);
            assert.strictEqual(res.totalElements, 1);
        });

        it('resolvePendingEligibility sends POST with status and notes', async () => {
            const payload = {
                status: 'ELIGIBLE',
                resolutionReason: 'Manual verification approved'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/referral/interview-rewards/12/resolve'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.status, 'ELIGIBLE');
                assert.strictEqual(body.resolutionReason, 'Manual verification approved');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: { id: 12, status: 'ELIGIBLE', resolutionReason: body.resolutionReason }
                    })
                };
            };

            const res = await ReferralInterviewRewardsApi.resolvePendingEligibility(12, payload);
            assert.strictEqual(res.status, 'ELIGIBLE');
        });
    });

    describe('2. UI Formatting and Status Helpers', () => {

        it('maps eligibility statuses to valid CSS badge classes', () => {
            assert.strictEqual(ReferralInterviewRewardsApp.getBadgeClass('ELIGIBLE'), 'eligible');
            assert.strictEqual(ReferralInterviewRewardsApp.getBadgeClass('INELIGIBLE'), 'ineligible');
            assert.strictEqual(ReferralInterviewRewardsApp.getBadgeClass('REQUIRES_REVIEW'), 'requires-review');
            assert.strictEqual(ReferralInterviewRewardsApp.getBadgeClass('REVOKED'), 'revoked');
            assert.strictEqual(ReferralInterviewRewardsApp.getBadgeClass('UNKNOWN'), '');
        });
    });
});

