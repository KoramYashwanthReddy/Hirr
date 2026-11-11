import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import RecruitmentEventsApi from '../app/user/recruitment-events/recruitment-events.api.js';
import { RecruitmentEventsDashboard } from '../app/user/recruitment-events/recruitment-events.js';

describe('Module 32 — Recruitment Event Integration Frontend Test Suite', () => {

    let originalFetch;

    beforeEach(() => {
        originalFetch = globalThis.fetch;
    });

    describe('1. RecruitmentEventsApi Client Contracts', () => {

        it('getMetrics sends GET request to /admin/recruitment-events/metrics', async () => {
            const mockMetrics = {
                pendingOutboxCount: 5,
                dispatchedOutboxCount: 120,
                failedOutboxCount: 2,
                deadLetterCount: 1,
                unresolvedFailuresCount: 1,
                averageProcessingLatencyMs: 124.0
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/recruitment-events/metrics'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockMetrics })
                };
            };

            const result = await RecruitmentEventsApi.getMetrics();
            assert.deepStrictEqual(result, mockMetrics);
        });

        it('getFailures sends GET request with resolved filter and pagination', async () => {
            const mockPage = {
                content: [
                    { id: 1, eventId: 'evt-101', eventType: 'APPLICATION_SUBMITTED', failureClassification: 'TRANSIENT' }
                ],
                totalElements: 1
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/recruitment-events/failures'));
                assert.ok(url.includes('resolved=false'));
                assert.ok(url.includes('page=0'));
                assert.ok(url.includes('size=20'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockPage })
                };
            };

            const result = await RecruitmentEventsApi.getFailures(false, 0, 20);
            assert.deepStrictEqual(result, mockPage);
        });

        it('getFailureById sends GET request to /failures/{id}', async () => {
            const mockDetail = {
                id: 42,
                eventId: 'evt-42',
                eventType: 'APPLICATION_STATUS_CHANGED',
                errorMessage: 'DB lock acquisition timeout'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/recruitment-events/failures/42'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockDetail })
                };
            };

            const result = await RecruitmentEventsApi.getFailureById(42);
            assert.deepStrictEqual(result, mockDetail);
        });

        it('retryFailure sends POST request to /failures/{id}/retry', async () => {
            const mockRetryRes = {
                failureId: 42,
                eventId: 'evt-42',
                status: 'RESOLVED',
                attemptCount: 3
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/recruitment-events/failures/42/retry'));
                assert.strictEqual(options.method, 'POST');
                const parsedBody = JSON.parse(options.body);
                assert.strictEqual(parsedBody.resolutionNotes, 'Manual test retry');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockRetryRes })
                };
            };

            const result = await RecruitmentEventsApi.retryFailure(42, { resolutionNotes: 'Manual test retry' });
            assert.deepStrictEqual(result, mockRetryRes);
        });

        it('dispatchPending sends POST request to /dispatch-pending', async () => {
            const mockDispatchRes = {
                scannedCount: 15,
                dispatchedCount: 14,
                failedCount: 1,
                executionTimeMs: 85,
                status: 'COMPLETED'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/recruitment-events/dispatch-pending'));
                assert.ok(url.includes('batchSize=50'));
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockDispatchRes })
                };
            };

            const result = await RecruitmentEventsApi.dispatchPending(50);
            assert.deepStrictEqual(result, mockDispatchRes);
        });
    });

    describe('2. RecruitmentEventsDashboard Component', () => {

        function createMockDOM() {
            const elements = {
                'val-pending': { textContent: '' },
                'val-dispatched': { textContent: '' },
                'val-failed': { textContent: '' },
                'val-dead-letter': { textContent: '' },
                'val-unresolved': { textContent: '' },
                'failures-table-body': { innerHTML: '', querySelectorAll: () => [] },
                'diagnostic-modal': { style: { display: 'none' } },
                'modal-body-content': { innerHTML: '' },
                'btn-refresh': { addEventListener: () => {} },
                'btn-dispatch-pending': { addEventListener: () => {} },
                'chk-show-resolved': { addEventListener: () => {} },
                'btn-close-modal': { addEventListener: () => {} }
            };

            return {
                querySelector: (selector) => {
                    const id = selector.replace('#', '');
                    return elements[id] || null;
                },
                elements
            };
        }

        it('renders metrics cards accurately on load', async () => {
            const mockDOM = createMockDOM();
            const mockApi = {
                getMetrics: async () => ({
                    pendingOutboxCount: 8,
                    dispatchedOutboxCount: 250,
                    failedOutboxCount: 3,
                    deadLetterCount: 2,
                    unresolvedFailuresCount: 2
                }),
                getFailures: async () => ({ content: [] })
            };

            const dashboard = new RecruitmentEventsDashboard(mockDOM, { api: mockApi, autoRefresh: false });
            await dashboard.init();

            assert.strictEqual(mockDOM.elements['val-pending'].textContent, 8);
            assert.strictEqual(mockDOM.elements['val-dispatched'].textContent, 250);
            assert.strictEqual(mockDOM.elements['val-failed'].textContent, 3);
            assert.strictEqual(mockDOM.elements['val-dead-letter'].textContent, 2);
            assert.strictEqual(mockDOM.elements['val-unresolved'].textContent, 2);
        });

        it('renders empty table when no failures exist', async () => {
            const mockDOM = createMockDOM();
            const mockApi = {
                getMetrics: async () => ({}),
                getFailures: async () => ({ content: [] })
            };

            const dashboard = new RecruitmentEventsDashboard(mockDOM, { api: mockApi, autoRefresh: false });
            await dashboard.init();

            assert.ok(mockDOM.elements['failures-table-body'].innerHTML.includes('No quarantined event failures found'));
        });

        it('renders table rows when quarantined failures are returned', async () => {
            const mockDOM = createMockDOM();
            const mockApi = {
                getMetrics: async () => ({}),
                getFailures: async () => ({
                    content: [
                        {
                            id: 10,
                            eventId: 'evt-fail-1',
                            eventType: 'APPLICATION_SUBMITTED',
                            failureClassification: 'TRANSIENT',
                            attemptCount: 3,
                            errorMessage: 'Deadlock found when trying to get lock',
                            createdAt: '2026-11-07T12:00:00Z',
                            resolved: false
                        }
                    ]
                })
            };

            const dashboard = new RecruitmentEventsDashboard(mockDOM, { api: mockApi, autoRefresh: false });
            await dashboard.init();

            const html = mockDOM.elements['failures-table-body'].innerHTML;
            assert.ok(html.includes('evt-fail-1'));
            assert.ok(html.includes('APPLICATION_SUBMITTED'));
            assert.ok(html.includes('badge-transient'));
            assert.ok(html.includes('ACTIVE'));
        });
    });
});

