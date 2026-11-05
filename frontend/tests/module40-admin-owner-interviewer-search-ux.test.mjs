import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 40 Test Suite
 * Interviewer, Company Administrator, and Company Owner Search Experience
 *
 * Comprehensive verification of:
 * 1. Company Administrator workspace search entry point (#ca-global-search-input, Ctrl+K, Enter redirect)
 * 2. Company Owner workspace search entry point (#co-global-search-input, Ctrl+K, Enter redirect to unified search)
 * 3. Interviewer workspace search entry point (#iv-global-search, Ctrl+K, Enter redirect, live HUSP APIs)
 * 4. Multi-role detection and role-aware requisition management URL resolution
 * 5. Interviewer access boundary enforcement (excluded from talent shortlisting/management actions)
 * 6. HTML escaping and XSS defense across search integration points
 */

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const CA_TOPBAR_JS = path.resolve(__dirname, '../app/company-admin/layout/topbar/topbar.js');
const CO_TOPBAR_JS = path.resolve(__dirname, '../app/company-owner/layout/topbar/topbar.js');
const IV_TOPBAR_JS = path.resolve(__dirname, '../app/interviewer/layout/topbar/topbar.js');
const IV_TOPBAR_API = path.resolve(__dirname, '../app/interviewer/layout/topbar/topbar.api.js');
const SEARCH_JS = path.resolve(__dirname, '../app/user/search/search.js');

const caTopbarContent = fs.readFileSync(CA_TOPBAR_JS, 'utf-8');
const coTopbarContent = fs.readFileSync(CO_TOPBAR_JS, 'utf-8');
const ivTopbarContent = fs.readFileSync(IV_TOPBAR_JS, 'utf-8');
const ivTopbarApiContent = fs.readFileSync(IV_TOPBAR_API, 'utf-8');
const searchJsContent = fs.readFileSync(SEARCH_JS, 'utf-8');

test('Module 40 - 1. Company Administrator Global Search Entry Point', () => {
    // Topbar search input exists with ID #ca-global-search-input
    assert.match(caTopbarContent, /ca-global-search-input/i, 'Company Admin topbar must bind ca-global-search-input');

    // Listens for Ctrl+K / ⌘K shortcut
    assert.match(caTopbarContent, /(e\.ctrlKey|e\.metaKey).*k/i, 'Company Admin topbar must support Ctrl+K / ⌘K shortcut');

    // Enter key redirects to unified search page
    assert.match(caTopbarContent, /\/app\/user\/search\/search\.html\?q=/i,
        'Company Admin topbar must redirect to unified search on Enter');
});

test('Module 40 - 2. Company Owner Global Search Entry Point', () => {
    // Topbar search input exists with ID #co-global-search-input
    assert.match(coTopbarContent, /co-global-search-input/i, 'Company Owner topbar must bind co-global-search-input');

    // Listens for Ctrl+K / ⌘K shortcut
    assert.match(coTopbarContent, /(e\.ctrlKey|e\.metaKey).*k/i, 'Company Owner topbar must support Ctrl+K / ⌘K shortcut');

    // Enter key redirects to unified search page (not local candidate page)
    assert.match(coTopbarContent, /\/app\/user\/search\/search\.html\?q=/i,
        'Company Owner topbar must redirect to unified search on Enter');
    assert.doesNotMatch(coTopbarContent, /\/app\/company-owner\/recruitment\/candidates\/\?q=/i,
        'Company Owner topbar must not redirect to local candidates page on Enter');
});

test('Module 40 - 3. Interviewer Global Search Entry Point & Real HUSP API', () => {
    // Topbar search input exists with ID #iv-global-search
    assert.match(ivTopbarContent, /iv-global-search/i, 'Interviewer topbar must bind iv-global-search input');

    // Listens for Ctrl+K / ⌘K shortcut
    assert.match(ivTopbarContent, /(e\.ctrlKey|e\.metaKey).*k/i, 'Interviewer topbar must support Ctrl+K / ⌘K shortcut');

    // Enter key redirects to unified search page
    assert.match(ivTopbarContent, /\/app\/user\/search\/search\.html\?q=/i,
        'Interviewer topbar must redirect to unified search on Enter');

    // Real API integration in topbar.api.js
    assert.match(ivTopbarApiContent, /\/api\/v1\/search\/autocomplete/i,
        'Interviewer topbar API must call HUSP autocomplete');
    assert.match(ivTopbarApiContent, /\/api\/v1\/interviews/i,
        'Interviewer topbar API must call assigned interviews endpoint');
    assert.doesNotMatch(ivTopbarApiContent, /Rahul Kumar/i,
        'Interviewer topbar API must not contain hardcoded mock candidates');
});

test('Module 40 - 4. Multi-Role Requisition Management URL Resolution', () => {
    // search.js defines getUserRoles and getRequisitionManageUrl
    assert.match(searchJsContent, /function getUserRoles\s*\(\)/i, 'search.js must define getUserRoles');
    assert.match(searchJsContent, /function getRequisitionManageUrl\s*\(jobId\)/i,
        'search.js must define getRequisitionManageUrl');

    // Resolves role-specific requisition routes
    assert.match(searchJsContent, /\/app\/company-owner\/recruitment\/jobs\/jobs\.html\?id=/i,
        'getRequisitionManageUrl must support COMPANY_OWNER route');
    assert.match(searchJsContent, /\/app\/company-admin\/jobs\/index\.html\?id=/i,
        'getRequisitionManageUrl must support COMPANY_ADMIN route');
    assert.match(searchJsContent, /\/app\/recruiter\/job-details\/job-details\.html\?id=/i,
        'getRequisitionManageUrl must support RECRUITER route');

    // Invoked in renderJobsSection
    assert.match(searchJsContent, /getRequisitionManageUrl\s*\(job\.id\)/i,
        'renderJobsSection must call getRequisitionManageUrl');
});

test('Module 40 - 5. Interviewer Security Boundaries & Access Restrictions', () => {
    // Interviewer role is NOT included in privileged recruiter/management roles
    assert.match(searchJsContent, /const privileged = \[[\s\S]*?'RECRUITER'[\s\S]*?'HIRING_MANAGER'[\s\S]*?'COMPANY_ADMIN'[\s\S]*?'COMPANY_OWNER'[\s\S]*?\];/i,
        'privileged list must strictly contain authorized hiring management roles');
    assert.doesNotMatch(searchJsContent, /'INTERVIEWER'/i,
        'INTERVIEWER role must NOT be granted broad candidate management privileges');

    // Access restricted message identifies interviewers and general users
    assert.match(searchJsContent, /As an interviewer or general member, you have full access to discover open jobs and explore hiring companies/i,
        'Access restricted state must explain permissions accurately for interviewers');
});

test('Module 40 - 6. Safe HTML Escaping and XSS Defense', () => {
    assert.match(searchJsContent, /escapeHtml\(job\.title\s*\|\|\s*'Open Requisition'\)/i,
        'Job titles must be escaped');
    assert.match(searchJsContent, /escapeHtml\(compName\)/i,
        'Company names must be escaped');
    assert.match(searchJsContent, /escapeHtml\(doc\.snippet\)/i,
        'Document snippets must be escaped');
});

