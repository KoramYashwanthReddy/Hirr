import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

describe('Module 83 — Hirr Platform Admin Fraud Investigation & Operational Review Console Tests', () => {

    describe('1. HTML Markup & Super Admin Layout', () => {
        const htmlPath = path.resolve(__dirname, '../app/superadmin/referrals/investigations/index.html');
        const html = fs.readFileSync(htmlPath, 'utf-8');

        it('includes auth defense script redirecting to /auth/login/', () => {
            assert.ok(html.includes('/app/superadmin/components/session-bootstrap.js'), 'Must include shared session-bootstrap.js auth defense');
            const bootstrapJs = fs.readFileSync(path.resolve(__dirname, '../app/superadmin/components/session-bootstrap.js'), 'utf-8');
            assert.ok(bootstrapJs.includes('/auth/login/'), 'Must redirect unauthenticated visitors to login');
        });

        it('includes page title and header metadata', () => {
            assert.ok(html.includes('Fraud Investigation & Operational Review Console'), 'Must include Fraud Investigation Console title');
            assert.ok(html.includes('SUPER ADMIN'), 'Must display Super Admin badge');
        });

        it('includes action toolbar with risk sweep, manual creation, and refresh', () => {
            assert.ok(html.includes('id="btn-run-sweep"'), 'Must include Run Risk Sweep button');
            assert.ok(html.includes('id="btn-create-case"'), 'Must include New Case button');
            assert.ok(html.includes('id="btn-refresh-cases"'), 'Must include Refresh button');
        });

        it('includes platform investigation KPI metrics', () => {
            assert.ok(html.includes('id="kpi-open-cases"'), 'Must include open cases KPI');
            assert.ok(html.includes('id="kpi-total-cases"'), 'Must include total cases KPI');
            assert.ok(html.includes('id="kpi-investigating-cases"'), 'Must include under investigation KPI');
            assert.ok(html.includes('id="kpi-pending-decision"'), 'Must include pending decision KPI');
            assert.ok(html.includes('id="kpi-critical-cases"'), 'Must include critical priority KPI');
            assert.ok(html.includes('id="kpi-resolved-cases"'), 'Must include resolved cases KPI');
        });

        it('includes queue table, filtering toolbar, and pagination', () => {
            assert.ok(html.includes('id="filter-query"'), 'Must include query search input');
            assert.ok(html.includes('id="filter-status"'), 'Must include status filter select');
            assert.ok(html.includes('id="filter-priority"'), 'Must include priority filter select');
            assert.ok(html.includes('id="cases-table"'), 'Must include cases table');
            assert.ok(html.includes('id="cases-table-body"'), 'Must include cases table body');
            assert.ok(html.includes('id="btn-prev-page"'), 'Must include previous page button');
            assert.ok(html.includes('id="btn-next-page"'), 'Must include next page button');
        });

        it('includes slide-over evidence dossier drawer and tab structure', () => {
            assert.ok(html.includes('id="case-dossier-drawer"'), 'Must include slide-over drawer');
            assert.ok(html.includes('data-tab="tab-evidence"'), 'Must include Evidence Dossier tab');
            assert.ok(html.includes('data-tab="tab-detail"'), 'Must include Alerts & Detail tab');
            assert.ok(html.includes('data-tab="tab-notes"'), 'Must include Notes & Audit tab');
        });

        it('includes defensible evidence sections with data minimization', () => {
            assert.ok(html.includes('id="dossier-signals-list"'), 'Must include deterministic risk signals list');
            assert.ok(html.includes('id="ev-candidate-name"'), 'Must include masked candidate name');
            assert.ok(html.includes('Candidate Name (Masked)'), 'Must indicate candidate name is masked');
            assert.ok(!html.includes('id="ev-candidate-email"'), 'Candidate email must NOT be present in dossier view (PII minimization)');
            assert.ok(!html.includes('id="ev-candidate-phone"'), 'Candidate phone must NOT be present in dossier view (PII minimization)');
            assert.ok(html.includes('Authoritative Credit Ledger (HC)'), 'Ledger must display credits in HC units');
            assert.ok(html.includes('id="dossier-ledger-list"'), 'Must include ledger transactions container');
            assert.ok(html.includes('id="dossier-conflicts-list"'), 'Must include attribution conflicts container');
            assert.ok(html.includes('id="dossier-quarantine-list"'), 'Must include quarantine defects container');
        });

        it('enforces read-only ledger policy: zero credit issuance or balance mutation controls', () => {
            assert.ok(!html.includes('btn-issue-credits'), 'Must NOT provide credit issuance button in investigation console');
            assert.ok(!html.includes('btn-deduct-balance'), 'Must NOT provide balance deduction button in investigation console');
            assert.ok(!html.includes('btn-mutate-ledger'), 'Must NOT provide ledger mutation button in investigation console');
        });

        it('includes operational review modals', () => {
            assert.ok(html.includes('id="modal-assign"'), 'Must include Assign Reviewer modal');
            assert.ok(html.includes('id="modal-status"'), 'Must include Update Status modal');
            assert.ok(html.includes('id="modal-decision"'), 'Must include Record Decision modal');
            assert.ok(html.includes('id="modal-create"'), 'Must include Create Case modal');
        });
    });

    describe('2. Super Admin Sidebar Navigation Integration', () => {
        const sidebarPath = path.resolve(__dirname, '../app/superadmin/components/sidebar/sidebar.js');
        const sidebarJs = fs.readFileSync(sidebarPath, 'utf-8');

        it('includes Fraud & Risk Queue navigation link under PLATFORM OPERATIONS', () => {
            assert.ok(sidebarJs.includes('nav-referral-investigations'), 'Must define nav-referral-investigations id');
            assert.ok(sidebarJs.includes('/app/superadmin/referrals/investigations/'), 'Must navigate to investigations console');
            assert.ok(sidebarJs.includes('Fraud &amp; Risk Queue'), 'Must display Fraud & Risk Queue label');
        });

        it('detects fraud investigations active route state', () => {
            assert.ok(sidebarJs.includes('isFraudInvestigations'), 'Must check active path for fraud investigations');
        });
    });

    describe('3. Investigation Console CSS Stylesheet', () => {
        const cssPath = path.resolve(__dirname, '../app/superadmin/referrals/investigations/investigations.css');
        const css = fs.readFileSync(cssPath, 'utf-8');

        it('defines accessible WCAG 2.2 AA compliant palette', () => {
            assert.ok(css.includes('--primary-blue: #2563EB'), 'Must define primary blue color variable');
            assert.ok(css.includes(':focus-visible'), 'Must define accessible focus-visible rings');
        });

        it('defines slide-over drawer styles with smooth transition', () => {
            assert.ok(css.includes('.sa-drawer'), 'Must define sa-drawer class');
            assert.ok(css.includes('.sa-drawer-overlay'), 'Must define sa-drawer-overlay class');
            assert.ok(css.includes('right: -720px'), 'Must position drawer off-canvas initially');
            assert.ok(css.includes('right: 0'), 'Must slide in when .open is applied');
        });

        it('defines severity and status badges', () => {
            assert.ok(css.includes('.sa-badge-critical'), 'Must define critical badge class');
            assert.ok(css.includes('.sa-badge-high'), 'Must define high badge class');
            assert.ok(css.includes('.sa-badge-status-investigating'), 'Must define investigating status badge');
            assert.ok(css.includes('.sa-badge-status-resolved'), 'Must define resolved status badge');
            assert.ok(css.includes('.sa-badge-status-dismissed'), 'Must define dismissed status badge');
        });
    });

    describe('4. Investigations API Client', () => {
        const apiPath = path.resolve(__dirname, '../app/superadmin/referrals/investigations/investigations.api.js');
        const apiJs = fs.readFileSync(apiPath, 'utf-8');

        it('defines ReferralInvestigationsApi with all endpoint operations', () => {
            assert.ok(apiJs.includes('getMetrics'), 'Must define getMetrics');
            assert.ok(apiJs.includes('searchCases'), 'Must define searchCases');
            assert.ok(apiJs.includes('getCaseDetail'), 'Must define getCaseDetail');
            assert.ok(apiJs.includes('getCaseEvidence'), 'Must define getCaseEvidence');
            assert.ok(apiJs.includes('createCase'), 'Must define createCase');
            assert.ok(apiJs.includes('triggerRiskSweep'), 'Must define triggerRiskSweep');
            assert.ok(apiJs.includes('assignCase'), 'Must define assignCase');
            assert.ok(apiJs.includes('updateCaseStatus'), 'Must define updateCaseStatus');
            assert.ok(apiJs.includes('addCaseNote'), 'Must define addCaseNote');
            assert.ok(apiJs.includes('recordCaseDecision'), 'Must define recordCaseDecision');
        });

        it('uses secure bearer token header and handles 401 unauthenticated redirect', () => {
            assert.ok(apiJs.includes('Bearer ${token}'), 'Must transmit Bearer token header');
            assert.ok(apiJs.includes("response.status === 401"), 'Must intercept 401 response');
            assert.ok(apiJs.includes("window.location.replace('/auth/login/')"), 'Must redirect expired sessions');
        });
    });

    describe('5. Investigation UI Controller Script', () => {
        const scriptPath = path.resolve(__dirname, '../app/superadmin/referrals/investigations/investigations.js');
        const scriptJs = fs.readFileSync(scriptPath, 'utf-8');

        it('binds sweep, filter, drawer, and modal interactions', () => {
            assert.ok(scriptJs.includes('handleRunSweep'), 'Must bind handleRunSweep');
            assert.ok(scriptJs.includes('openDossier'), 'Must bind openDossier');
            assert.ok(scriptJs.includes('handleConfirmAssign'), 'Must bind handleConfirmAssign');
            assert.ok(scriptJs.includes('handleConfirmStatus'), 'Must bind handleConfirmStatus');
            assert.ok(scriptJs.includes('handleConfirmDecision'), 'Must bind handleConfirmDecision');
            assert.ok(scriptJs.includes('handleAddNote'), 'Must bind handleAddNote');
            assert.ok(scriptJs.includes('handleConfirmCreate'), 'Must bind handleConfirmCreate');
        });

        it('enforces XSS prevention through HTML escaping', () => {
            assert.ok(scriptJs.includes('escapeHtml'), 'Must define and use escapeHtml');
        });

        it('renders HC credit units strictly in ledger transaction tables', () => {
            assert.ok(scriptJs.includes('${escapeHtml(tx.creditQuantity)} HC'), 'Must format ledger quantities in HC');
        });
    });
});

