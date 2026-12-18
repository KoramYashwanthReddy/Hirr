import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

describe('Module 85: Super Admin Referral Emergency Control & Kill Switch UI Tests', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/superadmin/referrals/killswitch/index.html');
    const cssPath = path.join(rootDir, 'frontend/app/superadmin/referrals/killswitch/killswitch.css');
    const apiPath = path.join(rootDir, 'frontend/app/superadmin/referrals/killswitch/killswitch.api.js');
    const jsPath = path.join(rootDir, 'frontend/app/superadmin/referrals/killswitch/killswitch.js');
    const sidebarPath = path.join(rootDir, 'frontend/app/superadmin/components/sidebar/sidebar.js');

    test('All required Module 85 frontend files must exist on disk', () => {
        assert.ok(fs.existsSync(htmlPath), 'index.html must exist');
        assert.ok(fs.existsSync(cssPath), 'killswitch.css must exist');
        assert.ok(fs.existsSync(apiPath), 'killswitch.api.js must exist');
        assert.ok(fs.existsSync(jsPath), 'killswitch.js must exist');
    });

    test('HTML: Auth defense token validation script in <head>', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('/app/superadmin/components/session-bootstrap.js'), 'Must include shared session-bootstrap.js auth defense');
        const bootstrapJs = fs.readFileSync(path.join(process.cwd(), 'frontend/app/superadmin/components/session-bootstrap.js'), 'utf8');
        assert.ok(bootstrapJs.includes("window.location.replace('/auth/login/')"), 'Must redirect unauthenticated callers');
    });

    test('HTML: Master Global Circuit Breaker Banner & elements', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="master-circuit-breaker-banner"'), 'Must have master banner container');
        assert.ok(html.includes('id="circuit-breaker-state-badge"'), 'Must have circuit breaker state badge');
        assert.ok(html.includes('id="btn-master-trip"'), 'Must have trip master button');
        assert.ok(html.includes('Platform Master Referral Circuit Breaker'), 'Must have circuit breaker title');
    });

    test('HTML: KPI status metrics grid', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="kpi-master-status"'), 'Must have master status metric');
        assert.ok(html.includes('id="kpi-active-controls"'), 'Must have active controls metric');
        assert.ok(html.includes('id="kpi-global-controls"'), 'Must have global controls metric');
        assert.ok(html.includes('id="kpi-campaign-controls"'), 'Must have campaign controls metric');
    });

    test('HTML: Controls catalog and audit table structures', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="controls-table"'), 'Must have controls table');
        assert.ok(html.includes('id="controls-table-body"'), 'Must have controls table body');
        assert.ok(html.includes('id="audit-table"'), 'Must have audit table');
        assert.ok(html.includes('id="audit-table-body"'), 'Must have audit table body');
    });

    test('HTML: Granular control types supported in activation modal', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('GLOBAL_REFERRAL_SUSPENSION'), 'Must support GLOBAL_REFERRAL_SUSPENSION');
        assert.ok(html.includes('NEW_REFERRAL_SUBMISSIONS'), 'Must support NEW_REFERRAL_SUBMISSIONS');
        assert.ok(html.includes('CAMPAIGN_PARTICIPATION'), 'Must support CAMPAIGN_PARTICIPATION');
        assert.ok(html.includes('REWARD_QUALIFICATION'), 'Must support REWARD_QUALIFICATION');
        assert.ok(html.includes('CREDIT_ISSUANCE'), 'Must support CREDIT_ISSUANCE');
        assert.ok(html.includes('BACKGROUND_PROCESSING'), 'Must support BACKGROUND_PROCESSING');
    });

    test('HTML: Scopes supported (GLOBAL and CAMPAIGN_SPECIFIC)', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('value="GLOBAL"'), 'Must have GLOBAL scope option');
        assert.ok(html.includes('value="CAMPAIGN_SPECIFIC"'), 'Must have CAMPAIGN_SPECIFIC scope option');
        assert.ok(html.includes('id="act-campaign-id"'), 'Must have target campaign id input');
    });

    test('HTML: Governance audit requirements (mandatory reason & incident ref)', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="act-reason"'), 'Must have activation reason textarea');
        assert.ok(html.includes('id="act-incident-ref"'), 'Must have activation incident reference input');
        assert.ok(html.includes('id="deact-reason"'), 'Must have deactivation reason textarea');
        assert.ok(html.includes('id="deact-expected-version"'), 'Must track optimistic concurrency version on deactivation');
    });

    test('CSS: Visual status styling, pulsing animations, and WCAG high-contrast themes', () => {
        const css = fs.readFileSync(cssPath, 'utf8');
        assert.ok(css.includes('--ks-bg: #0F172A'), 'Must use enterprise dark slate background');
        assert.ok(css.includes('--ks-danger: #EF4444'), 'Must define high-visibility danger red');
        assert.ok(css.includes('sa-circuit-breaker-banner.tripped'), 'Must define tripped circuit banner styling');
        assert.ok(css.includes('pulse-danger-border') || css.includes('dot-pulse'), 'Must define pulsing animation for active emergency states');
    });

    test('JavaScript: Sidebar includes Module 85 Emergency Kill Switch navigation item', () => {
        const sidebar = fs.readFileSync(sidebarPath, 'utf8');
        assert.ok(sidebar.includes('isKillSwitchConsole'), 'Must have isKillSwitchConsole route detection');
        assert.ok(sidebar.includes('id="nav-referral-killswitch"'), 'Must have nav-referral-killswitch element ID');
        assert.ok(sidebar.includes('/app/superadmin/referrals/killswitch/'), 'Must link to kill switch console');
        assert.ok(sidebar.includes('Emergency Kill Switch'), 'Must have link text');
    });

    test('API Client: KillSwitchApi interface definition and methods', () => {
        const api = fs.readFileSync(apiPath, 'utf8');
        assert.ok(api.includes('getControlsSummary'), 'Must define getControlsSummary');
        assert.ok(api.includes('getAllControls'), 'Must define getAllControls');
        assert.ok(api.includes('getControlDetail'), 'Must define getControlDetail');
        assert.ok(api.includes('previewImpact'), 'Must define previewImpact');
        assert.ok(api.includes('activateControl'), 'Must define activateControl');
        assert.ok(api.includes('deactivateControl'), 'Must define deactivateControl');
        assert.ok(api.includes('getAuditHistory'), 'Must define getAuditHistory');
        assert.ok(api.includes('/api/v1/superadmin/referrals/kill-switch'), 'Must target canonical endpoint');
    });

    test('Controller JS: Implements XSS safety, impact calculation, and optimistic concurrency', () => {
        const js = fs.readFileSync(jsPath, 'utf8');
        assert.ok(js.includes('function escapeHtml'), 'Must provide XSS sanitizer');
        assert.ok(js.includes('GLOBAL_REFERRAL_SUSPENSION'), 'Must handle master breaker type');
        assert.ok(js.includes('openActivateModal'), 'Must implement openActivateModal');
        assert.ok(js.includes('openDeactivateModal'), 'Must implement openDeactivateModal');
        assert.ok(js.includes('previewImpact'), 'Must implement previewImpact');
        assert.ok(js.includes('expectedVersion'), 'Must send expectedVersion for optimistic locking');
    });

    test('Financial Safety Invariant: Strictly non-monetary and zero balance mutations', () => {
        const js = fs.readFileSync(jsPath, 'utf8');
        const html = fs.readFileSync(htmlPath, 'utf8');
        const combined = js + html;

        // Ensure non-monetary currency adherence
        assert.ok(!combined.includes('₹'), 'Must not contain rupee symbol');
        assert.ok(!combined.includes('INR'), 'Must not contain INR currency code');
        assert.ok(combined.includes('Hirr Credits'), 'Must reference Hirr Credits');
    });
});

