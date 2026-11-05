import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 38 Test Suite
 * Candidate and General User Search Experience
 *
 * Comprehensive verification of:
 * 1. Global navigation & search entry points (topbar #usr-global-search & hero input)
 * 2. Rich job card rendering (salary formatting, skills pills, easyApply badge, employmentType, experienceLevel, links)
 * 3. Company discovery cards (industry, activeJobsCount, verified badge, FollowButton wrap, profile navigation)
 * 4. Section visibility & graceful handling of restricted domains (ALL domain hides empty talent/doc sections)
 * 5. 403 Forbidden "Access Restricted" state with candidate quick-actions ("Browse Open Jobs")
 * 6. 401 Unauthorized "Session Expired" state with "Sign In" redirect
 * 7. Empty state zero-results recovery action (#srch-btn-empty-clear-filters)
 * 8. Comprehensive HTML escaping & XSS prevention across all job & company attributes
 * 9. Responsive and accessible styling rules in search.css
 */

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const HTML_PATH = path.resolve(__dirname, '../app/user/search/search.html');
const CSS_PATH = path.resolve(__dirname, '../app/user/search/search.css');
const JS_PATH = path.resolve(__dirname, '../app/user/search/search.js');
const TOPBAR_JS_PATH = path.resolve(__dirname, '../app/user/layout/topbar/topbar.js');

const htmlContent = fs.readFileSync(HTML_PATH, 'utf-8');
const cssContent = fs.readFileSync(CSS_PATH, 'utf-8');
const jsContent = fs.readFileSync(JS_PATH, 'utf-8');
const topbarContent = fs.readFileSync(TOPBAR_JS_PATH, 'utf-8');

test('Module 38 - 1. Global Navigation & Search Entry Points', () => {
    // Topbar search input exists with shortcut and redirects to /app/user/search/search.html
    assert.match(topbarContent, /id=["']usr-global-search["']/i, 'Topbar must have usr-global-search entry point');
    assert.match(topbarContent, /\/app\/user\/search\/search\.html\?q=/i, 'Topbar must navigate to search page with query parameter');
    assert.match(topbarContent, /(e\.ctrlKey|e\.metaKey).*e\.key\.toLowerCase\(\)\s*===\s*['"]k['"]/i, 'Topbar must listen for ⌘K / Ctrl+K keyboard shortcut');

    // Search page hero search bar has combobox role and keyboard shortcut indicator
    assert.match(htmlContent, /id=["']srch-query-input["'][^>]*role=["']combobox["']/i, 'Search hero input must have role="combobox"');
    assert.match(htmlContent, /class=["']srch-kbd-shortcut["'][^>]*>⌘K<\/span>/i, 'Search hero input must display ⌘K shortcut badge');
});

test('Module 38 - 2. Rich Job Card Rendering & Formatting', () => {
    // formatSalary helper exists in search.js
    assert.match(jsContent, /function formatSalary\s*\(job\)/i, 'search.js must define formatSalary helper');
    assert.match(jsContent, /job\.salaryMin/i, 'formatSalary must check salaryMin');
    assert.match(jsContent, /job\.salaryMax/i, 'formatSalary must check salaryMax');

    // Job card details in renderJobsSection
    assert.match(jsContent, /function renderJobsSection\s*\(items\)/i, 'search.js must define renderJobsSection');
    assert.match(jsContent, /\/app\/user\/job-detail\/job-detail\.html\?id=/i, 'Job cards must link to job detail page with id parameter');
    assert.match(jsContent, /srch-easy-apply-badge/i, 'Job cards must render easy apply badge when job.easyApply is true');
    assert.match(jsContent, /srch-job-skills-row/i, 'Job cards must render skills tags in srch-job-skills-row');
    assert.match(jsContent, /job\.employmentType/i, 'Job cards must render employment type');
    assert.match(jsContent, /job\.experienceLevel/i, 'Job cards must render experience level');
});

test('Module 38 - 3. Company Card Discovery & Follow Integration', () => {
    assert.match(jsContent, /function renderCompaniesSection\s*\(items\)/i, 'search.js must define renderCompaniesSection');
    assert.match(jsContent, /\/app\/user\/view-company\/view-company\.html\?name=/i, 'Company card must link to view-company page');
    assert.match(jsContent, /srch-verified-badge/i, 'Company card must render verified badge for verified companies');
    assert.match(jsContent, /activeJobsCount/i, 'Company card must display active jobs count if present');
    assert.match(jsContent, /FollowButton/i, 'Company card must mount FollowButton for companies');
});

test('Module 38 - 4. Section Visibility & Graceful Domain Protection', () => {
    // When items are empty in ALL domain, sections should be hidden (display = 'none')
    assert.match(jsContent, /if\s*\(!items\s*\|\|\s*items\.length\s*===\s*0\)\s*\{[\s\S]*?secContainer\.style\.display\s*=\s*['"]none['"]/i,
        'Section renderers must hide container with display:none when items are empty in ALL domain');

    // Explicit domain displays empty state message
    assert.match(jsContent, /if\s*\(curDomain\s*===\s*['"]CANDIDATE['"]\)\s*\{[\s\S]*?No candidate profiles found matching your search/i,
        'renderPeopleSection must show empty message when curDomain is CANDIDATE');
    assert.match(jsContent, /if\s*\(curDomain\s*===\s*['"]JOB['"]\)\s*\{[\s\S]*?No job openings found matching your search/i,
        'renderJobsSection must show empty message when curDomain is JOB');
    assert.match(jsContent, /if\s*\(curDomain\s*===\s*['"]COMPANY['"]\)\s*\{[\s\S]*?No companies found matching your search/i,
        'renderCompaniesSection must show empty message when curDomain is COMPANY');
});

test('Module 38 - 5. 403 Forbidden "Access Restricted" State Handling', () => {
    // Error state handles 403 / restricted access gracefully
    assert.match(jsContent, /isForbidden/i, 'setUiState must detect 403 / forbidden status');
    assert.match(jsContent, /Access Restricted/i, 'setUiState must render "Access Restricted" title for 403 errors');
    assert.match(jsContent, /srch-btn-browse-jobs/i, 'Access restricted state must provide "Browse Open Jobs" button');
    assert.match(jsContent, /srch-btn-explore-companies/i, 'Access restricted state must provide "Explore Companies" button');
});

test('Module 38 - 6. 401 Unauthorized "Session Expired" State Handling', () => {
    assert.match(jsContent, /isAuth/i, 'setUiState must detect 401 / session expired status');
    assert.match(jsContent, /Session Expired/i, 'setUiState must render "Session Expired" title for 401 errors');
    assert.match(jsContent, /\/auth\/login\//i, 'Session expired state must provide link to /auth/login/');
});

test('Module 38 - 7. Empty State Zero-Results Filter Recovery', () => {
    // Empty state has clear filters button
    assert.match(htmlContent, /id=["']srch-btn-empty-clear-filters["']/i, 'Empty state HTML must contain Clear Active Filters button');
    // search.js hooks up listener
    assert.match(jsContent, /srch-btn-empty-clear-filters/i, 'search.js must attach event listener to #srch-btn-empty-clear-filters');
    assert.match(jsContent, /searchState\.resetFilters\(true\)/i, 'Clear filters button must trigger searchState.resetFilters');
});

test('Module 38 - 8. HTML Sanitization & XSS Defense Invariants', () => {
    // escapeHtml utility function
    assert.match(jsContent, /function escapeHtml\s*\(str\)/i, 'search.js must define escapeHtml');
    // Escapes job attributes
    assert.match(jsContent, /escapeHtml\(job\.title/i, 'Job title must be sanitized with escapeHtml');
    assert.match(jsContent, /escapeHtml\(compName\)/i, 'Company name must be sanitized with escapeHtml');
    assert.match(jsContent, /escapeHtml\(job\.location/i, 'Job location must be sanitized with escapeHtml');
    assert.match(jsContent, /escapeHtml\(s\)/i, 'Job skill tags must be sanitized with escapeHtml');
    // Escapes company attributes
    assert.match(jsContent, /escapeHtml\(comp\.industry/i, 'Company industry must be sanitized with escapeHtml');
    assert.match(jsContent, /escapeHtml\(comp\.location/i, 'Company location must be sanitized with escapeHtml');
});

test('Module 38 - 9. Candidate UX Styles in search.css', () => {
    assert.match(cssContent, /\.srch-easy-apply-badge\s*\{/i, 'search.css must contain .srch-easy-apply-badge styling');
    assert.match(cssContent, /\.srch-job-skills-row\s*\{/i, 'search.css must contain .srch-job-skills-row styling');
    assert.match(cssContent, /\.srch-verified-badge\s*\{/i, 'search.css must contain .srch-verified-badge styling');
    assert.match(cssContent, /\.srch-error-actions\s*\{/i, 'search.css must contain .srch-error-actions styling');
});
