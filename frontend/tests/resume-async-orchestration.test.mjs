import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeUploadController } from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 14 — Asynchronous Processing, Event Orchestration & Failure Recovery Frontend Test Suite', () => {

    describe('1. Resume Processing Orchestration API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        afterEach(() => {
            globalThis.fetch = originalFetch;
        });

        it('startResumeProcessingJob sends POST request and initiates job', async () => {
            const mockJob = {
                id: 101,
                jobKey: 'job_201_1700000000_abc123',
                documentId: 201,
                workflowType: 'STANDARD_PIPELINE',
                status: 'QUEUED',
                progressPercentage: 0,
                totalStagesCount: 12,
                completedStagesCount: 0
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/201/processing-jobs?workflowType=STANDARD_PIPELINE');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        message: 'Resume processing job initiated successfully',
                        data: mockJob
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.startResumeProcessingJob(201);
            assert.strictEqual(result.id, 101);
            assert.strictEqual(result.status, 'QUEUED');
        });

        it('getLatestResumeProcessingJob retrieves latest job for document', async () => {
            const mockJob = {
                id: 101,
                status: 'RUNNING',
                progressPercentage: 50,
                currentStage: 'EXPERIENCE_EXTRACTION'
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/201/processing-job');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: mockJob
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getLatestResumeProcessingJob(201);
            assert.strictEqual(result.id, 101);
            assert.strictEqual(result.status, 'RUNNING');
            assert.strictEqual(result.currentStage, 'EXPERIENCE_EXTRACTION');
        });

        it('getResumeProcessingJob retrieves job by jobId', async () => {
            const mockJob = {
                id: 101,
                status: 'COMPLETED',
                progressPercentage: 100
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/processing-jobs/101');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: mockJob
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeProcessingJob(101);
            assert.strictEqual(result.progressPercentage, 100);
            assert.strictEqual(result.status, 'COMPLETED');
        });

        it('getResumeProcessingStages retrieves stages for a job', async () => {
            const mockStages = [
                { id: 1, stageType: 'INGESTION_VALIDATION', sequenceOrder: 1, status: 'COMPLETED' },
                { id: 2, stageType: 'TEXT_EXTRACTION', sequenceOrder: 2, status: 'COMPLETED' }
            ];

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/processing-jobs/101/stages');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: mockStages
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeProcessingStages(101);
            assert.strictEqual(result.length, 2);
            assert.strictEqual(result[0].stageType, 'INGESTION_VALIDATION');
        });

        it('retryResumeProcessingJob schedules retry for failed job', async () => {
            const mockRetried = {
                id: 101,
                status: 'QUEUED',
                retryCount: 1
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/processing-jobs/101/retry');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: mockRetried
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.retryResumeProcessingJob(101);
            assert.strictEqual(result.status, 'QUEUED');
        });

        it('cancelResumeProcessingJob cancels running job', async () => {
            const mockCancelled = {
                id: 101,
                status: 'CANCELLED',
                isCancelled: true
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/processing-jobs/101/cancel');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        status: 'SUCCESS',
                        data: mockCancelled
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.cancelResumeProcessingJob(101);
            assert.strictEqual(result.status, 'CANCELLED');
            assert.strictEqual(result.isCancelled, true);
        });
    });

    describe('2. Resume Processing Orchestration UI Rendering (ResumeUploadController)', () => {

        it('renders empty state when no pipeline data exists', () => {
            const controller = new ResumeUploadController();
            const mockContainer = {
                innerHTML: '',
                querySelector: () => null
            };

            controller.renderOrchestrationStatus(null, mockContainer);
            assert.ok(mockContainer.innerHTML.includes('Pipeline Not Yet Triggered'));
            assert.ok(mockContainer.innerHTML.includes('Launch Pipeline'));
        });

        it('renders running pipeline with progress bar, stages, and badges', () => {
            const controller = new ResumeUploadController();
            const mockContainer = {
                innerHTML: '',
                querySelector: () => null,
                querySelectorAll: () => []
            };

            const mockData = {
                id: 42,
                jobKey: 'job_doc_42_v1',
                workflowType: 'STANDARD_PIPELINE',
                status: 'RUNNING',
                progressPercentage: 58,
                currentStage: 'SKILL_CANONICALIZATION',
                completedStagesCount: 7,
                totalStagesCount: 12,
                retryCount: 0,
                maxRetries: 3,
                stages: [
                    { id: 1, sequenceOrder: 1, stageType: 'INGESTION_VALIDATION', stageDisplayName: 'Ingestion & Validation', status: 'COMPLETED', durationMs: 45 },
                    { id: 2, sequenceOrder: 2, stageType: 'TEXT_EXTRACTION', stageDisplayName: 'Text Extraction', status: 'COMPLETED', durationMs: 120 },
                    { id: 8, sequenceOrder: 8, stageType: 'SKILL_CANONICALIZATION', stageDisplayName: 'Skill Taxonomy & Matching', status: 'RUNNING', durationMs: 0 }
                ],
                attempts: [
                    { attemptNumber: 1, stageType: 'TEXT_EXTRACTION', status: 'COMPLETED', durationMs: 120, workerId: 'worker-a1b2', executedAt: '2026-11-06T04:00:00' }
                ]
            };

            controller.renderOrchestrationStatus(mockData, mockContainer);
            assert.ok(mockContainer.innerHTML.includes('ru-orch-status-running'));
            assert.ok(mockContainer.innerHTML.includes('58%'));
            assert.ok(mockContainer.innerHTML.includes('SKILL_CANONICALIZATION'));
            assert.ok(mockContainer.innerHTML.includes('worker-a1b2'));
            assert.ok(mockContainer.innerHTML.includes('Cancel Job'));
        });

        it('renders failed pipeline with error category and retry action button', () => {
            const controller = new ResumeUploadController();
            const mockContainer = {
                innerHTML: '',
                querySelector: () => null,
                querySelectorAll: () => []
            };

            const mockData = {
                id: 42,
                jobKey: 'job_doc_42_v1',
                status: 'FAILED',
                progressPercentage: 41,
                lastErrorCategory: 'TRANSIENT_INFRASTRUCTURE',
                lastErrorMessage: 'Database connection reset during extraction',
                stages: [
                    { id: 5, sequenceOrder: 5, stageType: 'CONTACT_EXTRACTION', status: 'FAILED', errorMessage: 'Database connection reset' }
                ],
                attempts: []
            };

            controller.renderOrchestrationStatus(mockData, mockContainer);
            assert.ok(mockContainer.innerHTML.includes('ru-orch-status-failed'));
            assert.ok(mockContainer.innerHTML.includes('TRANSIENT_INFRASTRUCTURE'));
            assert.ok(mockContainer.innerHTML.includes('Database connection reset during extraction'));
            assert.ok(mockContainer.innerHTML.includes('Retry Job'));
        });

        it('startOrchestrationPolling and stopOrchestrationPolling properly manage timers', () => {
            const controller = new ResumeUploadController();
            assert.strictEqual(controller.orchestrationPollTimer, undefined);

            controller.startOrchestrationPolling(99);
            assert.notStrictEqual(controller.orchestrationPollTimer, null);

            controller.stopOrchestrationPolling();
            assert.strictEqual(controller.orchestrationPollTimer, null);
        });
    });
});

