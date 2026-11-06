import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeUploadController } from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 06 — Finite-State-Machine Resume Section Recognition Frontend Test Suite', () => {

    describe('1. Section Recognition API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('getResumeSections sends GET request and retrieves section recognition result', async () => {
            const mockSections = {
                id: 1,
                resumeVersionId: 10,
                documentId: 101,
                candidateId: 5,
                status: 'COMPLETED',
                sectionCount: 3,
                fsmState: 'COMPLETED',
                sections: [
                    {
                        sectionType: 'CONTACT',
                        normalizedHeading: 'CONTACT INFORMATION',
                        originalHeading: 'John Doe',
                        headingMatchType: 'PREAMBLE',
                        confidenceScore: 0.95,
                        startLineNumber: 1,
                        endLineNumber: 4,
                        lineCount: 4,
                        orderIndex: 0,
                        content: 'John Doe\njohn@example.com\n+1 555-0199'
                    },
                    {
                        sectionType: 'EXPERIENCE',
                        normalizedHeading: 'WORK EXPERIENCE',
                        originalHeading: 'PROFESSIONAL EXPERIENCE',
                        headingMatchType: 'EXACT_DICTIONARY',
                        confidenceScore: 1.0,
                        startLineNumber: 5,
                        endLineNumber: 15,
                        lineCount: 11,
                        orderIndex: 1,
                        content: 'Senior Java Engineer at Acme Corp'
                    },
                    {
                        sectionType: 'SKILLS',
                        normalizedHeading: 'TECHNICAL SKILLS',
                        originalHeading: 'SKILLS & COMPETENCIES',
                        headingMatchType: 'SYNONYM_DICTIONARY',
                        confidenceScore: 0.9,
                        startLineNumber: 16,
                        endLineNumber: 22,
                        lineCount: 7,
                        orderIndex: 2,
                        content: 'Java 21, Spring Boot, PostgreSQL'
                    }
                ],
                warnings: [],
                missingEssentialSections: ['EDUCATION'],
                repeatedSections: [],
                durationMs: 25
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/sections');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockSections
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeSections(101);
            assert.strictEqual(result.status, 'COMPLETED');
            assert.strictEqual(result.sectionCount, 3);
            assert.strictEqual(result.sections.length, 3);
            assert.strictEqual(result.sections[0].sectionType, 'CONTACT');
            assert.strictEqual(result.sections[1].sectionType, 'EXPERIENCE');
            assert.strictEqual(result.sections[2].sectionType, 'SKILLS');
            assert.deepStrictEqual(result.missingEssentialSections, ['EDUCATION']);

            globalThis.fetch = originalFetch;
        });

        it('getResumeVersionSections sends GET request for specific version number', async () => {
            const mockVersionSections = {
                id: 2,
                resumeVersionId: 20,
                documentId: 101,
                status: 'COMPLETED',
                sectionCount: 4
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/versions/3/sections');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockVersionSections
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersionSections(101, 3);
            assert.strictEqual(result.sectionCount, 4);
            assert.strictEqual(result.resumeVersionId, 20);

            globalThis.fetch = originalFetch;
        });

        it('recognizeResumeSections triggers POST request and returns recognized result', async () => {
            const mockRecognized = {
                id: 3,
                status: 'COMPLETED_WITH_WARNINGS',
                sectionCount: 2,
                warnings: ['Repeated section heading detected: SKILLS']
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/recognize-sections');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockRecognized
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.recognizeResumeSections(101);
            assert.strictEqual(result.status, 'COMPLETED_WITH_WARNINGS');
            assert.strictEqual(result.warnings.length, 1);

            globalThis.fetch = originalFetch;
        });
    });

    describe('2. Controller Section UI State & Section Card Rendering', () => {
        it('initializes with currentSectionsData as null', () => {
            const controller = new ResumeUploadController({});
            assert.strictEqual(controller.currentSectionsData, null);
            assert.strictEqual(controller.activeExtractionTab, 'normalized');
        });

        it('renderRecognizedSections produces empty state placeholder when no sections exist', () => {
            const controller = new ResumeUploadController({});
            const mockContainer = { innerHTML: '' };
            controller.renderRecognizedSections(mockContainer);
            assert.match(mockContainer.innerHTML, /No sections recognized yet/);
        });

        it('renderRecognizedSections correctly renders section cards with pills, headings, and lines', () => {
            const controller = new ResumeUploadController({});
            controller.currentSectionsData = {
                sections: [
                    {
                        sectionType: 'CONTACT',
                        originalHeading: 'Contact Info',
                        headingMatchType: 'PREAMBLE',
                        confidenceScore: 0.95,
                        startLineNumber: 1,
                        endLineNumber: 3,
                        lineCount: 3,
                        orderIndex: 0,
                        content: 'Jane Doe\njane@example.com'
                    },
                    {
                        sectionType: 'EXPERIENCE',
                        originalHeading: 'WORK EXPERIENCE',
                        headingMatchType: 'EXACT_DICTIONARY',
                        confidenceScore: 1.0,
                        startLineNumber: 4,
                        endLineNumber: 12,
                        lineCount: 9,
                        orderIndex: 1,
                        content: 'Tech Lead at BigCorp\n- Led team of 8 engineers'
                    },
                    {
                        sectionType: 'EDUCATION',
                        originalHeading: 'ACADEMIC BACKGROUND',
                        headingMatchType: 'SYNONYM_DICTIONARY',
                        confidenceScore: 0.85,
                        startLineNumber: 13,
                        endLineNumber: 18,
                        lineCount: 6,
                        orderIndex: 2,
                        content: 'B.S. in Computer Science, 2020'
                    }
                ]
            };

            const mockContainer = { innerHTML: '' };
            controller.renderRecognizedSections(mockContainer);

            assert.match(mockContainer.innerHTML, /ru-sec-contact/);
            assert.match(mockContainer.innerHTML, /ru-sec-experience/);
            assert.match(mockContainer.innerHTML, /ru-sec-education/);
            assert.match(mockContainer.innerHTML, /Contact Info/);
            assert.match(mockContainer.innerHTML, /WORK EXPERIENCE/);
            assert.match(mockContainer.innerHTML, /ACADEMIC BACKGROUND/);
            assert.match(mockContainer.innerHTML, /EXACT_DICTIONARY/);
            assert.match(mockContainer.innerHTML, /SYNONYM_DICTIONARY/);
            assert.match(mockContainer.innerHTML, /Lines 4–12 \(9 lines\)/);
            assert.match(mockContainer.innerHTML, /Tech Lead at BigCorp/);
            assert.match(mockContainer.innerHTML, /B\.S\. in Computer Science/);
        });

        it('renderVersionsList includes sectionsCount chip if available', () => {
            const controller = new ResumeUploadController({});
            const mockContainer = { innerHTML: '', querySelectorAll: () => [] };
            
            // Mock document getElementById
            const origGetEl = globalThis.document ? globalThis.document.getElementById : undefined;
            if (!globalThis.document) {
                globalThis.document = {
                    getElementById: (id) => id === 'ru-versions-list' ? mockContainer : null
                };
            }

            controller.renderVersionsList([
                {
                    versionNumber: 2,
                    isCurrent: true,
                    fileName: 'resume_v2.pdf',
                    fileSize: 1024,
                    mimeType: 'application/pdf',
                    processingStatus: 'COMPLETED',
                    sectionsCount: 7
                }
            ]);

            assert.match(mockContainer.innerHTML, /Sections: 7/);

            if (origGetEl) {
                globalThis.document.getElementById = origGetEl;
            } else {
                delete globalThis.document;
            }
        });
    });
});

