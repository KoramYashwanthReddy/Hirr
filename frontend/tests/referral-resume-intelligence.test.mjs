import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import ReferralResumeApi from '../app/user/referral-resume/referral-resume.api.js';

describe('Module 28 — Existing Resume Intelligence Engine Integration Frontend Test Suite', () => {

    let originalFetch;

    beforeEach(() => {
        originalFetch = globalThis.fetch;
    });

    describe('1. ReferralResumeApi Client Contracts', () => {

        it('getStatus sends GET request to /status/{submissionId}', async () => {
            const mockStatus = {
                submissionId: 10,
                candidateUserId: 42,
                companyId: 5,
                documentId: 101,
                resumeVersion: 2,
                status: 'COMPLETED',
                progressPercentage: 100,
                currentStage: 'COMPLETED',
                canonicalSkillsCount: 14,
                qualityScore: 88.5,
                canRetry: false
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/resume-intelligence/status/10'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockStatus })
                };
            };

            const result = await ReferralResumeApi.getStatus(10);
            assert.deepStrictEqual(result, mockStatus);
            assert.strictEqual(result.status, 'COMPLETED');
            assert.strictEqual(result.canonicalSkillsCount, 14);
        });

        it('getProfile sends GET request to /profile/{submissionId}', async () => {
            const mockProfile = {
                submissionId: 10,
                candidateUserId: 42,
                fullName: 'Alex Rivera',
                email: 'alex.rivera@example.com',
                phone: '+1 555-0199',
                location: 'San Francisco, CA',
                qualityScore: 92.0,
                workExperiences: [{ company: 'Acme Corp', title: 'Senior Engineer' }],
                skills: [{ name: 'Java', category: 'LANGUAGE' }]
            };

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/referral/resume-intelligence/profile/10'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockProfile })
                };
            };

            const result = await ReferralResumeApi.getProfile(10);
            assert.strictEqual(result.fullName, 'Alex Rivera');
            assert.strictEqual(result.skills.length, 1);
            assert.strictEqual(result.skills[0].name, 'Java');
        });

        it('getSkills sends GET request to /skills/{submissionId}', async () => {
            const mockSkills = [
                { canonicalId: 'skill_java', name: 'Java', category: 'LANGUAGE', confidenceScore: 1.0 },
                { canonicalId: 'skill_spring_boot', name: 'Spring Boot', category: 'FRAMEWORK', confidenceScore: 0.95 }
            ];

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/referral/resume-intelligence/skills/10'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockSkills })
                };
            };

            const result = await ReferralResumeApi.getSkills(10);
            assert.strictEqual(result.length, 2);
            assert.strictEqual(result[0].canonicalId, 'skill_java');
            assert.strictEqual(result[1].category, 'FRAMEWORK');
        });

        it('reprocess sends POST request with reason to /reprocess/{submissionId}', async () => {
            let capturedBody;

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/resume-intelligence/reprocess/10'));
                assert.strictEqual(options.method, 'POST');
                capturedBody = JSON.parse(options.body);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: { submissionId: 10, status: 'RETRY_PENDING', canRetry: false }
                    })
                };
            };

            const result = await ReferralResumeApi.reprocess(10, 'Recruiter requested refresh');
            assert.strictEqual(capturedBody.reason, 'Recruiter requested refresh');
            assert.strictEqual(result.status, 'RETRY_PENDING');
        });

        it('linkResume sends POST request to /link', async () => {
            let capturedBody;

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/resume-intelligence/link'));
                assert.strictEqual(options.method, 'POST');
                capturedBody = JSON.parse(options.body);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: { submissionId: 10, documentId: 105, resumeVersion: 3, status: 'PENDING' }
                    })
                };
            };

            const result = await ReferralResumeApi.linkResume(10, 105, 3);
            assert.strictEqual(capturedBody.submissionId, 10);
            assert.strictEqual(capturedBody.documentId, 105);
            assert.strictEqual(capturedBody.version, 3);
            assert.strictEqual(result.resumeVersion, 3);
        });

        it('getCandidateResumes sends GET request to /candidate/resumes', async () => {
            const mockList = [
                { documentId: 101, resumeVersion: 1, status: 'COMPLETED' },
                { documentId: 102, resumeVersion: 2, status: 'PROCESSING' }
            ];

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/referral/resume-intelligence/candidate/resumes'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockList })
                };
            };

            const result = await ReferralResumeApi.getCandidateResumes();
            assert.strictEqual(result.length, 2);
            assert.strictEqual(result[0].status, 'COMPLETED');
            assert.strictEqual(result[1].status, 'PROCESSING');
        });

        it('handles server error responses gracefully', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 403,
                statusText: 'Forbidden',
                json: async () => ({ message: 'Cross-tenant access forbidden' })
            });

            await assert.rejects(
                async () => await ReferralResumeApi.getStatus(999),
                /Cross-tenant access forbidden/
            );
        });
    });
});

