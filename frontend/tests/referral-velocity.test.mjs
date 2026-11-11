import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 23: velocity.html contains all required UI elements, badges, KPIs, and simulator', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/velocity.html');
    assert.ok(fs.existsSync(htmlPath), 'velocity.html must exist');
    const html = fs.readFileSync(htmlPath, 'utf8');

    // Header & Badges
    assert.ok(html.includes('Referral Velocity Limiting &amp; Automated Abuse Prevention') || html.includes('Referral Velocity Limiting & Automated Abuse Prevention'), 'Header title should be present');
    assert.ok(html.includes('Module 23 of 89'), 'Module 23 badge should be present');

    // KPIs
    assert.ok(html.includes('id="kpiTotalEvents"'), 'kpiTotalEvents should be present');
    assert.ok(html.includes('id="kpiThrottled"'), 'kpiThrottled should be present');
    assert.ok(html.includes('id="kpiBlocked"'), 'kpiBlocked should be present');
    assert.ok(html.includes('id="kpiRiskReferred"'), 'kpiRiskReferred should be present');
    assert.ok(html.includes('id="kpiActiveEnforcements"'), 'kpiActiveEnforcements should be present');

    // Simulator
    assert.ok(html.includes('id="simulatorForm"'), 'simulatorForm should be present');
    assert.ok(html.includes('id="simActivityType"'), 'simActivityType should be present');
    assert.ok(html.includes('id="simActorId"'), 'simActorId should be present');
    assert.ok(html.includes('id="btnSimulate"'), 'btnSimulate should be present');
    assert.ok(html.includes('id="simResult"'), 'simResult should be present');

    // Policies
    assert.ok(html.includes('id="policiesTable"'), 'policiesTable should be present');
    assert.ok(html.includes('id="policiesTableBody"'), 'policiesTableBody should be present');
    assert.ok(html.includes('id="btnOpenNewPolicyModal"'), 'btnOpenNewPolicyModal should be present');
    assert.ok(html.includes('id="policyModal"'), 'policyModal should be present');
    assert.ok(html.includes('id="policyForm"'), 'policyForm should be present');

    // Enforcements
    assert.ok(html.includes('id="enforcementsTable"'), 'enforcementsTable should be present');
    assert.ok(html.includes('id="enforcementsTableBody"'), 'enforcementsTableBody should be present');
    assert.ok(html.includes('id="releaseModal"'), 'releaseModal should be present');
    assert.ok(html.includes('id="releaseForm"'), 'releaseForm should be present');

    // Events
    assert.ok(html.includes('id="eventsTable"'), 'eventsTable should be present');
    assert.ok(html.includes('id="eventsTableBody"'), 'eventsTableBody should be present');
    assert.ok(html.includes('id="filterActivity"'), 'filterActivity should be present');
    assert.ok(html.includes('id="filterAction"'), 'filterAction should be present');
});

test('Module 23: velocity.api.js exports all required client methods', async () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/velocity.api.js');
    assert.ok(fs.existsSync(apiPath), 'velocity.api.js must exist');

    const content = fs.readFileSync(apiPath, 'utf8');
    assert.ok(content.includes('checkVelocity'), 'API client should export checkVelocity');
    assert.ok(content.includes('getPolicies'), 'API client should export getPolicies');
    assert.ok(content.includes('getPolicyById'), 'API client should export getPolicyById');
    assert.ok(content.includes('createPolicy'), 'API client should export createPolicy');
    assert.ok(content.includes('updatePolicy'), 'API client should export updatePolicy');
    assert.ok(content.includes('togglePolicyStatus'), 'API client should export togglePolicyStatus');
    assert.ok(content.includes('getMetrics'), 'API client should export getMetrics');
    assert.ok(content.includes('getEvents'), 'API client should export getEvents');
    assert.ok(content.includes('getEnforcements'), 'API client should export getEnforcements');
    assert.ok(content.includes('releaseEnforcement'), 'API client should export releaseEnforcement');
});

test('Module 23: velocity.css defines necessary styling classes and responsive design', () => {
    const cssPath = path.join(rootDir, 'frontend/app/admin/referral/velocity.css');
    assert.ok(fs.existsSync(cssPath), 'velocity.css must exist');

    const css = fs.readFileSync(cssPath, 'utf8');
    assert.ok(css.includes('.velocity-container'), 'velocity-container styling must exist');
    assert.ok(css.includes('.kpi-grid'), 'kpi-grid styling must exist');
    assert.ok(css.includes('.data-table'), 'data-table styling must exist');
    assert.ok(css.includes('.modal-overlay'), 'modal-overlay styling must exist');
});

test('Module 23: Subsystem navigation integrates velocity console across sibling consoles', () => {
    const consoles = [
        'frontend/app/admin/referral/email-screening.html',
        'frontend/app/admin/referral/duplicates.html',
        'frontend/app/admin/referral/identity.html',
        'frontend/app/admin/referral/risk.html'
    ];

    for (const consoleFile of consoles) {
        const fullPath = path.join(rootDir, consoleFile);
        if (fs.existsSync(fullPath)) {
            const html = fs.readFileSync(fullPath, 'utf8');
            assert.ok(html.includes('velocity.html'), `${consoleFile} should cross-link to velocity.html`);
        }
    }
});

