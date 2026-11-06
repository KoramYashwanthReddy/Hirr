import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import {
    getExtractionBadge,
    ResumeUploadController
} from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 03 — Document Text Extraction & Normalization Frontend Test Suite', () => {

    describe('1. Extraction Status Badge Mapping (getExtractionBadge)', () => {
        it('maps COMPLETED status to success badge', () => {
            const badge = getExtractionBadge('COMPLETED', false);
            assert.strictEqual(badge.className, 'ru-badge-extracted');
            assert.strictEqual(badge.text, 'Extracted');
            assert.strictEqual(badge.icon, '📝');
        });

        it('maps COMPLETED_WITH_WARNINGS status to warning badge', () => {
            const badge = getExtractionBadge('COMPLETED_WITH_WARNINGS', false);
            assert.strictEqual(badge.className, 'ru-badge-insufficient');
            assert.strictEqual(badge.text, 'Extracted (Warn)');
            assert.strictEqual(badge.icon, '⚠️');
        });

        it('maps INSUFFICIENT_TEXT status to low text badge', () => {
            const badge = getExtractionBadge('INSUFFICIENT_TEXT', false);
            assert.strictEqual(badge.className, 'ru-badge-insufficient');
            assert.strictEqual(badge.text, 'Low Text');
            assert.strictEqual(badge.icon, '📄');
        });

        it('maps REQUIRES_OCR status to OCR badge', () => {
            const badge = getExtractionBadge('REQUIRES_OCR', false);
            assert.strictEqual(badge.className, 'ru-badge-ocr-needed');
            assert.strictEqual(badge.text, 'OCR Required');
            assert.strictEqual(badge.icon, '📷');
        });

        it('overrides status with OCR badge when requiresOcr flag is true', () => {
            const badge = getExtractionBadge('COMPLETED', true);
            assert.strictEqual(badge.className, 'ru-badge-ocr-needed');
            assert.strictEqual(badge.text, 'OCR Required');
            assert.strictEqual(badge.icon, '📷');
        });

        it('maps ENCRYPTED status to encrypted badge', () => {
            const badge = getExtractionBadge('ENCRYPTED', false);
            assert.strictEqual(badge.className, 'ru-badge-corrupted');
            assert.strictEqual(badge.text, 'Encrypted');
            assert.strictEqual(badge.icon, '🔒');
        });

        it('maps CORRUPTED status to corrupted badge', () => {
            const badge = getExtractionBadge('CORRUPTED', false);
            assert.strictEqual(badge.className, 'ru-badge-corrupted');
            assert.strictEqual(badge.text, 'Corrupted');
            assert.strictEqual(badge.icon, '⚠️');
        });

        it('maps SECURITY_REJECTED status to blocked badge', () => {
            const badge = getExtractionBadge('SECURITY_REJECTED', false);
            assert.strictEqual(badge.className, 'ru-badge-corrupted');
            assert.strictEqual(badge.text, 'Blocked');
            assert.strictEqual(badge.icon, '🚫');
        });

        it('maps FAILED status to failed badge', () => {
            const badge = getExtractionBadge('FAILED', false);
            assert.strictEqual(badge.className, 'ru-badge-corrupted');
            assert.strictEqual(badge.text, 'Failed');
            assert.strictEqual(badge.icon, '❌');
        });

        it('defaults unknown or undefined status to Ready badge', () => {
            const badgeNull = getExtractionBadge(null, false);
            assert.strictEqual(badgeNull.text, 'Ready');
            assert.strictEqual(badgeNull.icon, '⚡');

            const badgeUnknown = getExtractionBadge('UNKNOWN_STATUS', false);
            assert.strictEqual(badgeUnknown.text, 'Ready');
        });
    });

    describe('2. Text Extraction API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('extractResumeText sends POST request and unwraps data payload', async () => {
            const mockExtractionData = {
                status: 'COMPLETED',
                pageCount: 2,
                wordCount: 450,
                lineCount: 45,
                characterCount: 2800,
                normalizedText: 'John Doe\nSoftware Engineer',
                diagnostics: {
                    extractionEngine: 'Apache PDFBox 3.0.5',
                    requiresOcr: false,
                    warnings: []
                }
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/res-101/extract');
                assert.strictEqual(options.method, 'POST');
                assert.strictEqual(options.headers.Accept, 'application/json');

                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockExtractionData
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.extractResumeText('res-101');
            assert.strictEqual(result.status, 'COMPLETED');
            assert.strictEqual(result.pageCount, 2);
            assert.strictEqual(result.wordCount, 450);
            assert.strictEqual(result.normalizedText, 'John Doe\nSoftware Engineer');

            globalThis.fetch = originalFetch;
        });

        it('extractResumeText handles error response with error message', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 403,
                json: async () => ({
                    success: false,
                    message: 'Document quarantined due to detected security risks'
                })
            });

            const api = new ResumeUploadApi('http://localhost:8080');
            await assert.rejects(
                async () => await api.extractResumeText('res-quarantined'),
                /Document quarantined due to detected security risks/
            );

            globalThis.fetch = originalFetch;
        });

        it('getResumeExtraction sends GET request and retrieves cached extraction', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/res-102/extraction');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: { status: 'COMPLETED', wordCount: 320 }
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeExtraction('res-102');
            assert.strictEqual(result.status, 'COMPLETED');
            assert.strictEqual(result.wordCount, 320);

            globalThis.fetch = originalFetch;
        });

        it('getNormalizedResumeText sends GET request accepting text/plain', async () => {
            const rawNormalized = 'Alice Smith\nCloud Architect\n• AWS, GCP, Kubernetes';

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/res-103/normalized-text');
                assert.strictEqual(options.headers.Accept, 'text/plain');
                return {
                    ok: true,
                    status: 200,
                    text: async () => rawNormalized
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const text = await api.getNormalizedResumeText('res-103');
            assert.strictEqual(text, rawNormalized);

            globalThis.fetch = originalFetch;
        });
    });

    describe('3. Controller Extraction Modal & UI State Management', () => {
        let elements;
        let mockDocument;

        beforeEach(() => {
            elements = {};
            const createEl = (id) => ({
                id,
                textContent: '',
                innerHTML: '',
                style: {},
                className: '',
                dataset: {},
                classList: {
                    add(cls) { this.classes = this.classes || new Set(); this.classes.add(cls); },
                    remove(cls) { if (this.classes) this.classes.delete(cls); },
                    contains(cls) { return this.classes ? this.classes.has(cls) : false; }
                }
            });

            const ids = [
                'ru-extraction-modal',
                'ru-extraction-title',
                'ru-extraction-text-box',
                'ru-extraction-alerts',
                'ru-kpi-status',
                'ru-kpi-pages',
                'ru-kpi-lines',
                'ru-kpi-words',
                'ru-kpi-chars',
                'ru-kpi-engine'
            ];

            ids.forEach(id => {
                elements[id] = createEl(id);
            });

            mockDocument = {
                getElementById: (id) => elements[id] || null
            };
            globalThis.document = mockDocument;
        });

        it('renderExtractionModalContent populates KPI cards and normalized text', () => {
            const controller = new ResumeUploadController();
            const data = {
                status: 'COMPLETED',
                pageCount: 3,
                lineCount: 65,
                wordCount: 520,
                characterCount: 3400,
                normalizedText: 'Normalized Content Line 1\nNormalized Content Line 2',
                rawText: 'Raw Content Line 1\r\nRaw Content Line 2',
                diagnostics: {
                    extractionEngine: 'Apache PDFBox 3.0.5',
                    requiresOcr: false,
                    warnings: []
                }
            };

            controller.currentExtractionData = data;
            controller.renderExtractionModalContent(data);

            assert.strictEqual(elements['ru-kpi-status'].textContent, 'COMPLETED');
            assert.strictEqual(elements['ru-kpi-pages'].textContent, 3);
            assert.strictEqual(elements['ru-kpi-lines'].textContent, 65);
            assert.strictEqual(elements['ru-kpi-words'].textContent, 520);
            assert.strictEqual(elements['ru-kpi-chars'].textContent, 3400);
            assert.strictEqual(elements['ru-kpi-engine'].textContent, 'Apache PDFBox 3.0.5');
            assert.strictEqual(elements['ru-extraction-text-box'].textContent, 'Normalized Content Line 1\nNormalized Content Line 2');
        });

        it('displays OCR warning alert when requiresOcr is true in diagnostics', () => {
            const controller = new ResumeUploadController();
            const data = {
                status: 'REQUIRES_OCR',
                pageCount: 1,
                lineCount: 0,
                wordCount: 0,
                characterCount: 12,
                normalizedText: '',
                diagnostics: {
                    extractionEngine: 'Apache PDFBox 3.0.5',
                    requiresOcr: true,
                    warnings: ['Document contains only 12 characters across 1 page.']
                }
            };

            controller.currentExtractionData = data;
            controller.renderExtractionModalContent(data);

            const alertsHtml = elements['ru-extraction-alerts'].innerHTML;
            assert.match(alertsHtml, /Scanned Document Detected/);
            assert.match(alertsHtml, /OCR engine is required/);
            assert.match(alertsHtml, /12 characters/);
        });

        it('toggles between normalized and raw text views', () => {
            const controller = new ResumeUploadController();
            controller.currentExtractionData = {
                normalizedText: 'Normalized resume text with unified bullets: • Java',
                rawText: 'Raw resume text with weird bullets: \u25AA Java'
            };

            controller.activeExtractionTab = 'normalized';
            controller.updateExtractionTextView();
            assert.strictEqual(elements['ru-extraction-text-box'].textContent, 'Normalized resume text with unified bullets: • Java');

            controller.activeExtractionTab = 'raw';
            controller.updateExtractionTextView();
            assert.strictEqual(elements['ru-extraction-text-box'].textContent, 'Raw resume text with weird bullets: \u25AA Java');
        });
    });
});

