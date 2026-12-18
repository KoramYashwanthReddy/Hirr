import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '..');

describe('Module 79 — Recruiter Referral Pipeline Monitoring & Candidate Progress React UI Tests', () => {
    const pipelineSecPath = path.join(ROOT, 'src/features/roles/company-roles/recruiter/sections/RecruiterPipelineSection.tsx');
    const rewardPanelPath = path.join(ROOT, 'src/features/roles/company-roles/common/components/referrals/RewardDistributionPanel.tsx');
    const govApiPath = path.join(ROOT, 'src/features/roles/company-roles/common/api/company-referral-governance.api.ts');

    it('1. React RecruiterPipelineSection & RewardDistributionPanel exist', () => {
        assert.ok(fs.existsSync(pipelineSecPath), 'RecruiterPipelineSection.tsx must exist');
        assert.ok(fs.existsSync(rewardPanelPath), 'RewardDistributionPanel.tsx must exist');
    });

    it('2. Governance API exposes canonical escrow and reward distribution endpoints', () => {
        const govApi = fs.readFileSync(govApiPath, 'utf-8');
        assert.ok(govApi.includes('/referral/escrow/allocations'));
        assert.ok(govApi.includes('/reward-distributions'));
    });

    it('3. Financial Non-Interference: RecruiterPipelineSection does not execute ledger mutations', () => {
        const src = fs.readFileSync(pipelineSecPath, 'utf-8');
        assert.ok(!/ledgerTransaction|issueCreditsDirect/i.test(src));
    });
});
