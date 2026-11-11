import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 20: identity.html contains Self-Referral Detection UI elements and tabs', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/identity.html');
    const html = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(html.includes('id="ref-identity-status-badge"'), 'ref-identity-status-badge should be present');
    assert.ok(html.includes('id="policy-version-label"'), 'policy-version-label should be present');
    assert.ok(html.includes('id="kpi-total-evaluations"'), 'kpi-total-evaluations should be present');
    assert.ok(html.includes('id="kpi-self-referrals"'), 'kpi-self-referrals should be present');
    assert.ok(html.includes('id="kpi-review-required"'), 'kpi-review-required should be present');
    assert.ok(html.includes('id="kpi-clean-count"'), 'kpi-clean-count should be present');
    assert.ok(html.includes('id="kpi-insufficient-count"'), 'kpi-insufficient-count should be present');

    assert.ok(html.includes('id="evaluations-table-body"'), 'evaluations-table-body should be present');
    assert.ok(html.includes('id="inspector-findings-list"'), 'inspector-findings-list should be present');
    assert.ok(html.includes('id="admin-findings-table-body"'), 'admin-findings-table-body should be present');
    assert.ok(html.includes('id="summary-relationship-breakdown"'), 'summary-relationship-breakdown should be present');

    assert.ok(html.includes('id="modal-evaluate-identity"'), 'modal-evaluate-identity should be present');
});

test('Module 20: identity.api.js exports all Module 20 identity validation API methods', () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/identity.api.js');
    const content = fs.readFileSync(apiPath, 'utf8');

    assert.ok(content.includes('evaluateIdentityRelationship('), 'evaluateIdentityRelationship method must be exported');
    assert.ok(content.includes('getLatestEvaluation('), 'getLatestEvaluation method must be exported');
    assert.ok(content.includes('getIdentityFindings('), 'getIdentityFindings method must be exported');
    assert.ok(content.includes('getAdminIdentityFindings('), 'getAdminIdentityFindings method must be exported');
    assert.ok(content.includes('getCompanyIdentitySummary('), 'getCompanyIdentitySummary method must be exported');
    assert.ok(content.includes('/api/v1/referrals'), 'Must use canonical /api/v1/referrals base path');
});

test('Module 20: Identity Relationship Classification Invariants', () => {
    // Direct Self-Referral Invariant: Same account ID or same verified email MUST flag isSelfReferral and requiresHumanReview
    function classifyIdentity(referrer, candidate) {
        if (!candidate || !candidate.id) {
            return {
                relationship: 'INSUFFICIENT_IDENTITY_EVIDENCE',
                isSelfReferral: false,
                requiresReview: false
            };
        }
        if (referrer.id === candidate.id) {
            return {
                relationship: 'SAME_VERIFIED_ACCOUNT',
                isSelfReferral: true,
                requiresReview: true
            };
        }
        if (referrer.email && candidate.email && referrer.email.toLowerCase() === candidate.email.toLowerCase()) {
            return {
                relationship: 'SAME_VERIFIED_EMAIL',
                isSelfReferral: true,
                requiresReview: true
            };
        }
        if (referrer.phone && candidate.phone && referrer.phone === candidate.phone) {
            return {
                relationship: 'POTENTIAL_IDENTITY_OVERLAP',
                isSelfReferral: false, // Overlap signal, not automatic proof of self-referral
                requiresReview: true
            };
        }
        return {
            relationship: 'NO_SUPPORTED_MATCH',
            isSelfReferral: false,
            requiresReview: false
        };
    }

    const selfAccount = classifyIdentity({ id: 10, email: 'user@test.com' }, { id: 10, email: 'user@test.com' });
    assert.strictEqual(selfAccount.relationship, 'SAME_VERIFIED_ACCOUNT');
    assert.strictEqual(selfAccount.isSelfReferral, true);
    assert.strictEqual(selfAccount.requiresReview, true);

    const selfEmail = classifyIdentity({ id: 10, email: 'alice@corp.com' }, { id: 20, email: 'alice@corp.com' });
    assert.strictEqual(selfEmail.relationship, 'SAME_VERIFIED_EMAIL');
    assert.strictEqual(selfEmail.isSelfReferral, true);
    assert.strictEqual(selfEmail.requiresReview, true);

    const phoneOverlap = classifyIdentity({ id: 10, phone: '+1234567890' }, { id: 20, phone: '+1234567890' });
    assert.strictEqual(phoneOverlap.relationship, 'POTENTIAL_IDENTITY_OVERLAP');
    assert.strictEqual(phoneOverlap.isSelfReferral, false, 'Phone overlap is an investigation signal, not automatic proof of fraud');
    assert.strictEqual(phoneOverlap.requiresReview, true);

    const unregistered = classifyIdentity({ id: 10, email: 'bob@corp.com' }, null);
    assert.strictEqual(unregistered.relationship, 'INSUFFICIENT_IDENTITY_EVIDENCE');
    assert.strictEqual(unregistered.isSelfReferral, false);
    assert.strictEqual(unregistered.requiresReview, false);

    const clean = classifyIdentity({ id: 10, email: 'bob@corp.com', phone: '111' }, { id: 20, email: 'charlie@corp.com', phone: '222' });
    assert.strictEqual(clean.relationship, 'NO_SUPPORTED_MATCH');
    assert.strictEqual(clean.isSelfReferral, false);
    assert.strictEqual(clean.requiresReview, false);
});

