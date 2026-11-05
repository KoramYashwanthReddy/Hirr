import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 42 Test Suite
 * Cross-Role Search Permissions and Tenant Isolation Verification
 *
 * Comprehensive frontend verification of:
 * 1. Persona Role Extraction and Canonical Role Normalization (getUserRoles)
 * 2. Privileged Recruitment Role Authorization (isRecruiterOrHiringManager)
 * 3. Role-Aware Requisition Workspace URL Resolution (getRequisitionManageUrl)
 * 4. Candidate Talent Protection (Shortlist action & candidate profile routing)
 * 5. Explanatory Restricted Access Guidance for Interviewers and General Users
 * 6. Super Admin vs Company Administrator Surface Isolation (Search Governance)
 * 7. Tenant Isolation Guarantees (No client-side tenant override parameter in UI)
 * 8. PII Sanitization & HTML Escaping Defense across Search Hit Renderers
 */

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const SEARCH_JS = path.resolve(__dirname, '../app/user/search/search.js');
const CA_TOPBAR_JS = path.resolve(__dirname, '../app/company-admin/layout/topbar/topbar.js');
const CO_TOPBAR_JS = path.resolve(__dirname, '../app/company-owner/layout/topbar/topbar.js');
const IV_TOPBAR_JS = path.resolve(__dirname, '../app/interviewer/layout/topbar/topbar.js');
const SIDEBAR_JS = path.resolve(__dirname, '../app/superadmin/components/sidebar/sidebar.js');

const searchJsContent = fs.readFileSync(SEARCH_JS, 'utf-8');
const caTopbarContent = fs.readFileSync(CA_TOPBAR_JS, 'utf-8');
const coTopbarContent = fs.readFileSync(CO_TOPBAR_JS, 'utf-8');
const ivTopbarContent = fs.readFileSync(IV_TOPBAR_JS, 'utf-8');
const sidebarContent = fs.readFileSync(SIDEBAR_JS, 'utf-8');

test('Module 42 - 1. Persona Role Extraction and Authority Parsing', () => {
    // Verifies getUserRoles parses all standard Spring Security & JWT storage formats
    assert.match(searchJsContent, /function getUserRoles\s*\(\)/, 'Must declare getUserRoles helper');
    assert.match(searchJsContent, /u\.role/, 'Must parse singular role property');
    assert.match(searchJsContent, /u\.roles/, 'Must parse roles array');
    assert.match(searchJsContent, /u\.authorities/, 'Must parse authorities array');
    assert.match(searchJsContent, /toUpperCase\(\)\.trim\(\)/, 'Must normalize roles to uppercase trimmed strings');
});

test('Module 42 - 2. Privileged Recruitment Role Boundary Verification', () => {
    // Verifies isRecruiterOrHiringManager includes only authorized roles
    assert.match(searchJsContent, /function isRecruiterOrHiringManager\s*\(\)/,
        'Must declare isRecruiterOrHiringManager helper');
    assert.match(searchJsContent, /'RECRUITER'/, 'Must authorize RECRUITER');
    assert.match(searchJsContent, /'HIRING_MANAGER'/, 'Must authorize HIRING_MANAGER');
    assert.match(searchJsContent, /'COMPANY_ADMIN'/, 'Must authorize COMPANY_ADMIN');
    assert.match(searchJsContent, /'COMPANY_OWNER'/, 'Must authorize COMPANY_OWNER');
    assert.match(searchJsContent, /'ADMIN'/, 'Must authorize ADMIN');

    // Ensures INTERVIEWER and CANDIDATE/USER are NOT in privileged list
    const privilegedMatch = searchJsContent.match(/const privileged\s*=\s*\[([\s\S]*?)\];/);
    assert.ok(privilegedMatch, 'Must define privileged roles array');
    const privilegedStr = privilegedMatch[1];
    assert.ok(!privilegedStr.includes('INTERVIEWER'), 'INTERVIEWER must not have recruiter privileges');
    assert.ok(!privilegedStr.includes('CANDIDATE'), 'CANDIDATE must not have recruiter privileges');
    assert.ok(!privilegedStr.includes('USER'), 'Standard USER must not have recruiter privileges');
});

test('Module 42 - 3. Role-Aware Requisition Workspace Routing', () => {
    // Verifies getRequisitionManageUrl routes to specific role workspaces
    assert.match(searchJsContent, /function getRequisitionManageUrl\s*\(jobId\)/,
        'Must declare getRequisitionManageUrl helper');
    assert.match(searchJsContent, /\/app\/company-owner\/recruitment\/jobs\/jobs\.html\?id=/,
        'Company Owner must route to company-owner workspace');
    assert.match(searchJsContent, /\/app\/company-admin\/jobs\/index\.html\?id=/,
        'Company Admin must route to company-admin workspace');
    assert.match(searchJsContent, /\/app\/recruiter\/job-details\/job-details\.html\?id=/,
        'Recruiter must route to recruiter job details workspace');
});

test('Module 42 - 4. Candidate Talent Protection in Search Results', () => {
    // Shortlist button rendered ONLY for recruiters
    assert.match(searchJsContent, /shortlistBtnHtml\s*=\s*isRecruiter/,
        'Candidate shortlist button must only be rendered for authorized recruiters');
    assert.match(searchJsContent, /srch-shortlist-btn/,
        'Must bind srch-shortlist-btn CSS class on recruiter shortlist button');

    // Profile URL is role-aware: recruiter view vs public user profile
    assert.match(searchJsContent, /\/app\/recruiter\/candidate-profile\/candidate-profile\.html/,
        'Recruiter must route to recruiter candidate profile');
    assert.match(searchJsContent, /\/app\/user\/view-profile\/view-profile\.html/,
        'General user must route to public profile view');
});

test('Module 42 - 5. Explanatory Restricted Access Guidance for Interviewers and General Users', () => {
    // Explanatory message when 403 / Access Restricted occurs
    assert.match(searchJsContent, /Access Restricted/i, 'Must display Access Restricted title');
    assert.match(searchJsContent, /Talent profiles and internal recruitment documents require recruiter/i,
        'Must provide clear role guidance explaining talent search restrictions');
    assert.match(searchJsContent, /As an interviewer or general member, you have full access to discover open jobs/i,
        'Must explain permitted alternatives (jobs and companies) to interviewer and general user');
});

test('Module 42 - 6. Super Admin vs Company Administrator Surface Isolation', () => {
    // Super Admin navigation includes search governance view
    assert.match(sidebarContent, /#nav-search-governance|\/app\/superadmin\/search-governance\//i,
        'Superadmin sidebar must include search governance link');

    // Company Admin topbar redirects to universal search, not governance
    assert.match(caTopbarContent, /\/app\/user\/search\/search\.html\?q=/i,
        'Company Admin topbar must route to user search page');
    assert.doesNotMatch(caTopbarContent, /\/app\/superadmin\/search-governance/i,
        'Company Admin topbar must never link to platform search governance');

    // Company Owner topbar redirects to universal search, not governance
    assert.match(coTopbarContent, /\/app\/user\/search\/search\.html\?q=/i,
        'Company Owner topbar must route to user search page');
    assert.doesNotMatch(coTopbarContent, /\/app\/superadmin\/search-governance/i,
        'Company Owner topbar must never link to platform search governance');

    // Interviewer topbar redirects to universal search, not governance
    assert.match(ivTopbarContent, /\/app\/user\/search\/search\.html\?q=/i,
        'Interviewer topbar must route to user search page');
    assert.doesNotMatch(ivTopbarContent, /\/app\/superadmin\/search-governance/i,
        'Interviewer topbar must never link to platform search governance');
});

test('Module 42 - 7. Tenant Isolation Guarantees in Frontend API Calls', () => {
    // Client-side search must not supply manual tenantId override in standard calls
    assert.doesNotMatch(searchJsContent, /tenantId:\s*['"]?[0-9]+['"]?/i,
        'Frontend search must not hardcode or inject tenantId parameter');
});

test('Module 42 - 8. PII Sanitization & HTML Escaping Defense', () => {
    // Verifies escapeHtml helper is applied across all rendered items
    assert.match(searchJsContent, /function escapeHtml\s*\(str\)/, 'Must declare escapeHtml helper');
    assert.match(searchJsContent, /escapeHtml\s*\(\s*job\.title/, 'Must escape job title');
    assert.match(searchJsContent, /escapeHtml\s*\(\s*name\s*\)/, 'Must escape candidate / company name variable');
    assert.match(searchJsContent, /escapeHtml\s*\(\s*comp\.industry/, 'Must escape company industry');
    assert.match(searchJsContent, /escapeHtml\s*\(\s*title\s*\)/, 'Must escape document title variable');
});
