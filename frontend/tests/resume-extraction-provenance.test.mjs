import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeUploadController } from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 13 — Extraction Evidence, Confidence & Data Provenance Frontend Test Suite', () => {

    describe('1. Candidate Resume Provenance API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('getResumeExtractionProvenance sends GET request and retrieves provenance profile', async () => {
            const mockProvenance = {
                resumeVersionId: 13,
                documentId: 201,
                candidateId: 5,
                status: 'COMPLETED',
                methodologyVersion: 'v1.0',
                totalFieldsCount: 15,
                fieldsWithEvidenceCount: 14,
                highConfidenceCount: 12,
                moderateConfidenceCount: 2,
                lowConfidenceCount: 0,
                unassessedCount: 1,
                requiresReviewCount: 1,
                coveragePercentage: 93.33,
                averageConfidenceScore: 89.5,
                fieldRecords: [
                    {
                        recordId: 'prov_contact_email',
                        entityType: 'CONTACT_INFO',
                        fieldName: 'primaryEmail',
                        sourceSnippet: 'Contact: jane.doe@example.com | (555) 123-4567',
                        startOffset: 9,
                        endOffset: 29,
                        pageNumber: 1,
                        lineIndex: 2,
                        sectionIdentifier: 'CONTACT',
                        extractionRuleId: 'CONTACT_EMAIL_REGEX',
                        originalValue: 'jane.doe@example.com',
                        normalizedValue: 'jane.doe@example.com',
                        canonicalValue: 'jane.doe@example.com',
                        transformationType: 'TEXT_NORMALIZATION',
                        evidenceStatus: 'AVAILABLE',
                        confidenceScore: 95,
                        confidenceLabel: 'HIGH',
                        requiresReview: false,
                        warnings: []
                    }
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/201/provenance');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        message: 'Extraction provenance retrieved successfully',
                        data: mockProvenance
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeExtractionProvenance(201);
            assert.strictEqual(result.documentId, 201);
            assert.strictEqual(result.coveragePercentage, 93.33);
            assert.strictEqual(result.averageConfidenceScore, 89.5);
            assert.strictEqual(result.fieldRecords.length, 1);
            assert.strictEqual(result.fieldRecords[0].fieldName, 'primaryEmail');

            globalThis.fetch = originalFetch;
        });

        it('getResumeVersionExtractionProvenance sends GET request for specific version', async () => {
            const mockProvenance = {
                resumeVersionId: 44,
                documentId: 201,
                coveragePercentage: 100.0,
                averageConfidenceScore: 92.0
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/201/versions/2/provenance');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: mockProvenance
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersionExtractionProvenance(201, 2);
            assert.strictEqual(result.resumeVersionId, 44);
            assert.strictEqual(result.coveragePercentage, 100.0);

            globalThis.fetch = originalFetch;
        });

        it('recalculateResumeExtractionProvenance sends POST request and returns recalculated profile', async () => {
            const mockProvenance = {
                resumeVersionId: 13,
                documentId: 201,
                status: 'COMPLETED',
                coveragePercentage: 96.0,
                averageConfidenceScore: 91.0
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/201/provenance/recalculate');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: mockProvenance
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.recalculateResumeExtractionProvenance(201);
            assert.strictEqual(result.coveragePercentage, 96.0);

            globalThis.fetch = originalFetch;
        });

        it('handles API error responses gracefully', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 404,
                json: async () => ({ message: 'Resume not found with id: 999' })
            });

            const api = new ResumeUploadApi('http://localhost:8080');
            await assert.rejects(
                async () => await api.getResumeExtractionProvenance(999),
                /Resume not found with id: 999/
            );

            globalThis.fetch = originalFetch;
        });
    });

    describe('2. Provenance Dashboard Rendering (renderExtractedProvenance)', () => {
        let controller;

        beforeEach(() => {
            controller = new ResumeUploadController(new ResumeUploadApi('http://localhost:8080'));
        });

        it('renders empty state when provenance data is absent', () => {
            const container = { innerHTML: '' };
            controller.renderExtractedProvenance(null, container);

            assert.ok(container.innerHTML.includes('ru-empty-state'));
            assert.ok(container.innerHTML.includes('Extraction Provenance Not Yet Traced'));
            assert.ok(container.innerHTML.includes('Trace Provenance'));
        });

        it('renders score circle, confidence label, and statistical metric pills correctly', () => {
            const mockData = {
                resumeVersionId: 10,
                status: 'COMPLETED',
                coveragePercentage: 88.5,
                averageConfidenceScore: 84.2,
                totalFieldsCount: 20,
                fieldsWithEvidenceCount: 18,
                highConfidenceCount: 15,
                moderateConfidenceCount: 3,
                lowConfidenceCount: 1,
                unassessedCount: 1,
                requiresReviewCount: 2,
                fieldRecords: []
            };

            const container = { innerHTML: '', querySelectorAll: () => [] };
            controller.renderExtractedProvenance(mockData, container);

            assert.ok(container.innerHTML.includes('84%'));
            assert.ok(container.innerHTML.includes('HIGH'));
            assert.ok(container.innerHTML.includes('conf-high'));
            assert.ok(container.innerHTML.includes('88.5%'));
            assert.ok(container.innerHTML.includes('18/20'));
            assert.ok(container.innerHTML.includes('Needs Review'));
        });

        it('renders field provenance cards with value flow, location info, and badges', () => {
            const mockData = {
                coveragePercentage: 100.0,
                averageConfidenceScore: 92.0,
                totalFieldsCount: 2,
                fieldsWithEvidenceCount: 2,
                highConfidenceCount: 2,
                requiresReviewCount: 0,
                fieldRecords: [
                    {
                        recordId: 'prov_contact_fullName',
                        entityType: 'CONTACT_INFO',
                        fieldName: 'fullName',
                        sourceSnippet: 'Jane Elizabeth Doe\nSenior Cloud Engineer',
                        startOffset: 0,
                        endOffset: 18,
                        pageNumber: 1,
                        lineIndex: 1,
                        sectionIdentifier: 'CONTACT',
                        extractionRuleId: 'CONTACT_FULLNAME_EXTRACTION',
                        originalValue: 'Jane Elizabeth Doe',
                        normalizedValue: 'Jane Elizabeth Doe',
                        canonicalValue: 'Jane Elizabeth Doe',
                        transformationType: 'TEXT_NORMALIZATION',
                        evidenceStatus: 'AVAILABLE',
                        confidenceScore: 95,
                        confidenceLabel: 'HIGH',
                        requiresReview: false,
                        warnings: []
                    },
                    {
                        recordId: 'prov_skill_1_Java',
                        entityType: 'SKILL',
                        fieldName: 'canonicalSkill',
                        sourceSnippet: 'Core Technologies: Java 21, Spring Boot, PostgreSQL',
                        startOffset: 19,
                        endOffset: 23,
                        pageNumber: 1,
                        lineIndex: 12,
                        sectionIdentifier: 'SKILLS',
                        extractionRuleId: 'SKILL_TAXONOMY_EXACT',
                        originalValue: 'Java',
                        normalizedValue: 'java',
                        canonicalValue: 'Java',
                        transformationType: 'EXACT_EXTRACTION',
                        evidenceStatus: 'AVAILABLE',
                        confidenceScore: 98,
                        confidenceLabel: 'HIGH',
                        requiresReview: false,
                        warnings: []
                    }
                ]
            };

            const container = { innerHTML: '', querySelectorAll: () => [] };
            controller.renderExtractedProvenance(mockData, container);

            assert.ok(container.innerHTML.includes('fullName'));
            assert.ok(container.innerHTML.includes('CONTACT_INFO'));
            assert.ok(container.innerHTML.includes('Jane Elizabeth Doe'));
            assert.ok(container.innerHTML.includes('TEXT_NORMALIZATION'));
            assert.ok(container.innerHTML.includes('95% HIGH'));
            assert.ok(container.innerHTML.includes('Page: <strong>1</strong>'));
            assert.ok(container.innerHTML.includes('Section: <strong>CONTACT</strong>'));
            assert.ok(container.innerHTML.includes('Offsets: <strong>[0, 18)</strong>'));

            assert.ok(container.innerHTML.includes('canonicalSkill'));
            assert.ok(container.innerHTML.includes('SKILL'));
            assert.ok(container.innerHTML.includes('SKILL_TAXONOMY_EXACT'));
            assert.ok(container.innerHTML.includes('98% HIGH'));
        });

        it('renders warning callout and sets needs-review class when flagged', () => {
            const mockData = {
                coveragePercentage: 50.0,
                averageConfidenceScore: 45.0,
                totalFieldsCount: 1,
                fieldsWithEvidenceCount: 0,
                requiresReviewCount: 1,
                fieldRecords: [
                    {
                        recordId: 'prov_exp_1_dates',
                        entityType: 'WORK_EXPERIENCE',
                        fieldName: 'startDate',
                        sourceSnippet: null,
                        startOffset: null,
                        endOffset: null,
                        pageNumber: 1,
                        lineIndex: 20,
                        sectionIdentifier: 'EXPERIENCE',
                        extractionRuleId: 'EXPERIENCE_DATE_EXTRACTION',
                        originalValue: '2020 - Current',
                        normalizedValue: '2020-01',
                        canonicalValue: '2020-01',
                        transformationType: 'DATE_NORMALIZATION',
                        evidenceStatus: 'PARTIAL',
                        confidenceScore: 40,
                        confidenceLabel: 'LOW',
                        requiresReview: true,
                        warnings: [
                            'Field value was extracted but exact character offset could not be located in normalized text'
                        ]
                    }
                ]
            };

            const container = { innerHTML: '', querySelectorAll: () => [] };
            controller.renderExtractedProvenance(mockData, container);

            assert.ok(container.innerHTML.includes('needs-review'));
            assert.ok(container.innerHTML.includes('40% LOW'));
            assert.ok(container.innerHTML.includes('ru-provenance-warnings-box'));
            assert.ok(container.innerHTML.includes('exact character offset could not be located'));
        });

        it('safely escapes HTML to protect against XSS injection', () => {
            const maliciousData = {
                coveragePercentage: 100.0,
                averageConfidenceScore: 90.0,
                fieldRecords: [
                    {
                        recordId: 'prov_xss_test',
                        entityType: 'CONTACT_INFO',
                        fieldName: '<script>alert("xss")</script>',
                        sourceSnippet: '<img src=x onerror=alert(1)>',
                        originalValue: '<b onmouseover=evil()>Name</b>',
                        normalizedValue: '<b onmouseover=evil()>Name</b>',
                        canonicalValue: '<b onmouseover=evil()>Name</b>',
                        warnings: ['<script>evil()</script>']
                    }
                ]
            };

            const container = { innerHTML: '', querySelectorAll: () => [] };
            controller.renderExtractedProvenance(maliciousData, container);

            assert.ok(!container.innerHTML.includes('<script>alert("xss")</script>'));
            assert.ok(container.innerHTML.includes('&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt;'));
            assert.ok(!container.innerHTML.includes('<img src=x onerror=alert(1)>'));
            assert.ok(container.innerHTML.includes('&lt;img src=x onerror=alert(1)&gt;'));
        });
    });
});

