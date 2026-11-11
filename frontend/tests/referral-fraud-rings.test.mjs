import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 25: fraud-rings.html contains all required UI elements, badges, KPIs, canvas and modal', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/fraud-rings.html');
    assert.ok(fs.existsSync(htmlPath), 'fraud-rings.html must exist');
    const html = fs.readFileSync(htmlPath, 'utf8');

    // Header & Badges
    assert.ok(html.includes('Coordinated Fraud Ring Detection &amp; Referral Abuse Analysis') || html.includes('Coordinated Fraud Ring Detection & Referral Abuse Analysis'), 'Header title should be present');
    assert.ok(html.includes('Module 25 of 89'), 'Module 25 badge should be present');
    assert.ok(html.includes('Phase 3'), 'Phase 3 badge should be present');

    // KPIs
    assert.ok(html.includes('id="kpiTotalClusters"'), 'kpiTotalClusters should be present');
    assert.ok(html.includes('id="kpiHighCritical"'), 'kpiHighCritical should be present');
    assert.ok(html.includes('id="kpiUnderInvestigation"'), 'kpiUnderInvestigation should be present');
    assert.ok(html.includes('id="kpiTotalRuns"'), 'kpiTotalRuns should be present');

    // Analysis trigger form
    assert.ok(html.includes('id="analysisForm"'), 'analysisForm should be present');
    assert.ok(html.includes('id="anaLookbackDays"'), 'anaLookbackDays should be present');
    assert.ok(html.includes('id="anaMaxDepth"'), 'anaMaxDepth should be present');
    assert.ok(html.includes('id="btnTriggerAnalysis"'), 'btnTriggerAnalysis should be present');

    // Clusters table & filters
    assert.ok(html.includes('id="clustersTable"'), 'clustersTable should be present');
    assert.ok(html.includes('id="clustersTableBody"'), 'clustersTableBody should be present');
    assert.ok(html.includes('id="filterSeverity"'), 'filterSeverity should be present');
    assert.ok(html.includes('id="filterStatus"'), 'filterStatus should be present');
    assert.ok(html.includes('id="filterPattern"'), 'filterPattern should be present');

    // Modal & Canvas
    assert.ok(html.includes('id="clusterModal"'), 'clusterModal should be present');
    assert.ok(html.includes('id="graphCanvas"'), 'graphCanvas should be present');
    assert.ok(html.includes('id="modalMembersTable"'), 'modalMembersTable should be present');
    assert.ok(html.includes('id="modalDetectionReasons"'), 'modalDetectionReasons should be present');
});

test('Module 25: fraud-rings.api.js exports all required client methods', () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/fraud-rings.api.js');
    assert.ok(fs.existsSync(apiPath), 'fraud-rings.api.js must exist');
    const apiContent = fs.readFileSync(apiPath, 'utf8');

    assert.ok(apiContent.includes('triggerAnalysis'), 'triggerAnalysis method should be exported');
    assert.ok(apiContent.includes('getClusters'), 'getClusters method should be exported');
    assert.ok(apiContent.includes('getClusterDetail'), 'getClusterDetail method should be exported');
    assert.ok(apiContent.includes('updateClusterStatus'), 'updateClusterStatus method should be exported');
    assert.ok(apiContent.includes('getAnalysisRuns'), 'getAnalysisRuns method should be exported');
    assert.ok(apiContent.includes('getMetrics'), 'getMetrics method should be exported');
});

test('Module 25: fraud-rings.css defines necessary styling classes and responsive design', () => {
    const cssPath = path.join(rootDir, 'frontend/app/admin/referral/fraud-rings.css');
    assert.ok(fs.existsSync(cssPath), 'fraud-rings.css must exist');
    const css = fs.readFileSync(cssPath, 'utf8');

    assert.ok(css.includes('.fraud-rings-container'), '.fraud-rings-container must be defined');
    assert.ok(css.includes('.kpi-grid'), '.kpi-grid must be defined');
    assert.ok(css.includes('.badge-sev'), '.badge-sev must be defined');
    assert.ok(css.includes('.graph-viewport-card'), '.graph-viewport-card must be defined');
    assert.ok(css.includes('.modal-overlay'), '.modal-overlay must be defined');
});

test('Module 25: Subsystem navigation integrates fraud rings console across sibling consoles', () => {
    const consoles = [
        'frontend/app/admin/referral/anomaly.html',
        'frontend/app/admin/referral/velocity.html',
        'frontend/app/admin/referral/email-screening.html',
        'frontend/app/admin/referral/duplicates.html',
        'frontend/app/admin/referral/identity.html',
        'frontend/app/admin/referral/risk.html'
    ];

    for (const c of consoles) {
        const filePath = path.join(rootDir, c);
        assert.ok(fs.existsSync(filePath), `${c} should exist`);
        const content = fs.readFileSync(filePath, 'utf8');
        assert.ok(content.includes('fraud-rings.html'), `${c} should contain a link to fraud-rings.html`);
    }
});

