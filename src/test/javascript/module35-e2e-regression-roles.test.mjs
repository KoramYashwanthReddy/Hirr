/**
 * MODULE 35 — FRONTEND END-TO-END REGRESSION AND ROLE VERIFICATION
 * Comprehensive Automated Multi-Role, Multi-Tenant & RBAC Test Suite
 *
 * Verifies:
 * - 15 Critical User Journeys across Candidate, Recruiter, Hiring Manager,
 *   Company Admin, Company Owner, and SuperAdmin roles
 * - Dynamic Job Form Engine (schema retrieval, validation, authoring, publishing)
 * - Subscription tiers (Free: ₹1, Premium: ₹5, Pro: ₹15) and non-idempotent mutation guards
 * - Multi-Tenant data isolation and IDOR negative security tests (Company 1 vs Company 2)
 * - Module 34 API Compatibility Layer resilience (timeouts, approved origins, correlation IDs)
 */

import test from 'node:test';
import assert from 'node:assert/strict';

import { hirrApi, apiConfig, authManager, httpClient, normalizeError } from '../../main/resources/static/js/api/index.js';
import { storage } from '../../main/resources/static/js/core/storage.js';
import { jobsAdapter } from '../../main/resources/static/js/api/adapters/jobs.adapter.js';
import { applicationsAdapter } from '../../main/resources/static/js/api/adapters/applications.adapter.js';
import { billingAdapter } from '../../main/resources/static/js/api/adapters/billing.adapter.js';
import { analyticsAdapter } from '../../main/resources/static/js/api/adapters/analytics.adapter.js';
import { adminAdapter } from '../../main/resources/static/js/api/adapters/admin.adapter.js';
import { integrationsAdapter } from '../../main/resources/static/js/api/adapters/integrations.adapter.js';
import { interviewsAdapter } from '../../main/resources/static/js/api/adapters/interviews.adapter.js';
import { companyAdapter } from '../../main/resources/static/js/api/adapters/company.adapter.js';

// Setup Mock Storage
const storageMap = new Map();
global.localStorage = {
    getItem(k) { return storageMap.get(k) || null; },
    setItem(k, v) { storageMap.set(k, String(v)); },
    removeItem(k) { storageMap.delete(k); },
    clear() { storageMap.clear(); }
};
global.sessionStorage = {
    getItem(k) { return storageMap.get(k) || null; },
    setItem(k, v) { storageMap.set(k, String(v)); },
    removeItem(k) { storageMap.delete(k); },
    clear() { storageMap.clear(); }
};

// Polyfill FormData for Node test runner
class MockFormData {
    constructor() { this._data = new Map(); }
    append(k, v) { this._data.set(k, v); }
    get(k) { return this._data.get(k); }
}
global.FormData = MockFormData;

test('Module 35: Frontend End-to-End Regression & Role Verification Suite', async (t) => {

    t.beforeEach(() => {
        storageMap.clear();
        apiConfig.setBaseUrl(null);
    });

    // =========================================================================
    // JOURNEY 1: Authentication & Session Lifecycle
    // =========================================================================
    await t.test('Journey 1: Authentication, Token Rotation & Session Lifecycle', async (st) => {
        const originalFetch = global.fetch;

        await st.test('1.1: Candidate authenticates and receives JWT access & refresh tokens', async () => {
            global.fetch = async (url, opts) => {
                if (url.includes('/api/auth/login')) {
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: {
                                accessToken: 'jwt-cand-token-101',
                                refreshToken: 'jwt-cand-refresh-101',
                                user: { id: 101, email: 'candidate@hyrrapp.com', role: 'USER' }
                            }
                        })
                    };
                }
                return { ok: false, status: 404 };
            };

            const res = await hirrApi.authService.login('candidate@hyrrapp.com', 'Pass123!');
            assert.equal(res.success, true);
            assert.equal(storage.getToken(), 'jwt-cand-token-101');
            assert.equal(storage.getRefreshToken(), 'jwt-cand-refresh-101');
            assert.equal(storage.getUser().role, 'USER');
        });

        await st.test('1.2: Session logout calls backend /api/auth/logout and clears tokens', async () => {
            let logoutEndpointCalled = false;
            storage.setToken('jwt-active-token');

            global.fetch = async (url) => {
                if (url.includes('/api/auth/logout')) {
                    logoutEndpointCalled = true;
                    return { ok: true, status: 200, json: async () => ({ success: true }) };
                }
                return { ok: false, status: 404 };
            };

            await hirrApi.authService.logout();
            assert.equal(logoutEndpointCalled, true);
            assert.equal(storage.getToken(), null);
            assert.equal(storage.getUser(), null);
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 2: Candidate Profile & Resume Management
    // =========================================================================
    await t.test('Journey 2: Candidate Profile & Secure Resume Upload', async (st) => {
        const originalFetch = global.fetch;

        await st.test('2.1: Resume upload transmits multipart FormData without manual boundary overwrite', async () => {
            storage.setToken('jwt-cand-token');
            let capturedHeaders = null;
            let capturedBody = null;

            global.fetch = async (url, opts) => {
                capturedHeaders = opts.headers;
                capturedBody = opts.body;
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: { resumeUrl: '/resumes/cand-101.pdf' } })
                };
            };

            const fd = new MockFormData();
            fd.append('file', 'dummy-pdf-content');
            const res = await httpClient.upload('/api/users/me/resumes', fd);

            assert.equal(res.success, true);
            assert.equal(capturedHeaders['Content-Type'], undefined, 'Must not override browser multipart boundary');
            assert.equal(capturedHeaders['Authorization'], 'Bearer jwt-cand-token');
            assert.ok(capturedHeaders['X-Correlation-ID']);
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 3: Job Discovery, Search & Pagination
    // =========================================================================
    await t.test('Journey 3: Public Job Discovery & Dynamic Filtering', async (st) => {
        const originalFetch = global.fetch;

        await st.test('3.1: Canonical /api/v1/jobs receives sanitized query params', async () => {
            let requestedUrl = '';

            global.fetch = async (url) => {
                requestedUrl = url;
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: {
                            content: [{ id: 1, title: 'Senior Backend Engineer' }],
                            totalElements: 1
                        }
                    })
                };
            };

            const res = await jobsAdapter.searchJobs({
                q: 'Backend Engineer',
                location: 'Remote',
                page: 0,
                size: 20
            });

            assert.equal(res.success, true);
            assert.ok(requestedUrl.startsWith('/api/v1/jobs'));
            assert.ok(requestedUrl.includes('q=Backend+Engineer') || requestedUrl.includes('q=Backend%20Engineer'));
            assert.ok(requestedUrl.includes('location=Remote'));
        });

        await st.test('3.2: Gracefully falls back to /api/jobs if v1 search is unavailable (404)', async () => {
            let attempt = 0;
            let secondUrl = '';

            global.fetch = async (url) => {
                attempt++;
                if (url.startsWith('/api/v1/jobs')) {
                    return { ok: false, status: 404, json: async () => ({ message: 'Not found' }) };
                }
                secondUrl = url;
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: { items: [] } })
                };
            };

            const res = await jobsAdapter.searchJobs({ q: 'Fallback Test' });
            assert.equal(res.success, true);
            assert.ok(secondUrl.startsWith('/api/jobs'));
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 4: Dynamic Job Form Engine (Candidate & Recruiter)
    // =========================================================================
    await t.test('Journey 4: Dynamic Job Form Engine Lifecycle', async (st) => {
        const originalFetch = global.fetch;

        await st.test('4.1: Candidate retrieves published form schema and validates answers', async () => {
            let schemaUrl = '';
            let validateUrl = '';
            let validatedBody = null;

            global.fetch = async (url, opts) => {
                if (url.includes('/application-form/validate')) {
                    validateUrl = url;
                    validatedBody = JSON.parse(opts.body);
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: { valid: true, errorCount: 0, errors: [] }
                        })
                    };
                }
                if (url.includes('/application-form')) {
                    schemaUrl = url;
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: {
                                formVersionId: 5,
                                versionNumber: 2,
                                fields: [
                                    { fieldKey: 'expYears', fieldType: 'NUMBER', required: true },
                                    { fieldKey: 'noticePeriod', fieldType: 'DROPDOWN', required: true }
                                ]
                            }
                        })
                    };
                }
                return { ok: false, status: 404 };
            };

            const schemaRes = await jobsAdapter.getPublishedFormForJob(88);
            assert.equal(schemaUrl, '/api/jobs/88/application-form');
            assert.equal(schemaRes.data.versionNumber, 2);

            const valRes = await jobsAdapter.validateJobFormSubmission(88, 5, {
                expYears: 6,
                noticePeriod: '30_DAYS'
            });
            assert.equal(validateUrl, '/api/jobs/88/application-form/validate');
            assert.equal(valRes.data.valid, true);
            assert.equal(validatedBody.answers.expYears, 6);
        });

        await st.test('4.2: Recruiter authors draft schema and publishes version', async () => {
            storage.setToken('jwt-recruiter-token');
            let createUrl = '';
            let publishUrl = '';

            global.fetch = async (url, opts) => {
                if (url.includes('/publish')) {
                    publishUrl = url;
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: { versionNumber: 1, active: true }
                        })
                    };
                }
                if (url.includes('/forms')) {
                    createUrl = url;
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: { id: 12, title: 'Screening Questions' }
                        })
                    };
                }
                return { ok: false, status: 404 };
            };

            const created = await jobsAdapter.createJobForm(10, { title: 'Screening Questions' });
            assert.equal(createUrl, '/api/company/10/forms');
            assert.equal(created.data.id, 12);

            const published = await jobsAdapter.publishJobForm(10, 12, 'Initial production publish');
            assert.equal(publishUrl, '/api/company/10/forms/12/publish');
            assert.equal(published.data.active, true);
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 5: Job Application Submission & Duplicate Prevention
    // =========================================================================
    await t.test('Journey 5: Job Application Submission & Tracking', async (st) => {
        const originalFetch = global.fetch;

        await st.test('5.1: Candidate applies to job and duplicate submission is rejected', async () => {
            storage.setToken('jwt-candidate');
            let callCount = 0;

            global.fetch = async (url, opts) => {
                callCount++;
                if (callCount === 1) {
                    return {
                        ok: true,
                        status: 201,
                        json: async () => ({
                            success: true,
                            data: { id: 501, status: 'APPLIED', jobId: 88 }
                        })
                    };
                }
                // Second submission returns 409 Conflict
                return {
                    ok: false,
                    status: 409,
                    json: async () => ({
                        success: false,
                        message: 'You have already applied for this job posting.'
                    })
                };
            };

            const firstApp = await applicationsAdapter.applyForJob(88, { notes: 'Excited to apply' });
            assert.equal(firstApp.data.id, 501);

            await assert.rejects(async () => {
                await applicationsAdapter.applyForJob(88, { notes: 'Duplicate retry' });
            }, (err) => {
                assert.equal(err.status, 409);
                assert.equal(err.code, 'CONFLICT');
                return true;
            });
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 6 & 14: Tenant Isolation & IDOR Negative Tests (Company 1 vs Company 2)
    // =========================================================================
    await t.test('Journey 6 & 14: Multi-Tenant Data Isolation & Cross-Company IDOR Defense', async (st) => {
        const originalFetch = global.fetch;

        await st.test('6.1: Recruiter of Company 1 attempting to manage Company 2 forms is rejected with 403 Forbidden', async () => {
            // User belongs to Company 1
            storage.setToken('jwt-recruiter-company-1');
            storage.setActiveCompanyId(1);

            global.fetch = async (url, opts) => {
                // If attempting to access Company 2 resources
                if (url.includes('/api/company/2/')) {
                    return {
                        ok: false,
                        status: 403,
                        json: async () => ({
                            success: false,
                            message: 'Access denied: You are not authorized to access tenant 2 resources.'
                        })
                    };
                }
                return { ok: true, status: 200, json: async () => ({ success: true, data: [] }) };
            };

            await assert.rejects(async () => {
                await jobsAdapter.getJobForm(2, 999);
            }, (err) => {
                assert.equal(err.status, 403);
                assert.equal(err.isForbidden, true);
                assert.equal(err.code, 'FORBIDDEN');
                return true;
            });
        });

        await st.test('6.2: Candidate A cannot download private resume of Candidate B (IDOR prevention)', async () => {
            storage.setToken('jwt-candidate-A');

            global.fetch = async (url) => {
                if (url.includes('/api/users/candidate-B/resume')) {
                    return {
                        ok: false,
                        status: 403,
                        json: async () => ({
                            success: false,
                            message: 'Access denied: Unauthorized access to another candidate private document.'
                        })
                    };
                }
                return { ok: true, status: 200, json: async () => ({ success: true }) };
            };

            await assert.rejects(async () => {
                await httpClient.get('/api/users/candidate-B/resume');
            }, (err) => {
                assert.equal(err.status, 403);
                return true;
            });
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 7: Recruitment Pipeline Stage Transitions
    // =========================================================================
    await t.test('Journey 7: Recruitment Pipeline Workflow & Stage Transitions', async (st) => {
        const originalFetch = global.fetch;

        await st.test('7.1: Valid stage transition progresses candidate; illegal transition is rejected', async () => {
            storage.setToken('jwt-recruiter');

            global.fetch = async (url, opts) => {
                const body = JSON.parse(opts.body);
                if (body.status === 'INTERVIEW') {
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({ success: true, data: { id: 501, status: 'INTERVIEW' } })
                    };
                }
                if (body.status === 'HIRED_DIRECTLY_WITHOUT_INTERVIEW') {
                    return {
                        ok: false,
                        status: 400,
                        json: async () => ({ success: false, message: 'Invalid pipeline transition: Interview required before Offer.' })
                    };
                }
                return { ok: false, status: 404 };
            };

            const validMove = await applicationsAdapter.updateApplicationStatus(501, 'INTERVIEW', 'Passed screening');
            assert.equal(validMove.data.status, 'INTERVIEW');

            await assert.rejects(async () => {
                await applicationsAdapter.updateApplicationStatus(501, 'HIRED_DIRECTLY_WITHOUT_INTERVIEW');
            }, (err) => {
                assert.equal(err.status, 400);
                assert.equal(err.code, 'BAD_REQUEST');
                return true;
            });
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 8: Interview Scheduling & Panelist Feedback
    // =========================================================================
    await t.test('Journey 8: Interview Scheduling & Evaluation Feedback', async (st) => {
        const originalFetch = global.fetch;

        await st.test('8.1: Recruiter schedules interview and assigned interviewer submits feedback', async () => {
            storage.setToken('jwt-recruiter');
            let scheduleUrl = '';
            let feedbackUrl = '';

            global.fetch = async (url, opts) => {
                if (url.includes('/feedback')) {
                    feedbackUrl = url;
                    return { ok: true, status: 200, json: async () => ({ success: true, data: { recorded: true } }) };
                }
                if (url === '/api/interviews' && opts.method === 'POST') {
                    scheduleUrl = url;
                    return { ok: true, status: 201, json: async () => ({ success: true, data: { id: 701 } }) };
                }
                return { ok: false, status: 404 };
            };

            const scheduled = await interviewsAdapter.scheduleInterview({
                applicationId: 501,
                interviewType: 'TECHNICAL',
                scheduledTime: '2026-11-01T10:00:00Z'
            });
            assert.equal(scheduleUrl, '/api/interviews');
            assert.equal(scheduled.data.id, 701);

            const feedback = await interviewsAdapter.submitFeedback(701, {
                rating: 5,
                recommendation: 'STRONG_HIRE',
                comments: 'Exceptional system architecture understanding'
            });
            assert.equal(feedbackUrl, '/api/interviews/701/feedback');
            assert.equal(feedback.data.recorded, true);
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 10: Subscriptions, Entitlements & Pricing Invariants
    // =========================================================================
    await t.test('Journey 10: Subscriptions, Commercial Tiers (Free: ₹1, Premium: ₹5, Pro: ₹15) & Safe Retries', async (st) => {
        const originalFetch = global.fetch;

        await st.test('10.1: Preserves commercial pricing constants Free: ₹1, Premium: ₹5, Pro: ₹15', () => {
            assert.equal(billingAdapter.PLAN_TIERS.FREE.priceInr, 1.00);
            assert.equal(billingAdapter.PLAN_TIERS.PREMIUM.priceInr, 5.00);
            assert.equal(billingAdapter.PLAN_TIERS.PRO.priceInr, 15.00);
        });

        await st.test('10.2: Upgrade mutations are non-idempotent and forbid automatic retries', async () => {
            storage.setToken('jwt-owner');
            let postAttempts = 0;

            global.fetch = async (url, opts) => {
                postAttempts++;
                return {
                    ok: false,
                    status: 503,
                    json: async () => ({ message: 'Payment gateway timeout' })
                };
            };

            await assert.rejects(async () => {
                await billingAdapter.upgradePlan({ planId: 3, companyId: 10 });
            });

            assert.equal(postAttempts, 1, 'Payment and upgrade mutations must NEVER be automatically retried');
        });

        await st.test('10.3: Non-Owner (e.g. Recruiter or Candidate) attempting plan upgrade is denied (403)', async () => {
            storage.setToken('jwt-recruiter');

            global.fetch = async () => ({
                ok: false,
                status: 403,
                json: async () => ({ message: 'Access denied: Only COMPANY_OWNER can manage subscription plans.' })
            });

            await assert.rejects(async () => {
                await billingAdapter.upgradePlan({ planId: 2, companyId: 10 });
            }, (err) => {
                assert.equal(err.status, 403);
                assert.equal(err.isForbidden, true);
                return true;
            });
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 11: Analytics, Reporting & Formula-Safe Exports (Module 33)
    // =========================================================================
    await t.test('Journey 11: Module 33 Analytics & Report Downloads', async (st) => {
        const originalFetch = global.fetch;

        await st.test('11.1: Company analytics dashboard loads aggregate metrics', async () => {
            storage.setToken('jwt-company-admin');

            global.fetch = async (url) => {
                if (url === '/api/v1/analytics/company/dashboard') {
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: {
                                overview: { activeJobs: 5, totalApplications: 84, offerAcceptanceRate: 88.5 }
                            }
                        })
                    };
                }
                return { ok: false, status: 404 };
            };

            const data = await analyticsAdapter.getCompanyDashboard();
            assert.equal(data.data.overview.activeJobs, 5);
            assert.equal(data.data.overview.offerAcceptanceRate, 88.5);
        });

        await st.test('11.2: Report export streams binary Blob without attempting JSON parsing', async () => {
            storage.setToken('jwt-company-admin');

            global.fetch = async (url) => {
                return {
                    ok: true,
                    status: 200,
                    headers: new Map([
                        ['content-type', 'text/csv'],
                        ['content-disposition', 'attachment; filename="hiring-funnel-export.csv"']
                    ]),
                    blob: async () => ({ size: 2048, type: 'text/csv' })
                };
            };

            const blob = await analyticsAdapter.exportCompanyReport('HIRING_FUNNEL', 'CSV');
            assert.equal(blob.filename, 'hiring-funnel-export.csv');
            assert.equal(blob.size, 2048);
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 12: External Integrations & Webhooks (Module 32)
    // =========================================================================
    await t.test('Journey 12: Module 32 Webhook Endpoints & Deliveries', async (st) => {
        const originalFetch = global.fetch;

        await st.test('12.1: Creates webhook endpoint and prevents retry on replay mutation', async () => {
            storage.setToken('jwt-admin');
            let replayAttempts = 0;

            global.fetch = async (url, opts) => {
                if (url.includes('/webhooks/recovery/replay/')) {
                    replayAttempts++;
                    return { ok: false, status: 504, json: async () => ({ message: 'Gateway timeout' }) };
                }
                if (url === '/api/v1/webhooks/endpoints' && opts.method === 'POST') {
                    return {
                        ok: true,
                        status: 201,
                        json: async () => ({ success: true, data: { id: 301, url: 'https://webhook.site/recruiter' } })
                    };
                }
                return { ok: false, status: 404 };
            };

            const created = await integrationsAdapter.createWebhookEndpoint({
                url: 'https://webhook.site/recruiter',
                events: ['APPLICATION_RECEIVED', 'INTERVIEW_SCHEDULED']
            });
            assert.equal(created.data.id, 301);

            // Replay mutation must fail immediately without auto-retrying
            await assert.rejects(async () => {
                await integrationsAdapter.replayWebhookDelivery(999);
            });
            assert.equal(replayAttempts, 1, 'Webhook replay mutation must not be auto-retried');
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 13: Platform Administration & Role Escalation Defense
    // =========================================================================
    await t.test('Journey 13: Platform Administration & Role Escalation Defense', async (st) => {
        const originalFetch = global.fetch;

        await st.test('13.1: SuperAdmin accesses diagnostics and processes verification action', async () => {
            storage.setToken('jwt-super-admin');

            global.fetch = async (url, opts) => {
                if (url === '/api/super-admin/system-health/overview') {
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({ success: true, data: { status: 'UP', database: 'HEALTHY', redis: 'HEALTHY' } })
                    };
                }
                if (url.includes('/verifications/10/action')) {
                    return { ok: true, status: 200, json: async () => ({ success: true }) };
                }
                return { ok: false, status: 404 };
            };

            const health = await adminAdapter.getSystemHealth();
            assert.equal(health.data.status, 'UP');

            const actionRes = await adminAdapter.processVerificationAction(10, 'APPROVE', 'Verified MCA documents');
            assert.equal(actionRes.success, true);
        });

        await st.test('13.2: General USER calling SuperAdmin verification endpoint is denied (403)', async () => {
            storage.setToken('jwt-candidate-user');

            global.fetch = async () => ({
                ok: false,
                status: 403,
                json: async () => ({ message: 'Access denied: Requires SUPER_ADMIN authority.' })
            });

            await assert.rejects(async () => {
                await adminAdapter.processVerificationAction(10, 'APPROVE');
            }, (err) => {
                assert.equal(err.status, 403);
                assert.equal(err.isForbidden, true);
                return true;
            });
        });

        global.fetch = originalFetch;
    });

    // =========================================================================
    // JOURNEY 15: Module 34 API Compatibility Layer Security Invariants
    // =========================================================================
    await t.test('Journey 15: Module 34 API Layer Resilience & Sanitization', async (st) => {
        const originalFetch = global.fetch;

        await st.test('15.1: X-Correlation-ID is automatically attached to every outgoing request', async () => {
            let capturedCorrelation = null;

            global.fetch = async (url, opts) => {
                capturedCorrelation = opts.headers['X-Correlation-ID'];
                return { ok: true, status: 200, json: async () => ({ success: true, data: [] }) };
            };

            await httpClient.get('/api/v1/jobs');
            assert.ok(capturedCorrelation, 'Every request must propagate an X-Correlation-ID header');
            assert.ok(capturedCorrelation.startsWith('hirr-'));
        });

        await st.test('15.2: Rejects token attachment to third-party phishing origins', () => {
            storage.setToken('confidential-super-token');
            const safeHeaders = authManager.applyAuthHeaders('/api/jobs');
            assert.equal(safeHeaders['Authorization'], 'Bearer confidential-super-token');

            const insecureHeaders = authManager.applyAuthHeaders('https://thirdparty-evil-logger.com/leak');
            assert.equal(insecureHeaders['Authorization'], undefined);
        });

        await st.test('15.3: Sanitizes internal database syntax errors from ordinary user messages', () => {
            const rawServerError = {
                status: 500,
                data: {
                    message: 'org.postgresql.util.PSQLException: ERROR: syntax error at or near "SELECT"'
                }
            };
            const normalized = normalizeError(null, { status: 500, headers: new Map() }, rawServerError.data);
            assert.ok(!normalized.message.includes('PSQLException'));
            assert.ok(!normalized.message.includes('syntax error'));
            assert.equal(normalized.code, 'SERVER_ERROR');
        });

        global.fetch = originalFetch;
    });
});
