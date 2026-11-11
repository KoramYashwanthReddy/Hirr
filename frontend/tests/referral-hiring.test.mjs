import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ReferralHiringApi } from '../app/user/referral-hiring/referral-hiring.api.js';

describe('Module 34 — Verified Hiring, Offer Acceptance & Joining Confirmation Frontend Tests', () => {

    describe('1. API Client Contracts', () => {

        it('verifyHiringOutcome sends POST to /api/v1/referral/hiring/application/{applicationId}/verify', async () => {
            const mockVerification = {
                id: 1,
                referralSubmissionId: 10,
                jobApplicationId: 101,
                status: 'VERIFIED',
                offerId: 55,
                offerVersion: 1
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/hiring/application/101/verify'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.evidenceType, 'OFFER_LETTER_ACCEPTED');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockVerification })
                };
            };

            const res = await ReferralHiringApi.verifyHiringOutcome(101, { evidenceType: 'OFFER_LETTER_ACCEPTED' });
            assert.deepStrictEqual(res, mockVerification);
            assert.strictEqual(res.status, 'VERIFIED');
        });

        it('confirmJoining sends POST to /api/v1/referral/hiring/application/{applicationId}/confirm-joining', async () => {
            const mockJoining = {
                id: 2,
                jobApplicationId: 101,
                actualJoiningDate: '2026-11-01',
                confirmationSource: 'RECRUITER_CONFIRMED',
                status: 'CONFIRMED'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/hiring/application/101/confirm-joining'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.actualJoiningDate, '2026-11-01');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockJoining })
                };
            };

            const res = await ReferralHiringApi.confirmJoining(101, {
                actualJoiningDate: '2026-11-01',
                confirmationSource: 'RECRUITER_CONFIRMED'
            });
            assert.deepStrictEqual(res, mockJoining);
            assert.strictEqual(res.status, 'CONFIRMED');
        });

        it('revokeJoiningConfirmation sends POST to /api/v1/referral/hiring/joining/{confirmationId}/revoke', async () => {
            const mockRevoked = {
                id: 2,
                status: 'REVOKED',
                revocationReason: 'Candidate reneged before start date'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/hiring/joining/2/revoke'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.revocationReason, 'Candidate reneged before start date');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockRevoked })
                };
            };

            const res = await ReferralHiringApi.revokeJoiningConfirmation(2, {
                revocationReason: 'Candidate reneged before start date'
            });
            assert.deepStrictEqual(res, mockRevoked);
            assert.strictEqual(res.status, 'REVOKED');
        });

        it('getDecisionExplanation sends GET to /api/v1/referral/hiring/reward/{id}/explanation', async () => {
            const mockExplanation = {
                eligibilityId: 44,
                milestone: 'OFFER_ACCEPTED',
                status: 'ELIGIBLE',
                rewardAmount: 150.00,
                checklist: [
                    { criterion: 'Authoritative Referral Attribution', passed: true, details: 'Linked' },
                    { criterion: 'Employment Offer Accepted', passed: true, details: 'Accepted' },
                    { criterion: 'Hiring Outcome Verified', passed: true, details: 'Verified' }
                ]
            };

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/referral/hiring/reward/44/explanation'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockExplanation })
                };
            };

            const res = await ReferralHiringApi.getDecisionExplanation(44);
            assert.deepStrictEqual(res, mockExplanation);
            assert.strictEqual(res.checklist.length, 3);
        });

        it('listPendingReview calls admin endpoint with pagination', async () => {
            const mockPage = {
                content: [{ id: 45, status: 'REQUIRES_REVIEW', qualifyingMilestone: 'CANDIDATE_HIRED' }],
                totalElements: 1
            };

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/admin/referral/hiring/pending-review'));
                assert.ok(url.includes('companyId=10'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockPage })
                };
            };

            const res = await ReferralHiringApi.listPendingReview(10, 0, 20);
            assert.deepStrictEqual(res, mockPage);
            assert.strictEqual(res.content.length, 1);
        });

        it('resolvePendingReward sends admin decision', async () => {
            const mockResolved = {
                id: 45,
                status: 'ELIGIBLE',
                rewardAmount: 500.00
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/referral/hiring/reward/45/resolve'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.decision, 'ELIGIBLE');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockResolved })
                };
            };

            const res = await ReferralHiringApi.resolvePendingReward(45, { decision: 'ELIGIBLE', resolutionNotes: 'Verified' });
            assert.deepStrictEqual(res, mockResolved);
            assert.strictEqual(res.status, 'ELIGIBLE');
        });
    });
});

