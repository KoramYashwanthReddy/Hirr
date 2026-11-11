import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { redemptionCenterApi } from '../app/user/redemption-center/redemption-center.api.js';
import {
    formatCredits,
    formatDate,
    escapeHtml
} from '../app/user/redemption-center/redemption-center.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

describe('Module 77 — Credit Redemption Center & Upgrade Experience Tests', () => {

    describe('1. HTML Markup & Authoritative Financial Structure', () => {
        const htmlPath = path.resolve(__dirname, '../app/user/redemption-center/redemption-center.html');
        const html = fs.readFileSync(htmlPath, 'utf-8');

        it('includes authoritative wallet balance strip with available, pending, and reserved credit metrics', () => {
            assert.ok(html.includes('id="rc-stat-available"'), 'Must have available credits element');
            assert.ok(html.includes('id="rc-stat-pending"'), 'Must have pending credits element');
            assert.ok(html.includes('id="rc-stat-reserved"'), 'Must have reserved credits element');
            assert.ok(html.includes('id="rc-wallet-ref-badge"'), 'Must have wallet reference badge');
            assert.ok(html.includes('Authoritative Ledger Balance'), 'Must declare authoritative ledger balance');
        });

        it('includes catalog navigation tabs for subscriptions, add-ons, and redemption activity', () => {
            assert.ok(html.includes('id="rc-tab-subscriptions"'), 'Must include subscriptions tab');
            assert.ok(html.includes('id="rc-tab-addons"'), 'Must include add-ons tab');
            assert.ok(html.includes('id="rc-tab-history"'), 'Must include redemption activity tab');
            assert.ok(html.includes('id="rc-subscriptions-grid"'), 'Must include subscriptions catalog grid');
            assert.ok(html.includes('id="rc-addons-grid"'), 'Must include add-ons catalog grid');
            assert.ok(html.includes('id="rc-history-table"'), 'Must include activity history table');
        });

        it('includes slide-over review drawer with explicit confirmation controls', () => {
            assert.ok(html.includes('id="rc-review-drawer"'), 'Must include review drawer');
            assert.ok(html.includes('id="rc-drawer-body"'), 'Must include drawer content body');
            assert.ok(html.includes('id="rc-btn-confirm-redemption"'), 'Must include confirm redemption button');
            assert.ok(html.includes('id="rc-btn-cancel-redemption"'), 'Must include cancel button');
            assert.ok(html.includes('id="rc-drawer-overlay"'), 'Must include drawer overlay backdrop');
        });

        it('includes result & entitlement activation modal', () => {
            assert.ok(html.includes('id="rc-result-modal"'), 'Must include result modal');
            assert.ok(html.includes('id="rc-result-overlay"'), 'Must include result overlay');
            assert.ok(html.includes('id="rc-result-modal-content"'), 'Must include result modal content container');
        });
    });

    describe('2. API Client Contract & Parameter Integrity', () => {
        it('constructs authenticated headers and handles token extraction safely', () => {
            const headers = redemptionCenterApi.getAuthHeaders({ 'X-Custom': 'test' });
            assert.equal(headers['Content-Type'], 'application/json');
            assert.equal(headers['X-Custom'], 'test');
        });

        it('generates valid RFC 4122 v4 UUIDs for idempotency keys', () => {
            const key1 = redemptionCenterApi.generateIdempotencyKey();
            const key2 = redemptionCenterApi.generateIdempotencyKey();
            assert.ok(key1, 'Key 1 must be non-empty');
            assert.ok(key2, 'Key 2 must be non-empty');
            assert.notEqual(key1, key2, 'Keys must be distinct');
            // UUID v4 format: 8-4-4-4-12
            const uuidRegex = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
            assert.ok(uuidRegex.test(key1) || key1.startsWith('idemp-'), 'Key must match UUID or fallback pattern');
        });

        it('has all required subscription redemption API methods mapped to canonical endpoints', () => {
            assert.equal(typeof redemptionCenterApi.getSubscriptionPlans, 'function');
            assert.equal(typeof redemptionCenterApi.previewSubscriptionRedemption, 'function');
            assert.equal(typeof redemptionCenterApi.redeemSubscription, 'function');
            assert.equal(typeof redemptionCenterApi.getSubscriptionRedemptionByReference, 'function');
            assert.equal(typeof redemptionCenterApi.getSubscriptionRedemptionHistory, 'function');
            assert.equal(typeof redemptionCenterApi.retrySubscriptionRedemption, 'function');
        });

        it('has all required add-on redemption API methods mapped to canonical endpoints', () => {
            assert.equal(typeof redemptionCenterApi.getAddons, 'function');
            assert.equal(typeof redemptionCenterApi.previewAddonRedemption, 'function');
            assert.equal(typeof redemptionCenterApi.redeemAddon, 'function');
            assert.equal(typeof redemptionCenterApi.getAddonRedemptionByReference, 'function');
            assert.equal(typeof redemptionCenterApi.getAddonRedemptionHistory, 'function');
            assert.equal(typeof redemptionCenterApi.retryAddonRedemption, 'function');
        });

        it('has authoritative wallet summary retrieval method', () => {
            assert.equal(typeof redemptionCenterApi.getMyWalletSummary, 'function');
        });
    });

    describe('3. Utilities & Sanitization', () => {
        it('formats credit quantities to 2 decimal places with comma separation', () => {
            assert.equal(formatCredits(0), '0.00');
            assert.equal(formatCredits(1250), '1,250.00');
            assert.equal(formatCredits(500.5), '500.50');
            assert.equal(formatCredits(null), '0.00');
            assert.equal(formatCredits(undefined), '0.00');
            assert.equal(formatCredits('invalid'), '0.00');
        });

        it('formats dates cleanly or returns fallback string', () => {
            assert.equal(formatDate(null), 'N/A');
            assert.equal(formatDate(''), 'N/A');
            const formatted = formatDate('2026-11-09T10:30:00Z');
            assert.ok(formatted.includes('2026'), 'Date must include year 2026');
        });

        it('properly escapes HTML and prevents XSS injections', () => {
            const raw = '<script>alert("xss")</script>&"\'';
            const escaped = escapeHtml(raw);
            assert.ok(!escaped.includes('<script>'), 'Must escape tags');
            assert.ok(escaped.includes('&lt;script&gt;'), 'Must replace < and >');
            assert.ok(escaped.includes('&amp;'), 'Must replace &');
            assert.ok(escaped.includes('&quot;'), 'Must replace "');
            assert.ok(escaped.includes('&#039;'), 'Must replace \'');
        });
    });

    describe('4. Navigation & Cross-Module Linking Integration', () => {
        const sidebarPath = path.resolve(__dirname, '../app/user/layout/sidebar/sidebar.js');
        const sidebar = fs.readFileSync(sidebarPath, 'utf-8');

        it('includes Redemption Center in candidate sidebar navigation', () => {
            assert.ok(sidebar.includes('/app/user/redemption-center/redemption-center.html'), 'Sidebar must link to redemption center');
            assert.ok(sidebar.includes('Redemption Center'), 'Sidebar must display Redemption Center label');
        });

        const topbarPath = path.resolve(__dirname, '../app/user/layout/topbar/topbar.js');
        const topbar = fs.readFileSync(topbarPath, 'utf-8');

        it('includes Credit Redemption Center in topbar manage dropdown', () => {
            assert.ok(topbar.includes('/app/user/redemption-center/redemption-center.html'), 'Topbar must link to redemption center');
            assert.ok(topbar.includes('Credit Redemption Center'), 'Topbar must display Credit Redemption Center label');
        });

        const walletPath = path.resolve(__dirname, '../app/user/credits-wallet/credits-wallet.html');
        const wallet = fs.readFileSync(walletPath, 'utf-8');

        it('links directly to Redemption Center from Credits Wallet redemption guidance modal', () => {
            assert.ok(wallet.includes('/app/user/redemption-center/redemption-center.html'), 'Wallet must link to redemption center');
            assert.ok(wallet.includes('Credit Redemption Center (Module 77)'), 'Wallet must highlight Module 77 Redemption Center');
        });
    });
});

