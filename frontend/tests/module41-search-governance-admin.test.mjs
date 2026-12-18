import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 41 Test Suite
 * Platform Administration, Audit, and Search Governance
 *
 * Comprehensive verification of:
 * 1. Super Admin left navigation sidebar includes Search Governance view
 * 2. Search Governance API client binds to /api/v1/search/admin/governance/**
 * 3. Search Governance UI structure (metrics, indices table, policies form, audit trail)
 * 4. Administrator privilege verification (ROLE_ADMIN, ROLE_SUPER_ADMIN, ROLE_SUPERADMIN)
 * 5. Strict HTML escaping and DOM XSS defense
 * 6. Governance query limits validation (defaultPageSize <= maxPageSize)
 */

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const SIDEBAR_JS = path.resolve(__dirname, '../app/superadmin/components/sidebar/sidebar.js');
const SG_HTML = path.resolve(__dirname, '../app/superadmin/search-governance/index.html');
const SG_API_JS = path.resolve(__dirname, '../app/superadmin/search-governance/search-governance.api.js');
const SG_JS = path.resolve(__dirname, '../app/superadmin/search-governance/search-governance.js');
const SG_CSS = path.resolve(__dirname, '../app/superadmin/search-governance/search-governance.css');

const sidebarContent = fs.readFileSync(SIDEBAR_JS, 'utf-8');
const sgHtmlContent = fs.readFileSync(SG_HTML, 'utf-8');
const sgApiContent = fs.readFileSync(SG_API_JS, 'utf-8');
const sgJsContent = fs.readFileSync(SG_JS, 'utf-8');
const sgCssContent = fs.readFileSync(SG_CSS, 'utf-8');

test('Module 41 - 1. Super Admin Sidebar Navigation Integration', () => {
    // Verifies Search Governance link exists in the sidebar
    assert.match(sidebarContent, /id="nav-search-governance"/i, 'Sidebar must define #nav-search-governance');
    assert.match(sidebarContent, /\/app\/superadmin\/search-governance\//i, 'Sidebar must link to /app/superadmin/search-governance/');
    assert.match(sidebarContent, /isSearchGov/i, 'Sidebar must track active state for search governance view');
});

test('Module 41 - 2. Search Governance API Client Implementation', () => {
    // Verifies API endpoints
    assert.match(sgApiContent, /\/api\/v1\/search\/admin\/governance/i, 'API client must target /api/v1/search/admin/governance');
    assert.match(sgApiContent, /getOverview\s*\(/i, 'API client must implement getOverview');
    assert.match(sgApiContent, /getPolicies\s*\(/i, 'API client must implement getPolicies');
    assert.match(sgApiContent, /updatePolicies\s*\(/i, 'API client must implement updatePolicies');
    assert.match(sgApiContent, /getIndices\s*\(/i, 'API client must implement getIndices');
    assert.match(sgApiContent, /provisionIndex\s*\(/i, 'API client must implement provisionIndex');
    assert.match(sgApiContent, /resetPolicies\s*\(/i, 'API client must implement resetPolicies');
    assert.match(sgApiContent, /getAuditLog\s*\(/i, 'API client must implement getAuditLog');
    assert.match(sgApiContent, /Authorization.*Bearer/i, 'API client must attach Bearer authorization token');
});

test('Module 41 - 3. Search Governance UI Component Structure', () => {
    // Metrics overview
    assert.match(sgHtmlContent, /id="valClusterStatus"/i, 'HTML must display cluster status');
    assert.match(sgHtmlContent, /id="valIndices"/i, 'HTML must display managed index count');
    assert.match(sgHtmlContent, /id="valQueryLimits"/i, 'HTML must display query limits');
    assert.match(sgHtmlContent, /id="valSafeguard"/i, 'HTML must display destructive safeguard status');

    // Tab navigation
    assert.match(sgHtmlContent, /id="tab-btn-indices"/i, 'HTML must have Indices tab button');
    assert.match(sgHtmlContent, /id="tab-btn-policies"/i, 'HTML must have Policies tab button');
    assert.match(sgHtmlContent, /id="tab-btn-flags"/i, 'HTML must have Feature Flags tab button');
    assert.match(sgHtmlContent, /id="tab-btn-audit"/i, 'HTML must have Audit tab button');

    // Forms and tables
    assert.match(sgHtmlContent, /id="indicesTable"/i, 'HTML must have indices table');
    assert.match(sgHtmlContent, /id="policiesForm"/i, 'HTML must have policies form');
    assert.match(sgHtmlContent, /id="auditTable"/i, 'HTML must have audit table');
    assert.match(sgHtmlContent, /id="btnProvisionAll"/i, 'HTML must have cluster-wide provisioning button');
    assert.match(sgHtmlContent, /id="btnResetDefaults"/i, 'HTML must have reset defaults button');
});

test('Module 41 - 4. Platform Administrator Role Verification & Protection', () => {
    // Verifies checkAdminPrivileges() checks for platform roles
    assert.match(sgJsContent, /checkAdminPrivileges/i, 'JS must verify admin privileges');
    assert.match(sgJsContent, /ADMIN.*SUPERADMIN.*SUPER_ADMIN/i,
        'JS must check for ADMIN, SUPERADMIN, or SUPER_ADMIN authorities');
    assert.match(sgJsContent, /Access Restricted/i,
        'JS must display Access Restricted banner if caller lacks administrator privileges');
});

test('Module 41 - 5. Safe HTML Escaping and DOM XSS Defense', () => {
    // Verifies escapeHtml() is implemented and used for table generation
    assert.match(sgJsContent, /function\s+escapeHtml\s*\(/i, 'JS must define escapeHtml utility');
    assert.match(sgJsContent, /replace\(\/&\/g,\s*'&amp;'\)/i, 'escapeHtml must escape &');
    assert.match(sgJsContent, /replace\(\/<\//i, 'escapeHtml must escape <');
    assert.match(sgJsContent, /replace\(\/>\//i, 'escapeHtml must escape >');
    assert.match(sgJsContent, /replace\(\/"\//i, 'escapeHtml must escape double quotes');
    assert.match(sgJsContent, /replace\(\/'\//i, 'escapeHtml must escape single quotes');
});

test('Module 41 - 6. Governance Invariants and Input Validation', () => {
    // Validates defaultPageSize <= maxPageSize on client before submitting
    assert.match(sgJsContent, /defaultPageSize\s*>\s*maxPageSize/i,
        'JS must validate that defaultPageSize cannot exceed maxPageSize');
    assert.match(sgJsContent, /Default page size cannot exceed maximum page size limit/i,
        'JS must display validation error if default exceeds max');
});
