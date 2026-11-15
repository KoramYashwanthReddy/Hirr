import test, { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '..', '..');

const CANONICAL_SUPPORT_ROLES = [
    { id: 'SUPPORT_AGENT', dir: 'support-agent' },
    { id: 'SUPPORT_TEAM_LEAD', dir: 'support-team-lead' },
    { id: 'SUPPORT_MANAGER', dir: 'support-manager' },
    { id: 'SUPPORT_ADMIN', dir: 'support-admin' },
    { id: 'TECHNICAL_SUPPORT_SPECIALIST', dir: 'technical-support-specialist' },
    { id: 'BILLING_SUPPORT_SPECIALIST', dir: 'billing-support-specialist' },
    { id: 'TRUST_SAFETY_SPECIALIST', dir: 'trust-safety-specialist' },
    { id: 'ESCALATION_MANAGER', dir: 'escalation-manager' },
    { id: 'CUSTOMER_SUCCESS_MANAGER', dir: 'customer-success-manager' },
    { id: 'SUPPORT_QUALITY_AUDITOR', dir: 'support-quality-auditor' }
];

describe('SRUI-26: Complete Support Role Dashboard Design, Widgets & Role-Specific Operational Insights', () => {

    describe('1. Shared Reusable Dashboard Widget Architecture', () => {
        const widgetModulePath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-widgets.js');
        const widgetCssPath = path.join(projectRoot, 'frontend', 'app', 'common', 'support-nav.css');

        it('should verify support-widgets.js exists and exports required widget helpers', () => {
            assert.ok(fs.existsSync(widgetModulePath), 'support-widgets.js module must exist');
            const code = fs.readFileSync(widgetModulePath, 'utf8');

            assert.ok(code.includes('export const WidgetState'), 'Must export WidgetState enum');
            assert.ok(code.includes('export function renderMetricCard'), 'Must export renderMetricCard');
            assert.ok(code.includes('export function renderDistributionWidget'), 'Must export renderDistributionWidget');
            assert.ok(code.includes('export function renderOperationalAlert'), 'Must export renderOperationalAlert');
            assert.ok(code.includes('export function escapeHtml'), 'Must export escapeHtml sanitizer');
            assert.ok(code.includes('export function formatTimestamp'), 'Must export formatTimestamp');
        });

        it('should verify support-widgets.js handles all 5 asynchronous states', () => {
            const code = fs.readFileSync(widgetModulePath, 'utf8');
            assert.ok(code.includes('LOADING'), 'Must handle LOADING state');
            assert.ok(code.includes('SUCCESS'), 'Must handle SUCCESS state');
            assert.ok(code.includes('EMPTY') || code.includes('empty'), 'Must handle EMPTY state');
            assert.ok(code.includes('ERROR'), 'Must handle ERROR state');
            assert.ok(code.includes('UNAVAILABLE'), 'Must handle UNAVAILABLE state');
            assert.ok(code.includes('support-widget-spinner'), 'Must render loading spinner element');
        });

        it('should verify shared CSS styles for cards, spinners, and hover transitions', () => {
            const css = fs.readFileSync(widgetCssPath, 'utf8');
            assert.ok(css.includes('.support-widget-card'), 'Must define .support-widget-card styles');
            assert.ok(css.includes('.support-widget-spinner'), 'Must define spinner CSS animation');
            assert.ok(css.includes('@keyframes spin'), 'Must define spin keyframes');
            assert.ok(css.includes('.support-distribution-row'), 'Must define distribution row hover styles');
        });
    });

    describe('2. Role-Specific Operational Insights & Widget Integration', () => {
        it('should verify SUPPORT_AGENT dashboard integrates reusable widget rendering and real counts', () => {
            const js = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-agent', 'dashboard.js'), 'utf8');
            assert.ok(js.includes('renderMetricCard'), 'Agent dashboard must import and use renderMetricCard');
            assert.ok(js.includes('Assigned To Me'), 'Agent dashboard must render Assigned To Me metric');
            assert.ok(js.includes('Unassigned Pool'), 'Agent dashboard must render Unassigned Pool metric');
            assert.ok(js.includes('Awaiting Customer'), 'Agent dashboard must render Awaiting Customer metric');
        });

        it('should verify TECHNICAL_SUPPORT_SPECIALIST dashboard renders diagnostic defect metrics', () => {
            const js = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'technical-support-specialist', 'dashboard.js'), 'utf8');
            assert.ok(js.includes('renderMetricCard'), 'Tech support dashboard must use renderMetricCard');
            assert.ok(js.includes('Active Tech Cases'), 'Tech support dashboard must render Active Tech Cases metric');
            assert.ok(js.includes('Critical SLA Bugs'), 'Tech support dashboard must render Critical SLA Bugs metric');
        });

        it('should verify BILLING_SUPPORT_SPECIALIST dashboard renders financial dispute metrics', () => {
            const js = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'billing-support-specialist', 'dashboard.js'), 'utf8');
            assert.ok(js.includes('renderMetricCard'), 'Billing support dashboard must use renderMetricCard');
            assert.ok(js.includes('Active Billing Cases'), 'Billing support dashboard must render Active Billing Cases metric');
            assert.ok(js.includes('Urgent Disputes'), 'Billing support dashboard must render Urgent Disputes metric');
        });

        it('should verify TRUST_SAFETY_SPECIALIST dashboard renders confidential abuse metrics', () => {
            const js = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'trust-safety-specialist', 'dashboard.js'), 'utf8');
            assert.ok(js.includes('renderMetricCard'), 'T&S dashboard must use renderMetricCard');
            assert.ok(js.includes('Active T&S Cases'), 'T&S dashboard must render Active T&S Cases metric');
            assert.ok(js.includes('Severe Harm Cases'), 'T&S dashboard must render Severe Harm Cases metric');
        });

        it('should verify ESCALATION_MANAGER dashboard renders critical SLA breach metrics', () => {
            const js = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'escalation-manager', 'dashboard.js'), 'utf8');
            assert.ok(js.includes('renderMetricCard'), 'Escalation dashboard must use renderMetricCard');
            assert.ok(js.includes('Active Escalations'), 'Escalation dashboard must render Active Escalations metric');
            assert.ok(js.includes('Critical SLA Breaches'), 'Escalation dashboard must render Critical SLA Breaches metric');
        });

        it('should verify CUSTOMER_SUCCESS_MANAGER dashboard renders account retention metrics', () => {
            const js = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'customer-success-manager', 'dashboard.js'), 'utf8');
            assert.ok(js.includes('renderMetricCard'), 'CS manager dashboard must use renderMetricCard');
            assert.ok(js.includes('Monitored Accounts'), 'CS manager dashboard must render Monitored Accounts metric');
            assert.ok(js.includes('At-Risk Escalations'), 'CS manager dashboard must render At-Risk Escalations metric');
        });

        it('should verify SUPPORT_QUALITY_AUDITOR dashboard renders audit compliance metrics', () => {
            const js = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'support-quality-auditor', 'dashboard.js'), 'utf8');
            assert.ok(js.includes('renderMetricCard'), 'Auditor dashboard must use renderMetricCard');
            assert.ok(js.includes('Cases Available for Audit'), 'Auditor dashboard must render Cases Available for Audit metric');
            assert.ok(js.includes('Critical Tier Cases'), 'Auditor dashboard must render Critical Tier Cases metric');
        });
    });

    describe('3. Backend Integration & Zero-Mock Enforcement', () => {
        CANONICAL_SUPPORT_ROLES.forEach(({ id, dir }) => {
            it(`should ensure ${id} dashboard connects exclusively to real backend APIs with zero synthetic mocks`, () => {
                const apiPath = path.join(projectRoot, 'frontend', 'app', dir, 'dashboard.api.js');
                const content = fs.readFileSync(apiPath, 'utf8');
                assert.ok(content.includes('fetch('), `${dir} must execute fetch calls`);
                assert.ok(content.includes('/api/v1/support/'), `${dir} must target /api/v1/support/`);
                assert.strictEqual(
                    /return\s*\[\s*\{\s*id:\s*['"](?:TICK|RUN|CASE|TEAM|HOTFIX)/i.test(content),
                    false,
                    `${dir} must not return synthetic mock data arrays`
                );
            });
        });
    });

    describe('4. Performance, State Resiliency & Safe Zero Differentiation', () => {
        it('should differentiate between genuine 0 values and loading/error states in renderMetricCard', async () => {
            const widgets = await import('../../frontend/app/common/support-widgets.js');
            
            // Mock DOM element
            const mockEl = {
                classList: { add: () => {} },
                setAttribute: () => {},
                innerHTML: ''
            };

            // Genuine Zero
            widgets.renderMetricCard(mockEl, { title: 'Open Tickets', value: 0, state: widgets.WidgetState.SUCCESS });
            assert.ok(mockEl.innerHTML.includes('>0<'), 'Genuine 0 must render numeric 0');

            // Loading state
            widgets.renderMetricCard(mockEl, { title: 'Open Tickets', value: 0, state: widgets.WidgetState.LOADING });
            assert.ok(mockEl.innerHTML.includes('Loading...'), 'Loading state must show spinner and loading text');

            // Error state
            widgets.renderMetricCard(mockEl, { title: 'Open Tickets', value: 0, state: widgets.WidgetState.ERROR, errorMessage: 'Timeout' });
            assert.ok(mockEl.innerHTML.includes('Unavailable') && mockEl.innerHTML.includes('Timeout'), 'Error state must display error message');
        });
    });
});

