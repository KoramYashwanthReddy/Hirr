import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { ReferralConsentEvidenceApi } from '../app/user/referral-consent-evidence/referral-consent-evidence.api.js';

describe('Module 36 — Candidate Consent, Referral Disclosure & Verification Evidence Frontend Tests', () => {

    describe('1. API Client Contracts', () => {

        it('captureConsent sends POST to /api/v1/referral/consent/capture', async () => {
            const mockConsent = {
                id: 1,
                candidateUserId: 50,
                jobApplicationId: 101,
                consentPurpose: 'RECRUITMENT_APPLICATION',
                consentStatus: 'GRANTED',
                policyVersion: 'v1'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/consent/capture'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.consentPurpose, 'RECRUITMENT_APPLICATION');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockConsent })
                };
            };

            const res = await ReferralConsentEvidenceApi.captureConsent({
                consentPurpose: 'RECRUITMENT_APPLICATION',
                applicationId: 101,
                policyVersion: 'v1'
            });
            assert.deepStrictEqual(res, mockConsent);
            assert.strictEqual(res.consentStatus, 'GRANTED');
        });

        it('withdrawConsent sends POST to /api/v1/referral/consent/{consentId}/withdraw', async () => {
            const mockConsent = {
                id: 1,
                candidateUserId: 50,
                consentPurpose: 'RECRUITMENT_APPLICATION',
                consentStatus: 'WITHDRAWN',
                withdrawalReason: 'Candidate requested erasure'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/consent/1/withdraw'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.withdrawalReason, 'Candidate requested erasure');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockConsent })
                };
            };

            const res = await ReferralConsentEvidenceApi.withdrawConsent(1, {
                withdrawalReason: 'Candidate requested erasure'
            });
            assert.strictEqual(res.consentStatus, 'WITHDRAWN');
        });

        it('acknowledgeDisclosure sends POST to /api/v1/referral/consent/disclosure/acknowledge', async () => {
            const mockDisclosure = {
                id: 10,
                jobApplicationId: 101,
                referralSubmissionId: 5,
                disclosureStatus: 'ACKNOWLEDGED'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/consent/disclosure/acknowledge'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.jobApplicationId, 101);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockDisclosure })
                };
            };

            const res = await ReferralConsentEvidenceApi.acknowledgeDisclosure({
                jobApplicationId: 101,
                referralSubmissionId: 5
            });
            assert.strictEqual(res.disclosureStatus, 'ACKNOWLEDGED');
        });

        it('submitEvidence sends POST to /api/v1/referral/evidence/submit', async () => {
            const mockEvidence = {
                id: 20,
                jobApplicationId: 101,
                evidenceCategory: 'OFFER_LETTER',
                fileName: 'offer_signed.pdf',
                verificationStatus: 'PENDING_REVIEW'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/evidence/submit'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.evidenceCategory, 'OFFER_LETTER');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockEvidence })
                };
            };

            const res = await ReferralConsentEvidenceApi.submitEvidence({
                jobApplicationId: 101,
                evidenceCategory: 'OFFER_LETTER',
                fileName: 'offer_signed.pdf',
                contentType: 'application/pdf',
                fileSizeBytes: 102400,
                documentReference: 'vault://docs/101.pdf'
            });
            assert.strictEqual(res.verificationStatus, 'PENDING_REVIEW');
        });

        it('reviewEvidence sends POST to /api/v1/referral/evidence/{evidenceId}/review', async () => {
            const mockReview = {
                id: 20,
                verificationStatus: 'ACCEPTED',
                reviewDecisionNotes: 'Verified against HRIS'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/evidence/20/review'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.decision, 'ACCEPTED');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockReview })
                };
            };

            const res = await ReferralConsentEvidenceApi.reviewEvidence(20, {
                decision: 'ACCEPTED',
                reviewNotes: 'Verified against HRIS'
            });
            assert.strictEqual(res.verificationStatus, 'ACCEPTED');
        });

        it('getComplianceSummary sends GET to /api/v1/referral/evidence/application/{applicationId}/compliance-summary', async () => {
            const mockSummary = {
                jobApplicationId: 101,
                isReferredApplication: true,
                recruitmentApplicationConsentActive: true,
                referralAttributionConsentActive: true,
                consentCompliant: true,
                referralDisclosureAcknowledged: true,
                disclosureCompliant: true,
                acceptedEvidenceCount: 1,
                evidenceCompliant: true,
                overallCompliant: true,
                complianceIssues: []
            };

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/referral/evidence/application/101/compliance-summary'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockSummary })
                };
            };

            const res = await ReferralConsentEvidenceApi.getComplianceSummary(101);
            assert.strictEqual(res.overallCompliant, true);
            assert.strictEqual(res.complianceIssues.length, 0);
        });

        it('listPendingReview sends GET to /api/v1/admin/referral/evidence/pending-review', async () => {
            const mockPage = {
                content: [{ id: 20, fileName: 'offer.pdf' }],
                totalElements: 1
            };

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/admin/referral/evidence/pending-review'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockPage })
                };
            };

            const res = await ReferralConsentEvidenceApi.listPendingReview(0, 10);
            assert.strictEqual(res.content.length, 1);
        });

        it('throws appropriate error when backend responds with non-ok status', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 403,
                statusText: 'Forbidden',
                json: async () => ({ message: 'Cross-tenant access prohibited' })
            });

            await assert.rejects(
                async () => await ReferralConsentEvidenceApi.getComplianceSummary(101),
                /Cross-tenant access prohibited/
            );
        });
    });
});

