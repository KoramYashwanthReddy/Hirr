import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeUploadController } from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 04 — Resume Parsing Domain Model, Persistence & Versioning Frontend Test Suite', () => {

    describe('1. Versioning & Parsing API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('getResumeVersions sends GET request and retrieves version history', async () => {
            const mockVersions = [
                {
                    id: 1,
                    versionNumber: 1,
                    isCurrent: false,
                    fileName: 'resume_v1.pdf',
                    fileSize: 102400,
                    processingStatus: 'EXTRACTED',
                    extractionStatus: 'COMPLETED',
                    parsingStatus: 'PENDING'
                },
                {
                    id: 2,
                    versionNumber: 2,
                    isCurrent: true,
                    fileName: 'resume_v2.pdf',
                    fileSize: 105600,
                    processingStatus: 'EXTRACTED',
                    extractionStatus: 'COMPLETED',
                    parsingStatus: 'PARSED'
                }
            ];

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/versions');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockVersions
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersions(101);
            assert.strictEqual(result.length, 2);
            assert.strictEqual(result[0].versionNumber, 1);
            assert.strictEqual(result[1].isCurrent, true);

            globalThis.fetch = originalFetch;
        });

        it('getResumeVersion sends GET request for specific version number', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/versions/2');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: {
                            id: 2,
                            versionNumber: 2,
                            isCurrent: true,
                            fileName: 'resume_v2.pdf'
                        }
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersion(101, 2);
            assert.strictEqual(result.versionNumber, 2);
            assert.strictEqual(result.isCurrent, true);

            globalThis.fetch = originalFetch;
        });

        it('getResumeVersionParsing sends GET request for parsing result contract', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/versions/2/parsing-result');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: {
                            versionNumber: 2,
                            status: 'PARSED',
                            parserVersion: '1.0.0',
                            schemaVersion: 'v1',
                            sectionsDetected: ['CONTACT', 'EXPERIENCE', 'SKILLS']
                        }
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersionParsing(101, 2);
            assert.strictEqual(result.status, 'PARSED');
            assert.strictEqual(result.parserVersion, '1.0.0');
            assert.strictEqual(result.sectionsDetected.length, 3);

            globalThis.fetch = originalFetch;
        });

        it('getResumeVersionAudits retrieves immutable version audit records', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/audits');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: [
                            { action: 'VERSION_CREATED', details: 'Created initial resume version 1' },
                            { action: 'REPLACEMENT_UPLOAD', details: 'Uploaded version 2 replacing version 1' }
                        ]
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const audits = await api.getResumeVersionAudits(101);
            assert.strictEqual(audits.length, 2);
            assert.strictEqual(audits[0].action, 'VERSION_CREATED');

            globalThis.fetch = originalFetch;
        });

        it('handles API failure gracefully with clear error message', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 404,
                json: async () => ({
                    success: false,
                    message: 'Resume version 5 not found'
                })
            });

            const api = new ResumeUploadApi('http://localhost:8080');
            await assert.rejects(
                async () => await api.getResumeVersion(101, 5),
                /Resume version 5 not found/
            );

            globalThis.fetch = originalFetch;
        });
    });

    describe('2. Controller Version History UI & State Rendering', () => {
        let elements;

        beforeEach(() => {
            elements = {};
            const createEl = (id) => ({
                id,
                textContent: '',
                innerHTML: '',
                style: {},
                querySelectorAll: () => []
            });

            const ids = [
                'ru-versions-modal',
                'ru-versions-title',
                'ru-versions-list',
                'ru-versions-alert'
            ];

            ids.forEach(id => {
                elements[id] = createEl(id);
            });

            globalThis.document = {
                getElementById: (id) => elements[id] || null
            };
        });

        it('renderVersionsList distinguishes current active version from archived version', () => {
            const controller = new ResumeUploadController();
            const mockVersions = [
                {
                    id: 1,
                    versionNumber: 1,
                    isCurrent: false,
                    fileName: 'john_resume_v1.pdf',
                    fileSize: 102400,
                    mimeType: 'application/pdf',
                    processingStatus: 'EXTRACTED',
                    extractionStatus: 'COMPLETED',
                    parsingStatus: 'PENDING',
                    createdAt: '2026-11-01T10:00:00Z',
                    downloadUri: '/api/v1/candidates/me/resumes/1/download'
                },
                {
                    id: 2,
                    versionNumber: 2,
                    isCurrent: true,
                    fileName: 'john_resume_v2.pdf',
                    fileSize: 1048576,
                    mimeType: 'application/pdf',
                    processingStatus: 'PARSED',
                    extractionStatus: 'COMPLETED',
                    parsingStatus: 'PARSED',
                    changeSummary: 'Added AWS certification',
                    createdAt: '2026-11-05T12:00:00Z',
                    downloadUri: '/api/v1/candidates/me/resumes/2/download'
                }
            ];

            controller.renderVersionsList(mockVersions);

            const html = elements['ru-versions-list'].innerHTML;
            assert.match(html, /v1/);
            assert.match(html, /v2/);
            assert.match(html, /Active Current/);
            assert.match(html, /Archived/);
            assert.match(html, /john_resume_v1\.pdf/);
            assert.match(html, /john_resume_v2\.pdf/);
            assert.match(html, /Added AWS certification/);
        });

        it('renderVersionsList shows empty state when no versions exist', () => {
            const controller = new ResumeUploadController();
            controller.renderVersionsList([]);

            assert.match(elements['ru-versions-list'].innerHTML, /No version history available/);
        });
    });
});

