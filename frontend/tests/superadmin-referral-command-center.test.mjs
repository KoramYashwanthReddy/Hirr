import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

describe('Module 82 — Hirr Super Admin Referral Command Center UI & API Tests', () => {

    describe('1. HTML Markup & Super Admin Layout', () => {
        const htmlPath = path.resolve(__dirname, '../app/superadmin/referrals/index.html');
        const html = fs.readFileSync(htmlPath, 'utf-8');

        it('includes auth defense script redirecting to /auth/login/', () => {
            assert.ok(html.includes('/app/superadmin/components/session-bootstrap.js'), 'Must include shared session-bootstrap.js auth defense');
            const bootstrapJs = fs.readFileSync(path.resolve(__dirname, '../app/superadmin/components/session-bootstrap.js'), 'utf-8');
            assert.ok(bootstrapJs.includes('/auth/login/'), 'Must redirect unauthenticated visitors to login');
        });

        it('includes page title and header metadata', () => {
            assert.ok(html.includes('Referral Command Center'), 'Must include Referral Command Center in title/header');
            assert.ok(html.includes('id="platform-health-pill"'), 'Must include platform health status indicator');
        });

        it('includes time-window presets and refresh control', () => {
            assert.ok(html.includes('data-preset="7d"'), 'Must include 7-day preset');
            assert.ok(html.includes('data-preset="30d"'), 'Must include 30-day preset');
            assert.ok(html.includes('data-preset="90d"'), 'Must include 90-day preset');
            assert.ok(html.includes('data-preset="all"'), 'Must include All-time preset');
            assert.ok(html.includes('id="btn-refresh-dashboard"'), 'Must include refresh button');
        });

        it('includes core platform KPI metric containers', () => {
            assert.ok(html.includes('id="kpi-total-referrals"'), 'Must include total referrals KPI');
            assert.ok(html.includes('id="kpi-period-referrals"'), 'Must include period referrals KPI');
            assert.ok(html.includes('id="kpi-active-pipeline"'), 'Must include active pipeline KPI');
            assert.ok(html.includes('id="kpi-conversion-rate"'), 'Must include conversion rate');
            assert.ok(html.includes('id="kpi-credits-issued"'), 'Must include total Hirr Credits issued KPI');
            assert.ok(html.includes('id="kpi-active-campaigns"'), 'Must include active campaigns KPI');
            assert.ok(html.includes('id="kpi-hired-count"'), 'Must include hired candidates KPI');
        });

        it('includes trend chart canvas', () => {
            assert.ok(html.includes('id="referral-trends-chart"'), 'Must include trends canvas');
            assert.ok(html.includes('chart.js'), 'Must include Chart.js library');
        });

        it('includes authoritative double-entry credit ledger oversight card', () => {
            assert.ok(html.includes('id="ledger-total-issued"'), 'Must include total issued credits metric');
            assert.ok(html.includes('id="ledger-period-issued"'), 'Must include period issued credits metric');
            assert.ok(html.includes('id="ledger-matured"'), 'Must include matured credits metric');
            assert.ok(html.includes('id="ledger-reserved"'), 'Must include reserved credits metric');
            assert.ok(html.includes('id="ledger-consumed"'), 'Must include consumed credits metric');
            assert.ok(html.includes('id="ledger-expired"'), 'Must include expired credits metric');
            assert.ok(html.includes('id="ledger-reversed"'), 'Must include reversed credits metric');
        });

        it('includes operational exceptions & integrity console', () => {
            assert.ok(html.includes('id="box-quarantines"'), 'Must include quarantines exception container');
            assert.ok(html.includes('id="box-conflicts"'), 'Must include conflicts exception container');
            assert.ok(html.includes('id="box-recovery"'), 'Must include recovery cases exception container');
            assert.ok(html.includes('id="exceptions-table-body"'), 'Must include exceptions table body');
        });

        it('includes pipeline outcomes and reward eligibility cards', () => {
            assert.ok(html.includes('id="pipe-in-progress"'), 'Must include in-progress pipeline metric');
            assert.ok(html.includes('id="pipe-qualified"'), 'Must include qualified metric');
            assert.ok(html.includes('id="pipe-hired"'), 'Must include hired metric');
            assert.ok(html.includes('id="pipe-terminal"'), 'Must include terminal metric');
            assert.ok(html.includes('id="reward-eligible"'), 'Must include eligible rewards metric');
            assert.ok(html.includes('id="reward-settled"'), 'Must include settled rewards metric');
            assert.ok(html.includes('id="reward-pending"'), 'Must include pending rewards metric');
            assert.ok(html.includes('id="reward-forfeited"'), 'Must include forfeited rewards metric');
        });

        it('includes administrative quick links container', () => {
            assert.ok(html.includes('id="quick-links-container"'), 'Must include quick links container');
        });
    });

    describe('2. Super Admin Sidebar Navigation Integration', () => {
        const sidebarPath = path.resolve(__dirname, '../app/superadmin/components/sidebar/sidebar.js');
        const sidebarJs = fs.readFileSync(sidebarPath, 'utf-8');

        it('includes nav-referral-command-center under PLATFORM OPERATIONS', () => {
            assert.ok(sidebarJs.includes('nav-referral-command-center'), 'Must define nav-referral-command-center id');
            assert.ok(sidebarJs.includes('/app/superadmin/referrals/'), 'Must navigate to /app/superadmin/referrals/');
            assert.ok(sidebarJs.includes('Referral Command Center'), 'Must display Referral Command Center label');
        });

        it('detects referral command center active route state', () => {
            assert.ok(sidebarJs.includes('isReferralCommandCenter'), 'Must check active path for referral command center');
        });
    });

    describe('3. Command Center CSS Stylesheet', () => {
        const cssPath = path.resolve(__dirname, '../app/superadmin/referrals/referral-command-center.css');
        const css = fs.readFileSync(cssPath, 'utf-8');

        it('defines responsive grid and cards', () => {
            assert.ok(css.includes('.sa-kpi-grid'), 'Must define KPI grid');
            assert.ok(css.includes('.sa-dashboard-grid'), 'Must define dashboard main grid');
            assert.ok(css.includes('.sa-ledger-grid'), 'Must define ledger grid');
        });

        it('defines health status pills (healthy, degraded, attention_required)', () => {
            assert.ok(css.includes('.sa-health-pill.healthy'), 'Must define healthy pill');
            assert.ok(css.includes('.sa-health-pill.degraded'), 'Must define degraded pill');
            assert.ok(css.includes('.sa-health-pill.attention_required'), 'Must define attention_required pill');
        });

        it('defines loading spinner animation', () => {
            assert.ok(css.includes('.sa-spinner'), 'Must define spinner');
            assert.ok(css.includes('@keyframes sa-spin'), 'Must define spin keyframes');
        });
    });

    describe('4. API Client Layer Verification', () => {
        const apiPath = path.resolve(__dirname, '../app/superadmin/referrals/referral-command-center.api.js');
        const apiJs = fs.readFileSync(apiPath, 'utf-8');

        it('targets the canonical Super Admin Command Center REST endpoints', () => {
            assert.ok(apiJs.includes('/api/v1/superadmin/referrals/command-center'), 'Must call /api/v1/superadmin/referrals/command-center');
            assert.ok(apiJs.includes('/overview'), 'Must have overview endpoint call');
            assert.ok(apiJs.includes('/trends'), 'Must have trends endpoint call');
            assert.ok(apiJs.includes('/lifecycle-breakdown'), 'Must have lifecycle-breakdown endpoint call');
            assert.ok(apiJs.includes('/campaigns-summary'), 'Must have campaigns-summary endpoint call');
            assert.ok(apiJs.includes('/ledger-summary'), 'Must have ledger-summary endpoint call');
            assert.ok(apiJs.includes('/operational-exceptions'), 'Must have operational-exceptions endpoint call');
        });

        it('implements authenticated Bearer token resolution and 401 handling', () => {
            assert.ok(apiJs.includes('Bearer'), 'Must attach Bearer authorization header');
            assert.ok(apiJs.includes('res.status === 401'), 'Must intercept 401 Unauthorized');
            assert.ok(apiJs.includes('/auth/login/'), 'Must redirect to login on 401');
        });
    });

    describe('5. Data Minimization, Non-Monetary Credits & Financial Safety', () => {
        const htmlPath = path.resolve(__dirname, '../app/superadmin/referrals/index.html');
        const scriptPath = path.resolve(__dirname, '../app/superadmin/referrals/referral-command-center.js');
        const html = fs.readFileSync(htmlPath, 'utf-8');
        const script = fs.readFileSync(scriptPath, 'utf-8');

        it('strictly formats rewards and balances in Hirr Credits (HC)', () => {
            assert.ok(html.includes('HC'), 'HTML must present credit units as HC');
            assert.ok(script.includes("'HC'"), 'Script must use HC as credit unit');
        });

        it('does not expose candidate personal identifiable information (PII)', () => {
            assert.ok(!html.includes('candidate-email'), 'Must not expose candidate email input/table cell');
            assert.ok(!html.includes('candidate-phone'), 'Must not expose candidate phone number');
            assert.ok(!html.includes('interview-feedback'), 'Must not expose candidate interview feedback');
        });

        it('enforces read-only behavior with zero financial mutation buttons', () => {
            assert.ok(!html.includes('btn-issue-credit'), 'Must not contain manual credit issuance button');
            assert.ok(!html.includes('btn-reverse-redemption'), 'Must not contain redemption reversal button');
            assert.ok(!html.includes('btn-override-balance'), 'Must not contain balance override button');
        });
    });
});

