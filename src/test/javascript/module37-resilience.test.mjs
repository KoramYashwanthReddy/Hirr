import test from 'node:test';
import assert from 'node:assert/strict';

import { HttpClient } from '../../main/resources/static/js/api/http-client.js';
import { apiConfig } from '../../main/resources/static/js/api/api-config.js';
import { normalizeError, ApiError } from '../../main/resources/static/js/api/error-normalizer.js';

// Setup minimal browser environment mocks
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

test('RES-JS-01: HttpClient request timeout budgeting aborts slow requests', async (t) => {
    const client = new HttpClient();
    
    // Mock global fetch with a delay longer than timeout
    const originalFetch = global.fetch;
    global.fetch = (url, options) => {
        return new Promise((resolve, reject) => {
            const timer = setTimeout(() => {
                resolve(new Response(JSON.stringify({ ok: true }), { status: 200 }));
            }, 300);

            if (options.signal) {
                options.signal.addEventListener('abort', () => {
                    clearTimeout(timer);
                    const abortErr = new Error('The operation was aborted');
                    abortErr.name = 'AbortError';
                    reject(abortErr);
                });
            }
        });
    };

    try {
        await client.request('/api/jobs', {
            timeout: 50, // Short timeout
            retries: 0
        });
        assert.fail('Expected request to timeout');
    } catch (err) {
        assert.equal(err instanceof ApiError, true);
        assert.equal(err.isTimeout, true);
        assert.equal(err.code, 'TIMEOUT');
        assert.equal(err.retryable, true);
    } finally {
        global.fetch = originalFetch;
    }
});

test('RES-JS-02: HttpClient retries transient 503 on idempotent GET requests', async (t) => {
    const client = new HttpClient();
    let callCount = 0;

    const originalFetch = global.fetch;
    global.fetch = async (url, options) => {
        callCount++;
        if (callCount === 1) {
            // Transient 503 Service Unavailable
            return new Response(JSON.stringify({ error: 'Service Unavailable' }), {
                status: 503,
                headers: { 'Content-Type': 'application/json' }
            });
        }
        // Succeeds on retry
        return new Response(JSON.stringify({ success: true, data: ['job-1', 'job-2'] }), {
            status: 200,
            headers: { 'Content-Type': 'application/json' }
        });
    };

    try {
        const response = await client.request('/api/jobs', {
            method: 'GET',
            retries: 2
        });

        assert.equal(callCount, 2, 'Should have retried exactly once after transient 503');
        assert.equal(response.success, true);
        assert.deepEqual(response.data, ['job-1', 'job-2']);
    } finally {
        global.fetch = originalFetch;
    }
});

test('RES-JS-03: HttpClient strictly does NOT retry non-idempotent POST mutations', async (t) => {
    const client = new HttpClient();
    let callCount = 0;

    const originalFetch = global.fetch;
    global.fetch = async (url, options) => {
        callCount++;
        return new Response(JSON.stringify({ error: 'Gateway Timeout' }), {
            status: 504,
            headers: { 'Content-Type': 'application/json' }
        });
    };

    try {
        await client.request('/api/jobs/apply', {
            method: 'POST',
            body: { jobId: 101 }
        });
        assert.fail('Expected 504 to throw without retry');
    } catch (err) {
        assert.equal(callCount, 1, 'POST mutation must not be retried automatically');
        assert.equal(err.status, 504);
        assert.equal(err.code, 'SERVICE_UNAVAILABLE');
    } finally {
        global.fetch = originalFetch;
    }
});

test('RES-JS-04: Error normalizer sanitizes internal server exceptions into user-safe messages', (t) => {
    const rawError = {
        status: 500,
        message: 'NullPointerException at org.hibernate.engine.internal.Cascade.cascade'
    };

    const normalized = normalizeError(rawError);
    assert.equal(normalized.status, 500);
    assert.equal(normalized.code, 'SERVER_ERROR');
    // Sensitive technical details must be stripped from user-facing message
    assert.equal(normalized.message.includes('NullPointerException'), false);
    assert.equal(normalized.message.includes('org.hibernate'), false);
    assert.equal(normalized.message, 'A server processing error occurred. Please contact support if the issue persists.');
});

test('RES-JS-05: Permanent validation and authorization errors are not retryable', (t) => {
    const badRequest = normalizeError(null, new Response(JSON.stringify({ message: 'Invalid email' }), { status: 400 }), { message: 'Invalid email' });
    assert.equal(badRequest.code, 'BAD_REQUEST');
    assert.equal(badRequest.retryable, false);

    const unauthorized = normalizeError(null, new Response(null, { status: 401 }), null);
    assert.equal(unauthorized.code, 'UNAUTHORIZED');
    assert.equal(unauthorized.retryable, false);

    const forbidden = normalizeError(null, new Response(null, { status: 403 }), null);
    assert.equal(forbidden.code, 'FORBIDDEN');
    assert.equal(forbidden.retryable, false);

    const validationFailed = normalizeError(null, new Response(null, { status: 422 }), null);
    assert.equal(validationFailed.code, 'VALIDATION_FAILED');
    assert.equal(validationFailed.retryable, false);
});

test('RES-JS-06: HttpClient attaches and preserves X-Correlation-ID header', async (t) => {
    const client = new HttpClient();
    let sentHeaders = null;

    const originalFetch = global.fetch;
    global.fetch = async (url, options) => {
        sentHeaders = options.headers;
        return new Response(JSON.stringify({ ok: true }), {
            status: 200,
            headers: { 'Content-Type': 'application/json' }
        });
    };

    try {
        await client.request('/api/profile', {
            correlationId: 'test-trace-999'
        });

        assert.equal(sentHeaders['X-Correlation-ID'], 'test-trace-999');
    } finally {
        global.fetch = originalFetch;
    }
});
