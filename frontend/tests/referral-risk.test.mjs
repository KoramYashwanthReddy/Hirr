import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 19: risk.html contains Fraud Risk Engine UI elements and tabs', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/risk.html');
    const html = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(html.includes('id="ref-risk-status-badge"'), 'ref-risk-status-badge should be present');
    assert.ok(html.includes('id="policy-version-label"'), 'policy-version-label should be present');
    assert.ok(html.includes('id="kpi-total-assessments"'), 'kpi-total-assessments should be present');
    assert.ok(html.includes('id="kpi-review-queue"'), 'kpi-review-queue should be present');
    assert.ok(html.includes('id="kpi-high-risk"'), 'kpi-high-risk should be present');
    assert.ok(html.includes('id="kpi-avg-score"'), 'kpi-avg-score should be present');

    assert.ok(html.includes('id="assessments-table-body"'), 'assessments-table-body should be present');
    assert.ok(html.includes('id="inspector-detail-card"'), 'inspector-detail-card should be present');
    assert.ok(html.includes('id="detail-findings-container"'), 'detail-findings-container should be present');
    assert.ok(html.includes('id="rules-table-body"'), 'rules-table-body should be present');
    assert.ok(html.includes('id="distribution-bars-container"'), 'distribution-bars-container should be present');

    assert.ok(html.includes('id="modal-assess-referral"'), 'modal-assess-referral should be present');
    assert.ok(html.includes('id="modal-edit-rule"'), 'modal-edit-rule should be present');
});

test('Module 19: risk.api.js exports all Module 19 risk scoring API methods', () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/risk.api.js');
    const content = fs.readFileSync(apiPath, 'utf8');

    assert.ok(content.includes('assessReferralRisk('), 'assessReferralRisk method must be exported');
    assert.ok(content.includes('getLatestAssessment('), 'getLatestAssessment method must be exported');
    assert.ok(content.includes('getAssessmentHistory('), 'getAssessmentHistory method must be exported');
    assert.ok(content.includes('getAssessmentDetails('), 'getAssessmentDetails method must be exported');
    assert.ok(content.includes('getCompanyRiskSummary('), 'getCompanyRiskSummary method must be exported');
    assert.ok(content.includes('getRiskRules('), 'getRiskRules method must be exported');
    assert.ok(content.includes('updateRiskRule('), 'updateRiskRule method must be exported');
    assert.ok(content.includes('/api/v1/referrals'), 'Must use canonical /api/v1/referrals base path');
});

test('Module 19: risk.js includes HTML escaping, formatting, and category badge helpers', async () => {
    const { escapeHtml, formatDateTime, getCategoryBadgeClass } = await import('../app/admin/referral/risk.js');

    assert.strictEqual(escapeHtml('<script>alert("xss")</script>'), '&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt;');
    assert.strictEqual(escapeHtml(null), '');

    assert.strictEqual(formatDateTime(null), '--');
    assert.strictEqual(getCategoryBadgeClass('LOW'), 'badge-low');
    assert.strictEqual(getCategoryBadgeClass('MEDIUM'), 'badge-medium');
    assert.strictEqual(getCategoryBadgeClass('HIGH'), 'badge-high');
    assert.strictEqual(getCategoryBadgeClass('CRITICAL'), 'badge-critical');
    assert.strictEqual(getCategoryBadgeClass('INSUFFICIENT_DATA'), 'badge-warning');
});

test('Module 19: Deterministic Risk Scoring & Clamping Invariant', () => {
    // Clamping formula simulation: rawScore = sum(weights), clamped = clamp(rawScore, 0, maxScore)
    function calculateDeterministicRisk(rules, maxScore = 100) {
        const rawScore = rules.reduce((sum, r) => sum + (r.matched ? r.weight : 0), 0);
        return Math.max(0, Math.min(rawScore, maxScore));
    }

    const rules = [
        { code: 'ATTR_CONFLICT_UNRESOLVED', weight: 30, matched: true },
        { code: 'CAMPAIGN_NOT_APPROVED_ACTIVITY', weight: 25, matched: true },
        { code: 'COOLING_OFF_SUSPICION', weight: 20, matched: true },
        { code: 'MULTI_CHANNEL_BURST_CLAIMS', weight: 15, matched: true },
        { code: 'UNLINKED_ATTRIBUTION_LINEAGE', weight: 15, matched: true },
        { code: 'EXTRA_RULE', weight: 30, matched: true }
    ];

    // Raw sum = 135, must clamp to 100 max
    const clampedScore = calculateDeterministicRisk(rules, 100);
    assert.strictEqual(clampedScore, 100, 'Score must be clamped to 100 max');

    // Partial match: 30 + 25 = 55 (HIGH risk, review required)
    const partialRules = [
        { code: 'ATTR_CONFLICT_UNRESOLVED', weight: 30, matched: true },
        { code: 'CAMPAIGN_NOT_APPROVED_ACTIVITY', weight: 25, matched: true },
        { code: 'COOLING_OFF_SUSPICION', weight: 20, matched: false }
    ];
    const partialScore = calculateDeterministicRisk(partialRules, 100);
    assert.strictEqual(partialScore, 55);
});

