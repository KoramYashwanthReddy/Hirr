import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 26: review-queue.html contains all required UI elements, badges, KPIs, drawer, and dual-control banner', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/review-queue.html');
    assert.ok(fs.existsSync(htmlPath), 'review-queue.html must exist');
    const html = fs.readFileSync(htmlPath, 'utf8');

    // Title & Subtitle
    assert.ok(html.includes('Fraud Review Queue &amp; Enforcement Policies') || html.includes('Fraud Review Queue & Enforcement Policies'), 'Header title should be present');
    assert.ok(html.includes('Module 26'), 'Module 26 should be referenced');
    assert.ok(html.includes('Phase 3'), 'Phase 3 should be referenced');

    // Navigation Links to Sibling Consoles
    assert.ok(html.includes('href="fraud-rings.html"'), 'Link to fraud-rings.html should be present');
    assert.ok(html.includes('href="anomaly.html"'), 'Link to anomaly.html should be present');
    assert.ok(html.includes('href="velocity.html"'), 'Link to velocity.html should be present');
    assert.ok(html.includes('href="email-screening.html"'), 'Link to email-screening.html should be present');
    assert.ok(html.includes('href="duplicates.html"'), 'Link to duplicates.html should be present');
    assert.ok(html.includes('href="identity.html"'), 'Link to identity.html should be present');
    assert.ok(html.includes('href="risk.html"'), 'Link to risk.html should be present');
    assert.ok(html.includes('href="campaigns.html"'), 'Link to campaigns.html should be present');

    // KPI Elements
    assert.ok(html.includes('id="kpi-total-cases"'), 'kpi-total-cases element should be present');
    assert.ok(html.includes('id="kpi-open-cases"'), 'kpi-open-cases element should be present');
    assert.ok(html.includes('id="kpi-critical-cases"'), 'kpi-critical-cases element should be present');
    assert.ok(html.includes('id="kpi-pending-enforcements"'), 'kpi-pending-enforcements element should be present');
    assert.ok(html.includes('id="kpi-resolved-cases"'), 'kpi-resolved-cases element should be present');

    // Toolbar & Table
    assert.ok(html.includes('id="input-company-id"'), 'input-company-id should be present');
    assert.ok(html.includes('id="select-status"'), 'select-status should be present');
    assert.ok(html.includes('id="select-priority"'), 'select-priority should be present');
    assert.ok(html.includes('id="btn-apply-filters"'), 'btn-apply-filters should be present');
    assert.ok(html.includes('id="btn-new-case"'), 'btn-new-case should be present');
    assert.ok(html.includes('id="cases-table"'), 'cases-table should be present');
    assert.ok(html.includes('id="cases-tbody"'), 'cases-tbody should be present');

    // Drawer Panel & Sections
    assert.ok(html.includes('id="case-drawer"'), 'case-drawer should be present');
    assert.ok(html.includes('id="drawer-case-ref"'), 'drawer-case-ref should be present');
    assert.ok(html.includes('id="drawer-alerts-list"'), 'drawer-alerts-list should be present');
    assert.ok(html.includes('id="drawer-notes-timeline"'), 'drawer-notes-timeline should be present');
    assert.ok(html.includes('id="form-add-note"'), 'form-add-note should be present');
    assert.ok(html.includes('id="form-record-decision"'), 'form-record-decision should be present');
    assert.ok(html.includes('id="form-propose-enforcement"'), 'form-propose-enforcement should be present');

    // Dual-Control Governance Notice
    assert.ok(html.includes('rq-dual-control-banner'), 'rq-dual-control-banner should be present');
    assert.ok(html.includes('Separation of Duties Enforced'), 'Dual-control notice should be clearly stated');
});

test('Module 26: review-queue.api.js exports all required client methods', () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/review-queue.api.js');
    assert.ok(fs.existsSync(apiPath), 'review-queue.api.js must exist');
    const apiContent = fs.readFileSync(apiPath, 'utf8');

    assert.ok(apiContent.includes('createCase'), 'createCase method should be exported');
    assert.ok(apiContent.includes('getCases'), 'getCases method should be exported');
    assert.ok(apiContent.includes('getCaseDetail'), 'getCaseDetail method should be exported');
    assert.ok(apiContent.includes('assignCase'), 'assignCase method should be exported');
    assert.ok(apiContent.includes('updateCaseStatus'), 'updateCaseStatus method should be exported');
    assert.ok(apiContent.includes('addNote'), 'addNote method should be exported');
    assert.ok(apiContent.includes('recordDecision'), 'recordDecision method should be exported');
    assert.ok(apiContent.includes('proposeEnforcement'), 'proposeEnforcement method should be exported');
    assert.ok(apiContent.includes('approveEnforcement'), 'approveEnforcement method should be exported');
    assert.ok(apiContent.includes('rejectEnforcement'), 'rejectEnforcement method should be exported');
    assert.ok(apiContent.includes('revokeEnforcement'), 'revokeEnforcement method should be exported');
    assert.ok(apiContent.includes('getEnforcementActions'), 'getEnforcementActions method should be exported');
    assert.ok(apiContent.includes('getMetrics'), 'getMetrics method should be exported');
    assert.ok(apiContent.includes('getPolicies'), 'getPolicies method should be exported');
});

test('Module 26: review-queue.css defines necessary styling classes and responsive design', () => {
    const cssPath = path.join(rootDir, 'frontend/app/admin/referral/review-queue.css');
    assert.ok(fs.existsSync(cssPath), 'review-queue.css must exist');
    const cssContent = fs.readFileSync(cssPath, 'utf8');

    assert.ok(cssContent.includes('.rq-container'), 'rq-container class should be defined');
    assert.ok(cssContent.includes('.rq-kpi-card'), 'rq-kpi-card class should be defined');
    assert.ok(cssContent.includes('.rq-badge'), 'rq-badge class should be defined');
    assert.ok(cssContent.includes('.rq-drawer'), 'rq-drawer class should be defined');
    assert.ok(cssContent.includes('.rq-timeline'), 'rq-timeline class should be defined');
    assert.ok(cssContent.includes('.rq-dual-control-banner'), 'rq-dual-control-banner class should be defined');
});

test('Module 26: review-queue.js defines functions and event hooks', () => {
    const jsPath = path.join(rootDir, 'frontend/app/admin/referral/review-queue.js');
    assert.ok(fs.existsSync(jsPath), 'review-queue.js must exist');
    const jsContent = fs.readFileSync(jsPath, 'utf8');

    assert.ok(jsContent.includes('loadMetrics'), 'loadMetrics should be defined');
    assert.ok(jsContent.includes('loadCases'), 'loadCases should be defined');
    assert.ok(jsContent.includes('openCaseDrawer'), 'openCaseDrawer should be defined');
    assert.ok(jsContent.includes('handleAddNote'), 'handleAddNote should be defined');
    assert.ok(jsContent.includes('handleRecordDecision'), 'handleRecordDecision should be defined');
    assert.ok(jsContent.includes('handleProposeEnforcement'), 'handleProposeEnforcement should be defined');
    assert.ok(jsContent.includes('handleApproveEnforcement'), 'handleApproveEnforcement should be defined');
});

