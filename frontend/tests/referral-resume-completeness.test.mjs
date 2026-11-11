import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import ReferralResumeCompletenessApi from '../app/user/referral-resume-completeness/referral-resume-completeness.api.js';
import ReferralResumeCompletenessUI from '../app/user/referral-resume-completeness/referral-resume-completeness.js';

describe('Module 29 — Resume Completeness Validation & Referral Eligibility Gate Frontend Test Suite', () => {

    let originalFetch;

    beforeEach(() => {
        originalFetch = globalThis.fetch;
    });

    describe('1. ReferralResumeCompletenessApi Client Contracts', () => {

        it('evaluate sends POST request to /evaluate', async () => {
            const mockRequest = { candidateUserId: 3, documentId: 101, companyId: 5 };
            const mockResponse = {
                validationReference: 'VAL-123',
                completenessStatus: 'COMPLETE',
                eligibilityStatus: 'ELIGIBLE'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/resume-completeness/evaluate'));
                assert.strictEqual(options.method, 'POST');
                assert.deepStrictEqual(JSON.parse(options.body), mockRequest);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockResponse })
                };
            };

            const result = await ReferralResumeCompletenessApi.evaluate(mockRequest);
            assert.deepStrictEqual(result, mockResponse);
        });

        it('evaluateSubmission sends POST with triggerSource query param', async () => {
            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/resume-completeness/submissions/10/evaluate?triggerSource=CANDIDATE_RECHECK'));
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: { validationReference: 'VAL-SUB-10' } })
                };
            };

            const result = await ReferralResumeCompletenessApi.evaluateSubmission(10, 'CANDIDATE_RECHECK');
            assert.strictEqual(result.validationReference, 'VAL-SUB-10');
        });

        it('getCurrentValidation sends GET request', async () => {
            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/referral/resume-completeness/submissions/10/current'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: { completenessStatus: 'COMPLETE' } })
                };
            };

            const result = await ReferralResumeCompletenessApi.getCurrentValidation(10);
            assert.strictEqual(result.completenessStatus, 'COMPLETE');
        });

        it('getRemediation sends GET request and retrieves remediation model', async () => {
            const mockRemediation = {
                referralSubmissionId: 10,
                completenessStatus: 'INCOMPLETE',
                eligibilityStatus: 'INELIGIBLE',
                canSubmitReferral: false,
                summaryMessage: 'Missing 1 required field',
                blockingIssues: [
                    { ruleCode: 'SKILLS_REQUIRED', ruleName: 'Skills', guidance: 'Add 1 skill' }
                ]
            };

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/referral/resume-completeness/submissions/10/remediation'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockRemediation })
                };
            };

            const result = await ReferralResumeCompletenessApi.getRemediation(10);
            assert.strictEqual(result.canSubmitReferral, false);
            assert.strictEqual(result.blockingIssues.length, 1);
        });

        it('getEffectivePolicy constructs proper hierarchical query params', async () => {
            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/admin/referral-resume-completeness-policies/effective?companyId=10&jobId=20&campaignId=30'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: { policyCode: 'POLICY_JOB_20' } })
                };
            };

            const result = await ReferralResumeCompletenessApi.getEffectivePolicy(10, 20, 30);
            assert.strictEqual(result.policyCode, 'POLICY_JOB_20');
        });
    });

    describe('2. ReferralResumeCompletenessUI Rendering & Gate Verification', () => {

        it('renders status badges with appropriate CSS classes', () => {
            const validationComplete = { completenessStatus: 'COMPLETE', eligibilityStatus: 'ELIGIBLE' };
            const html = ReferralResumeCompletenessUI.renderCompletenessBadge(validationComplete);
            assert.ok(html.includes('status-badge-complete'));
            assert.ok(html.includes('status-badge-eligible'));
            assert.ok(html.includes('COMPLETE'));
            assert.ok(html.includes('ELIGIBLE'));
        });

        it('renders remediation banner blocking submission when ineligible', () => {
            const remediation = {
                canSubmitReferral: false,
                completenessStatus: 'INCOMPLETE',
                summaryMessage: 'Resume missing required fields',
                blockingIssues: [
                    { ruleName: 'Candidate Name', guidance: 'Please provide full name' }
                ],
                warnings: [
                    { ruleName: 'Phone Number', guidance: 'Add phone for faster recruiter reach' }
                ]
            };

            const bannerHtml = ReferralResumeCompletenessUI.renderRemediationBanner(remediation);
            assert.ok(bannerHtml.includes('banner-warning'));
            assert.ok(bannerHtml.includes('disabled'));
            assert.ok(bannerHtml.includes('Required to Submit (1)'));
            assert.ok(bannerHtml.includes('Candidate Name'));
            assert.ok(bannerHtml.includes('Recommended Improvements (1)'));
        });

        it('renders remediation banner enabling submission when eligible', () => {
            const remediation = {
                canSubmitReferral: true,
                completenessStatus: 'COMPLETE',
                summaryMessage: 'All criteria satisfied',
                blockingIssues: [],
                warnings: []
            };

            const bannerHtml = ReferralResumeCompletenessUI.renderRemediationBanner(remediation);
            assert.ok(bannerHtml.includes('banner-success'));
            assert.ok(!bannerHtml.includes('disabled'));
            assert.ok(bannerHtml.includes('Submit Referral Now'));
        });

        it('renders rule checklist with severity and outcome pills', () => {
            const ruleResults = [
                {
                    ruleCode: 'RESUME_UPLOADED',
                    ruleName: 'Resume Uploaded',
                    severity: 'BLOCKING',
                    outcome: 'PASS',
                    expectedCondition: 'File attached',
                    actualValue: 'Document #101'
                },
                {
                    ruleCode: 'SKILLS_REQUIRED',
                    ruleName: 'Canonical Skills',
                    severity: 'BLOCKING',
                    outcome: 'FAIL',
                    expectedCondition: '>= 1 skill',
                    actualValue: '0 skills'
                }
            ];

            const checklistHtml = ReferralResumeCompletenessUI.renderRuleChecklist(ruleResults);
            assert.ok(checklistHtml.includes('outcome-pass'));
            assert.ok(checklistHtml.includes('outcome-fail'));
            assert.ok(checklistHtml.includes('Resume Uploaded'));
            assert.ok(checklistHtml.includes('Document #101'));
            assert.ok(checklistHtml.includes('Canonical Skills'));
        });

        it('renders policy provenance metadata with version and validation reference', () => {
            const validation = {
                policyName: 'Acme Custom Completeness Policy',
                policyVersion: 2,
                validationReference: 'VAL-987654321',
                evaluatedAt: '2026-11-07T12:00:00Z',
                isStale: true
            };

            const provHtml = ReferralResumeCompletenessUI.renderPolicyProvenance(validation);
            assert.ok(provHtml.includes('Acme Custom Completeness Policy (v2)'));
            assert.ok(provHtml.includes('VAL-987654321'));
            assert.ok(provHtml.includes('STALE'));
        });
    });
});

