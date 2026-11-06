import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeReviewApi } from '../app/user/resume-review/resume-review.api.js';
import { ResumeReviewController } from '../app/user/resume-review/resume-review.js';

describe('Module 15 — Extraction Staging, Candidate Review & Approval Workflow Frontend Test Suite', () => {

    describe('1. Resume Review API Client (ResumeReviewApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        afterEach(() => {
            globalThis.fetch = originalFetch;
        });

        it('createOrGetStaging sends POST request with documentId parameter', async () => {
            const mockStaging = {
                id: 10,
                stagingKey: 'stg_201_v1_abc',
                documentId: 201,
                status: 'PENDING_REVIEW',
                revisionNumber: 1
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/resume-review/stages/create?documentId=201');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        message: 'Staging retrieved or created',
                        data: mockStaging
                    })
                };
            };

            const api = new ResumeReviewApi('http://localhost:8080');
            const result = await api.createOrGetStaging(201);
            assert.strictEqual(result.id, 10);
            assert.strictEqual(result.status, 'PENDING_REVIEW');
        });

        it('getStagingById sends GET request with staging ID', async () => {
            const mockStaging = {
                id: 10,
                status: 'IN_REVIEW',
                revisionNumber: 2
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/resume-review/10');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: mockStaging
                    })
                };
            };

            const api = new ResumeReviewApi('http://localhost:8080');
            const result = await api.getStagingById(10);
            assert.strictEqual(result.id, 10);
            assert.strictEqual(result.status, 'IN_REVIEW');
        });

        it('saveDraft sends PUT request with optimistic locking revisionNumber', async () => {
            const editedData = {
                personalInfo: { fullName: 'Alex Smith', email: 'alex@example.com' }
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/resume-review/10/draft');
                assert.strictEqual(options.method, 'PUT');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.revisionNumber, 2);
                assert.strictEqual(body.editedData.personalInfo.fullName, 'Alex Smith');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: { id: 10, revisionNumber: 3, status: 'DRAFT_SAVED' }
                    })
                };
            };

            const api = new ResumeReviewApi('http://localhost:8080');
            const result = await api.saveDraft(10, 2, editedData, 'Draft update');
            assert.strictEqual(result.revisionNumber, 3);
            assert.strictEqual(result.status, 'DRAFT_SAVED');
        });

        it('submitReview sends POST request to /submit', async () => {
            const finalData = {
                personalInfo: { fullName: 'Alex Smith', email: 'alex@example.com' }
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/resume-review/10/submit');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: { id: 10, revisionNumber: 4, status: 'SUBMITTED' }
                    })
                };
            };

            const api = new ResumeReviewApi('http://localhost:8080');
            const result = await api.submitReview(10, 3, finalData);
            assert.strictEqual(result.status, 'SUBMITTED');
        });

        it('approveReview sends POST request to /approve', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/resume-review/10/approve');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: { id: 10, revisionNumber: 5, status: 'APPROVED' }
                    })
                };
            };

            const api = new ResumeReviewApi('http://localhost:8080');
            const result = await api.approveReview(10, null, 'Self-approved');
            assert.strictEqual(result.status, 'APPROVED');
        });

        it('requestChanges sends POST request to /request-changes with reason', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/resume-review/10/request-changes');
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.reason, 'Need to update 2022 job title');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: { id: 10, status: 'CHANGES_REQUESTED' }
                    })
                };
            };

            const api = new ResumeReviewApi('http://localhost:8080');
            const result = await api.requestChanges(10, 'Need to update 2022 job title');
            assert.strictEqual(result.status, 'CHANGES_REQUESTED');
        });

        it('getReviewHistory sends GET request to /history', async () => {
            const mockEvents = [
                { id: 1, actionType: 'STAGING_CREATED', revisionNumber: 1 },
                { id: 2, actionType: 'DRAFT_SAVED', revisionNumber: 2 }
            ];

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/resume-review/10/history');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: mockEvents
                    })
                };
            };

            const api = new ResumeReviewApi('http://localhost:8080');
            const history = await api.getReviewHistory(10);
            assert.strictEqual(history.length, 2);
            assert.strictEqual(history[0].actionType, 'STAGING_CREATED');
        });
    });

    describe('2. Resume Review UI Controller Logic', () => {
        let controller;

        beforeEach(() => {
            controller = new ResumeReviewController();
        });

        it('getStatusBadgeClass returns appropriate CSS badge classes', () => {
            assert.strictEqual(controller.getStatusBadgeClass('PENDING_REVIEW'), 'status-pending');
            assert.strictEqual(controller.getStatusBadgeClass('IN_REVIEW'), 'status-in-review');
            assert.strictEqual(controller.getStatusBadgeClass('DRAFT_SAVED'), 'status-draft');
            assert.strictEqual(controller.getStatusBadgeClass('SUBMITTED'), 'status-submitted');
            assert.strictEqual(controller.getStatusBadgeClass('APPROVED'), 'status-approved');
            assert.strictEqual(controller.getStatusBadgeClass('CHANGES_REQUESTED'), 'status-changes-requested');
            assert.strictEqual(controller.getStatusBadgeClass('REJECTED'), 'status-rejected');
            assert.strictEqual(controller.getStatusBadgeClass('SUPERSEDED'), 'status-superseded');
            assert.strictEqual(controller.getStatusBadgeClass('UNKNOWN'), 'status-pending');
        });

        it('escapeHtml prevents XSS injections', () => {
            const raw = '<script>alert("xss")</script>&"\'';
            const escaped = controller.escapeHtml(raw);
            assert.strictEqual(escaped, '&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt;&amp;&quot;&#039;');
            assert.strictEqual(controller.escapeHtml(null), '');
            assert.strictEqual(controller.escapeHtml(undefined), '');
        });

        it('formatDate formats timestamp safely', () => {
            const dateStr = '2026-11-06T04:00:00Z';
            const formatted = controller.formatDate(dateStr);
            assert.ok(formatted.includes('2026'));
            assert.strictEqual(controller.formatDate(null), '—');
        });
    });
});

