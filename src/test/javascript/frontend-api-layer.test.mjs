import test from 'node:test';
import assert from 'node:assert/strict';

import { apiConfig } from '../../main/resources/static/js/api/api-config.js';
import { normalizeError, ApiError } from '../../main/resources/static/js/api/error-normalizer.js';
import { authManager } from '../../main/resources/static/js/api/auth-manager.js';
import { httpClient, HttpClient } from '../../main/resources/static/js/api/http-client.js';
import { storage } from '../../main/resources/static/js/core/storage.js';

import { authAdapter } from '../../main/resources/static/js/api/adapters/auth.adapter.js';
import { jobsAdapter } from '../../main/resources/static/js/api/adapters/jobs.adapter.js';
import { applicationsAdapter } from '../../main/resources/static/js/api/adapters/applications.adapter.js';
import { interviewsAdapter } from '../../main/resources/static/js/api/adapters/interviews.adapter.js';
import { companyAdapter } from '../../main/resources/static/js/api/adapters/company.adapter.js';
import { billingAdapter } from '../../main/resources/static/js/api/adapters/billing.adapter.js';
import { analyticsAdapter } from '../../main/resources/static/js/api/adapters/analytics.adapter.js';
import { adminAdapter } from '../../main/resources/static/js/api/adapters/admin.adapter.js';
import { integrationsAdapter } from '../../main/resources/static/js/api/adapters/integrations.adapter.js';
import { hirrApi } from '../../main/resources/static/js/api/index.js';

// Setup minimal mock browser storage environment
const mockStorage = new Map();
global.localStorage = {
    getItem(k) { return mockStorage.get(k) || null; },
    setItem(k, v) { mockStorage.set(k, String(v)); },
    removeItem(k) { mockStorage.delete(k); },
    clear() { mockStorage.clear(); }
};
global.sessionStorage = {
    getItem(k) { return mockStorage.get(k) || null; },
    setItem(k, v) { mockStorage.set(k, String(v)); },
    removeItem(k) { mockStorage.delete(k); },
    clear() { mockStorage.clear(); }
};

test('Module 34 — Frontend API Migration & Compatibility Layer Test Suite', async (t) => {

    t.beforeEach(() => {
        mockStorage.clear();
        apiConfig.setBaseUrl(null);
        apiConfig.setVersionPrefix(null);
    });

    // =========================================================================
    // 1. Centralized API Configuration Tests
    // =========================================================================
    await t.test('1. Centralized API Configuration: base URL, versioning and approved origins', async (st) => {
        await st.test('resolves default relative base URL when unconfigured', () => {
            assert.equal(apiConfig.getBaseUrl(), '');
            assert.equal(apiConfig.buildUrl('/api/jobs'), '/api/jobs');
        });

        await st.test('resolves custom base URL when set', () => {
            apiConfig.setBaseUrl('https://api.hyrrapp.com/');
            assert.equal(apiConfig.getBaseUrl(), 'https://api.hyrrapp.com');
            assert.equal(apiConfig.buildUrl('/api/v1/jobs'), 'https://api.hyrrapp.com/api/v1/jobs');
        });

        await st.test('builds canonical v1 endpoints when useVersionPrefix is true', () => {
            apiConfig.setBaseUrl('');
            assert.equal(apiConfig.buildUrl('/api/jobs', true), '/api/v1/jobs');
            assert.equal(apiConfig.buildUrl('/api/v1/jobs', true), '/api/v1/jobs');
        });

        await st.test('identifies approved origins and rejects unapproved external URLs', () => {
            apiConfig.setBaseUrl('https://api.hyrrapp.com');
            assert.equal(apiConfig.isOriginApproved('/api/jobs'), true);
            assert.equal(apiConfig.isOriginApproved('https://api.hyrrapp.com/api/v1/jobs'), true);
            assert.equal(apiConfig.isOriginApproved('https://evil-hacker.com/steal-jwt'), false);
        });

        await st.test('provides category-specific timeouts', () => {
            assert.equal(apiConfig.getTimeout('default'), 15000);
            assert.equal(apiConfig.getTimeout('upload'), 60000);
            assert.equal(apiConfig.getTimeout('export'), 60000);
            assert.equal(apiConfig.getTimeout('health'), 5000);
        });
    });

    // =========================================================================
    // 2. Standardized Error Normalization Tests
    // =========================================================================
    await t.test('2. Standardized Error Normalization', async (st) => {
        await st.test('normalizes timeout into ApiError with TIMEOUT code', () => {
            const abortErr = new Error('The user aborted a request.');
            abortErr.name = 'AbortError';
            const normalized = normalizeError(abortErr);
            assert.ok(normalized instanceof ApiError);
            assert.equal(normalized.code, 'TIMEOUT');
            assert.equal(normalized.status, 0);
            assert.equal(normalized.isTimeout, true);
            assert.equal(normalized.retryable, true);
        });

        await st.test('normalizes network disconnect into NETWORK_ERROR', () => {
            const netErr = new TypeError('Failed to fetch');
            const normalized = normalizeError(netErr);
            assert.equal(normalized.code, 'NETWORK_ERROR');
            assert.equal(normalized.status, 0);
            assert.equal(normalized.isNetworkError, true);
            assert.equal(normalized.retryable, true);
        });

        await st.test('strips Java stack traces and SQL diagnostics from user messages', () => {
            const rawResponse = {
                status: 500,
                headers: new Map([['x-correlation-id', 'test-cor-123']])
            };
            const dirtyData = {
                message: 'org.hibernate.exception.SQLGrammarException: syntax error at or near select *'
            };
            const normalized = normalizeError(null, rawResponse, dirtyData, 'test-cor-123');
            assert.equal(normalized.status, 500);
            assert.equal(normalized.code, 'SERVER_ERROR');
            assert.ok(!normalized.message.includes('org.hibernate'));
            assert.ok(!normalized.message.includes('syntax error'));
            assert.equal(normalized.correlationId, 'test-cor-123');
        });

        await st.test('extracts structured field validation errors', () => {
            const rawResponse = { status: 422 };
            const validationData = {
                message: 'Validation failed',
                errors: [
                    { field: 'email', message: 'Email must be valid' },
                    { field: 'password', message: 'Password too short' }
                ]
            };
            const normalized = normalizeError(null, rawResponse, validationData);
            assert.equal(normalized.code, 'VALIDATION_FAILED');
            assert.equal(normalized.fieldErrors.email, 'Email must be valid');
            assert.equal(normalized.fieldErrors.password, 'Password too short');
        });
    });

    // =========================================================================
    // 3. Authentication & Token Lifecycle Tests
    // =========================================================================
    await t.test('3. Authentication & Token Lifecycle Security', async (st) => {
        await st.test('attaches token to approved origins only', () => {
            storage.setToken('secure-jwt-candidate-token');
            const relativeHeaders = authManager.applyAuthHeaders('/api/jobs');
            assert.equal(relativeHeaders['Authorization'], 'Bearer secure-jwt-candidate-token');

            const unapprovedHeaders = authManager.applyAuthHeaders('https://external-phishing.org/leak');
            assert.equal(unapprovedHeaders['Authorization'], undefined);
        });

        await st.test('injects active tenant context (X-Company-ID)', () => {
            storage.setActiveCompanyId(42);
            const headers = authManager.applyAuthHeaders('/api/company/42/jobs');
            assert.equal(headers['X-Company-ID'], '42');
            storage.clearActiveCompany();
        });

        await st.test('executes single-flight refresh mutex preventing refresh storms', async () => {
            storage.setToken('expired-access-token');
            storage.setRefreshToken('valid-refresh-token');

            let refreshCalls = 0;
            const originalFetch = global.fetch;
            global.fetch = async (url, opts) => {
                if (url.includes('/api/auth/refresh')) {
                    refreshCalls++;
                    await new Promise(r => setTimeout(r, 50));
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: {
                                accessToken: 'brand-new-rotated-access-token',
                                refreshToken: 'brand-new-rotated-refresh-token',
                                user: { id: 10, email: 'candidate@example.com' }
                            }
                        })
                    };
                }
                return { ok: false, status: 404 };
            };

            try {
                // Simulate 5 simultaneous requests hitting 401 and attempting refresh
                const results = await Promise.all([
                    authManager.refreshToken(),
                    authManager.refreshToken(),
                    authManager.refreshToken(),
                    authManager.refreshToken(),
                    authManager.refreshToken()
                ]);

                assert.equal(refreshCalls, 1, 'Single-flight mutex must execute refresh only once');
                results.forEach(res => assert.equal(res, 'brand-new-rotated-access-token'));
                assert.equal(storage.getToken(), 'brand-new-rotated-access-token');
                assert.equal(storage.getRefreshToken(), 'brand-new-rotated-refresh-token');
            } finally {
                global.fetch = originalFetch;
            }
        });

        await st.test('clears auth on refresh failure and notifies session expired', async () => {
            storage.setToken('bad-token');
            storage.setRefreshToken('expired-refresh-token');

            let expiredNotificationReceived = false;
            const unsubscribe = authManager.subscribe((event) => {
                if (event === 'session-expired') expiredNotificationReceived = true;
            });

            const originalFetch = global.fetch;
            global.fetch = async () => ({
                ok: false,
                status: 401,
                json: async () => ({ message: 'Refresh token invalid' })
            });

            try {
                await assert.rejects(async () => {
                    await authManager.refreshToken();
                });
                assert.equal(storage.getToken(), null);
                assert.equal(storage.getRefreshToken(), null);
                assert.equal(expiredNotificationReceived, true);
            } finally {
                global.fetch = originalFetch;
                unsubscribe();
            }
        });
    });

    // =========================================================================
    // 4. HttpClient Request Lifecycle & Safe Retries Tests
    // =========================================================================
    await t.test('4. HttpClient Core Capabilities', async (st) => {
        const client = new HttpClient();

        await st.test('safely encodes complex query params and handles arrays', () => {
            const url = client.appendQueryParams('/api/v1/jobs', {
                q: 'Java Developer',
                page: 0,
                skills: ['Spring', 'PostgreSQL'],
                remote: true,
                empty: null
            });
            assert.ok(url.includes('q=Java+Developer') || url.includes('q=Java%20Developer'));
            assert.ok(url.includes('page=0'));
            assert.ok(url.includes('skills=Spring'));
            assert.ok(url.includes('skills=PostgreSQL'));
            assert.ok(url.includes('remote=true'));
            assert.ok(!url.includes('empty'));
        });

        await st.test('omits Content-Type header on FormData multipart uploads', async () => {
            let capturedHeaders = null;
            const originalFetch = global.fetch;
            global.fetch = async (url, opts) => {
                capturedHeaders = opts.headers;
                return {
                    ok: true,
                    status: 200,
                    headers: new Map(),
                    json: async () => ({ success: true, data: { id: 101 } })
                };
            };

            // Minimal FormData mock for Node
            class MockFormData {
                append(k, v) {}
            }
            global.FormData = MockFormData;
            const fd = new MockFormData();

            try {
                await client.upload('/api/resume/upload', fd);
                assert.equal(capturedHeaders['Content-Type'], undefined, 'Must not override browser multipart boundary');
                assert.ok(capturedHeaders['X-Correlation-ID']);
            } finally {
                global.fetch = originalFetch;
            }
        });

        await st.test('downloads blob responses and extracts filename from Content-Disposition', async () => {
            const originalFetch = global.fetch;
            global.fetch = async () => ({
                ok: true,
                status: 200,
                headers: new Map([
                    ['content-type', 'text/csv'],
                    ['content-disposition', 'attachment; filename="hiring-funnel-2026.csv"']
                ]),
                blob: async () => ({ size: 1024, type: 'text/csv' })
            });

            try {
                const blob = await client.download('/api/v1/analytics/company/reports/export?format=CSV');
                assert.equal(blob.filename, 'hiring-funnel-2026.csv');
            } finally {
                global.fetch = originalFetch;
            }
        });

        await st.test('safe retry policy: retries GET on 503 but NEVER retries POST mutations', async () => {
            let getAttempts = 0;
            let postAttempts = 0;

            const originalFetch = global.fetch;
            global.fetch = async (url, opts) => {
                if (opts.method === 'GET') {
                    getAttempts++;
                    if (getAttempts < 2) {
                        return { ok: false, status: 503, headers: new Map(), json: async () => ({}) };
                    }
                    return { ok: true, status: 200, headers: new Map(), json: async () => ({ success: true, data: 'ok' }) };
                }
                if (opts.method === 'POST') {
                    postAttempts++;
                    return { ok: false, status: 503, headers: new Map(), json: async () => ({}) };
                }
            };

            try {
                // Idempotent GET should retry and succeed
                const getResult = await client.get('/api/v1/jobs');
                assert.equal(getResult.data, 'ok');
                assert.equal(getAttempts, 2);

                // Non-idempotent POST mutation must fail on first attempt without auto-retrying
                await assert.rejects(async () => {
                    await client.post('/api/v1/subscriptions/upgrade', { planId: 3 });
                });
                assert.equal(postAttempts, 1, 'POST mutation must not be auto-retried');
            } finally {
                global.fetch = originalFetch;
            }
        });
    });

    // =========================================================================
    // 5. Feature Adapters Verification
    // =========================================================================
    await t.test('5. Feature Adapters & Domain Integration', async (st) => {

        await st.test('jobsAdapter supports search and dynamic job forms', async () => {
            let capturedUrl = null;
            let capturedMethod = null;

            const originalRequest = httpClient.request;
            httpClient.request = async (endpoint, opts = {}) => {
                capturedUrl = endpoint;
                capturedMethod = opts.method || 'GET';
                return { success: true, data: { items: [] } };
            };

            try {
                await jobsAdapter.searchJobs({ q: 'Architect', page: 1 });
                assert.equal(capturedUrl, '/api/v1/jobs');
                assert.equal(capturedMethod, 'GET');

                // Dynamic Job Form - Candidate
                await jobsAdapter.getPublishedFormForJob(99);
                assert.equal(capturedUrl, '/api/jobs/99/application-form');

                // Dynamic Job Form - Validate answers
                await jobsAdapter.validateJobFormSubmission(99, 1, { experienceYears: 5 });
                assert.equal(capturedUrl, '/api/jobs/99/application-form/validate');
                assert.equal(capturedMethod, 'POST');

                // Dynamic Job Form - Recruiter
                await jobsAdapter.createJobForm(10, { title: 'Engineer Screening' });
                assert.equal(capturedUrl, '/api/company/10/forms');

                await jobsAdapter.publishJobForm(10, 5, 'V2 release');
                assert.equal(capturedUrl, '/api/company/10/forms/5/publish');

                // Centralized Job Management (Module 04)
                await jobsAdapter.createJob({ title: 'Senior Lead' });
                assert.equal(capturedUrl, '/api/v1/jobs/manage');
                assert.equal(capturedMethod, 'POST');

                await jobsAdapter.updateJob(101, { title: 'Principal Lead' });
                assert.equal(capturedUrl, '/api/v1/jobs/manage/101');
                assert.equal(capturedMethod, 'PUT');

                await jobsAdapter.updateJobStatus(101, 'PUBLISHED');
                assert.equal(capturedUrl, '/api/v1/jobs/manage/101/status');
                assert.equal(capturedMethod, 'PATCH');

                await jobsAdapter.getMyIndividualJobs(0, 10);
                assert.equal(capturedUrl, '/api/v1/jobs/manage/mine');
                assert.equal(capturedMethod, 'GET');

                await jobsAdapter.getCompanyManagementJobs(10, 0, 10);
                assert.equal(capturedUrl, '/api/v1/jobs/manage/company/10');
                assert.equal(capturedMethod, 'GET');

                await jobsAdapter.getJobManagementStats(10);
                assert.equal(capturedUrl, '/api/v1/jobs/manage/stats');
                assert.equal(capturedMethod, 'GET');

                await jobsAdapter.deleteJob(101);
                assert.equal(capturedUrl, '/api/v1/jobs/manage/101');
                assert.equal(capturedMethod, 'DELETE');
            } finally {
                httpClient.request = originalRequest;
            }
        });

        await st.test('billingAdapter preserves Free: ₹1, Premium: ₹5, Pro: ₹15 plans and forbids mutation retries', async () => {
            assert.equal(billingAdapter.PLAN_TIERS.FREE.priceInr, 1.00);
            assert.equal(billingAdapter.PLAN_TIERS.PREMIUM.priceInr, 5.00);
            assert.equal(billingAdapter.PLAN_TIERS.PRO.priceInr, 15.00);

            let capturedOptions = null;
            const originalPost = httpClient.post;
            httpClient.post = async (endpoint, body, opts) => {
                capturedOptions = opts;
                return { success: true };
            };

            try {
                await billingAdapter.upgradePlan({ planId: 2 });
                assert.equal(capturedOptions.idempotent, false);
                assert.equal(capturedOptions.retries, 0);
            } finally {
                httpClient.post = originalPost;
            }
        });

        await st.test('analyticsAdapter bridges Module 33 dashboard and report downloads', async () => {
            let capturedDownloadUrl = null;
            const originalDownload = httpClient.download;
            httpClient.download = async (url, opts) => {
                capturedDownloadUrl = url;
                return { size: 512, filename: 'funnel-report.csv' };
            };

            try {
                const res = await analyticsAdapter.exportCompanyReport('HIRING_FUNNEL', 'CSV');
                assert.equal(capturedDownloadUrl, '/api/v1/analytics/company/reports/export');
                assert.equal(res.filename, 'funnel-report.csv');
            } finally {
                httpClient.download = originalDownload;
            }
        });

        await st.test('hirrApi provides authoritative centralized access to all services', () => {
            assert.ok(hirrApi.config);
            assert.ok(hirrApi.auth);
            assert.ok(hirrApi.http);
            assert.ok(hirrApi.authService);
            assert.ok(hirrApi.jobsService);
            assert.ok(hirrApi.applicationsService);
            assert.ok(hirrApi.interviewsService);
            assert.ok(hirrApi.companyService);
            assert.ok(hirrApi.billingService);
            assert.ok(hirrApi.analyticsService);
            assert.ok(hirrApi.adminService);
            assert.ok(hirrApi.integrationsService);
        });
    });
});
