import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeMonitoringApi } from '../app/admin/resume-monitoring/resume-monitoring.api.js';
import { ResumeMonitoringController } from '../app/admin/resume-monitoring/resume-monitoring.js';

describe('Module 24 — Resume Processing Operations, Monitoring & Observability Frontend Tests', () => {

    describe('1. ResumeMonitoringApi Client Endpoints', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        afterEach(() => {
            globalThis.fetch = originalFetch;
        });

        it('getOverviewMetrics sends GET request to /api/v1/admin/resume-monitoring/overview with window parameter', async () => {
            const mockMetrics = {
                totalJobsCount: 120,
                queuedJobsCount: 5,
                runningJobsCount: 2,
                completedJobsCount: 105,
                failedJobsCount: 8,
                successRatePercentage: 92.9,
                failureRatePercentage: 7.1,
                averageDurationMs: 1250,
                subsystemHealthStatus: 'UP'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.startsWith('/api/v1/admin/resume-monitoring/overview'));
                assert.ok(url.includes('timeWindowMinutes=1440'));
                assert.strictEqual(options.method, 'GET');
                assert.strictEqual(options.headers.Accept, 'application/json');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockMetrics })
                };
            };

            const metrics = await ResumeMonitoringApi.getOverviewMetrics(1440);
            assert.strictEqual(metrics.totalJobsCount, 120);
            assert.strictEqual(metrics.completedJobsCount, 105);
            assert.strictEqual(metrics.successRatePercentage, 92.9);
            assert.strictEqual(metrics.subsystemHealthStatus, 'UP');
        });

        it('listProcessingJobs sends GET request to /api/v1/admin/resume-monitoring/jobs with query parameters', async () => {
            const mockPage = {
                content: [
                    { id: 101, jobKey: 'job_1_abc', status: 'RUNNING', currentStage: 'TEXT_EXTRACTION', progressPercentage: 16 },
                    { id: 102, jobKey: 'job_2_def', status: 'COMPLETED', currentStage: 'FINALIZATION', progressPercentage: 100 }
                ],
                totalElements: 2,
                totalPages: 1,
                number: 0
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.startsWith('/api/v1/admin/resume-monitoring/jobs'));
                assert.ok(url.includes('status=RUNNING'));
                assert.ok(url.includes('stage=TEXT_EXTRACTION'));
                assert.ok(url.includes('search=abc'));
                assert.ok(url.includes('page=0'));
                assert.ok(url.includes('size=20'));
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockPage })
                };
            };

            const result = await ResumeMonitoringApi.listProcessingJobs({
                status: 'RUNNING',
                stage: 'TEXT_EXTRACTION',
                search: 'abc',
                page: 0,
                size: 20
            });

            assert.strictEqual(result.totalElements, 2);
            assert.strictEqual(result.content.length, 2);
            assert.strictEqual(result.content[0].jobKey, 'job_1_abc');
        });

        it('getJobDetail sends GET request to /api/v1/admin/resume-monitoring/jobs/{jobId}', async () => {
            const mockDetail = {
                id: 55,
                jobKey: 'job_55_sample',
                correlationId: 'corr-55',
                status: 'FAILED',
                currentStage: 'CONTACT_EXTRACTION',
                candidateIdMasked: 'Candidate #101',
                retryCount: 1,
                maxRetries: 3,
                isRetryEligible: true,
                stages: [
                    { sequenceOrder: 1, displayName: 'Ingestion & Validation', status: 'COMPLETED', durationMs: 100 },
                    { sequenceOrder: 2, displayName: 'Deterministic Text Extraction', status: 'FAILED', sanitizedErrorMessage: 'Read timeout' }
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/admin/resume-monitoring/jobs/55');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockDetail })
                };
            };

            const detail = await ResumeMonitoringApi.getJobDetail(55);
            assert.strictEqual(detail.id, 55);
            assert.strictEqual(detail.status, 'FAILED');
            assert.strictEqual(detail.candidateIdMasked, 'Candidate #101');
            assert.strictEqual(detail.stages.length, 2);
            assert.strictEqual(detail.isRetryEligible, true);
        });

        it('getFailureAnalysis sends GET request to /api/v1/admin/resume-monitoring/failures', async () => {
            const mockFailures = {
                totalFailedJobs: 5,
                recoverableFailures: 3,
                unrecoverableFailures: 2,
                failuresByStage: { TEXT_EXTRACTION: 3, CONTACT_EXTRACTION: 2 },
                failuresByCategory: { TRANSIENT_INFRASTRUCTURE: 3, SECURITY_SCAN_REJECTION: 2 }
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/admin/resume-monitoring/failures');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockFailures })
                };
            };

            const data = await ResumeMonitoringApi.getFailureAnalysis();
            assert.strictEqual(data.totalFailedJobs, 5);
            assert.strictEqual(data.recoverableFailures, 3);
            assert.strictEqual(data.failuresByStage['TEXT_EXTRACTION'], 3);
        });

        it('retryJob sends POST request to /api/v1/admin/resume-monitoring/jobs/{jobId}/retry with payload', async () => {
            const mockResult = {
                jobId: 55,
                previousStatus: 'FAILED',
                newStatus: 'QUEUED',
                retryCount: 2,
                resetStagesCount: 1,
                message: 'Job #55 successfully requeued'
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/admin/resume-monitoring/jobs/55/retry');
                assert.strictEqual(options.method, 'POST');
                assert.strictEqual(options.headers['Content-Type'], 'application/json');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.reason, 'Storage connection fixed');
                assert.strictEqual(body.confirmed, true);
                assert.strictEqual(body.resetFailedStagesOnly, true);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockResult })
                };
            };

            const res = await ResumeMonitoringApi.retryJob(55, {
                reason: 'Storage connection fixed',
                resetFailedStagesOnly: true,
                confirmed: true
            });

            assert.strictEqual(res.jobId, 55);
            assert.strictEqual(res.newStatus, 'QUEUED');
            assert.strictEqual(res.resetStagesCount, 1);
        });

        it('getSubsystemHealth sends GET request to /api/v1/admin/resume-monitoring/health', async () => {
            const mockHealth = {
                status: 'DEGRADED',
                databaseConnectivity: true,
                activeRunningWorkers: 4,
                queuedBacklogCount: 65,
                staleJobsCount: 1,
                warnings: ['Queue backlog elevated', 'Stale worker lease detected']
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/admin/resume-monitoring/health');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockHealth })
                };
            };

            const health = await ResumeMonitoringApi.getSubsystemHealth();
            assert.strictEqual(health.status, 'DEGRADED');
            assert.strictEqual(health.databaseConnectivity, true);
            assert.strictEqual(health.queuedBacklogCount, 65);
            assert.strictEqual(health.warnings.length, 2);
        });

        it('getRecentActivities sends GET request to /api/v1/admin/resume-monitoring/activities', async () => {
            const mockActivities = [
                { id: 1, action: 'JOB_STATE_TRANSITION', jobId: 55, details: 'Job transitioned to COMPLETED' }
            ];

            globalThis.fetch = async (url, options) => {
                assert.ok(url.startsWith('/api/v1/admin/resume-monitoring/activities'));
                assert.ok(url.includes('limit=10'));
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockActivities })
                };
            };

            const activities = await ResumeMonitoringApi.getRecentActivities(10);
            assert.strictEqual(activities.length, 1);
            assert.strictEqual(activities[0].action, 'JOB_STATE_TRANSITION');
        });
    });

    describe('2. ResumeMonitoringController Pure Logic & Formatting Helpers', () => {

        it('formatStatusBadge produces accurate badges for all job states', () => {
            assert.ok(ResumeMonitoringController.formatStatusBadge('QUEUED').includes('st-queued'));
            assert.ok(ResumeMonitoringController.formatStatusBadge('RUNNING').includes('st-running'));
            assert.ok(ResumeMonitoringController.formatStatusBadge('COMPLETED').includes('st-completed'));
            assert.ok(ResumeMonitoringController.formatStatusBadge('FAILED').includes('st-failed'));
            assert.ok(ResumeMonitoringController.formatStatusBadge('RETRY_WAIT').includes('st-retry'));
            assert.ok(ResumeMonitoringController.formatStatusBadge('CANCELLED').includes('st-cancelled'));
        });

        it('formatStageStatusBadge produces correct labels and badges', () => {
            assert.ok(ResumeMonitoringController.formatStageStatusBadge('COMPLETED').includes('Done'));
            assert.ok(ResumeMonitoringController.formatStageStatusBadge('RUNNING').includes('Running'));
            assert.ok(ResumeMonitoringController.formatStageStatusBadge('FAILED').includes('Failed'));
            assert.ok(ResumeMonitoringController.formatStageStatusBadge('SKIPPED').includes('Skipped'));
            assert.ok(ResumeMonitoringController.formatStageStatusBadge('PENDING').includes('Pending'));
        });

        it('formatDuration converts milliseconds into human-readable notation', () => {
            assert.strictEqual(ResumeMonitoringController.formatDuration(0), '0s');
            assert.strictEqual(ResumeMonitoringController.formatDuration(null), '0s');
            assert.strictEqual(ResumeMonitoringController.formatDuration(450), '450ms');
            assert.strictEqual(ResumeMonitoringController.formatDuration(1200), '1.2s');
            assert.strictEqual(ResumeMonitoringController.formatDuration(5000), '5.0s');
        });

        it('escapeHtml protects against XSS character injection', () => {
            const raw = '<img src=x onerror=alert(1)> & "quotes"';
            const escaped = ResumeMonitoringController.escapeHtml(raw);
            assert.strictEqual(escaped, '&lt;img src=x onerror=alert(1)&gt; &amp; &quot;quotes&quot;');
            assert.strictEqual(ResumeMonitoringController.escapeHtml(null), '');
            assert.strictEqual(ResumeMonitoringController.escapeHtml(undefined), '');
        });

        it('validateRetryPayload enforces required operator justification and confirmation', () => {
            // Null or missing payload
            assert.strictEqual(ResumeMonitoringController.validateRetryPayload(null).valid, false);

            // Missing reason
            const noReason = ResumeMonitoringController.validateRetryPayload({ reason: '   ', confirmed: true });
            assert.strictEqual(noReason.valid, false);
            assert.strictEqual(noReason.error, 'Administrative justification / reason is required');

            // Unconfirmed payload
            const unconfirmed = ResumeMonitoringController.validateRetryPayload({ reason: 'Resolved storage timeout', confirmed: false });
            assert.strictEqual(unconfirmed.valid, false);
            assert.strictEqual(unconfirmed.error, 'Explicit confirmation is required');

            // Valid payload
            const valid = ResumeMonitoringController.validateRetryPayload({ reason: 'Resolved storage timeout', confirmed: true });
            assert.strictEqual(valid.valid, true);
        });
    });

    describe('3. ResumeMonitoringController State & Queue Loading', () => {

        it('loadJobs populates controller state and pagination metadata', async () => {
            const mockApi = {
                listProcessingJobs: async (params) => {
                    assert.strictEqual(params.page, 2);
                    return {
                        content: [
                            { id: 201, jobKey: 'job_201', status: 'COMPLETED' },
                            { id: 202, jobKey: 'job_202', status: 'RUNNING' }
                        ],
                        totalElements: 45,
                        totalPages: 5,
                        number: 2
                    };
                }
            };

            const controller = { ...ResumeMonitoringController };
            controller.api = mockApi;
            controller.state = {
                ...ResumeMonitoringController.state,
                pageSize: 10
            };

            await controller.loadJobs(2);

            assert.strictEqual(controller.state.jobs.length, 2);
            assert.strictEqual(controller.state.currentPage, 2);
            assert.strictEqual(controller.state.totalPages, 5);
            assert.strictEqual(controller.state.totalElements, 45);
        });
    });
});

