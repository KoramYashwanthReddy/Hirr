/**
 * HirrApp Relationship Integrity & Blocking / Reporting Client Tests
 * Tests followApi.block, followApi.unblock, followApi.isBlocked, followApi.getBlocked, followApi.reportProfile
 */

import test from 'node:test';
import assert from 'node:assert/strict';
import { followApi } from '../../main/resources/static/js/components/follow/follow-api.js';

test('followApi.block sends POST request to /api/v1/network/relationships/block', async () => {
    let capturedUrl = '';
    let capturedOptions = {};

    globalThis.fetch = async (url, options) => {
        capturedUrl = url;
        capturedOptions = options;
        return {
            ok: true,
            status: 200,
            json: async () => ({ success: true, message: 'Identity blocked successfully' })
        };
    };

    const res = await followApi.block('USER', 42, 'Abusive messages');
    assert.strictEqual(capturedUrl, '/api/v1/network/relationships/block');
    assert.strictEqual(capturedOptions.method, 'POST');
    const parsedBody = JSON.parse(capturedOptions.body);
    assert.strictEqual(parsedBody.targetType, 'USER');
    assert.strictEqual(parsedBody.targetId, 42);
    assert.strictEqual(parsedBody.reason, 'Abusive messages');
    assert.strictEqual(res.success, true);
});

test('followApi.unblock sends DELETE request to /api/v1/network/relationships/block/{targetId}', async () => {
    let capturedUrl = '';
    let capturedOptions = {};

    globalThis.fetch = async (url, options) => {
        capturedUrl = url;
        capturedOptions = options;
        return {
            ok: true,
            status: 200,
            json: async () => ({ success: true, message: 'Identity unblocked successfully' })
        };
    };

    const res = await followApi.unblock('USER', 42);
    assert.strictEqual(capturedUrl, '/api/v1/network/relationships/block/42?targetType=USER');
    assert.strictEqual(capturedOptions.method, 'DELETE');
    assert.strictEqual(res.success, true);
});

test('followApi.isBlocked sends GET request to /api/v1/network/relationships/is-blocked', async () => {
    let capturedUrl = '';

    globalThis.fetch = async (url, options) => {
        capturedUrl = url;
        return {
            ok: true,
            status: 200,
            json: async () => ({ success: true, data: true })
        };
    };

    const res = await followApi.isBlocked('USER', 10);
    assert.strictEqual(capturedUrl, '/api/v1/network/relationships/is-blocked?targetId=10&targetType=USER');
    assert.strictEqual(res, true);
});

test('followApi.getBlocked sends GET request to /api/v1/network/relationships/blocked', async () => {
    let capturedUrl = '';

    globalThis.fetch = async (url, options) => {
        capturedUrl = url;
        return {
            ok: true,
            status: 200,
            json: async () => ({
                content: [{ id: 1, targetType: 'USER', targetId: 2, name: 'Blocked User' }],
                totalElements: 1,
                page: 0
            })
        };
    };

    const res = await followApi.getBlocked(0, 10);
    assert.strictEqual(capturedUrl, '/api/v1/network/relationships/blocked?page=0&size=10');
    assert.strictEqual(res.totalElements, 1);
    assert.strictEqual(res.content[0].name, 'Blocked User');
});

test('followApi.reportProfile sends POST request to /api/v1/network/relationships/report', async () => {
    let capturedUrl = '';
    let capturedOptions = {};

    globalThis.fetch = async (url, options) => {
        capturedUrl = url;
        capturedOptions = options;
        return {
            ok: true,
            status: 200,
            json: async () => ({ success: true, message: 'Report submitted successfully. Our team will review it.' })
        };
    };

    const res = await followApi.reportProfile({
        targetType: 'USER',
        targetId: 42,
        reason: 'SPAM',
        details: 'Persistent promotional messages'
    });
    assert.strictEqual(capturedUrl, '/api/v1/network/relationships/report');
    assert.strictEqual(capturedOptions.method, 'POST');
    const parsedBody = JSON.parse(capturedOptions.body);
    assert.strictEqual(parsedBody.targetType, 'USER');
    assert.strictEqual(parsedBody.targetId, 42);
    assert.strictEqual(parsedBody.reason, 'SPAM');
    assert.strictEqual(parsedBody.details, 'Persistent promotional messages');
    assert.strictEqual(res.success, true);
});
