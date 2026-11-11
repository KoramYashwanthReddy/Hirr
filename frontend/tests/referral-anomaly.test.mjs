import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 24: anomaly.html contains all required UI elements, badges, KPIs, and simulator', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/anomaly.html');
    assert.ok(fs.existsSync(htmlPath), 'anomaly.html must exist');
    const html = fs.readFileSync(htmlPath, 'utf8');

    // Header & Badges
    assert.ok(html.includes('Device, Network &amp; Behavioral Anomaly Detection') || html.includes('Device, Network & Behavioral Anomaly Detection'), 'Header title should be present');
    assert.ok(html.includes('Module 24 of 89'), 'Module 24 badge should be present');

    // KPIs
    assert.ok(html.includes('id="kpiTotalFindings"'), 'kpiTotalFindings should be present');
    assert.ok(html.includes('id="kpiRecentFindings"'), 'kpiRecentFindings should be present');
    assert.ok(html.includes('id="kpiHighConcern"'), 'kpiHighConcern should be present');
    assert.ok(html.includes('id="kpiTotalObservations"'), 'kpiTotalObservations should be present');

    // Simulator
    assert.ok(html.includes('id="simulatorForm"'), 'simulatorForm should be present');
    assert.ok(html.includes('id="simSubjectId"'), 'simSubjectId should be present');
    assert.ok(html.includes('id="simActivityType"'), 'simActivityType should be present');
    assert.ok(html.includes('id="btnEvaluate"'), 'btnEvaluate should be present');
    assert.ok(html.includes('id="simResult"'), 'simResult should be present');

    // Findings
    assert.ok(html.includes('id="findingsTable"'), 'findingsTable should be present');
    assert.ok(html.includes('id="findingsTableBody"'), 'findingsTableBody should be present');
    assert.ok(html.includes('id="filterCategory"'), 'filterCategory should be present');
    assert.ok(html.includes('id="filterSeverity"'), 'filterSeverity should be present');

    // Rules
    assert.ok(html.includes('id="rulesTable"'), 'rulesTable should be present');
    assert.ok(html.includes('id="rulesTableBody"'), 'rulesTableBody should be present');
    assert.ok(html.includes('id="btnOpenNewRuleModal"'), 'btnOpenNewRuleModal should be present');
    assert.ok(html.includes('id="ruleModal"'), 'ruleModal should be present');

    // Modals & Privacy
    assert.ok(html.includes('id="findingModal"'), 'findingModal should be present');
    assert.ok(html.includes('privacy-banner'), 'privacy-banner should be present');
});

test('Module 24: anomaly.api.js exports all required client methods', () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/anomaly.api.js');
    assert.ok(fs.existsSync(apiPath), 'anomaly.api.js must exist');

    const content = fs.readFileSync(apiPath, 'utf8');
    assert.ok(content.includes('evaluateAnomaly'), 'API client should export evaluateAnomaly');
    assert.ok(content.includes('getRules'), 'API client should export getRules');
    assert.ok(content.includes('getRuleById'), 'API client should export getRuleById');
    assert.ok(content.includes('createRule'), 'API client should export createRule');
    assert.ok(content.includes('updateRule'), 'API client should export updateRule');
    assert.ok(content.includes('toggleRuleStatus'), 'API client should export toggleRuleStatus');
    assert.ok(content.includes('getFindings'), 'API client should export getFindings');
    assert.ok(content.includes('getFindingById'), 'API client should export getFindingById');
    assert.ok(content.includes('markFindingReviewed'), 'API client should export markFindingReviewed');
    assert.ok(content.includes('getObservations'), 'API client should export getObservations');
    assert.ok(content.includes('getMetrics'), 'API client should export getMetrics');
});

test('Module 24: anomaly.css defines necessary styling classes and responsive design', () => {
    const cssPath = path.join(rootDir, 'frontend/app/admin/referral/anomaly.css');
    assert.ok(fs.existsSync(cssPath), 'anomaly.css must exist');

    const css = fs.readFileSync(cssPath, 'utf8');
    assert.ok(css.includes('.anomaly-container'), 'anomaly-container styling must exist');
    assert.ok(css.includes('.kpi-grid'), 'kpi-grid styling must exist');
    assert.ok(css.includes('.data-table'), 'data-table styling must exist');
    assert.ok(css.includes('.privacy-banner'), 'privacy-banner styling must exist');
});

test('Module 24: Subsystem navigation integrates anomaly console across sibling consoles', () => {
    const consoles = [
        'frontend/app/admin/referral/velocity.html',
        'frontend/app/admin/referral/email-screening.html',
        'frontend/app/admin/referral/duplicates.html',
        'frontend/app/admin/referral/identity.html',
        'frontend/app/admin/referral/risk.html'
    ];

    for (const consoleFile of consoles) {
        const fullPath = path.join(rootDir, consoleFile);
        if (fs.existsSync(fullPath)) {
            const html = fs.readFileSync(fullPath, 'utf8');
            assert.ok(html.includes('anomaly.html'), `${consoleFile} should cross-link to anomaly.html`);
        }
    }
});

