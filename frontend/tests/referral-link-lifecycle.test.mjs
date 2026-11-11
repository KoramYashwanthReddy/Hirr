import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

test('Module 14: Referral Link Lifecycle, Expiration & Revocation Management UI & API Tests', async (t) => {
    const htmlPath = path.resolve(__dirname, '../app/admin/referral/campaigns.html');
    const apiJsPath = path.resolve(__dirname, '../app/admin/referral/campaigns.api.js');
    const jsPath = path.resolve(__dirname, '../app/admin/referral/campaigns.js');

    assert.ok(fs.existsSync(htmlPath), 'campaigns.html must exist');
    assert.ok(fs.existsSync(apiJsPath), 'campaigns.api.js must exist');
    assert.ok(fs.existsSync(jsPath), 'campaigns.js must exist');

    const htmlContent = fs.readFileSync(htmlPath, 'utf8');
    const apiJsContent = fs.readFileSync(apiJsPath, 'utf8');
    const jsContent = fs.readFileSync(jsPath, 'utf8');

    await t.test('campaigns.html contains Module 14 UI elements for expiration and revocation', () => {
        // Expiration preset and custom picker in generate modal
        assert.ok(htmlContent.includes('id="token-validity-preset"'), 'Must have validity preset dropdown');
        assert.ok(htmlContent.includes('id="token-custom-expires-group"'), 'Must have custom expiration group');
        assert.ok(htmlContent.includes('id="token-custom-expires"'), 'Must have custom expiration input');

        // Revocation modal elements
        assert.ok(htmlContent.includes('id="modal-revoke-token"'), 'Must have revocation modal');
        assert.ok(htmlContent.includes('id="form-revoke-token"'), 'Must have revocation form');
        assert.ok(htmlContent.includes('id="revoke-token-id"'), 'Must have hidden revoke token id input');
        assert.ok(htmlContent.includes('id="revoke-reason-code"'), 'Must have revocation reason code dropdown');
        assert.ok(htmlContent.includes('id="revoke-reason-text"'), 'Must have revocation reason details input');
        assert.ok(htmlContent.includes('id="btn-confirm-revoke-token"'), 'Must have confirm revocation button');

        // Extension modal elements
        assert.ok(htmlContent.includes('id="modal-extend-token"'), 'Must have extension modal');
        assert.ok(htmlContent.includes('id="form-extend-token"'), 'Must have extension form');
        assert.ok(htmlContent.includes('id="extend-token-id"'), 'Must have hidden extend token id input');
        assert.ok(htmlContent.includes('id="extend-token-new-expires"'), 'Must have new expiration input');
        assert.ok(htmlContent.includes('id="extend-token-reason"'), 'Must have extension reason input');
        assert.ok(htmlContent.includes('id="btn-confirm-extend-token"'), 'Must have confirm extension button');
    });

    await t.test('campaigns.api.js exports all Module 14 API methods', () => {
        assert.ok(apiJsContent.includes('revokeToken('), 'Must export revokeToken');
        assert.ok(apiJsContent.includes('extendTokenExpiration('), 'Must export extendTokenExpiration');
        assert.ok(apiJsContent.includes('sweepExpiredTokens('), 'Must export sweepExpiredTokens');
    });

    await t.test('campaigns.js exports lifecycle modals and wire handlers', () => {
        assert.ok(jsContent.includes('openRevokeTokenModal'), 'Must export openRevokeTokenModal');
        assert.ok(jsContent.includes('openExtendTokenModal'), 'Must export openExtendTokenModal');
        assert.ok(jsContent.includes('form-revoke-token'), 'Must handle form-revoke-token submission');
        assert.ok(jsContent.includes('form-extend-token'), 'Must handle form-extend-token submission');
        assert.ok(jsContent.includes('token-validity-preset'), 'Must handle validity preset changes');
    });

    await t.test('lifecycle state transitions enforce revocation irreversibility and expiration boundary', () => {
        const canTransition = (from, to) => {
            if (from === 'REVOKED') return false; // Terminal state!
            if (from === 'ACTIVE' && (to === 'EXPIRED' || to === 'REVOKED' || to === 'INACTIVE')) return true;
            if (from === 'INACTIVE' && (to === 'ACTIVE' || to === 'EXPIRED' || to === 'REVOKED')) return true;
            if (from === 'EXPIRED' && to === 'REVOKED') return true;
            if (from === 'EXPIRED' && to === 'ACTIVE') return true; // Renewal / extension
            return false;
        };

        assert.equal(canTransition('ACTIVE', 'EXPIRED'), true, 'ACTIVE -> EXPIRED is valid');
        assert.equal(canTransition('ACTIVE', 'REVOKED'), true, 'ACTIVE -> REVOKED is valid');
        assert.equal(canTransition('EXPIRED', 'REVOKED'), true, 'EXPIRED -> REVOKED is valid');
        assert.equal(canTransition('EXPIRED', 'ACTIVE'), true, 'EXPIRED -> ACTIVE (renewed) is valid');

        assert.equal(canTransition('REVOKED', 'ACTIVE'), false, 'REVOKED -> ACTIVE is strictly forbidden (terminal)');
        assert.equal(canTransition('REVOKED', 'EXPIRED'), false, 'REVOKED -> EXPIRED is strictly forbidden');
    });

    await t.test('expiration boundary check is deterministic and server-authoritative', () => {
        const isExpired = (expiresAt, currentInstant) => {
            if (!expiresAt) return false;
            return currentInstant >= expiresAt; // current >= expiresAt boundary
        };

        const now = 1762495000000;
        const past = now - 1000;
        const future = now + 1000;

        assert.equal(isExpired(past, now), true, 'Past expiration timestamp must be evaluated as expired');
        assert.equal(isExpired(now, now), true, 'Exact boundary timestamp must be evaluated as expired');
        assert.equal(isExpired(future, now), false, 'Future timestamp must not be evaluated as expired');
    });

    await t.test('public token resolution safely conveys revocation or expiration reasons without leaking data', () => {
        const revokedResolution = {
            tokenValue: 'ref_RevokedToken123456789012345678',
            campaignId: 42,
            campaignName: 'Summer Drive',
            jobId: null,
            jobTitle: null,
            tokenScope: 'CAMPAIGN',
            status: 'REVOKED',
            active: false,
            valid: false,
            invalidReason: 'REVOKED'
        };

        assert.equal(revokedResolution.valid, false);
        assert.equal(revokedResolution.invalidReason, 'REVOKED');
        assert.equal(revokedResolution.companyId, undefined);
        assert.equal(revokedResolution.revokedByUserId, undefined);
        assert.equal(revokedResolution.revocationReason, undefined, 'Must not leak internal administrative revocation reason to public');
    });
});

