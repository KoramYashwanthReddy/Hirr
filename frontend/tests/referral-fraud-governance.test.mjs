import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 27: governance.html contains all required tabs, badges, KPIs, drawer, modals, and sample-size warning guardrail', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/governance.html');
    assert.ok(fs.existsSync(htmlPath), 'governance.html must exist');
    const html = fs.readFileSync(htmlPath, 'utf8');

    // Title & Subtitle
    assert.ok(html.includes('Fraud Rule Governance') || html.includes('Fraud Rule Versioning'), 'Header title should be present');
    assert.ok(html.includes('Module 27'), 'Module 27 should be referenced');
    assert.ok(html.includes('Phase 3'), 'Phase 3 should be referenced');

    // Navigation Links to Sibling Consoles
    assert.ok(html.includes('href="fraud-rings.html"'), 'Link to fraud-rings.html should be present');
    assert.ok(html.includes('href="anomaly.html"'), 'Link to anomaly.html should be present');
    assert.ok(html.includes('href="velocity.html"'), 'Link to velocity.html should be present');
    assert.ok(html.includes('href="email-screening.html"'), 'Link to email-screening.html should be present');
    assert.ok(html.includes('href="duplicates.html"'), 'Link to duplicates.html should be present');
    assert.ok(html.includes('href="identity.html"'), 'Link to identity.html should be present');
    assert.ok(html.includes('href="risk.html"'), 'Link to risk.html should be present');
    assert.ok(html.includes('href="review-queue.html"'), 'Link to review-queue.html should be present');
    assert.ok(html.includes('href="campaigns.html"'), 'Link to campaigns.html should be present');

    // KPI Elements
    assert.ok(html.includes('id="kpi-total-rules"'), 'kpi-total-rules element should be present');
    assert.ok(html.includes('id="kpi-active-rules"'), 'kpi-active-rules element should be present');
    assert.ok(html.includes('id="kpi-draft-versions"'), 'kpi-draft-versions element should be present');
    assert.ok(html.includes('id="kpi-pending-approvals"'), 'kpi-pending-approvals element should be present');

    // Tabs
    assert.ok(html.includes('data-tab="tab-rules"'), 'tab-rules should be present');
    assert.ok(html.includes('data-tab="tab-effectiveness"'), 'tab-effectiveness should be present');
    assert.ok(html.includes('data-tab="tab-calibration"'), 'tab-calibration should be present');
    assert.ok(html.includes('data-tab="tab-monitoring"'), 'tab-monitoring should be present');

    // Table & Filters
    assert.ok(html.includes('id="select-category"') || html.includes('id="filter-category"'), 'Category select filter should be present');
    assert.ok(html.includes('id="select-status"') || html.includes('id="filter-status"'), 'Status select filter should be present');
    assert.ok(html.includes('id="rules-tbody"') || html.includes('id="tbody-rules"'), 'Rules table body should be present');

    // Drawer Panel & Sections
    assert.ok(html.includes('id="rule-drawer"'), 'rule-drawer should be present');
    assert.ok(html.includes('id="drawer-rule-code"'), 'drawer-rule-code should be present');
    assert.ok(html.includes('id="drawer-versions-list"'), 'drawer-versions-list should be present');
    assert.ok(html.includes('id="drawer-activations-list"'), 'drawer-activations-list should be present');

    // Modals
    assert.ok(html.includes('id="modal-create-rule"'), 'modal-create-rule should be present');
    assert.ok(html.includes('id="modal-draft-version"') || html.includes('id="modal-new-version"'), 'Draft version modal should be present');
    assert.ok(html.includes('id="modal-validate"') || html.includes('id="modal-validate-version"'), 'Validate modal should be present');
    assert.ok(html.includes('id="modal-rollback"'), 'modal-rollback should be present');

    // Calibration & Effectiveness Containers
    assert.ok(html.includes('id="form-calibrate"'), 'form-calibrate should be present');
    assert.ok(html.includes('id="calibration-results"') || html.includes('id="calibration-result-card"'), 'calibration results container should be present');
    assert.ok(html.includes('id="effectiveness-container"') || html.includes('id="tab-effectiveness"'), 'effectiveness container should be present');
    assert.ok(html.includes('id="monitoring-tbody"') || html.includes('id="tbody-monitoring-events"'), 'monitoring tbody should be present');

    // Quality Guardrail
    assert.ok(html.includes('Quality Guardrail &amp; Dual-Control') || html.includes('Quality Guardrail & Dual-Control'), 'Quality guardrail banner should be present');
});

test('Module 27: governance.api.js exports all required client methods', () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/governance.api.js');
    assert.ok(fs.existsSync(apiPath), 'governance.api.js must exist');
    const apiContent = fs.readFileSync(apiPath, 'utf8');

    assert.ok(apiContent.includes('createRule'), 'createRule method should be exported');
    assert.ok(apiContent.includes('listRules'), 'listRules method should be exported');
    assert.ok(apiContent.includes('getRuleByCode'), 'getRuleByCode method should be exported');
    assert.ok(apiContent.includes('createDraftVersion'), 'createDraftVersion method should be exported');
    assert.ok(apiContent.includes('compareVersions'), 'compareVersions method should be exported');
    assert.ok(apiContent.includes('validateVersion'), 'validateVersion method should be exported');
    assert.ok(apiContent.includes('submitForReview'), 'submitForReview method should be exported');
    assert.ok(apiContent.includes('approveVersion'), 'approveVersion method should be exported');
    assert.ok(apiContent.includes('activateVersion'), 'activateVersion method should be exported');
    assert.ok(apiContent.includes('rollbackRule'), 'rollbackRule method should be exported');
    assert.ok(apiContent.includes('runCalibration'), 'runCalibration method should be exported');
    assert.ok(apiContent.includes('getEffectiveness'), 'getEffectiveness method should be exported');
    assert.ok(apiContent.includes('listMonitoringEvents'), 'listMonitoringEvents method should be exported');
    assert.ok(apiContent.includes('getMetrics'), 'getMetrics method should be exported');
});

test('Module 27: governance.css defines necessary styling classes and responsive design', () => {
    const cssPath = path.join(rootDir, 'frontend/app/admin/referral/governance.css');
    assert.ok(fs.existsSync(cssPath), 'governance.css must exist');
    const cssContent = fs.readFileSync(cssPath, 'utf8');

    assert.ok(cssContent.includes('.gov-container'), 'gov-container class should be defined');
    assert.ok(cssContent.includes('.gov-kpi-card'), 'gov-kpi-card class should be defined');
    assert.ok(cssContent.includes('.gov-tab'), 'gov-tab class should be defined');
    assert.ok(cssContent.includes('.gov-drawer'), 'gov-drawer class should be defined');
    assert.ok(cssContent.includes('.gov-badge'), 'gov-badge class should be defined');
    assert.ok(cssContent.includes('.gov-code-box'), 'gov-code-box class should be defined');
    assert.ok(cssContent.includes('.gov-notice-banner'), 'gov-notice-banner class should be defined');
});

test('Module 27: governance.js defines functions and event hooks', () => {
    const jsPath = path.join(rootDir, 'frontend/app/admin/referral/governance.js');
    assert.ok(fs.existsSync(jsPath), 'governance.js must exist');
    const jsContent = fs.readFileSync(jsPath, 'utf8');

    assert.ok(jsContent.includes('loadMetrics'), 'loadMetrics should be defined');
    assert.ok(jsContent.includes('loadRules'), 'loadRules should be defined');
    assert.ok(jsContent.includes('openRuleDrawer'), 'openRuleDrawer should be defined');
    assert.ok(jsContent.includes('switchTab'), 'switchTab should be defined');
    assert.ok(jsContent.includes('handleCreateRule'), 'handleCreateRule should be defined');
    assert.ok(jsContent.includes('handleCreateNewVersion'), 'handleCreateNewVersion should be defined');
    assert.ok(jsContent.includes('handleApproveVersion'), 'handleApproveVersion should be defined');
    assert.ok(jsContent.includes('handleActivateVersion'), 'handleActivateVersion should be defined');
    assert.ok(jsContent.includes('handleRunValidation'), 'handleRunValidation should be defined');
    assert.ok(jsContent.includes('handleRollback'), 'handleRollback should be defined');
    assert.ok(jsContent.includes('handleCalibrateThreshold'), 'handleCalibrateThreshold should be defined');
    assert.ok(jsContent.includes('loadEffectiveness'), 'loadEffectiveness should be defined');
    assert.ok(jsContent.includes('loadMonitoringEvents'), 'loadMonitoringEvents should be defined');
});
