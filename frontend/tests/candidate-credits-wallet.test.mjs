import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { creditsWalletApi } from '../app/user/credits-wallet/credits-wallet.api.js';
import {
    escapeHtml,
    formatNumber,
    formatDate,
    formatDateTime
} from '../app/user/credits-wallet/credits-wallet.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

describe('Module 76 — Hirr Credits Wallet, Reward Status & Transaction History UI Tests', () => {

    describe('1. HTML Markup & Authoritative Financial Structure', () => {

        const htmlPath = path.resolve(__dirname, '../app/user/credits-wallet/credits-wallet.html');
        const html = fs.readFileSync(htmlPath, 'utf-8');

        it('includes authoritative balance components separating available, pending, reserved, and expired credits', () => {
            assert.ok(html.includes('id="cw-available-credits"'), 'Must have available credits element');
            assert.ok(html.includes('id="cw-pending-credits"'), 'Must have pending maturation element');
            assert.ok(html.includes('id="cw-reserved-credits"'), 'Must have reserved credits element');
            assert.ok(html.includes('id="cw-expired-credits"'), 'Must have expired/reversed credits element');
            assert.ok(html.includes('id="cw-wallet-reference-tag"'), 'Must have wallet reference tag element');
            assert.ok(html.includes('id="cw-last-updated"'), 'Must have authoritative ledger sync timestamp element');
        });

        it('prominently features non-monetary policy notice and double-entry ledger guarantee', () => {
            assert.ok(html.includes('Financial Source of Truth Guarantee'), 'Must declare financial source of truth guarantee');
            assert.ok(html.includes('double-entry immutable ledger accounting'), 'Must mention immutable ledger accounting');
            assert.ok(html.includes('not cash or bank-withdrawable funds'), 'Must specify credits are non-monetary utility');
            assert.ok(html.includes('retention window'), 'Must explain maturation retention window');
        });

        it('includes referral rewards status section with status filter tabs', () => {
            assert.ok(html.includes('id="cw-reward-tabs"'), 'Must include reward tabs container');
            assert.ok(html.includes('data-status="ALL"'), 'Must have ALL tab');
            assert.ok(html.includes('data-status="PENDING"'), 'Must have PENDING tab');
            assert.ok(html.includes('data-status="AVAILABLE"'), 'Must have AVAILABLE tab');
            assert.ok(html.includes('data-status="UNDER_REVIEW"'), 'Must have UNDER_REVIEW tab');
            assert.ok(html.includes('id="cw-rewards-container"'), 'Must include rewards grid container');
        });

        it('includes transaction history table with required filtering controls and pagination', () => {
            assert.ok(html.includes('id="cw-search-input"'), 'Must include transaction search input');
            assert.ok(html.includes('id="cw-category-filter"'), 'Must include category filter dropdown');
            assert.ok(html.includes('id="cw-direction-filter"'), 'Must include direction filter dropdown');
            assert.ok(html.includes('id="cw-date-from"'), 'Must include from-date picker');
            assert.ok(html.includes('id="cw-date-to"'), 'Must include to-date picker');
            assert.ok(html.includes('id="btn-reset-filters"'), 'Must include reset filters button');
            assert.ok(html.includes('id="cw-tx-tbody"'), 'Must include transaction table body');
            assert.ok(html.includes('id="cw-pagination-bar"'), 'Must include pagination footer');
            assert.ok(html.includes('id="btn-page-prev"'), 'Must include previous page button');
            assert.ok(html.includes('id="btn-page-next"'), 'Must include next page button');
        });

        it('includes slide-over transaction detail drawer and statement modal', () => {
            assert.ok(html.includes('id="cw-detail-drawer"'), 'Must include transaction detail drawer');
            assert.ok(html.includes('id="cw-statement-modal"'), 'Must include statement modal');
            assert.ok(html.includes('id="cw-statement-period-select"'), 'Must include statement period dropdown');
            assert.ok(html.includes('id="btn-export-csv"'), 'Must include export CSV button');
        });

        it('preserves strict Module 77 boundary in redemption modal', () => {
            assert.ok(html.includes('id="cw-redemption-modal"'), 'Must include redemption guidance modal');
            assert.ok(html.includes('/app/user/subscription/index.html'), 'Must link to subscriptions');
            assert.ok(html.includes('/app/user/resume-intelligence/resume-intelligence.html'), 'Must link to resume intelligence');
            assert.ok(html.includes('Module 77'), 'Must acknowledge Module 77 future boundary');
        });
    });

    describe('2. Navigation Integration Across Candidate Experience', () => {

        it('candidate sidebar includes Credits Wallet navigation link', () => {
            const sidebarPath = path.resolve(__dirname, '../app/user/layout/sidebar/sidebar.js');
            const sidebarJs = fs.readFileSync(sidebarPath, 'utf-8');

            assert.ok(sidebarJs.includes('/app/user/credits-wallet/credits-wallet.html'), 'Sidebar must link to credits wallet');
            assert.ok(sidebarJs.includes('Credits Wallet'), 'Sidebar must display Credits Wallet label');
            assert.ok(sidebarJs.includes('data-path="/credits-wallet/"'), 'Sidebar must set data-path for active state');
        });

        it('candidate topbar includes Hirr Credits Wallet link in account dropdown', () => {
            const topbarPath = path.resolve(__dirname, '../app/user/layout/topbar/topbar.js');
            const topbarJs = fs.readFileSync(topbarPath, 'utf-8');

            assert.ok(topbarJs.includes('/app/user/credits-wallet/credits-wallet.html'), 'Topbar must link to credits wallet');
            assert.ok(topbarJs.includes('Hirr Credits Wallet'), 'Topbar must display Hirr Credits Wallet title');
        });

        it('candidate referral center links directly to credits wallet from balance badge', () => {
            const refCenterPath = path.resolve(__dirname, '../app/user/referral-center/referral-center.html');
            const refCenterHtml = fs.readFileSync(refCenterPath, 'utf-8');

            assert.ok(refCenterHtml.includes('/app/user/credits-wallet/credits-wallet.html'), 'Referral center badge must link to wallet');
        });
    });

    describe('3. API Layer Endpoints & Authorization Invariants', () => {

        it('getAuthHeaders injects Bearer token from localStorage', () => {
            // Mock global localStorage
            const originalLocalStorage = global.localStorage;
            global.localStorage = {
                getItem: (k) => k === 'hyrr_access_token' ? 'mock-jwt-token-xyz' : null
            };

            const headers = creditsWalletApi.getAuthHeaders();
            assert.equal(headers['Content-Type'], 'application/json');
            assert.equal(headers['Authorization'], 'Bearer mock-jwt-token-xyz');

            global.localStorage = originalLocalStorage;
        });

        it('getMyWalletSummary targets GET /api/v1/hirr-credit-wallets/me', async () => {
            const originalFetch = global.fetch;
            let capturedUrl = null;
            let capturedMethod = null;

            global.fetch = async (url, options) => {
                capturedUrl = url;
                capturedMethod = options.method;
                return {
                    ok: true,
                    headers: { get: () => 'application/json' },
                    json: async () => ({
                        success: true,
                        data: {
                            walletReference: 'HCA-USR-77-TEST',
                            availableCredits: 450.00,
                            pendingCredits: 200.00,
                            reservedCredits: 0.00
                        }
                    })
                };
            };

            const data = await creditsWalletApi.getMyWalletSummary();
            assert.equal(capturedUrl, '/api/v1/hirr-credit-wallets/me');
            assert.equal(capturedMethod, 'GET');
            assert.equal(data.walletReference, 'HCA-USR-77-TEST');
            assert.equal(data.availableCredits, 450.00);

            global.fetch = originalFetch;
        });

        it('getMyRewards queries /api/v1/hirr-credit-wallets/me/rewards with filters', async () => {
            const originalFetch = global.fetch;
            let capturedUrl = null;

            global.fetch = async (url) => {
                capturedUrl = url;
                return {
                    ok: true,
                    headers: { get: () => 'application/json' },
                    json: async () => ({
                        success: true,
                        data: { content: [], totalElements: 0 }
                    })
                };
            };

            await creditsWalletApi.getMyRewards({ status: 'PENDING', page: 1, size: 5 });
            assert.ok(capturedUrl.includes('/api/v1/hirr-credit-wallets/me/rewards?status=PENDING&page=1&size=5'));

            global.fetch = originalFetch;
        });

        it('getTransactionHistory targets /api/v1/credit-history/transactions with query parameters', async () => {
            const originalFetch = global.fetch;
            let capturedUrl = null;

            global.fetch = async (url) => {
                capturedUrl = url;
                return {
                    ok: true,
                    headers: { get: () => 'application/json' },
                    json: async () => ({ content: [], totalElements: 0 })
                };
            };

            await creditsWalletApi.getTransactionHistory({
                displayCategory: 'CREDIT_EARNED',
                direction: 'CREDIT',
                searchKeyword: 'Acme',
                page: 0,
                size: 10
            });

            assert.ok(capturedUrl.includes('/api/v1/credit-history/transactions?'));
            assert.ok(capturedUrl.includes('displayCategory=CREDIT_EARNED'));
            assert.ok(capturedUrl.includes('direction=CREDIT'));
            assert.ok(capturedUrl.includes('searchKeyword=Acme'));

            global.fetch = originalFetch;
        });

        it('getTransactionDetail targets /api/v1/credit-history/transactions/{ref}', async () => {
            const originalFetch = global.fetch;
            let capturedUrl = null;

            global.fetch = async (url) => {
                capturedUrl = url;
                return {
                    ok: true,
                    headers: { get: () => 'application/json' },
                    json: async () => ({
                        transactionReference: 'HCL-TX-12345',
                        creditAmount: 250.00,
                        direction: 'CREDIT'
                    })
                };
            };

            const detail = await creditsWalletApi.getTransactionDetail('HCL-TX-12345');
            assert.equal(capturedUrl, '/api/v1/credit-history/transactions/HCL-TX-12345');
            assert.equal(detail.transactionReference, 'HCL-TX-12345');

            global.fetch = originalFetch;
        });

        it('generateStatement targets POST /api/v1/credit-history/statements', async () => {
            const originalFetch = global.fetch;
            let capturedUrl = null;
            let capturedBody = null;

            global.fetch = async (url, options) => {
                capturedUrl = url;
                capturedBody = JSON.parse(options.body);
                return {
                    ok: true,
                    headers: { get: () => 'application/json' },
                    json: async () => ({
                        statementReference: 'STMT-99',
                        openingAvailableCredits: 100.00,
                        closingAvailableCredits: 350.00
                    })
                };
            };

            const stmt = await creditsWalletApi.generateStatement({ periodType: 'LAST_90_DAYS' });
            assert.equal(capturedUrl, '/api/v1/credit-history/statements');
            assert.equal(capturedBody.periodType, 'LAST_90_DAYS');
            assert.equal(stmt.statementReference, 'STMT-99');

            global.fetch = originalFetch;
        });
    });

    describe('4. Frontend Utilities & Formatting', () => {

        it('escapeHtml escapes dangerous HTML injection vectors', () => {
            const malicious = '<script>alert("xss")</script>&foo=\'bar\'';
            const safe = escapeHtml(malicious);
            assert.ok(!safe.includes('<script>'), 'Must escape opening tag');
            assert.ok(safe.includes('&lt;script&gt;'), 'Must replace with entities');
            assert.ok(safe.includes('&amp;foo='), 'Must replace &');
            assert.ok(safe.includes('&quot;xss&quot;'), 'Must replace quotes');
            assert.ok(safe.includes('&#39;bar&#39;'), 'Must replace single quotes');
        });

        it('escapeHtml handles null and undefined gracefully', () => {
            assert.equal(escapeHtml(null), '');
            assert.equal(escapeHtml(undefined), '');
            assert.equal(escapeHtml(''), '');
        });

        it('formatNumber formats numbers with 2 decimals and commas', () => {
            assert.equal(formatNumber(1250.5), '1,250.50');
            assert.equal(formatNumber(0), '0.00');
            assert.equal(formatNumber('500'), '500.00');
            assert.equal(formatNumber(null), '0.00');
            assert.equal(formatNumber(undefined), '0.00');
            assert.equal(formatNumber(NaN), '0.00');
        });

        it('formatDate formats ISO dates without altering timestamps', () => {
            const formatted = formatDate('2026-11-08T14:30:00');
            assert.ok(formatted.includes('Nov') || formatted.includes('11'), 'Must format date correctly');
            assert.ok(formatted.includes('2026'), 'Must preserve year');
            assert.equal(formatDate(null), '—');
        });

        it('formatDateTime includes time without timezone shift', () => {
            const formatted = formatDateTime('2026-11-08T14:30:00');
            assert.ok(formatted.includes('2026'), 'Must preserve year');
            assert.equal(formatDateTime(null), '—');
        });
    });
});

