import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '..');

test('Module 78 Frontend: React Referral Workspace components and APIs exist', () => {
    const toolbar = path.join(ROOT, 'src/features/roles/company-roles/common/components/referrals/ReferralCampaignToolbar.tsx');
    const budget = path.join(ROOT, 'src/features/roles/company-roles/common/components/referrals/CampaignBudgetPanel.tsx');
    const fundingApi = path.join(ROOT, 'src/features/roles/company-roles/common/api/company-referral-funding.api.ts');
    const routes = path.join(ROOT, 'src/app/routes.tsx');

    assert.ok(fs.existsSync(toolbar), 'ReferralCampaignToolbar.tsx must exist');
    assert.ok(fs.existsSync(budget), 'CampaignBudgetPanel.tsx must exist');
    assert.ok(fs.readFileSync(fundingApi, 'utf-8').includes('/api/v1/referrals/campaigns'));
    assert.ok(fs.readFileSync(routes, 'utf-8').includes('OwnerReferralFinancePage'));
});
