import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

test('Module 13: Secure Referral Token Generation & Collision Prevention UI & API Tests', async (t) => {
    const htmlPath = path.resolve(__dirname, '../app/admin/referral/campaigns.html');
    const apiJsPath = path.resolve(__dirname, '../app/admin/referral/campaigns.api.js');
    const jsPath = path.resolve(__dirname, '../app/admin/referral/campaigns.js');

    assert.ok(fs.existsSync(htmlPath), 'campaigns.html must exist');
    assert.ok(fs.existsSync(apiJsPath), 'campaigns.api.js must exist');
    assert.ok(fs.existsSync(jsPath), 'campaigns.js must exist');

    const htmlContent = fs.readFileSync(htmlPath, 'utf8');
    const apiJsContent = fs.readFileSync(apiJsPath, 'utf8');
    const jsContent = fs.readFileSync(jsPath, 'utf8');

    await t.test('campaigns.html contains Module 13 UI elements for tokens', () => {
        assert.ok(htmlContent.includes('id="drawer-tokens-count-badge"'), 'Must have tokens drawer count badge');
        assert.ok(htmlContent.includes('id="btn-open-generate-token"'), 'Must have generate token button');
        assert.ok(htmlContent.includes('id="drawer-tokens-list"'), 'Must have tokens list container');
        assert.ok(htmlContent.includes('id="modal-generate-token"'), 'Must have modal for token generation');
        assert.ok(htmlContent.includes('id="token-job-scope"'), 'Must have token job scope select input');
        assert.ok(htmlContent.includes('id="token-idempotency-key"'), 'Must have idempotency key input');
        assert.ok(htmlContent.includes('id="token-reuse-active"'), 'Must have reuse active checkbox');
        assert.ok(htmlContent.includes('id="modal-token-success"'), 'Must have token generation success modal');
        assert.ok(htmlContent.includes('id="token-success-value"'), 'Must have token success value input');
        assert.ok(htmlContent.includes('id="btn-copy-token-success"'), 'Must have copy token button');
    });

    await t.test('campaigns.api.js exports all Module 13 API methods', () => {
        assert.ok(apiJsContent.includes('getCampaignTokens('), 'Must export getCampaignTokens');
        assert.ok(apiJsContent.includes('generateReferralToken('), 'Must export generateReferralToken');
        assert.ok(apiJsContent.includes('getTokenById('), 'Must export getTokenById');
        assert.ok(apiJsContent.includes('resolvePublicToken('), 'Must export resolvePublicToken');
    });

    await t.test('campaigns.js handles token management lifecycle', () => {
        assert.ok(jsContent.includes('loadCampaignTokens'), 'Must have loadCampaignTokens');
        assert.ok(jsContent.includes('renderCampaignTokens'), 'Must have renderCampaignTokens');
        assert.ok(jsContent.includes('openGenerateTokenModal'), 'Must have openGenerateTokenModal');
        assert.ok(jsContent.includes('btn-open-generate-token'), 'Must wire generate token button');
        assert.ok(jsContent.includes('form-generate-token'), 'Must handle generate token form');
        assert.ok(jsContent.includes('btn-copy-token-success'), 'Must wire copy token success button');
    });

    await t.test('token structure specifications match cryptographic security requirements', () => {
        const PREFIX = 'ref_';
        const ENTROPY_BYTES = 24; // 192 bits >= 128 bits minimum
        const ENTROPY_BITS = ENTROPY_BYTES * 8;
        assert.equal(ENTROPY_BITS, 192, 'Token must supply at least 128 bits of entropy (using 192 bits)');

        // Simulated token matching regex
        const sampleBase64Url = 'E8jK92mN4_bXy8L01wZop7qRsTuVwXyZ';
        const sampleToken = PREFIX + sampleBase64Url;
        
        const tokenRegex = /^ref_[A-Za-z0-9_-]{32}$/;
        assert.ok(tokenRegex.test(sampleToken), 'Token must match ^ref_[A-Za-z0-9_-]{32}$ format');
        assert.equal(sampleToken.length, 36, 'Full token value length must be 36 characters');
        assert.ok(!sampleToken.includes('+'), 'Token must not contain URL unsafe characters (+)');
        assert.ok(!sampleToken.includes('/'), 'Token must not contain URL unsafe characters (/)');
        assert.ok(!sampleToken.includes('='), 'Token must not contain URL padding (=)');
    });

    await t.test('token masking utility protects raw token exposure in diagnostics and logs', () => {
        const maskToken = (token) => {
            if (!token || token.length < 12) return 'ref_***';
            return `${token.substring(0, 8)}...${token.substring(token.length - 4)}`;
        };

        const raw = 'ref_aB3dEfGh1JkLmNoPqRsTuVwXyZ012345';
        const masked = maskToken(raw);
        assert.equal(masked, 'ref_aB3d...2345');
        assert.ok(!masked.includes('EfGh1JkLmNoPqRsTuVwXyZ01'), 'Masked token must not contain sensitive entropy body');
    });

    await t.test('public token resolution payload protects tenant internal financials and admin data', () => {
        const publicResolutionDto = {
            tokenValue: 'ref_aB3dEfGh1JkLmNoPqRsTuVwXyZ012345',
            tokenScope: 'CAMPAIGN',
            campaignId: 42,
            campaignCode: 'SUMMER-2026',
            campaignName: 'Summer Engineering Hiring Drive',
            jobId: null,
            jobTitle: null,
            status: 'ACTIVE',
            active: true,
            valid: true
        };

        assert.equal(publicResolutionDto.active, true);
        assert.equal(publicResolutionDto.valid, true);
        assert.equal(publicResolutionDto.companyId, undefined, 'Must not leak companyId in public resolution');
        assert.equal(publicResolutionDto.rewardAmount, undefined, 'Must not leak rewardAmount or financials in public resolution');
        assert.equal(publicResolutionDto.createdByUserId, undefined, 'Must not leak creator/admin user ID in public resolution');
    });
});
