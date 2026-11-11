import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { ReferralHiringApi } from '../app/user/referral-hiring/referral-hiring.api.js';
import { ReferralHiringApp } from '../app/user/referral-hiring/referral-hiring.js';
import { ReferralInterviewRewardsApp } from '../app/user/referral-interview-rewards/referral-interview-rewards.js';
import {
    formatHirrCreditsReward,
    validateCreditRuleConfig,
    validateCampaignForm
} from '../app/admin/referral/campaigns.js';
import { referralCampaignsApi } from '../app/admin/referral/campaigns.api.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

describe('Module 58 — Referral Frontend, Administration & Reporting Money-to-Credits Transformation Tests', () => {

    describe('1. UI Terminology & Non-Monetary Separation Invariants (Section 17.1)', () => {

        it('user referral hiring screen displays Hirr Credits terminology and non-monetary policy notice', () => {
            const htmlPath = path.resolve(__dirname, '../app/user/referral-hiring/referral-hiring.html');
            const html = fs.readFileSync(htmlPath, 'utf-8');

            assert.ok(html.includes('Hirr Credits'), 'Must display Hirr Credits terminology');
            assert.ok(html.includes('HIRR_CREDITS'), 'Must reference HIRR_CREDITS unit');
            assert.ok(html.includes('not cash or withdrawable to bank accounts'), 'Must state credits are not cash or withdrawable');
            assert.ok(html.includes('Recruitment Eligibility Status'), 'Must display separate Recruitment Eligibility Status column');
            assert.ok(html.includes('Hirr Credits Lifecycle State'), 'Must display separate Hirr Credits Lifecycle State column');
            assert.ok(html.includes('kpiPendingCredits'), 'Must include Pending Hirr Credits KPI');
            assert.ok(html.includes('kpiAvailableCredits'), 'Must include Available Hirr Credits KPI');
            assert.ok(html.includes('kpiReservedCredits'), 'Must include Reserved Hirr Credits KPI');
            assert.ok(html.includes('kpiRedeemedCredits'), 'Must include Redeemed Hirr Credits KPI');
            assert.ok(html.includes('kpiReversedCredits'), 'Must include Reversed Hirr Credits KPI');
        });

        it('user interview micro-reward screen uses Hirr Credits terminology and removes cash disbursement claims', () => {
            const htmlPath = path.resolve(__dirname, '../app/user/referral-interview-rewards/referral-interview-rewards.html');
            const html = fs.readFileSync(htmlPath, 'utf-8');

            assert.ok(html.includes('Interview Micro-Reward Eligibility (Hirr Credits)'), 'Must display Hirr Credits in header');
            assert.ok(html.includes('Reward Quantity (Hirr Credits)'), 'Must label reward column as Hirr Credits');
            assert.ok(html.includes('Credit Lifecycle'), 'Must display Credit Lifecycle column');
            assert.ok(!html.includes('Actual financial disbursement is decoupled'), 'Must not claim cash financial disbursement for micro-rewards');
        });

        it('company owner monetary screens preserve monetary accounting while explicitly separating Hirr Credits', () => {
            const fundingHtml = fs.readFileSync(
                path.resolve(__dirname, '../app/company-owner/business/referral-funding/referral-funding.html'),
                'utf-8'
            );
            const ledgerHtml = fs.readFileSync(
                path.resolve(__dirname, '../app/company-owner/business/ledger/ledger.html'),
                'utf-8'
            );
            const distHtml = fs.readFileSync(
                path.resolve(__dirname, '../app/company-owner/business/reward-distribution/reward-distribution.html'),
                'utf-8'
            );
            const bountyPoliciesHtml = fs.readFileSync(
                path.resolve(__dirname, '../app/company-owner/business/bounty-policies/bounty-policies.html'),
                'utf-8'
            );

            assert.ok(fundingHtml.includes('monetary-domain-separation-notice'), 'Funding screen must include monetary vs credits separation notice');
            assert.ok(ledgerHtml.includes('ledger-domain-separation-notice'), 'Ledger screen must include monetary vs credits separation notice');
            assert.ok(distHtml.includes('distribution-domain-separation-notice'), 'Distribution screen must include monetary vs credits separation notice');
            assert.ok(bountyPoliciesHtml.includes('company-credits-separation-banner'), 'Bounty policies screen must include domain separation banner');
            assert.ok(bountyPoliciesHtml.includes('Referrer Credit Reward (HIRR_CREDITS)'), 'Bounty policies must separate Referrer Credit Reward from Company Monetary Reservation');
        });

        it('strictly preserves the 4-file folder convention in Company Owner business directories', () => {
            const businessDirs = ['bounty-policies', 'referral-funding', 'ledger', 'reward-distribution'];
            for (const dirName of businessDirs) {
                const fullDir = path.resolve(__dirname, `../app/company-owner/business/${dirName}`);
                const files = fs.readdirSync(fullDir).sort();
                const expected = [
                    `${dirName}.api.js`,
                    `${dirName}.css`,
                    `${dirName}.html`,
                    `${dirName}.js`
                ].sort();
                assert.deepStrictEqual(files, expected, `Directory ${dirName} must strictly contain only its 4 canonical files`);
            }
        });
    });

    describe('2. Dashboard Rendering & Status Separation Helpers (Section 17.2)', () => {

        it('formats Hirr Credits quantities without currency symbols and preserves Legacy Monetary labels for historical records', () => {
            const creditRecord = {
                id: 101,
                qualifyingMilestone: 'CANDIDATE_HIRED',
                status: 'ELIGIBLE',
                rewardUnitType: 'HIRR_CREDITS',
                creditRewardQuantity: 1500,
                rewardAmount: 1500,
                currency: 'USD',
                creditLifecycleState: 'PENDING',
                creditAwardReference: 'CRD-AWD-101'
            };

            const formattedCredit = ReferralHiringApp.formatRewardDisplay(creditRecord);
            assert.strictEqual(formattedCredit, '1,500.00 Hirr Credits');
            assert.ok(!formattedCredit.includes('$') && !formattedCredit.includes('USD'), 'Credit reward display must not use currency symbols');

            const legacyRecord = {
                id: 55,
                qualifyingMilestone: 'OFFER_ACCEPTED',
                status: 'ELIGIBLE',
                rewardUnitType: 'LEGACY_MONETARY',
                creditRewardQuantity: 0,
                rewardAmount: 500,
                currency: 'USD'
            };

            const formattedLegacy = ReferralHiringApp.formatRewardDisplay(legacyRecord);
            assert.strictEqual(formattedLegacy, 'USD 500.00 (Legacy Monetary)');
        });

        it('resolves distinct recruitment eligibility status vs Hirr Credits lifecycle state', () => {
            assert.strictEqual(
                ReferralHiringApp.resolveCreditLifecycleState({ status: 'ELIGIBLE', creditLifecycleState: 'AVAILABLE' }),
                'AVAILABLE'
            );
            assert.strictEqual(
                ReferralHiringApp.resolveCreditLifecycleState({ status: 'ELIGIBLE' }),
                'PENDING'
            );
            assert.strictEqual(
                ReferralHiringApp.resolveCreditLifecycleState({ status: 'REVOKED' }),
                'REVERSED'
            );
            assert.strictEqual(
                ReferralHiringApp.resolveCreditLifecycleState({ status: 'REQUIRES_REVIEW' }),
                'SUSPENDED_FRAUD_REVIEW'
            );
            assert.strictEqual(
                ReferralInterviewRewardsApp.formatMicroRewardCredits({
                    rewardUnitType: 'HIRR_CREDITS',
                    creditRewardQuantity: 75.5
                }),
                '75.50 Hirr Credits'
            );
        });
    });

    describe('3. Administrative Reward Configuration & Validation (Section 17.3)', () => {

        it('validates positive Hirr Credits reward quantities and rejects zero/negative or invalid unit types', () => {
            const valid = validateCreditRuleConfig({
                ruleName: 'Senior Engineer Hiring Credit Reward',
                creditRewardQuantity: 2500,
                rewardUnitType: 'HIRR_CREDITS',
                probationDays: 90
            });
            assert.strictEqual(valid.isValid, true);
            assert.strictEqual(Object.keys(valid.errors).length, 0);

            const invalidZero = validateCreditRuleConfig({
                ruleName: 'Zero Credit Rule',
                creditRewardQuantity: 0,
                rewardUnitType: 'HIRR_CREDITS'
            });
            assert.strictEqual(invalidZero.isValid, false);
            assert.ok(invalidZero.errors.creditRewardQuantity);

            const invalidUnit = validateCreditRuleConfig({
                ruleName: 'Invalid Unit Rule',
                creditRewardQuantity: 100,
                rewardUnitType: 'CASH_WITHDRAWAL'
            });
            assert.strictEqual(invalidUnit.isValid, false);
            assert.ok(invalidUnit.errors.rewardUnitType);
        });

        it('validates campaign default Hirr Credits reward alongside monetary budget', () => {
            const invalidCredits = validateCampaignForm({
                name: 'Q4 Engineering Campaign',
                startDate: '2026-11-10T00:00:00',
                bountyAmount: 1000,
                defaultCreditReward: -50
            });
            assert.strictEqual(invalidCredits.isValid, false);
            assert.ok(invalidCredits.errors.defaultCreditReward);

            assert.strictEqual(formatHirrCreditsReward(2500), '2,500.00 Hirr Credits');
        });
    });

    describe('4. Hirr Credits Transaction & Admin Adjustment API Integration (Section 17.4)', () => {

        it('fetches individual referrer credit account position and credit transactions from Module 57 endpoints', async () => {
            const mockPosition = {
                ownerType: 'INDIVIDUAL_REFERRER',
                ownerId: 101,
                pendingCredits: 500.00,
                availableCredits: 1200.00,
                reservedCredits: 0.00,
                redeemedCredits: 300.00,
                reversedCredits: 0.00
            };

            globalThis.fetch = async (url) => {
                assert.ok(url.includes('/api/v1/referral-credits-integration/positions/individual/101'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockPosition })
                };
            };

            const pos = await ReferralHiringApi.getCreditAccountPosition(101);
            assert.strictEqual(pos.availableCredits, 1200.00);
            assert.strictEqual(pos.pendingCredits, 500.00);
        });

        it('sends administrative Hirr Credits adjustment with mandatory reason and idempotency key', async () => {
            const mockTx = {
                transactionReference: 'CRD-TX-9001',
                transactionType: 'ADMIN_ADJUSTMENT',
                creditQuantity: 150.00,
                resultingLifecycleState: 'AVAILABLE'
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral-credits-integration/admin/adjustments'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.ownerType, 'INDIVIDUAL_REFERRER');
                assert.strictEqual(body.ownerId, 101);
                assert.strictEqual(body.deltaCredits, 150);
                assert.strictEqual(body.reason, 'Approved executive bonus credit adjustment');
                assert.strictEqual(body.idempotencyKey, 'ADJ-TEST-001');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockTx })
                };
            };

            const res = await referralCampaignsApi.applyAdminCreditAdjustment({
                ownerType: 'INDIVIDUAL_REFERRER',
                ownerId: 101,
                companyId: 1,
                deltaCredits: 150,
                targetBucket: 'AVAILABLE',
                reason: 'Approved executive bonus credit adjustment',
                idempotencyKey: 'ADJ-TEST-001'
            });
            assert.strictEqual(res.transactionReference, 'CRD-TX-9001');
            assert.strictEqual(res.transactionType, 'ADMIN_ADJUSTMENT');
        });
    });
});

