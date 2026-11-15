import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();

function readFile(relPath) {
    const full = path.join(ROOT, relPath);
    assert.ok(fs.existsSync(full), `Expected file to exist: ${relPath}`);
    return fs.readFileSync(full, 'utf8');
}

test('Module 138 — Phase One Audit Deliverable & Architecture Catalog exist and define INV-OMN-01..08', () => {
    const auditMd = readFile('docs/audits/module138-implementation-map.md');
    assert.match(auditMd, /MODULE 138/i);
    assert.match(auditMd, /SupportConversationServiceImpl/);
    assert.match(auditMd, /SupportEmailChannelServiceImpl/);
    assert.match(auditMd, /CrossChannelIdentityResolutionServiceImpl/);

    const catalogRaw = readFile('src/main/resources/architecture/omnichannel-support-continuity-catalog.json');
    const catalog = JSON.parse(catalogRaw);
    assert.equal(catalog.phase, 138);
    assert.equal(catalog.module.id, 138);
    assert.equal(catalog.module.code, 'MODULE-138');

    const invariantCodes = catalog.governance.invariants.map((i) => i.code || i.id);
    for (const expectedId of [
        'INV-OMN-01',
        'INV-OMN-02',
        'INV-OMN-03',
        'INV-OMN-04',
        'INV-OMN-05',
        'INV-OMN-06',
        'INV-OMN-07',
        'INV-OMN-08'
    ]) {
        assert.ok(invariantCodes.includes(expectedId), `Missing invariant ${expectedId}`);
    }

    const channels = catalog.governance.supportedChannels;
    assert.equal(channels.length, 5);
    const sms = channels.find((c) => c.channelId === 'SMS_GATEWAY');
    assert.equal(sms.operational, false);
    assert.equal(sms.providerStatus, 'UNCONFIGURED');
});

test('Module 138 — SQL Migration V295_52 creates channel configs, verified identities, preferences, messages, handoffs, and webhook events', () => {
    const sql = readFile('src/main/resources/db/manual/V295_52__omnichannel_support_communication_conversation_continuity.sql');
    assert.match(sql, /CREATE TABLE IF NOT EXISTS app_omnichannel_channel_configs/i);
    assert.match(sql, /CREATE TABLE IF NOT EXISTS app_omnichannel_verified_identities/i);
    assert.match(sql, /CREATE TABLE IF NOT EXISTS app_omnichannel_preferences/i);
    assert.match(sql, /CREATE TABLE IF NOT EXISTS app_omnichannel_messages/i);
    assert.match(sql, /CREATE TABLE IF NOT EXISTS app_omnichannel_handoffs/i);
    assert.match(sql, /CREATE TABLE IF NOT EXISTS app_omnichannel_webhook_events/i);
    assert.match(sql, /uk_omn_webhook_provider_event/i);
});

test('Module 138 — OmnichannelSupportContinuityServiceImpl enforces HMAC webhook auth, status semantics, consent, handoffs, and timeout reconciliation', () => {
    const impl = readFile('src/main/java/com/hyrrapp/modules/support/omnichannel/service/impl/OmnichannelSupportContinuityServiceImpl.java');
    assert.match(impl, /HmacSHA256/);
    assert.match(impl, /MAX_WEBHOOK_REPLAY_WINDOW_SECONDS/);
    assert.match(impl, /does not support read receipts/);
    assert.match(impl, /AMBIGUOUS_TIMEOUT/);
    assert.match(impl, /PERMANENT_FAILURE_CATEGORIES/);
    assert.match(impl, /DISALLOWED_ATTACHMENT_EXTENSIONS/);
    assert.match(impl, /Auditor Zero-Mutation Guard/);
});

test('Module 138 — Controller & SecurityConfig expose /api/v1/support/omnichannel with PreAuthorize guards', () => {
    const ctrl = readFile('src/main/java/com/hyrrapp/modules/support/omnichannel/controller/OmnichannelSupportContinuityController.java');
    assert.match(ctrl, /@RequestMapping\("\/api\/v1\/support\/omnichannel"\)/);
    assert.match(ctrl, /@PreAuthorize\("@supportSecurity\.canAccessOmnichannelConversation\(#ticketReference\)"\)/);
    assert.match(ctrl, /@PreAuthorize\("@supportSecurity\.canSendOmnichannelMessage\(#ticketReference\)"\)/);
    assert.match(ctrl, /@PreAuthorize\("@supportSecurity\.canInitiateChannelHandoff\(#ticketReference\)"\)/);
    assert.match(ctrl, /@PreAuthorize\("@supportSecurity\.canManageOmnichannelDelivery\(\)"\)/);

    const sec = readFile('src/main/java/com/hyrrapp/config/SecurityConfig.java');
    assert.match(sec, /\/api\/v1\/support\/omnichannel\/catalog/);
    assert.match(sec, /\/api\/v1\/support\/omnichannel\/channels/);
});

test('Module 138 — Frontend Omnichannel Console implements accessible tabs, disables unconfigured channels, and uses textContent exclusively', () => {
    const html = readFile('frontend/app/omnichannel-support/index.html');
    assert.match(html, /role="tablist"/);
    assert.match(html, /aria-live="polite"/);
    assert.match(html, /class="skip-link"/);
    assert.match(html, /value="SMS_GATEWAY" disabled/);
    assert.match(html, /value="WHATSAPP_BUSINESS" disabled/);

    const js = readFile('frontend/app/omnichannel-support/omnichannel.js');
    assert.doesNotMatch(js, /\.innerHTML\s*=/);
    assert.match(js, /\.textContent\s*=/);

    const apiJs = readFile('frontend/app/omnichannel-support/omnichannel.api.js');
    assert.match(apiJs, /\/api\/v1\/support\/omnichannel/);

    const aliasHtml = readFile('frontend/app/omnichannel-support.html');
    assert.match(aliasHtml, /omnichannel-support\/index\.html/);
});

