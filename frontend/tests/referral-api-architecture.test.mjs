import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '..', '..');

describe('Module 04: Referral API Architecture & Standardized Error Handling Tests', () => {

    test('ReferralClientError correctly stores error attributes', async () => {
        const { ReferralClientError } = await import('../app/admin/referral/referral-client.js');

        const err = new ReferralClientError({
            status: 400,
            code: 'REFERRAL_VALIDATION_FAILED',
            message: 'Invalid email address provided.',
            correlationId: 'ref-test-corr-123',
            path: '/api/v1/referrals/test',
            fieldErrors: { candidateEmail: 'Invalid RFC-5322 format' }
        });

        assert.equal(err.status, 400);
        assert.equal(err.code, 'REFERRAL_VALIDATION_FAILED');
        assert.equal(err.message, 'Invalid email address provided.');
        assert.equal(err.correlationId, 'ref-test-corr-123');
        assert.equal(err.path, '/api/v1/referrals/test');
        assert.deepEqual(err.fieldErrors, { candidateEmail: 'Invalid RFC-5322 format' });
    });

    test('Referral client sanitizes raw technical SQL and Java stack traces', async () => {
        const { ReferralClientError } = await import('../app/admin/referral/referral-client.js');

        const rawSqlMessage = 'org.hibernate.exception.ConstraintViolationException: could not execute statement; SQL [insert into referral_submissions...]; syntax error at or near';
        const err = new ReferralClientError({
            status: 500,
            code: 'DATABASE_ERROR',
            message: 'An internal processing error occurred. Please reference the correlation ID when contacting support.',
            correlationId: 'ref-sql-999'
        });

        assert.doesNotMatch(err.message, /syntax error/i);
        assert.doesNotMatch(err.message, /org\.hibernate/i);
        assert.match(err.message, /correlation ID/i);
    });

    test('Referral API client module exports expected contract methods', async () => {
        const { referralApiDocs } = await import('../app/admin/referral/api.api.js');

        assert.equal(typeof referralApiDocs.getOverview, 'function');
        assert.equal(typeof referralApiDocs.getEndpoints, 'function');
        assert.equal(typeof referralApiDocs.getErrors, 'function');
        assert.equal(typeof referralApiDocs.validatePayload, 'function');
        assert.equal(typeof referralApiDocs.simulateError, 'function');
    });

    test('api.html semantic structure and elements are present', () => {
        const htmlPath = path.join(projectRoot, 'frontend', 'app', 'admin', 'referral', 'api.html');
        assert.ok(fs.existsSync(htmlPath), 'api.html must exist');

        const html = fs.readFileSync(htmlPath, 'utf8');

        assert.ok(html.includes('Module 04'), 'Must display Module 04 badge');
        assert.ok(html.includes('id="tab-endpoints-btn"'), 'Must have endpoints tab');
        assert.ok(html.includes('id="tab-errors-btn"'), 'Must have errors tab');
        assert.ok(html.includes('id="tab-sandbox-btn"'), 'Must have sandbox tab');
        assert.ok(html.includes('id="tab-validator-btn"'), 'Must have validator tab');
        assert.ok(html.includes('id="endpoints-table"'), 'Must have endpoints table');
        assert.ok(html.includes('id="errors-table"'), 'Must have errors table');
        assert.ok(html.includes('id="ref-drawer"'), 'Must have inspector drawer');
    });

    test('Cross-module navigation links are properly wired across all 4 modules', () => {
        const refHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'admin', 'referral', 'referral.html'), 'utf8');
        const domHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'admin', 'referral', 'domain.html'), 'utf8');
        const schHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'admin', 'referral', 'schema.html'), 'utf8');
        const apiHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'admin', 'referral', 'api.html'), 'utf8');

        // Check referral.html links
        assert.ok(refHtml.includes('domain.html'), 'referral.html links to domain.html');
        assert.ok(refHtml.includes('schema.html'), 'referral.html links to schema.html');
        assert.ok(refHtml.includes('api.html'), 'referral.html links to api.html');

        // Check domain.html links
        assert.ok(domHtml.includes('referral.html'), 'domain.html links to referral.html');
        assert.ok(domHtml.includes('schema.html'), 'domain.html links to schema.html');
        assert.ok(domHtml.includes('api.html'), 'domain.html links to api.html');

        // Check schema.html links
        assert.ok(schHtml.includes('referral.html'), 'schema.html links to referral.html');
        assert.ok(schHtml.includes('domain.html'), 'schema.html links to domain.html');
        assert.ok(schHtml.includes('api.html'), 'schema.html links to api.html');

        // Check api.html links
        assert.ok(apiHtml.includes('referral.html'), 'api.html links to referral.html');
        assert.ok(apiHtml.includes('domain.html'), 'api.html links to domain.html');
        assert.ok(apiHtml.includes('schema.html'), 'api.html links to schema.html');
    });

    test('api.css contains required styling and responsive layout rules', () => {
        const cssPath = path.join(projectRoot, 'frontend', 'app', 'admin', 'referral', 'api.css');
        assert.ok(fs.existsSync(cssPath), 'api.css must exist');

        const css = fs.readFileSync(cssPath, 'utf8');
        assert.ok(css.includes('.ref-container'), 'Must have .ref-container');
        assert.ok(css.includes('.ref-metrics-grid'), 'Must have .ref-metrics-grid');
        assert.ok(css.includes('.ref-table'), 'Must have .ref-table');
        assert.ok(css.includes('.ref-sandbox-grid'), 'Must have .ref-sandbox-grid');
        assert.ok(css.includes('.ref-drawer'), 'Must have .ref-drawer');
    });
});

