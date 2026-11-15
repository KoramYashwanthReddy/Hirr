import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const frontendRoot = path.resolve(__dirname, '..');

/**
 * Module 1: Support System Audit Dashboard Tests
 */

test('Module 1 UI: Support System Audit Dashboard HTML Structure & Semantic Elements', () => {
    const htmlPath = path.join(frontendRoot, 'app', 'admin', 'support-audit', 'index.html');
    assert.ok(fs.existsSync(htmlPath), 'Dashboard index.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');

    // Root and Header
    assert.ok(html.includes('id="support-audit-root"'), 'Must have root container');
    assert.ok(html.includes('Support System Audit & Architecture Dashboard'), 'Must include canonical title');
    assert.ok(html.includes('id="ssa-btn-run-audit"'), 'Must include Run Audit action button');
    assert.ok(html.includes('id="ssa-btn-refresh"'), 'Must include Refresh action button');
    assert.ok(html.includes('id="ssa-header-status-pill"'), 'Must include status indicator pill');

    // 5 Navigation Tabs
    assert.ok(html.includes('data-tab="overview"'), 'Must include Overview & Verification tab');
    assert.ok(html.includes('data-tab="findings"'), 'Must include Findings Explorer tab');
    assert.ok(html.includes('data-tab="architecture"'), 'Must include Architecture & Microservices tab');
    assert.ok(html.includes('data-tab="inventory"'), 'Must include Repository Inventory tab');
    assert.ok(html.includes('data-tab="history"'), 'Must include Audit Run History tab');

    // 6 Summary Metrics Elements
    assert.ok(html.includes('id="ssa-val-audited-components"'), 'Must display audited components count');
    assert.ok(html.includes('id="ssa-val-verified-findings"'), 'Must display verified findings count');
    assert.ok(html.includes('id="ssa-val-critical-findings"'), 'Must display critical findings count');
    assert.ok(html.includes('id="ssa-val-completed-checks"'), 'Must display completed checks count');
    assert.ok(html.includes('id="ssa-val-failed-checks"'), 'Must display failed checks count');
    assert.ok(html.includes('id="ssa-val-unverified-checks"'), 'Must display unverified checks count');

    // Verification Status Matrix
    assert.ok(html.includes('id="status-backend-build"'), 'Must include backend build check status');
    assert.ok(html.includes('id="status-backend-tests"'), 'Must include backend test baseline check status');
    assert.ok(html.includes('id="status-database"'), 'Must include database baseline check status');
    assert.ok(html.includes('id="status-frontend-val"'), 'Must include frontend validation check status');
    assert.ok(html.includes('id="status-security"'), 'Must include security least-privilege check status');
    assert.ok(html.includes('id="status-infra"'), 'Must include infrastructure dependencies check status');
    assert.ok(html.includes('id="ssa-list-blockers"'), 'Must include known blockers and caveats list');

    // Filter Controls in Findings Explorer
    assert.ok(html.includes('id="ssa-input-search"'), 'Must have findings search input');
    assert.ok(html.includes('id="ssa-select-severity"'), 'Must have severity filter dropdown');
    assert.ok(html.includes('id="ssa-select-category"'), 'Must have category filter dropdown');
    assert.ok(html.includes('id="ssa-select-status"'), 'Must have verification status filter dropdown');

    // Detail Drawer
    assert.ok(html.includes('id="ssa-detail-drawer"'), 'Must have detail slide-over drawer');
    assert.ok(html.includes('id="ssa-drawer-explanation"'), 'Drawer must display explanation');
    assert.ok(html.includes('id="ssa-drawer-evidence"'), 'Drawer must display evidence references');
    assert.ok(html.includes('id="ssa-drawer-action"'), 'Drawer must display recommended action');
});

test('Module 1 UI: CSS Design System Compatibility & Severity Tags', () => {
    const cssPath = path.join(frontendRoot, 'app', 'admin', 'support-audit', 'style.css');
    assert.ok(fs.existsSync(cssPath), 'Dashboard style.css must exist');

    const css = fs.readFileSync(cssPath, 'utf8');

    // Enterprise Tags
    assert.ok(css.includes('.ssa-tag-critical'), 'Must define critical severity styling');
    assert.ok(css.includes('.ssa-tag-high'), 'Must define high severity styling');
    assert.ok(css.includes('.ssa-tag-medium'), 'Must define medium severity styling');
    assert.ok(css.includes('.ssa-tag-low'), 'Must define low severity styling');
    assert.ok(css.includes('.ssa-tag-informational'), 'Must define informational styling');

    // Verification Status Tags
    assert.ok(css.includes('.ssa-tag-verified'), 'Must define verified status styling');
    assert.ok(css.includes('.ssa-tag-partially_verified'), 'Must define partially verified styling');
    assert.ok(css.includes('.ssa-tag-inferred_risk'), 'Must define inferred risk styling');
    assert.ok(css.includes('.ssa-tag-recommendation'), 'Must define recommendation styling');

    // Responsive rules
    assert.ok(css.includes('@media'), 'Must include responsive media queries');
    assert.ok(css.includes('.ssa-drawer'), 'Must define slide-over drawer layout');
});

test('Module 1 API: Rest Client Exposes Canonical Endpoints and Injects Authorization', () => {
    const apiPath = path.join(frontendRoot, 'app', 'admin', 'support-audit', 'api.js');
    assert.ok(fs.existsSync(apiPath), 'Dashboard api.js must exist');

    const apiCode = fs.readFileSync(apiPath, 'utf8');

    // Endpoint paths
    assert.ok(apiCode.includes('/api/v1/support/audit/runs/latest'), 'Must target latest run endpoint');
    assert.ok(apiCode.includes('/api/v1/support/audit/summary'), 'Must target summary endpoint');
    assert.ok(apiCode.includes('/api/v1/support/audit/runs'), 'Must target runs list and create endpoint');
    assert.ok(apiCode.includes('/api/v1/support/audit/inventory'), 'Must target inventory endpoint');
    assert.ok(apiCode.includes('/api/v1/support/audit/architecture'), 'Must target architecture overview endpoint');

    // Authorization injection
    assert.ok(apiCode.includes('Authorization'), 'Must inject Authorization header');
    assert.ok(apiCode.includes('Bearer'), 'Must format Bearer token');
    assert.ok(apiCode.includes('localStorage.getItem'), 'Must retrieve token from localStorage');
});

test('Module 1 Script: Controller Logic & XSS Sanitization Invariants', () => {
    const scriptPath = path.join(frontendRoot, 'app', 'admin', 'support-audit', 'script.js');
    assert.ok(fs.existsSync(scriptPath), 'Dashboard script.js must exist');

    const scriptCode = fs.readFileSync(scriptPath, 'utf8');

    // Functions present
    assert.ok(scriptCode.includes('function escapeHtml'), 'Must include escapeHtml utility');
    assert.ok(scriptCode.includes('ensureSupportAuditViewLoaded'), 'Must export view loader');
    assert.ok(scriptCode.includes('refreshSupportAuditView'), 'Must export refresh handler');
    assert.ok(scriptCode.includes('switchSsaTab'), 'Must export tab switcher');
    assert.ok(scriptCode.includes('applySsaFilters'), 'Must export filter application');
    assert.ok(scriptCode.includes('openSsaDrawer'), 'Must export detail drawer opener');
    assert.ok(scriptCode.includes('triggerNewSupportAudit'), 'Must export audit trigger');

    // Verify XSS prevention handles key attack vectors
    assert.ok(scriptCode.includes('&amp;'), 'escapeHtml must escape &');
    assert.ok(scriptCode.includes('&lt;'), 'escapeHtml must escape <');
    assert.ok(scriptCode.includes('&gt;'), 'escapeHtml must escape >');
    assert.ok(scriptCode.includes('&quot;'), 'escapeHtml must escape "');
});

test('Module 1 Integration: Admin Console Workspace Cross-Links & Navigation Mount', () => {
    const adminHtmlPath = path.join(frontendRoot, 'app', 'admin', 'index.html');
    assert.ok(fs.existsSync(adminHtmlPath), 'Admin index.html must exist');
    const adminHtml = fs.readFileSync(adminHtmlPath, 'utf8');

    // Stylesheet registered
    assert.ok(adminHtml.includes('/app/admin/support-audit/style.css'), 'Admin console must load support audit stylesheet');

    // Sidebar link registered
    assert.ok(adminHtml.includes('id="nav-support-audit"'), 'Sidebar must include Support System Audit navigation link');
    assert.ok(adminHtml.includes('data-view="support-audit"'), 'Sidebar must configure data-view="support-audit"');

    // View container registered
    assert.ok(adminHtml.includes('id="view-support-audit"'), 'Main view area must declare #view-support-audit');

    // View switcher registered
    assert.ok(adminHtml.includes("'support-audit':"), 'fnMap must route support-audit target view');

    // Admin script integration
    const adminScriptPath = path.join(frontendRoot, 'app', 'admin', 'script.js');
    const adminScript = fs.readFileSync(adminScriptPath, 'utf8');
    assert.ok(adminScript.includes('./support-audit/script.js'), 'Admin script must import support audit module');
    assert.ok(adminScript.includes('ensureSupportAuditViewLoaded'), 'Admin script must define ensureSupportAuditViewLoaded');

    // Existing Help & Support banner cross-link
    const supportHtmlPath = path.join(frontendRoot, 'app', 'admin', 'support', 'index.html');
    const supportHtml = fs.readFileSync(supportHtmlPath, 'utf8');
    assert.ok(supportHtml.includes("window.switchAdminView('support-audit')"), 'Support view must cross-link to Support System Audit Dashboard');
});

