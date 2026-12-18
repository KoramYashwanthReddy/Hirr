import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '..');

describe('Module 80 — Company Referral Budget, Bounty & Campaign Analytics React UI Tests', () => {
    const fundingApiPath = path.join(ROOT, 'src/features/roles/company-roles/common/api/company-referral-funding.api.ts');
    const govApiPath = path.join(ROOT, 'src/features/roles/company-roles/common/api/company-referral-governance.api.ts');
    const budgetPanelPath = path.join(ROOT, 'src/features/roles/company-roles/common/components/referrals/CampaignBudgetPanel.tsx');
    const reconPanelPath = path.join(ROOT, 'src/features/roles/company-roles/common/components/referrals/BudgetReconciliationPanel.tsx');
    const ownerFinancePath = path.join(ROOT, 'src/features/roles/company-roles/company-owner/pages/OwnerReferralFinancePage.tsx');

    it('1. React Referral Budget & Analytics components and page exist', () => {
        assert.ok(fs.existsSync(budgetPanelPath), 'CampaignBudgetPanel.tsx must exist');
        assert.ok(fs.existsSync(reconPanelPath), 'BudgetReconciliationPanel.tsx must exist');
        assert.ok(fs.existsSync(ownerFinancePath), 'OwnerReferralFinancePage.tsx must exist');
    });

    it('2. Frontend API Client Layer targets canonical referral funding & budget endpoints', () => {
        const fundingApi = fs.readFileSync(fundingApiPath, 'utf-8');
        const govApi = fs.readFileSync(govApiPath, 'utf-8');
        assert.ok(fundingApi.includes('/referral-campaigns/') && fundingApi.includes('/budget'));
        assert.ok(fundingApi.includes('/referral-funding/account'));
        assert.ok(govApi.includes('/referral-budget/reconciliation-summary'));
        assert.ok(govApi.includes('/bounty-policies'));
    });

    it('3. Strict Domain Boundary: no cash payouts or direct fiat disbursements in referral panels', () => {
        const budgetSrc = fs.readFileSync(budgetPanelPath, 'utf-8');
        const reconSrc = fs.readFileSync(reconPanelPath, 'utf-8');
        assert.ok(!/cash_payout|fiat_disbursement/i.test(budgetSrc));
        assert.ok(!/cash_payout|fiat_disbursement/i.test(reconSrc));
    });
});
