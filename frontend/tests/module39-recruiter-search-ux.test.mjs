import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 39 Test Suite
 * Recruiter and Hiring Manager Search Experience
 *
 * Comprehensive verification of:
 * 1. Recruiter workspace global search entry point (#rc-global-search, Ctrl+K, Enter redirect, live API)
 * 2. Hiring Manager workspace global search entry point (#hm-global-search, Ctrl+K, Enter redirect)
 * 3. Role detection helper (isRecruiterOrHiringManager across single roles, arrays, Spring authorities)
 * 4. Recruiter candidate card rendering (recruiter profile link, match score pill, current company, shortlist action)
 * 5. Requisition management integration in job cards (department, Manage Requisition action)
 * 6. Recruitment content and document search rendering (file size, category, verification status, candidate link)
 * 7. HTML escaping and XSS defense across recruiter search UI elements
 * 8. Recruiter search CSS styling rules (.srch-shortlist-btn, .srch-score-pill, .srch-doc-candidate-link)
 */

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const CSS_PATH = path.resolve(__dirname, '../app/user/search/search.css');
const JS_PATH = path.resolve(__dirname, '../app/user/search/search.js');
const RC_TOPBAR_JS = path.resolve(__dirname, '../app/recruiter/layout/topbar/topbar.js');
const RC_TOPBAR_API = path.resolve(__dirname, '../app/recruiter/layout/topbar/topbar.api.js');
const HM_SCRIPT = path.resolve(__dirname, '../app/hiring-manager/script.js');

const cssContent = fs.readFileSync(CSS_PATH, 'utf-8');
const jsContent = fs.readFileSync(JS_PATH, 'utf-8');
const rcTopbarJsContent = fs.readFileSync(RC_TOPBAR_JS, 'utf-8');
const rcTopbarApiContent = fs.readFileSync(RC_TOPBAR_API, 'utf-8');
const hmScriptContent = fs.readFileSync(HM_SCRIPT, 'utf-8');

test('Module 39 - 1. Recruiter Workspace Search Entry Point & Live HUSP API', () => {
    // Recruiter topbar has #rc-global-search entry point
    assert.match(rcTopbarJsContent, /rc-global-search/i, 'Recruiter topbar must bind to rc-global-search input');
    
    // Listens for Ctrl+K / ⌘K shortcut
    assert.match(rcTopbarJsContent, /(e\.ctrlKey|e\.metaKey).*k/i, 'Recruiter topbar must support Ctrl+K / ⌘K shortcut');

    // Enter key redirects to unified search page with query parameter
    assert.match(rcTopbarJsContent, /\/app\/user\/search\/search\.html\?q=/i, 'Recruiter topbar must redirect to unified search on Enter');

    // Uses real HUSP search APIs, not hardcoded mock data
    assert.match(rcTopbarApiContent, /\/api\/v1\/search\/autocomplete/i, 'Recruiter topbar API must call HUSP autocomplete');
    assert.match(rcTopbarApiContent, /\/api\/v1\/search/i, 'Recruiter topbar API must call HUSP search');
    assert.doesNotMatch(rcTopbarApiContent, /mockResults/i, 'Recruiter topbar API must not use mockResults');
});

test('Module 39 - 2. Hiring Manager Workspace Search Entry Point', () => {
    // Hiring manager dashboard script binds to #hm-global-search
    assert.match(hmScriptContent, /hm-global-search/i, 'Hiring manager script must bind to hm-global-search input');

    // Listens for Ctrl+K / ⌘K shortcut
    assert.match(hmScriptContent, /(e\.ctrlKey|e\.metaKey).*k/i, 'Hiring manager script must support Ctrl+K / ⌘K shortcut');

    // Enter key redirects to unified search page with query parameter
    assert.match(hmScriptContent, /\/app\/user\/search\/search\.html\?q=/i, 'Hiring manager script must redirect to unified search on Enter');
});

test('Module 39 - 3. Role Detection Helper Logic', () => {
    // search.js defines isRecruiterOrHiringManager helper
    assert.match(jsContent, /function isRecruiterOrHiringManager\s*\(\)/i, 'search.js must define isRecruiterOrHiringManager');

    // Checks storage.getUser()
    assert.match(jsContent, /storage\.getUser\(\)/i, 'isRecruiterOrHiringManager must read user from storage');

    // Recognizes RECRUITER and HIRING_MANAGER roles
    assert.match(jsContent, /RECRUITER/i, 'isRecruiterOrHiringManager must check for RECRUITER role');
    assert.match(jsContent, /HIRING_MANAGER/i, 'isRecruiterOrHiringManager must check for HIRING_MANAGER role');
});

test('Module 39 - 4. Recruiter Candidate Card Rendering & Shortlist Action', () => {
    // Recruiter-specific profile navigation
    assert.match(jsContent, /\/app\/recruiter\/candidate-profile\/candidate-profile\.html\?id=/i,
        'Candidate cards for recruiters must link to recruiter candidate profile page');

    // Recruiter match score pill
    assert.match(jsContent, /srch-score-pill/i, 'Candidate cards must render match score pill for recruiters');

    // Recruiter candidate shortlisting action
    assert.match(jsContent, /srch-shortlist-btn/i, 'Candidate cards must render shortlist button');
    assert.match(jsContent, /\/api\/v1\/recommendations\/candidates\/.*\/save/i,
        'Shortlist button must invoke candidate save endpoint');

    // Current company & experience
    assert.match(jsContent, /person\.currentCompany/i, 'Candidate cards must render current company');
    assert.match(jsContent, /person\.experienceYears/i, 'Candidate cards must render experience years');
});

test('Module 39 - 5. Requisition Management Integration in Job Search', () => {
    // Renders department if available
    assert.match(jsContent, /job\.department/i, 'Job cards must render department when present');

    // Renders Manage Requisition link for recruiters
    assert.match(jsContent, /\/app\/recruiter\/job-details\/job-details\.html\?id=/i,
        'Job cards for recruiters must link to recruiter job details management page');
    assert.match(jsContent, /Manage Requisition/i, 'Job cards must display "Manage Requisition" text for recruiters');
});

test('Module 39 - 6. Recruitment Content & Document Search Rendering', () => {
    // formatFileSize helper
    assert.match(jsContent, /function formatFileSize\s*\(bytes\)/i, 'search.js must define formatFileSize helper');

    // Document category, original filename, fileSize, verificationStatus
    assert.match(jsContent, /doc\.documentCategory/i, 'Document cards must check documentCategory');
    assert.match(jsContent, /doc\.originalFilename/i, 'Document cards must render originalFilename');
    assert.match(jsContent, /doc\.verificationStatus/i, 'Document cards must render verificationStatus');

    // Candidate profile link associated with document
    assert.match(jsContent, /srch-doc-candidate-link/i, 'Document cards must render candidate link when doc.candidateId is present');
});

test('Module 39 - 7. HTML Escaping & XSS Defense', () => {
    assert.match(jsContent, /escapeHtml\(person\.currentCompany\)/i, 'Candidate current company must be escaped');
    assert.match(jsContent, /escapeHtml\(job\.department\)/i, 'Job department must be escaped');
    assert.match(jsContent, /escapeHtml\(doc\.originalFilename\)/i, 'Document original filename must be escaped');
    assert.match(jsContent, /escapeHtml\(doc\.verificationStatus\)/i, 'Document verification status must be escaped');
});

test('Module 39 - 8. Recruiter Search CSS Styling Rules', () => {
    assert.match(cssContent, /\.srch-shortlist-btn/i, 'search.css must define .srch-shortlist-btn');
    assert.match(cssContent, /\.srch-score-pill/i, 'search.css must define .srch-score-pill');
    assert.match(cssContent, /\.srch-doc-candidate-link/i, 'search.css must define .srch-doc-candidate-link');
});

