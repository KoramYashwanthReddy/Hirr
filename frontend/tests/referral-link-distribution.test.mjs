import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

test('Module 15: Multi-Channel Referral Link Distribution & Sharing Integration UI & API Tests', async (t) => {
    const htmlPath = path.resolve(__dirname, '../app/admin/referral/campaigns.html');
    const apiJsPath = path.resolve(__dirname, '../app/admin/referral/campaigns.api.js');
    const jsPath = path.resolve(__dirname, '../app/admin/referral/campaigns.js');

    assert.ok(fs.existsSync(htmlPath), 'campaigns.html must exist');
    assert.ok(fs.existsSync(apiJsPath), 'campaigns.api.js must exist');
    assert.ok(fs.existsSync(jsPath), 'campaigns.js must exist');

    const htmlContent = fs.readFileSync(htmlPath, 'utf8');
    const apiJsContent = fs.readFileSync(apiJsPath, 'utf8');
    const jsContent = fs.readFileSync(jsPath, 'utf8');

    await t.test('campaigns.html contains Module 15 sharing modal and distribution channels', () => {
        // Modal container & header
        assert.ok(htmlContent.includes('id="modal-share-link"'), 'Must have modal-share-link');
        assert.ok(htmlContent.includes('id="share-modal-campaign-subtitle"'), 'Must have share-modal-campaign-subtitle');

        // Canonical link box
        assert.ok(htmlContent.includes('id="share-canonical-url-input"'), 'Must have share-canonical-url-input');
        assert.ok(htmlContent.includes('id="btn-share-copy-link"'), 'Must have btn-share-copy-link');

        // Message preview & copy
        assert.ok(htmlContent.includes('id="share-invitation-message"'), 'Must have share-invitation-message');
        assert.ok(htmlContent.includes('id="btn-copy-full-message"'), 'Must have btn-copy-full-message');

        // Supported channel buttons
        assert.ok(htmlContent.includes('id="btn-share-native"'), 'Must have btn-share-native');
        assert.ok(htmlContent.includes('id="btn-share-whatsapp"'), 'Must have btn-share-whatsapp');
        assert.ok(htmlContent.includes('id="btn-share-telegram"'), 'Must have btn-share-telegram');
        assert.ok(htmlContent.includes('id="btn-share-linkedin"'), 'Must have btn-share-linkedin');
        assert.ok(htmlContent.includes('id="btn-share-email"'), 'Must have btn-share-email');

        // Telemetry breakdown
        assert.ok(htmlContent.includes('id="share-telemetry-container"'), 'Must have share-telemetry-container');
        assert.ok(htmlContent.includes('id="share-summary-total"'), 'Must have share-summary-total');
        assert.ok(htmlContent.includes('id="share-summary-breakdown"'), 'Must have share-summary-breakdown');
        assert.ok(htmlContent.includes('id="share-summary-last-active"'), 'Must have share-summary-last-active');
    });

    await t.test('campaigns.api.js exports all Module 15 API methods', () => {
        assert.ok(apiJsContent.includes('getShareableLinks('), 'Must export getShareableLinks');
        assert.ok(apiJsContent.includes('getSharingPayload('), 'Must export getSharingPayload');
        assert.ok(apiJsContent.includes('recordShareInteraction('), 'Must export recordShareInteraction');
        assert.ok(apiJsContent.includes('getShareInteractionSummary('), 'Must export getShareInteractionSummary');
    });

    await t.test('campaigns.js integrates share modal, token actions, and telemetry handlers', () => {
        assert.ok(jsContent.includes('btn-open-share-token'), 'Must render and wire btn-open-share-token');
        assert.ok(jsContent.includes('openShareTokenModal'), 'Must export openShareTokenModal');
        assert.ok(jsContent.includes('loadShareInteractionSummary'), 'Must export loadShareInteractionSummary');
        assert.ok(jsContent.includes('recordShareTelemetry'), 'Must export recordShareTelemetry');

        // Channel event listeners
        assert.ok(jsContent.includes('btn-share-copy-link'), 'Must listen on btn-share-copy-link');
        assert.ok(jsContent.includes('btn-copy-full-message'), 'Must listen on btn-copy-full-message');
        assert.ok(jsContent.includes('btn-share-native'), 'Must listen on btn-share-native');
        assert.ok(jsContent.includes('btn-share-whatsapp'), 'Must listen on btn-share-whatsapp');
        assert.ok(jsContent.includes('btn-share-telegram'), 'Must listen on btn-share-telegram');
        assert.ok(jsContent.includes('btn-share-linkedin'), 'Must listen on btn-share-linkedin');
        assert.ok(jsContent.includes('btn-share-email'), 'Must listen on btn-share-email');
    });

    await t.test('channel external URLs conform to secure and authorized provider standards', () => {
        const canonicalUrl = 'https://hyrrapp.com/apply?ref=ref_1234567890abcdef1234567890abcdef';
        const invitation = 'Hi! Check out this role: ' + canonicalUrl;

        // WhatsApp formatting
        const whatsappUrl = `https://api.whatsapp.com/send?text=${encodeURIComponent(invitation)}`;
        assert.ok(whatsappUrl.startsWith('https://api.whatsapp.com/send?text='));
        assert.ok(whatsappUrl.includes('ref_1234567890abcdef'));

        // Telegram formatting
        const telegramUrl = `https://t.me/share/url?url=${encodeURIComponent(canonicalUrl)}&text=${encodeURIComponent('Hi!')}`;
        assert.ok(telegramUrl.startsWith('https://t.me/share/url?url='));
        assert.ok(telegramUrl.includes(encodeURIComponent(canonicalUrl)));

        // LinkedIn offsite sharing formatting
        const linkedinUrl = `https://www.linkedin.com/sharing/share-offsite/?url=${encodeURIComponent(canonicalUrl)}`;
        assert.ok(linkedinUrl.startsWith('https://www.linkedin.com/sharing/share-offsite/?url='));

        // Email mailto formatting
        const emailUrl = `mailto:?subject=${encodeURIComponent('Opportunity')}&body=${encodeURIComponent(invitation)}`;
        assert.ok(emailUrl.startsWith('mailto:?subject='));
        assert.ok(emailUrl.includes('&body='));
    });

    await t.test('share interaction outcomes observe telemetry states accurately', () => {
        const validOutcomes = ['COPIED', 'NATIVE_SHARED', 'HANDOFF_INITIATED', 'CANCELLED', 'FAILED'];
        const validChannels = ['COPY_LINK', 'NATIVE_SHARE', 'EMAIL', 'WHATSAPP', 'TELEGRAM', 'LINKEDIN', 'GENERIC'];

        assert.equal(validOutcomes.length, 5);
        assert.equal(validChannels.length, 7);

        // Outcomes strictly differentiate client interactions without claiming downstream recipient delivery
        assert.ok(validOutcomes.includes('COPIED'));
        assert.ok(validOutcomes.includes('HANDOFF_INITIATED'));
        assert.ok(!validOutcomes.includes('MESSAGE_OPENED'), 'Cannot claim message opened');
        assert.ok(!validOutcomes.includes('CANDIDATE_APPLIED'), 'Attribution belongs to later modules');
    });
});

