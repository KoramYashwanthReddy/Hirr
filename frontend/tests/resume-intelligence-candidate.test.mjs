import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeIntelligenceApi } from '../app/user/resume-intelligence/resume-intelligence.api.js';
import { ResumeIntelligenceController } from '../app/user/resume-intelligence/resume-intelligence.js';

describe('Module 19 — Candidate Resume Intelligence UI & Profile Review Experience Frontend Tests', () => {

    describe('1. ResumeIntelligenceApi Client Tests', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        afterEach(() => {
            globalThis.fetch = originalFetch;
        });

        it('getDashboard sends GET request to /api/v1/candidates/me/resume-intelligence/dashboard', async () => {
            const mockDashboard = {
                totalResumes: 3,
                completedResumes: 2,
                inReviewResumes: 1,
                processingResumes: 0,
                resumes: [
                    { documentId: 101, filename: 'resume.pdf', orchestrationStatus: 'COMPLETED', isPrimary: true }
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resume-intelligence/dashboard');
                assert.strictEqual(options.method, 'GET');
                assert.strictEqual(options.headers.Accept, 'application/json');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: mockDashboard
                    })
                };
            };

            const result = await ResumeIntelligenceApi.getDashboard();
            assert.strictEqual(result.totalResumes, 3);
            assert.strictEqual(result.completedResumes, 2);
            assert.strictEqual(result.resumes.length, 1);
            assert.strictEqual(result.resumes[0].filename, 'resume.pdf');
        });

        it('getResumeDetail sends GET request to /resumes/{documentId}', async () => {
            const mockDetail = {
                documentId: 101,
                filename: 'resume.pdf',
                orchestrationStatus: 'COMPLETED',
                qualityAssessment: { overallScore: 88.0, grade: 'B', completenessScore: 92.0 },
                skills: [{ canonicalName: 'Java', category: 'Backend', confidenceScore: 0.95 }]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resume-intelligence/resumes/101');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: mockDetail
                    })
                };
            };

            const result = await ResumeIntelligenceApi.getResumeDetail(101);
            assert.strictEqual(result.documentId, 101);
            assert.strictEqual(result.qualityAssessment.overallScore, 88.0);
            assert.strictEqual(result.skills[0].canonicalName, 'Java');
        });

        it('retryProcessing sends POST request to /resumes/{documentId}/retry', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resume-intelligence/resumes/101/retry');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: { success: true }
                    })
                };
            };

            const result = await ResumeIntelligenceApi.retryProcessing(101);
            assert.strictEqual(result.success, true);
        });

        it('createOrGetStaging sends POST request to /resumes/{documentId}/stages/create', async () => {
            const mockStaging = {
                stagingId: 55,
                documentId: 101,
                status: 'PENDING_REVIEW'
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resume-intelligence/resumes/101/stages/create');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: mockStaging
                    })
                };
            };

            const result = await ResumeIntelligenceApi.createOrGetStaging(101);
            assert.strictEqual(result.stagingId, 55);
            assert.strictEqual(result.status, 'PENDING_REVIEW');
        });

        it('saveDraft sends PUT request to /staging/{stagingId}/draft with payload', async () => {
            const payload = { fullName: 'Jane Doe', email: 'jane@example.com' };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resume-intelligence/staging/55/draft');
                assert.strictEqual(options.method, 'PUT');
                assert.strictEqual(options.body, JSON.stringify(payload));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: { stagingId: 55, fullName: 'Jane Doe', status: 'DRAFT' }
                    })
                };
            };

            const result = await ResumeIntelligenceApi.saveDraft(55, payload);
            assert.strictEqual(result.fullName, 'Jane Doe');
            assert.strictEqual(result.status, 'DRAFT');
        });

        it('approveReview sends POST request to /staging/{stagingId}/approve with payload', async () => {
            const payload = { notes: 'Self approved by candidate' };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resume-intelligence/staging/55/approve');
                assert.strictEqual(options.method, 'POST');
                assert.strictEqual(options.body, JSON.stringify(payload));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: { stagingId: 55, status: 'APPROVED' }
                    })
                };
            };

            const result = await ResumeIntelligenceApi.approveReview(55, payload);
            assert.strictEqual(result.status, 'APPROVED');
        });

        it('uploadResume sends multipart POST request to /api/v1/candidates/me/resumes', async () => {
            const dummyFormData = { dummy: true };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resumes');
                assert.strictEqual(options.method, 'POST');
                assert.strictEqual(options.body, dummyFormData);
                return {
                    ok: true,
                    status: 201,
                    json: async () => ({
                        data: { documentId: 105, filename: 'new_cv.pdf' }
                    })
                };
            };

            const result = await ResumeIntelligenceApi.uploadResume(dummyFormData);
            assert.strictEqual(result.documentId, 105);
        });

        it('API throws descriptive error on HTTP failure response', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 403,
                statusText: 'Forbidden',
                json: async () => ({ message: 'User does not own requested document' })
            });

            await assert.rejects(
                async () => await ResumeIntelligenceApi.getResumeDetail(999),
                /User does not own requested document/
            );
        });
    });

    describe('2. ResumeIntelligenceController UI & Utility Tests', () => {

        it('getStatusBadgeClass returns correct CSS classes for each status', () => {
            assert.strictEqual(ResumeIntelligenceController.getStatusBadgeClass('COMPLETED'), 'badge-success');
            assert.strictEqual(ResumeIntelligenceController.getStatusBadgeClass('APPROVED'), 'badge-success');
            assert.strictEqual(ResumeIntelligenceController.getStatusBadgeClass('PENDING'), 'badge-warning');
            assert.strictEqual(ResumeIntelligenceController.getStatusBadgeClass('PROCESSING'), 'badge-warning');
            assert.strictEqual(ResumeIntelligenceController.getStatusBadgeClass('PENDING_REVIEW'), 'badge-warning');
            assert.strictEqual(ResumeIntelligenceController.getStatusBadgeClass('FAILED'), 'badge-danger');
            assert.strictEqual(ResumeIntelligenceController.getStatusBadgeClass('REJECTED'), 'badge-danger');
            assert.strictEqual(ResumeIntelligenceController.getStatusBadgeClass(null), 'badge-neutral');
        });

        it('formatFileSize correctly formats bytes into KB and MB', () => {
            assert.strictEqual(ResumeIntelligenceController.formatFileSize(0), '0 KB');
            assert.strictEqual(ResumeIntelligenceController.formatFileSize(1024), '1.0 KB');
            assert.strictEqual(ResumeIntelligenceController.formatFileSize(204800), '200.0 KB');
            assert.strictEqual(ResumeIntelligenceController.formatFileSize(1572864), '1.5 MB');
            assert.strictEqual(ResumeIntelligenceController.formatFileSize(null), '0 KB');
        });

        it('formatDate formats valid timestamps and falls back gracefully', () => {
            const timestamp = '2026-11-06T10:30:00Z';
            const formatted = ResumeIntelligenceController.formatDate(timestamp);
            assert.ok(formatted.includes('2026'));
            assert.strictEqual(ResumeIntelligenceController.formatDate(null), '-');
            assert.strictEqual(ResumeIntelligenceController.formatDate(''), '-');
        });

        it('escapeHtml protects against XSS character injection', () => {
            const raw = '<img src=x onerror=alert(1)> & "quotes" \'test\'';
            const escaped = ResumeIntelligenceController.escapeHtml(raw);
            assert.strictEqual(escaped, '&lt;img src=x onerror=alert(1)&gt; &amp; &quot;quotes&quot; &#39;test&#39;');
            assert.strictEqual(ResumeIntelligenceController.escapeHtml(null), '');
            assert.strictEqual(ResumeIntelligenceController.escapeHtml(''), '');
        });

        it('polling controls set and clear intervals safely', () => {
            ResumeIntelligenceController.stopPolling();
            assert.strictEqual(ResumeIntelligenceController.state.pollingInterval, null);

            ResumeIntelligenceController.startPolling();
            assert.ok(ResumeIntelligenceController.state.pollingInterval !== null);

            ResumeIntelligenceController.stopPolling();
            assert.strictEqual(ResumeIntelligenceController.state.pollingInterval, null);
        });
    });
});

