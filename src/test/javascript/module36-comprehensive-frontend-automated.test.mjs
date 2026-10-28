import test from 'node:test';
import assert from 'node:assert/strict';

import { storage } from '../../main/resources/static/js/core/storage.js';
import { authManager } from '../../main/resources/static/js/api/auth-manager.js';
import { normalizeError, ApiError } from '../../main/resources/static/js/api/error-normalizer.js';
import { HttpClient } from '../../main/resources/static/js/api/http-client.js';

// Setup browser storage mock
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

// =========================================================================
// 1. API Client & HTTP Error Handling
// =========================================================================
test('FE-01: HttpClient handles 401 Unauthorized by clearing session credentials', async (t) => {
    storage.setToken('expired-jwt-token');
    storage.setUser({ id: 101, email: 'user@example.com' });

    const originalFetch = global.fetch;
    global.fetch = async () => ({
        ok: false,
        status: 401,
        statusText: 'Unauthorized',
        json: async () => ({ message: 'JWT token has expired', code: 'UNAUTHORIZED' }),
        text: async () => JSON.stringify({ message: 'JWT token has expired' }),
        headers: new Headers()
    });

    const client = new HttpClient();
    try {
        await client.get('/api/v1/jobs/manage');
        assert.fail('Should have thrown ApiError on 401');
    } catch (err) {
        assert.equal(err.status, 401);
        assert.equal(storage.getToken(), null, 'Token must be cleared upon 401');
    } finally {
        global.fetch = originalFetch;
        storage.clearAuth();
    }
});

test('FE-02: HttpClient handles 403 Forbidden with exact status and message', async (t) => {
    const originalFetch = global.fetch;
    global.fetch = async () => ({
        ok: false,
        status: 403,
        statusText: 'Forbidden',
        json: async () => ({ message: 'Cross-company access denied', code: 'ACCESS_DENIED' }),
        text: async () => JSON.stringify({ message: 'Cross-company access denied' }),
        headers: new Headers()
    });

    const client = new HttpClient();
    try {
        await client.get('/api/v1/jobs/manage/999');
        assert.fail('Should have thrown on 403');
    } catch (err) {
        assert.equal(err.status, 403);
        assert.ok(err.message.includes('denied') || err.message.includes('Forbidden'));
    } finally {
        global.fetch = originalFetch;
    }
});

test('FE-03: HttpClient parses 429 Too Many Requests and extracts Retry-After header', async (t) => {
    const originalFetch = global.fetch;
    const headers = new Headers();
    headers.set('Retry-After', '60');
    headers.set('X-RateLimit-Limit', '10');
    headers.set('X-RateLimit-Remaining', '0');

    global.fetch = async () => ({
        ok: false,
        status: 429,
        statusText: 'Too Many Requests',
        json: async () => ({ message: 'Rate limit exceeded. Try again in 60 seconds.', code: 'RATE_LIMIT_EXCEEDED' }),
        text: async () => JSON.stringify({ message: 'Rate limit exceeded' }),
        headers
    });

    const client = new HttpClient();
    try {
        await client.post('/api/v1/jobs/manage', { title: 'New Job' });
        assert.fail('Should have thrown on 429');
    } catch (err) {
        assert.equal(err.status, 429);
        assert.equal(err.retryAfter, 60);
    } finally {
        global.fetch = originalFetch;
    }
});

test('FE-04: HttpClient handles 500 Internal Server Error without exposing stack trace', async (t) => {
    const originalFetch = global.fetch;
    global.fetch = async () => ({
        ok: false,
        status: 500,
        statusText: 'Internal Server Error',
        json: async () => ({
            message: 'Database connection failed: PSQLException: connection refused',
            stack: 'org.postgresql.util.PSQLException at ...'
        }),
        text: async () => JSON.stringify({ message: 'Database connection failed' }),
        headers: new Headers()
    });

    const client = new HttpClient();
    try {
        await client.get('/api/v1/jobs/manage');
        assert.fail('Should have thrown on 500');
    } catch (err) {
        assert.equal(err.status, 500);
        // Normalized error must never leak raw Postgres/Hibernate stack traces to users
        assert.ok(!err.message.includes('PSQLException'));
        assert.ok(!err.message.includes('org.postgresql'));
    } finally {
        global.fetch = originalFetch;
    }
});

test('FE-05: HttpClient handles network drops and connection timeout cleanly', async (t) => {
    const originalFetch = global.fetch;
    global.fetch = async () => {
        throw new TypeError('Failed to fetch');
    };

    const client = new HttpClient();
    try {
        await client.get('/api/v1/jobs/manage');
        assert.fail('Should have thrown network error');
    } catch (err) {
        assert.ok(err instanceof ApiError);
        assert.equal(err.status, 0);
        assert.ok(err.isNetworkError);
        assert.equal(err.code, 'NETWORK_ERROR');
    } finally {
        global.fetch = originalFetch;
    }
});

// =========================================================================
// 2. Dynamic Job Form Engine & Validation Logic
// =========================================================================
test('FE-06: Dynamic form validator validates required fields and boundary rules', (t) => {
    function validateFormField(field, value) {
        if (field.required && (value == null || String(value).trim() === '')) {
            return `${field.label} is required`;
        }
        if (field.type === 'NUMBER' && value != null && value !== '') {
            const num = Number(value);
            if (isNaN(num)) return `${field.label} must be a number`;
            if (field.min != null && num < field.min) return `${field.label} must be at least ${field.min}`;
            if (field.max != null && num > field.max) return `${field.label} must not exceed ${field.max}`;
        }
        if (field.type === 'URL' && value) {
            if (!String(value).startsWith('http://') && !String(value).startsWith('https://')) {
                return `${field.label} must be a valid HTTP or HTTPS URL`;
            }
        }
        if (field.type === 'EMAIL' && value) {
            if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(String(value))) {
                return `${field.label} must be a valid email address`;
            }
        }
        return null;
    }

    const titleField = { label: 'Job Title', type: 'SHORT_TEXT', required: true };
    const expField = { label: 'Experience Years', type: 'NUMBER', required: true, min: 0, max: 50 };
    const urlField = { label: 'Apply URL', type: 'URL', required: false };
    const emailField = { label: 'Contact Email', type: 'EMAIL', required: true };

    // Blank title
    assert.equal(validateFormField(titleField, ''), 'Job Title is required');
    assert.equal(validateFormField(titleField, 'Software Engineer'), null);

    // Negative experience
    assert.equal(validateFormField(expField, -1), 'Experience Years must be at least 0');
    assert.equal(validateFormField(expField, 5), null);

    // Malformed URL
    assert.equal(validateFormField(urlField, 'javascript:alert(1)'), 'Apply URL must be a valid HTTP or HTTPS URL');
    assert.equal(validateFormField(urlField, 'https://careers.company.com/apply'), null);

    // Malformed Email
    assert.equal(validateFormField(emailField, 'not-an-email'), 'Contact Email must be a valid email address');
    assert.equal(validateFormField(emailField, 'jobs@company.com'), null);
});

test('FE-07: Dynamic form conditional visibility resolves child display state correctly', (t) => {
    function isFieldVisible(field, answers) {
        if (!field.conditionalRule) return true;
        const parentVal = answers[field.conditionalRule.dependsOn];
        if (field.conditionalRule.operator === 'EQUALS') {
            return String(parentVal).toLowerCase() === String(field.conditionalRule.expectedValue).toLowerCase();
        }
        return true;
    }

    const visaChildField = {
        key: 'visa_type',
        label: 'Visa Status',
        conditionalRule: {
            dependsOn: 'requires_sponsorship',
            operator: 'EQUALS',
            expectedValue: 'Yes'
        }
    };

    assert.equal(isFieldVisible(visaChildField, { requires_sponsorship: 'Yes' }), true);
    assert.equal(isFieldVisible(visaChildField, { requires_sponsorship: 'No' }), false);
    assert.equal(isFieldVisible(visaChildField, {}), false);
});

// =========================================================================
// 3. Duplicate Submission / Flight Guard Protection
// =========================================================================
test('FE-08: Submission guard prevents duplicate concurrent mutations', async (t) => {
    let callCount = 0;
    let isSubmitting = false;

    async function guardedSubmit(action) {
        if (isSubmitting) {
            return { rejected: true, reason: 'Duplicate in-flight submission suppressed' };
        }
        isSubmitting = true;
        try {
            callCount++;
            return await action();
        } finally {
            isSubmitting = false;
        }
    }

    const slowOperation = () => new Promise(resolve => setTimeout(() => resolve({ success: true }), 20));

    // Fire two submissions simultaneously
    const [res1, res2] = await Promise.all([
        guardedSubmit(slowOperation),
        guardedSubmit(slowOperation)
    ]);

    assert.equal(callCount, 1, 'Only first submission should execute');
    assert.equal(res1.success, true);
    assert.equal(res2.rejected, true);
});

// =========================================================================
// 4. Individual Poster Subscription Quota Calculation
// =========================================================================
test('FE-09: Individual poster quota helper derives correct plan allowances and progress percentages', (t) => {
    function calculateQuotaDisplay(quota) {
        const remainingPosts = Math.max(0, quota.totalPostsAllocated - quota.postsConsumed);
        const remainingActive = Math.max(0, quota.maxActiveJobs - quota.activeJobsCount);
        const postsPercent = Math.min(100, Math.round((quota.postsConsumed / quota.totalPostsAllocated) * 100));
        const activePercent = Math.min(100, Math.round((quota.activeJobsCount / quota.maxActiveJobs) * 100));
        const canPost = remainingPosts > 0 && remainingActive > 0;

        return {
            remainingPosts,
            remainingActive,
            postsPercent,
            activePercent,
            canPost
        };
    }

    // Free plan: 1 total, 0 consumed, 0 active
    const freeFresh = calculateQuotaDisplay({ totalPostsAllocated: 1, postsConsumed: 0, maxActiveJobs: 1, activeJobsCount: 0 });
    assert.equal(freeFresh.remainingPosts, 1);
    assert.equal(freeFresh.remainingActive, 1);
    assert.equal(freeFresh.canPost, true);
    assert.equal(freeFresh.postsPercent, 0);

    // Free plan: 1 total, 1 consumed, 0 active (job closed)
    const freeExhausted = calculateQuotaDisplay({ totalPostsAllocated: 1, postsConsumed: 1, maxActiveJobs: 1, activeJobsCount: 0 });
    assert.equal(freeExhausted.remainingPosts, 0);
    assert.equal(freeExhausted.remainingActive, 1);
    assert.equal(freeExhausted.canPost, false, 'Lifetime post limit exhausted');
    assert.equal(freeExhausted.postsPercent, 100);

    // Premium plan: 5 total, 3 consumed, 3 active
    const premiumActiveFull = calculateQuotaDisplay({ totalPostsAllocated: 5, postsConsumed: 3, maxActiveJobs: 3, activeJobsCount: 3 });
    assert.equal(premiumActiveFull.remainingPosts, 2);
    assert.equal(premiumActiveFull.remainingActive, 0);
    assert.equal(premiumActiveFull.canPost, false, 'Active job capacity full');
    assert.equal(premiumActiveFull.activePercent, 100);
});

// =========================================================================
// 5. Stars Optimistic Toggle & Rollback Invariant
// =========================================================================
test('FE-10: Star button toggles state optimistically and reverts on server error', async (t) => {
    let uiStarredState = false;
    let uiStarCount = 5;

    async function toggleStar(jobId, serverSuccess) {
        // 1. Optimistic update
        const previousState = uiStarredState;
        const previousCount = uiStarCount;

        uiStarredState = !uiStarredState;
        uiStarCount += uiStarredState ? 1 : -1;

        // 2. Server request
        try {
            if (!serverSuccess) {
                throw new Error('Server 500: Failed to persist star');
            }
            return { success: true };
        } catch (err) {
            // 3. Rollback on error
            uiStarredState = previousState;
            uiStarCount = previousCount;
            return { success: false, error: err.message };
        }
    }

    // Successful star toggle
    await toggleStar(101, true);
    assert.equal(uiStarredState, true);
    assert.equal(uiStarCount, 6);

    // Failed unstar toggle rolls back to starred
    const failResult = await toggleStar(101, false);
    assert.equal(failResult.success, false);
    assert.equal(uiStarredState, true, 'Must revert to original state on server error');
    assert.equal(uiStarCount, 6, 'Must revert counter on server error');
});
