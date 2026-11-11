/**
 * HirrApp — Module 09: Referral Data Integrity, Backward Compatibility & Migration Safety
 * Automated Frontend Test Suite
 */
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import {
    escapeHtml,
    validateRemediationInput
} from '../app/admin/referral/integrity.js';
import { referralIntegrityApi } from '../app/admin/referral/integrity.api.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

test('Module 09 — escapeHtml neutralizes XSS characters safely', () => {
    const malicious = '<script>alert("xss")</script>&"\'';
    const escaped = escapeHtml(malicious);
    assert.ok(!escaped.includes('<script>'));
    assert.ok(escaped.includes('&lt;script&gt;'));
    assert.equal(escapeHtml(null), '');
});

test('Module 09 — validateRemediationInput validates action and notes bounds', () => {
    assert.equal(validateRemediationInput('', 'Valid notes here').valid, false);
    assert.equal(validateRemediationInput('MANUAL_REPAIRED', '').valid, false);
    assert.equal(validateRemediationInput('MANUAL_REPAIRED', '123').valid, false);
    assert.equal(validateRemediationInput('MANUAL_REPAIRED', 'Valid notes explaining action').valid, true);
});

test('Module 09 — referralIntegrityApi exports all required REST client methods', () => {
    const requiredMethods = [
        'getOverview',
        'runAuditSweep',
        'getQuarantineRecords',
        'getQuarantineRecordByUuid',
        'remediateQuarantinedRecord'
    ];
    for (const method of requiredMethods) {
        assert.equal(typeof referralIntegrityApi[method], 'function', `Missing API client method: ${method}`);
    }
});

test('Module 09 — integrity.html and all 8 prior referral consoles have cross-module navigation links', () => {
    const integrityHtmlPath = path.resolve(__dirname, '../app/admin/referral/integrity.html');
    const integrityHtml = fs.readFileSync(integrityHtmlPath, 'utf8');

    assert.ok(integrityHtml.includes('id="quarantine-tbody"'), 'integrity.html must include quarantine table body');
    assert.ok(integrityHtml.includes('id="remediation-drawer"'), 'integrity.html must include remediation slide-over drawer');
    assert.ok(integrityHtml.includes('id="btn-run-sweep"'), 'integrity.html must include audit sweep trigger button');

    const consoles = [
        'referral.html',
        'domain.html',
        'schema.html',
        'api.html',
        'permissions.html',
        'isolation.html',
        'audit.html',
        'config.html'
    ];
    for (const file of consoles) {
        const content = fs.readFileSync(path.resolve(__dirname, '../app/admin/referral', file), 'utf8');
        assert.ok(
            content.includes('/app/admin/referral/integrity.html'),
            `${file} should include cross-module navigation link to Module 09 integrity.html`
        );
    }
});

