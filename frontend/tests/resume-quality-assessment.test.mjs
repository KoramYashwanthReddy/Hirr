import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeUploadController } from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 12 — Resume Quality Assessment & Completeness Validation Frontend Test Suite', () => {

    describe('1. Candidate Resume Quality Assessment API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('getResumeQualityAssessment sends GET request and retrieves quality assessment profile', async () => {
            const mockQualityProfile = {
                resumeVersionId: 12,
                documentId: 102,
                candidateId: 7,
                overallScore: 88,
                status: 'COMPLETE',
                statusDisplayName: 'Complete',
                ruleSetVersion: 'v1.0',
                passedRulesCount: 22,
                failedRulesCount: 2,
                skippedRulesCount: 1,
                totalIssuesCount: 2,
                criticalIssuesCount: 0,
                errorIssuesCount: 0,
                warningIssuesCount: 1,
                infoIssuesCount: 1,
                categoryResults: [
                    {
                        category: 'CONTACT_INFORMATION',
                        categoryName: 'Contact Information',
                        status: 'COMPLETE',
                        statusDisplayName: 'Complete',
                        score: 20,
                        maxScore: 20,
                        passedRulesCount: 3,
                        failedRulesCount: 0,
                        skippedRulesCount: 0,
                        issuesCount: 0,
                        summary: 'Name: Jane Doe, Email: jane@example.com'
                    }
                ],
                issues: [
                    {
                        ruleCode: 'EDU_INSTITUTION_MISSING',
                        category: 'EDUCATION',
                        severity: 'WARNING',
                        title: 'Educational institution name missing',
                        message: 'An education entry lacks the university or school name.',
                        recommendation: 'Specify the institution name for every education entry.',
                        affectedSection: 'EDUCATION',
                        userActionable: true
                    }
                ],
                recommendations: [
                    'Specify the institution name for every education entry.'
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/102/quality-assessment');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockQualityProfile
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeQualityAssessment(102);

            assert.strictEqual(result.overallScore, 88);
            assert.strictEqual(result.status, 'COMPLETE');
            assert.strictEqual(result.passedRulesCount, 22);
            assert.strictEqual(result.totalIssuesCount, 2);
            assert.strictEqual(result.categoryResults.length, 1);
            assert.strictEqual(result.categoryResults[0].score, 20);
        });

        it('getResumeVersionQualityAssessment sends GET request for specific version', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/102/versions/3/quality-assessment');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: {
                            resumeVersionId: 15,
                            documentId: 102,
                            overallScore: 92,
                            status: 'COMPLETE'
                        }
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersionQualityAssessment(102, 3);

            assert.strictEqual(result.overallScore, 92);
            assert.strictEqual(result.resumeVersionId, 15);
        });

        it('recalculateResumeQualityAssessment sends POST request and returns recalculated profile', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/102/quality-assessment/recalculate');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: {
                            resumeVersionId: 12,
                            overallScore: 95,
                            status: 'COMPLETE'
                        }
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.recalculateResumeQualityAssessment(102);

            assert.strictEqual(result.overallScore, 95);
        });

        it('handles API error responses gracefully', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 404,
                json: async () => ({
                    message: 'Resume quality assessment not found'
                })
            });

            const api = new ResumeUploadApi('http://localhost:8080');
            await assert.rejects(
                async () => await api.getResumeQualityAssessment(999),
                { message: 'Resume quality assessment not found' }
            );
        });
    });

    describe('2. Quality Assessment Dashboard Rendering (renderExtractedQualityAssessment)', () => {
        let controller;

        beforeEach(() => {
            controller = new ResumeUploadController();
        });

        it('renders empty state when quality data is absent', () => {
            const container = { innerHTML: '' };
            controller.renderExtractedQualityAssessment(null, container);

            assert.ok(container.innerHTML.includes('Quality Assessment Not Yet Run'));
            assert.ok(container.innerHTML.includes('ru-empty-state'));
        });

        it('renders overall score gauge, status badge, and statistical counters correctly', () => {
            const mockData = {
                overallScore: 82,
                status: 'MOSTLY_COMPLETE',
                statusDisplayName: 'Mostly Complete',
                ruleSetVersion: 'v1.0',
                passedRulesCount: 18,
                failedRulesCount: 3,
                skippedRulesCount: 0,
                totalIssuesCount: 3,
                criticalIssuesCount: 0,
                errorIssuesCount: 1,
                warningIssuesCount: 2,
                infoIssuesCount: 0,
                categoryResults: [],
                issues: [],
                recommendations: []
            };

            const container = { innerHTML: '' };
            controller.renderExtractedQualityAssessment(mockData, container);

            assert.ok(container.innerHTML.includes('82'));
            assert.ok(container.innerHTML.includes('/ 100'));
            assert.ok(container.innerHTML.includes('score-medium'));
            assert.ok(container.innerHTML.includes('status-MOSTLY_COMPLETE'));
            assert.ok(container.innerHTML.includes('Mostly Complete'));
            assert.ok(container.innerHTML.includes('Ruleset v1.0'));
            assert.ok(container.innerHTML.includes('18')); // passed
            assert.ok(container.innerHTML.includes('3')); // failed
            assert.ok(container.innerHTML.includes('ru-quality-disclaimer'));
        });

        it('renders score high for >= 85 and score low for < 50', () => {
            const containerHigh = { innerHTML: '' };
            controller.renderExtractedQualityAssessment({ overallScore: 90, status: 'COMPLETE' }, containerHigh);
            assert.ok(containerHigh.innerHTML.includes('score-high'));

            const containerLow = { innerHTML: '' };
            controller.renderExtractedQualityAssessment({ overallScore: 40, status: 'INSUFFICIENT_DATA' }, containerLow);
            assert.ok(containerLow.innerHTML.includes('score-low'));
        });

        it('renders category completeness breakdown cards with progress bars', () => {
            const mockData = {
                overallScore: 78,
                status: 'MOSTLY_COMPLETE',
                categoryResults: [
                    {
                        category: 'CONTACT_INFORMATION',
                        categoryName: 'Contact Information',
                        status: 'COMPLETE',
                        statusDisplayName: 'Complete',
                        score: 20,
                        maxScore: 20,
                        passedRulesCount: 3,
                        failedRulesCount: 0,
                        summary: 'Name: John Smith, Email: john@example.com'
                    },
                    {
                        category: 'EMPLOYMENT_HISTORY',
                        categoryName: 'Employment History',
                        status: 'PARTIALLY_COMPLETE',
                        statusDisplayName: 'Partially Complete',
                        score: 20,
                        maxScore: 30,
                        passedRulesCount: 3,
                        failedRulesCount: 2,
                        summary: '2 roles evaluated'
                    }
                ],
                issues: [],
                recommendations: []
            };

            const container = { innerHTML: '' };
            controller.renderExtractedQualityAssessment(mockData, container);

            assert.ok(container.innerHTML.includes('Category Completeness Breakdown (2)'));
            assert.ok(container.innerHTML.includes('Contact Information'));
            assert.ok(container.innerHTML.includes('cat-COMPLETE'));
            assert.ok(container.innerHTML.includes('20 / 20'));
            assert.ok(container.innerHTML.includes('Employment History'));
            assert.ok(container.innerHTML.includes('cat-PARTIALLY_COMPLETE'));
            assert.ok(container.innerHTML.includes('20 / 30'));
            assert.ok(container.innerHTML.includes('ru-quality-category-progress-bar'));
        });

        it('renders actionable recommendations list', () => {
            const mockData = {
                overallScore: 65,
                status: 'NEEDS_REVIEW',
                recommendations: [
                    'Include start and end dates for every employment entry.',
                    'Add at least 3 canonical skills relevant to your target industry.'
                ]
            };

            const container = { innerHTML: '' };
            controller.renderExtractedQualityAssessment(mockData, container);

            assert.ok(container.innerHTML.includes('Actionable Recommendations (2)'));
            assert.ok(container.innerHTML.includes('Include start and end dates for every employment entry.'));
            assert.ok(container.innerHTML.includes('Add at least 3 canonical skills relevant to your target industry.'));
        });

        it('renders quality issues cards with severity classes and recommendations', () => {
            const mockData = {
                overallScore: 45,
                status: 'INSUFFICIENT_DATA',
                issues: [
                    {
                        ruleCode: 'CONT_NAME_MISSING',
                        category: 'CONTACT_INFORMATION',
                        severity: 'CRITICAL',
                        title: 'Candidate full name is missing',
                        message: 'No candidate name could be detected in header.',
                        recommendation: 'Place candidate full name prominently at top of resume.',
                        affectedSection: 'CONTACT'
                    },
                    {
                        ruleCode: 'EXP_DATES_MISSING',
                        category: 'EMPLOYMENT_HISTORY',
                        severity: 'WARNING',
                        title: 'Employment entry missing dates',
                        message: 'Role at Acme Corp does not have dates.',
                        recommendation: 'Add start and end dates.',
                        affectedSection: 'EXPERIENCE'
                    }
                ]
            };

            const container = { innerHTML: '' };
            controller.renderExtractedQualityAssessment(mockData, container);

            assert.ok(container.innerHTML.includes('Detected Issues & Anomalies (2)'));
            assert.ok(container.innerHTML.includes('sev-CRITICAL'));
            assert.ok(container.innerHTML.includes('Candidate full name is missing'));
            assert.ok(container.innerHTML.includes('sev-WARNING'));
            assert.ok(container.innerHTML.includes('Employment entry missing dates'));
            assert.ok(container.innerHTML.includes('Place candidate full name prominently at top of resume.'));
        });

        it('safely escapes HTML in user data to prevent XSS attacks', () => {
            const maliciousData = {
                overallScore: 70,
                status: 'NEEDS_REVIEW',
                statusDisplayName: '<script>alert("status")</script>',
                ruleSetVersion: '<script>alert("ver")</script>',
                categoryResults: [
                    {
                        categoryName: '<img src=x onerror=alert("cat")>',
                        status: 'COMPLETE',
                        summary: '<script>alert("summary")</script>',
                        score: 10,
                        maxScore: 10
                    }
                ],
                recommendations: [
                    '<svg onload=alert("rec")>'
                ],
                issues: [
                    {
                        title: '<script>alert("title")</script>',
                        severity: 'ERROR',
                        message: '<script>alert("msg")</script>',
                        recommendation: '<script>alert("rec")</script>'
                    }
                ]
            };

            const container = { innerHTML: '' };
            controller.renderExtractedQualityAssessment(maliciousData, container);

            assert.strictEqual(container.innerHTML.includes('<script>'), false);
            assert.strictEqual(container.innerHTML.includes('<img src=x onerror'), false);
            assert.strictEqual(container.innerHTML.includes('<svg onload='), false);
            assert.ok(container.innerHTML.includes('&lt;script&gt;'));
        });
    });
});

