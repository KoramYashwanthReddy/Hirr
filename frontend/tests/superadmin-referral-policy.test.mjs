import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

describe('Module 84: Super Admin Referral Policy & Governance UI Tests', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/superadmin/referrals/policies/index.html');
    const cssPath = path.join(rootDir, 'frontend/app/superadmin/referrals/policies/policies.css');
    const apiPath = path.join(rootDir, 'frontend/app/superadmin/referrals/policies/policies.api.js');
    const jsPath = path.join(rootDir, 'frontend/app/superadmin/referrals/policies/policies.js');
    const sidebarPath = path.join(rootDir, 'frontend/app/superadmin/components/sidebar/sidebar.js');
    const commandCenterServicePath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/referral/superadmin/service/impl/SuperAdminReferralCommandCenterServiceImpl.java');

    test('All required Module 84 frontend files must exist on disk', () => {
        assert.ok(fs.existsSync(htmlPath), 'index.html must exist');
        assert.ok(fs.existsSync(cssPath), 'policies.css must exist');
        assert.ok(fs.existsSync(apiPath), 'policies.api.js must exist');
        assert.ok(fs.existsSync(jsPath), 'policies.js must exist');
    });

    test('HTML: Auth defense token validation script in <head>', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('/app/superadmin/components/session-bootstrap.js'), 'Must include shared session-bootstrap.js auth defense');
        const bootstrapJs = fs.readFileSync(path.join(process.cwd(), 'frontend/app/superadmin/components/session-bootstrap.js'), 'utf8');
        assert.ok(bootstrapJs.includes("window.location.replace('/auth/login/')"), 'Must redirect unauthenticated callers');
    });

    test('HTML: Super Admin layout structure, header, and action buttons', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('Global Referral Policy &amp; Reward Governance') || html.includes('Global Referral Policy & Reward Governance'), 'Must have page title');
        assert.ok(html.includes('SUPER ADMIN'), 'Must display SUPER ADMIN badge');
        assert.ok(html.includes('btn-create-policy'), 'Must include create policy button');
        assert.ok(html.includes('btn-refresh-policies'), 'Must include refresh button');
    });

    test('HTML: KPI metrics row elements for all policy lifecycle states', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="kpi-total-policies"'), 'Must have total policies metric');
        assert.ok(html.includes('id="kpi-active-policies"'), 'Must have active policies metric');
        assert.ok(html.includes('id="kpi-draft-policies"'), 'Must have draft policies metric');
        assert.ok(html.includes('id="kpi-scheduled-policies"'), 'Must have scheduled policies metric');
        assert.ok(html.includes('id="kpi-retired-policies"'), 'Must have retired policies metric');
    });

    test('HTML: Filter toolbar with search, category, and status filters', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="filter-search"'), 'Must have search input');
        assert.ok(html.includes('id="filter-category"'), 'Must have category dropdown');
        assert.ok(html.includes('ELIGIBILITY_CRITERIA'), 'Must include ELIGIBILITY_CRITERIA option');
        assert.ok(html.includes('REWARD_QUANTITY_CREDITS'), 'Must include REWARD_QUANTITY_CREDITS option');
        assert.ok(html.includes('MATURATION_AND_EXPIRATION'), 'Must include MATURATION_AND_EXPIRATION option');
        assert.ok(html.includes('ATTRIBUTION_RULES'), 'Must include ATTRIBUTION_RULES option');
        assert.ok(html.includes('CAMPAIGN_GOVERNANCE'), 'Must include CAMPAIGN_GOVERNANCE option');
        assert.ok(html.includes('id="filter-status"'), 'Must have status dropdown');
        assert.ok(html.includes('ACTIVE'), 'Must include ACTIVE status option');
        assert.ok(html.includes('DRAFT'), 'Must include DRAFT status option');
        assert.ok(html.includes('SCHEDULED'), 'Must include SCHEDULED status option');
        assert.ok(html.includes('RETIRED'), 'Must include RETIRED status option');
    });

    test('HTML: Accessible policies catalog table and pagination', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="policies-table"'), 'Must have policies table');
        assert.ok(html.includes('id="policies-tbody"'), 'Must have policies tbody');
        assert.ok(html.includes('id="policies-pagination"'), 'Must have pagination container');
        assert.ok(html.includes('id="btn-prev-page"'), 'Must have prev page button');
        assert.ok(html.includes('id="btn-next-page"'), 'Must have next page button');
    });

    test('HTML: Policy Detail and Version History slide-over drawer with 4 tabs', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="policy-drawer"'), 'Must have slide-over drawer');
        assert.ok(html.includes('data-tab="active-config"'), 'Must have active config tab');
        assert.ok(html.includes('data-tab="draft-config"'), 'Must have draft staging tab');
        assert.ok(html.includes('data-tab="version-history"'), 'Must have version history tab');
        assert.ok(html.includes('data-tab="audit-log"'), 'Must have audit trail tab');
        assert.ok(html.includes('id="active-config-content"'), 'Must have active config pane container');
        assert.ok(html.includes('id="draft-config-content"'), 'Must have draft config pane container');
        assert.ok(html.includes('id="version-history-tbody"'), 'Must have version history tbody');
        assert.ok(html.includes('id="audit-log-timeline"'), 'Must have audit log timeline');
    });

    test('HTML: Required Modals for Draft Creation, Edit, Diff, Publish, and Retire', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="create-policy-modal"'), 'Must have create policy modal');
        assert.ok(html.includes('id="edit-draft-modal"'), 'Must have edit draft modal');
        assert.ok(html.includes('id="diff-modal"'), 'Must have diff preview modal');
        assert.ok(html.includes('id="publish-modal"'), 'Must have publish confirmation modal');
        assert.ok(html.includes('id="retire-modal"'), 'Must have retire confirmation modal');
    });

    test('Non-monetary currency enforcement: Hirr Credits strictly denominated in HC units', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(!html.includes('₹'), 'HTML must not contain Rupee symbol ₹');
        assert.ok(!html.includes('$'), 'HTML must not contain Dollar symbol $');
        assert.ok(!html.includes('INR'), 'HTML must not mention INR');
        assert.ok(!html.includes('USD'), 'HTML must not mention USD');

        assert.ok(html.includes('(HC)'), 'Labels must indicate HC denomination');

        const js = fs.readFileSync(jsPath, 'utf8');
        assert.ok(!js.includes('₹'), 'JS must not contain Rupee symbol ₹');
        assert.ok(!js.includes('INR'), 'JS must not contain currency INR');
        assert.ok(js.includes('HC'), 'JS must use HC credit unit');
    });

    test('Zero direct balance mutations: Policy administration must not contain wallet balance modifications', () => {
        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(!html.includes('btn-credit-grant'), 'Must not contain credit grant button');
        assert.ok(!html.includes('btn-balance-adjust'), 'Must not contain balance adjustment button');

        const js = fs.readFileSync(jsPath, 'utf8');
        assert.ok(!js.includes('/api/v1/credits/adjust'), 'Must not call credit balance adjustment');
        assert.ok(!js.includes('/api/v1/wallet/adjust'), 'Must not call wallet adjustment');
    });

    test('Sidebar Navigation: sidebar.js has link to Referral Policies console', () => {
        const sidebar = fs.readFileSync(sidebarPath, 'utf8');
        assert.ok(sidebar.includes('id="nav-referral-policies"'), 'Must have nav-referral-policies link in sidebar');
        assert.ok(sidebar.includes('/app/superadmin/referrals/policies/'), 'Must navigate to /app/superadmin/referrals/policies/');
        assert.ok(sidebar.includes('isPolicyConsole'), 'Must detect active policy console state');
    });

    test('Command Center Quick Links: includes Referral Policies link', () => {
        const java = fs.readFileSync(commandCenterServicePath, 'utf8');
        assert.ok(java.includes('/app/superadmin/referrals/policies/'), 'Command center quick links must include policies path');
        assert.ok(java.includes('Global Referral Policies & Reward Governance'), 'Command center quick links must have policies title');
    });

    test('API Client: PolicyApi contains all required endpoints and auth handling', () => {
        const api = fs.readFileSync(apiPath, 'utf8');
        assert.ok(api.includes('/api/v1/superadmin/referrals/policies'), 'API must target policies endpoint');
        assert.ok(api.includes('getMetrics'), 'Must include getMetrics()');
        assert.ok(api.includes('searchPolicies'), 'Must include searchPolicies()');
        assert.ok(api.includes('getPolicyDetail'), 'Must include getPolicyDetail()');
        assert.ok(api.includes('createPolicy'), 'Must include createPolicy()');
        assert.ok(api.includes('updatePolicyDraft'), 'Must include updatePolicyDraft()');
        assert.ok(api.includes('validateDraft'), 'Must include validateDraft()');
        assert.ok(api.includes('getDiff'), 'Must include getDiff()');
        assert.ok(api.includes('publishPolicy'), 'Must include publishPolicy()');
        assert.ok(api.includes('retirePolicy'), 'Must include retirePolicy()');
        assert.ok(api.includes("Authorization': `Bearer ${token}`") || api.includes('Authorization'), 'Must inject Bearer auth header');
    });

    test('CSS: Design system conformity, badges, diff formatting, and responsive classes', () => {
        const css = fs.readFileSync(cssPath, 'utf8');
        assert.ok(css.includes('.sa-policies-content'), 'Must have content container');
        assert.ok(css.includes('.sa-badge-active'), 'Must have active badge');
        assert.ok(css.includes('.sa-badge-draft'), 'Must have draft badge');
        assert.ok(css.includes('.sa-badge-scheduled'), 'Must have scheduled badge');
        assert.ok(css.includes('.sa-badge-retired'), 'Must have retired badge');
        assert.ok(css.includes('.sa-badge-superseded'), 'Must have superseded badge');
        assert.ok(css.includes('.sa-diff-old'), 'Must style old diff values');
        assert.ok(css.includes('.sa-diff-new'), 'Must style new diff values');
        assert.ok(css.includes('.sa-checksum-box'), 'Must style SHA-256 checksum box');
        assert.ok(css.includes('.sa-drawer'), 'Must style drawer');
    });

    test('JS: XSS defense, validation reporting, and SHA-256 tamper-evident integrity display', () => {
        const js = fs.readFileSync(jsPath, 'utf8');
        assert.ok(js.includes('escapeHtml'), 'Must include escapeHtml utility');
        assert.ok(js.includes('validateDraftRules'), 'Must handle draft validation');
        assert.ok(js.includes('renderDiffModal'), 'Must render side-by-side differences');
        assert.ok(js.includes('SHA-256 Tamper-Evident Integrity Checksum'), 'Must render SHA-256 checksum in UI');
        assert.ok(js.includes('showToast'), 'Must provide toast feedback to users');
    });
});

