import test from 'node:test';
import assert from 'node:assert/strict';

import { storage } from '../../main/resources/static/js/core/storage.js';
import { authManager } from '../../main/resources/static/js/api/auth-manager.js';
import { normalizeError, ApiError } from '../../main/resources/static/js/api/error-normalizer.js';
import { HttpClient } from '../../main/resources/static/js/api/http-client.js';

// Setup minimal browser storage mock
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

test('SEC-JS-01: AuthManager securely attaches Bearer token to approved endpoints only', (t) => {
    storage.clearAuth();
    storage.setToken('eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.validtoken.signature');

    // Approved internal route must receive Authorization header
    const internalHeaders = authManager.applyAuthHeaders('/api/jobs');
    assert.equal(internalHeaders['Authorization'], 'Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.validtoken.signature');

    // External / unapproved third-party URL must NEVER receive Authorization header (prevents credential leakage)
    const externalHeaders = authManager.applyAuthHeaders('https://evil-phishing.com/harvest');
    assert.equal(externalHeaders['Authorization'], undefined);
});

test('SEC-JS-02: AuthManager propagates verified active tenant context (X-Company-ID)', (t) => {
    storage.clearAuth();
    storage.setToken('candidate-token');
    storage.setActiveCompanyId(789);

    const headers = authManager.applyAuthHeaders('/api/company/789/candidates');
    assert.equal(headers['Authorization'], 'Bearer candidate-token');
    assert.equal(headers['X-Company-ID'], '789');

    storage.clearActiveCompany();
});

test('SEC-JS-03: Storage clearAuth cleanly wipes tokens and user data', (t) => {
    storage.setToken('temp-token');
    storage.setRefreshToken('temp-refresh');
    storage.setUser({ id: 99, email: 'user@example.com' });

    assert.equal(storage.getToken(), 'temp-token');
    storage.clearAuth();

    assert.equal(storage.getToken(), null);
    assert.equal(storage.getRefreshToken(), null);
    assert.equal(storage.getUser(), null);
});

test('SEC-JS-04: ErrorNormalizer scrubs SQL and Hibernate stack traces from user-facing errors', (t) => {
    const rawSqlError = {
        message: 'org.postgresql.util.PSQLException: ERROR: duplicate key value violates unique constraint "idx_users_email"',
        status: 500,
        stack: 'PSQLException at org.postgresql.core.v3.QueryExecutorImpl.processResults(QueryExecutorImpl.java:2384)\n\tat com.hyrrapp.modules.auth.service.impl.UserServiceImpl.save(UserServiceImpl.java:120)'
    };

    const normalized = normalizeError(rawSqlError);
    assert.ok(normalized instanceof ApiError);
    // User-facing message must not leak raw SQL error internals or table/index constraints
    assert.ok(!normalized.message.includes('PSQLException'));
    assert.ok(!normalized.message.includes('QueryExecutorImpl'));
    assert.ok(!normalized.message.includes('idx_users_email'));
});

test('SEC-JS-05: ErrorNormalizer safely normalizes structured backend error responses', (t) => {
    const backendError = {
        status: 400,
        data: {
            code: 'BAD_REQUEST',
            message: 'Invalid request parameters'
        }
    };

    const normalized = normalizeError(backendError);
    assert.equal(normalized.code, 'BAD_REQUEST');
    assert.equal(normalized.message, 'Invalid request parameters');
    assert.equal(normalized.status, 400);
});

test('SEC-JS-06: HttpClient injects X-Correlation-ID on all outbound API requests', async (t) => {
    let capturedHeaders = null;
    const originalFetch = global.fetch;

    global.fetch = async (url, opts) => {
        capturedHeaders = opts.headers;
        return {
            ok: true,
            status: 200,
            json: async () => ({ success: true })
        };
    };

    const client = new HttpClient();

    try {
        await client.get('/api/health');
        assert.ok(capturedHeaders != null);
        assert.ok(capturedHeaders['X-Correlation-ID'], 'Must contain X-Correlation-ID');
        assert.ok(capturedHeaders['X-Correlation-ID'].startsWith('hirr-'));
    } finally {
        global.fetch = originalFetch;
    }
});
