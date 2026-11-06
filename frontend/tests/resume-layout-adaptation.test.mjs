import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeUploadController, getLayoutProfileBadge } from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 05 — Resume Format Compatibility & Layout Adaptation Frontend Test Suite', () => {

    describe('1. Layout Adaptation API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('getResumeLayout sends GET request and retrieves layout adaptation', async () => {
            const mockLayout = {
                id: 1,
                resumeVersionId: 10,
                documentId: 101,
                candidateId: 5,
                layoutProfile: 'MULTI_COLUMN_LEFT_RAIL',
                layoutProfileDisplay: 'Multi-Column (Left Rail)',
                compatibilityStatus: 'MULTI_COLUMN_ADAPTED',
                compatibilityStatusDisplay: 'Multi-Column Linearized',
                adaptedText: 'Linearized resume text content...',
                structuralBlocks: [
                    { pageNumber: 1, blockType: 'HEADING', text: 'SKILLS', orderIndex: 0, columnRole: 'LEFT_RAIL' },
                    { pageNumber: 1, blockType: 'COLUMN_BLOCK', text: 'Java 21, Spring Boot', orderIndex: 1, columnRole: 'LEFT_RAIL' }
                ],
                strippedHeadersCount: 1,
                strippedFootersCount: 2,
                warnings: ['Stripped repeated header on page 2'],
                durationMs: 38
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/layout');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockLayout
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeLayout(101);
            assert.strictEqual(result.layoutProfile, 'MULTI_COLUMN_LEFT_RAIL');
            assert.strictEqual(result.compatibilityStatus, 'MULTI_COLUMN_ADAPTED');
            assert.strictEqual(result.structuralBlocks.length, 2);
            assert.strictEqual(result.strippedHeadersCount, 1);

            globalThis.fetch = originalFetch;
        });

        it('getResumeVersionLayout sends GET request for specific version number', async () => {
            const mockVersionLayout = {
                id: 2,
                resumeVersionId: 20,
                documentId: 101,
                layoutProfile: 'SINGLE_COLUMN',
                compatibilityStatus: 'COMPATIBLE'
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/versions/2/layout');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockVersionLayout
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersionLayout(101, 2);
            assert.strictEqual(result.layoutProfile, 'SINGLE_COLUMN');
            assert.strictEqual(result.compatibilityStatus, 'COMPATIBLE');

            globalThis.fetch = originalFetch;
        });

        it('adaptResumeLayout triggers POST request and returns adapted result', async () => {
            const mockAdapted = {
                id: 3,
                layoutProfile: 'TABLE_BASED_LAYOUT',
                compatibilityStatus: 'COMPATIBLE_WITH_ADAPTATIONS',
                structuralBlocks: [
                    { pageNumber: 1, blockType: 'TABLE_ROW', text: 'Category | Tools', orderIndex: 0 }
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/adapt-layout');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockAdapted
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.adaptResumeLayout(101);
            assert.strictEqual(result.layoutProfile, 'TABLE_BASED_LAYOUT');
            assert.strictEqual(result.compatibilityStatus, 'COMPATIBLE_WITH_ADAPTATIONS');

            globalThis.fetch = originalFetch;
        });
    });

    describe('2. Layout Profile Badge Mapping (getLayoutProfileBadge)', () => {
        it('maps SINGLE_COLUMN correctly', () => {
            const badge = getLayoutProfileBadge('SINGLE_COLUMN');
            assert.strictEqual(badge.className, 'ru-badge-layout-single');
            assert.strictEqual(badge.text, 'Single Column');
        });

        it('maps MULTI_COLUMN_LEFT_RAIL correctly', () => {
            const badge = getLayoutProfileBadge('MULTI_COLUMN_LEFT_RAIL');
            assert.strictEqual(badge.className, 'ru-badge-layout-multi');
            assert.strictEqual(badge.text, 'Multi-Col (Left Rail)');
        });

        it('maps MULTI_COLUMN_RIGHT_RAIL correctly', () => {
            const badge = getLayoutProfileBadge('MULTI_COLUMN_RIGHT_RAIL');
            assert.strictEqual(badge.className, 'ru-badge-layout-multi');
            assert.strictEqual(badge.text, 'Multi-Col (Right Rail)');
        });

        it('maps MULTI_COLUMN_EQUAL correctly', () => {
            const badge = getLayoutProfileBadge('MULTI_COLUMN_EQUAL');
            assert.strictEqual(badge.className, 'ru-badge-layout-multi');
            assert.strictEqual(badge.text, 'Multi-Col (Equal)');
        });

        it('maps TABLE_BASED_LAYOUT correctly', () => {
            const badge = getLayoutProfileBadge('TABLE_BASED_LAYOUT');
            assert.strictEqual(badge.className, 'ru-badge-layout-table');
            assert.strictEqual(badge.text, 'Table Grid');
        });

        it('maps RAW_TEXT correctly', () => {
            const badge = getLayoutProfileBadge('RAW_TEXT');
            assert.strictEqual(badge.className, 'ru-badge-layout-raw');
            assert.strictEqual(badge.text, 'Raw Text');
        });

        it('falls back gracefully on empty or unknown profile', () => {
            const badge = getLayoutProfileBadge(null);
            assert.strictEqual(badge.className, 'ru-badge-layout-raw');
            assert.strictEqual(badge.text, 'Auto');
        });
    });

    describe('3. Controller Layout UI State & Block Rendering', () => {
        it('initializes with currentLayoutData as null', () => {
            const controller = new ResumeUploadController({});
            assert.strictEqual(controller.currentLayoutData, null);
            assert.strictEqual(controller.activeExtractionTab, 'normalized');
        });

        it('renderLayoutBlocks produces empty state message when no blocks exist', () => {
            const controller = new ResumeUploadController({});
            const mockContainer = { innerHTML: '' };
            controller.renderLayoutBlocks(mockContainer);
            assert.match(mockContainer.innerHTML, /No structural blocks adapted yet/);
        });

        it('renderLayoutBlocks correctly renders cards for column, table, and heading blocks', () => {
            const controller = new ResumeUploadController({});
            controller.currentLayoutData = {
                structuralBlocks: [
                    { pageNumber: 1, blockType: 'HEADING', text: 'TECHNICAL SKILLS', orderIndex: 0, columnRole: 'MAIN' },
                    { pageNumber: 1, blockType: 'COLUMN_BLOCK', text: 'Java 21, Spring Boot\nPostgreSQL', orderIndex: 1, columnRole: 'LEFT_RAIL' },
                    { pageNumber: 1, blockType: 'TABLE_ROW', text: 'Backend | 8 Years', orderIndex: 2, columnRole: 'TABLE' }
                ]
            };

            const mockContainer = { innerHTML: '' };
            controller.renderLayoutBlocks(mockContainer);

            assert.match(mockContainer.innerHTML, /TECHNICAL SKILLS/);
            assert.match(mockContainer.innerHTML, /Java 21, Spring Boot/);
            assert.match(mockContainer.innerHTML, /Backend \| 8 Years/);
            assert.match(mockContainer.innerHTML, /ru-block-type-heading/);
            assert.match(mockContainer.innerHTML, /ru-block-type-column/);
            assert.match(mockContainer.innerHTML, /ru-block-type-table/);
            assert.match(mockContainer.innerHTML, /LEFT_RAIL/);
        });
    });
});

