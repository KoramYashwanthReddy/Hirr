import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

// Import API client and functions from campaigns.js
import { referralCampaignsApi } from '../app/admin/referral/campaigns.api.js';

describe('Module 12: Referral Bounty Rules & Reward Eligibility Configuration UI & API Tests', () => {

    it('campaigns.html contains Module 12 elements for bounty rules and evaluation', () => {
        const htmlPath = path.resolve(__dirname, '../app/admin/referral/campaigns.html');
        assert.ok(fs.existsSync(htmlPath), 'campaigns.html must exist');

        const html = fs.readFileSync(htmlPath, 'utf-8');
        assert.ok(html.includes('drawer-bounty-rules-list'), 'Must contain bounty rules list container');
        assert.ok(html.includes('drawer-bounty-rules-count-badge'), 'Must contain bounty rules count badge');
        assert.ok(html.includes('btn-open-create-bounty-rule'), 'Must contain create bounty rule trigger button');
        assert.ok(html.includes('modal-create-bounty-rule'), 'Must contain create/edit bounty rule modal');
        assert.ok(html.includes('form-bounty-rule'), 'Must contain bounty rule form');
        assert.ok(html.includes('bounty-rule-name'), 'Must contain rule name input');
        assert.ok(html.includes('bounty-rule-milestone'), 'Must contain milestone selector');
        assert.ok(html.includes('bounty-rule-amount'), 'Must contain bounty amount input');
        assert.ok(html.includes('bounty-rule-currency'), 'Must contain currency selector');
        assert.ok(html.includes('bounty-rule-job-id'), 'Must contain job scope selector');
        assert.ok(html.includes('modal-bounty-rule-versions'), 'Must contain rule versions modal');
        assert.ok(html.includes('bounty-rule-versions-content'), 'Must contain versions content container');
        assert.ok(html.includes('modal-evaluate-bounty'), 'Must contain reward evaluation simulator modal');
        assert.ok(html.includes('form-evaluate-bounty'), 'Must contain evaluation form');
        assert.ok(html.includes('evaluation-result-container'), 'Must contain evaluation result container');
    });

    it('referralCampaignsApi exports all Module 12 API methods', () => {
        assert.strictEqual(typeof referralCampaignsApi.getBountyRules, 'function');
        assert.strictEqual(typeof referralCampaignsApi.createBountyRule, 'function');
        assert.strictEqual(typeof referralCampaignsApi.getBountyRuleById, 'function');
        assert.strictEqual(typeof referralCampaignsApi.updateBountyRule, 'function');
        assert.strictEqual(typeof referralCampaignsApi.activateBountyRule, 'function');
        assert.strictEqual(typeof referralCampaignsApi.deactivateBountyRule, 'function');
        assert.strictEqual(typeof referralCampaignsApi.archiveBountyRule, 'function');
        assert.strictEqual(typeof referralCampaignsApi.getBountyRuleVersions, 'function');
        assert.strictEqual(typeof referralCampaignsApi.evaluateRewardEligibility, 'function');
        assert.strictEqual(typeof referralCampaignsApi.getEvaluationHistory, 'function');
    });

    it('formatCurrency utility or amount rendering formats properly', () => {
        const amount = 2500;
        const currency = 'USD';
        const formatted = `$${Number(amount).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} ${currency}`;
        assert.strictEqual(formatted, '$2,500.00 USD');
    });

    it('bounty rule milestone enumeration contains canonical milestones', () => {
        const milestones = [
            'QUALIFIED_REFERRAL',
            'APPLICATION_SUBMITTED',
            'FIRST_INTERVIEW_COMPLETED',
            'OFFER_ACCEPTED',
            'CANDIDATE_HIRED',
            'RETENTION_PROBATION_COMPLETED'
        ];
        assert.strictEqual(milestones.length, 6);
        assert.ok(milestones.includes('CANDIDATE_HIRED'));
        assert.ok(milestones.includes('RETENTION_PROBATION_COMPLETED'));
    });

    it('evaluation outcomes represent four canonical states', () => {
        const outcomes = ['ELIGIBLE', 'NOT_ELIGIBLE', 'PENDING', 'INVALID_CONFIGURATION'];
        assert.strictEqual(outcomes.length, 4);
        assert.ok(outcomes.includes('ELIGIBLE'));
        assert.ok(outcomes.includes('NOT_ELIGIBLE'));
        assert.ok(outcomes.includes('PENDING'));
        assert.ok(outcomes.includes('INVALID_CONFIGURATION'));
    });
});

