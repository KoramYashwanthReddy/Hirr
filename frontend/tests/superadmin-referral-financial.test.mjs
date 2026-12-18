import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

describe('Module 86: Super Admin Referral Financial & Reconciliation UI Tests', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/superadmin/referrals/financial/index.html');
    const cssPath = path.join(rootDir, 'frontend/app/superadmin/referrals/financial/financial.css');
    const apiPath = path.join(rootDir, 'frontend/app/superadmin/referrals/financial/financial.api.js');
    const jsPath = path.join(rootDir, 'frontend/app/superadmin/referrals/financial/financial.js');
    const sidebarPath = path.join(rootDir, 'frontend/app/superadmin/components/sidebar/sidebar.js');

    test('All required Module 86 frontend files must exist on disk', () => {
        assert.ok(fs.existsSync(htmlPath), 'index.html must exist');
        assert.ok(fs.existsSync(cssPath), 'financial.css must exist');
        assert.ok(fs.existsSync(apiPath), 'financial.api.js must exist');
        assert.ok(fs.existsSync(jsPath), 'financial.js must exist');
        assert.ok(fs.existsSync(sidebarPath), 'sidebar.js must exist');
    });

    test('HTML: Auth defense token validation script in <head>', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('/app/superadmin/components/session-bootstrap.js'), 'Must include shared session-bootstrap.js auth defense');
        const bootstrapJs = fs.readFileSync(path.join(process.cwd(), 'frontend/app/superadmin/components/session-bootstrap.js'), 'utf8');
        assert.ok(bootstrapJs.includes("window.location.replace('/auth/login/')"), 'Must redirect unauthenticated callers');
    });

    test('HTML: Non-Monetary Legal Accounting Notice Banner exists', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('class="sa-legal-notice-banner"'), 'Must have legal accounting notice banner');
        assert.ok(html.includes('Non-Monetary Legal Characterization'), 'Must state legal characterization');
        assert.ok(html.includes('Hirr Credits (HC) are internal platform utility points'), 'Must state utility points');
    });

    test('HTML: KPI Metric elements exist for platform overview and cash deposits', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="kpi-total-issued"'), 'Must have total issued KPI');
        assert.ok(html.includes('id="kpi-total-consumed"'), 'Must have total consumed KPI');
        assert.ok(html.includes('id="kpi-available-balance"'), 'Must have available balance KPI');
        assert.ok(html.includes('id="kpi-reserved-balance"'), 'Must have reserved balance KPI');
        assert.ok(html.includes('id="kpi-pending-obligations"'), 'Must have pending obligations KPI');
        assert.ok(html.includes('id="kpi-issued-exposure"'), 'Must have issued exposure KPI');
        assert.ok(html.includes('id="kpi-monetary-funding"'), 'Must have monetary funding KPI');
        assert.ok(html.includes('id="kpi-monetary-currency"'), 'Must have monetary currency KPI');
    });

    test('HTML: Exposure Breakdown & Reconciliation elements exist', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="exp-promised-pending"'), 'Must have promised pending');
        assert.ok(html.includes('id="exp-issued-available"'), 'Must have issued available');
        assert.ok(html.includes('id="exp-issued-reserved"'), 'Must have issued reserved');
        assert.ok(html.includes('id="exp-total-issued"'), 'Must have total issued exposure');
        assert.ok(html.includes('id="recon-status-badge"'), 'Must have reconciliation status badge');
        assert.ok(html.includes('id="recon-open-findings"'), 'Must have open findings stat');
        assert.ok(html.includes('id="recon-total-delta"'), 'Must have unreconciled delta stat');
        assert.ok(html.includes('id="btn-trigger-recon"'), 'Must have run reconciliation trigger button');
    });

    test('HTML: Cross-Tenant & Campaign Budget table structures exist', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="tenants-table"'), 'Must have tenants table');
        assert.ok(html.includes('id="tenants-table-body"'), 'Must have tenants table body');
        assert.ok(html.includes('id="campaigns-table"'), 'Must have campaigns table');
        assert.ok(html.includes('id="campaigns-table-body"'), 'Must have campaigns table body');
        assert.ok(html.includes('id="modal-drilldown"'), 'Must have ledger drilldown modal');
    });

    test('Sidebar: Navigation item exists and is active for financial dashboard route', () => {
        const sidebar = fs.readFileSync(sidebarPath, 'utf8');
        assert.ok(sidebar.includes('nav-referral-financial'), 'Must have nav-referral-financial element ID');
        assert.ok(sidebar.includes('/app/superadmin/referrals/financial/'), 'Must link to /app/superadmin/referrals/financial/');
        assert.ok(sidebar.includes('isFinancialDashboard'), 'Must declare isFinancialDashboard route matcher');
    });

    test('API Client: Exports methods and calls /api/v1/superadmin/referrals/financial endpoints', () => {
        const apiContent = fs.readFileSync(apiPath, 'utf8');
        assert.ok(apiContent.includes('/api/v1/superadmin/referrals/financial'), 'Must use canonical v1 endpoint');
        assert.ok(apiContent.includes('/api/superadmin/referrals/financial'), 'Must support fallback endpoint');
        assert.ok(apiContent.includes('getOverview'), 'Must have getOverview');
        assert.ok(apiContent.includes('getExposureBreakdown'), 'Must have getExposureBreakdown');
        assert.ok(apiContent.includes('getTenants'), 'Must have getTenants');
        assert.ok(apiContent.includes('getTenantDetail'), 'Must have getTenantDetail');
        assert.ok(apiContent.includes('getCampaigns'), 'Must have getCampaigns');
        assert.ok(apiContent.includes('getReconciliationSummary'), 'Must have getReconciliationSummary');
        assert.ok(apiContent.includes('getReconciliationFindings'), 'Must have getReconciliationFindings');
        assert.ok(apiContent.includes('executeReadOnlyReconciliation'), 'Must have executeReadOnlyReconciliation');
        assert.ok(apiContent.includes('getTransactionDrilldown'), 'Must have getTransactionDrilldown');
    });

    test('JS: Enforces XSS protection and exposes FinancialDashboard controller', () => {
        const jsContent = fs.readFileSync(jsPath, 'utf8');
        assert.ok(jsContent.includes('function escapeHtml'), 'Must define HTML escaping function');
        assert.ok(jsContent.includes('window.FinancialDashboard'), 'Must expose FinancialDashboard object');
        assert.ok(jsContent.includes('openDrilldown'), 'Must provide openDrilldown action');
        assert.ok(jsContent.includes('executeReconciliation'), 'Must provide executeReconciliation');
    });
});

