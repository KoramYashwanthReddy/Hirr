import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 69 Test Suite
 * Cross-Profile Skill and Competency Matching Frontend Verification
 */

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const HTML_PATH = path.resolve(__dirname, '../app/user/search/search.html');
const CSS_PATH = path.resolve(__dirname, '../app/user/search/search.css');
const JS_PATH = path.resolve(__dirname, '../app/user/search/search.js');
const API_PATH = path.resolve(__dirname, '../app/user/search/search.api.js');

const htmlContent = fs.readFileSync(HTML_PATH, 'utf-8');
const cssContent = fs.readFileSync(CSS_PATH, 'utf-8');
const jsContent = fs.readFileSync(JS_PATH, 'utf-8');
const apiContent = fs.readFileSync(API_PATH, 'utf-8');

test('Module 69 - 1. API Client Contracts in search.api.js', () => {
    assert.match(apiContent, /compareCandidateProfiles\s*\(/, 'search.api.js must export compareCandidateProfiles');
    assert.match(apiContent, /\/api\/v1\/search\/cross-profile\/compare-profiles/, 'compareCandidateProfiles must call /api/v1/search/cross-profile/compare-profiles');
    assert.match(apiContent, /compareCandidatesAgainstJob\s*\(/, 'search.api.js must export compareCandidatesAgainstJob');
    assert.match(apiContent, /\/api\/v1\/search\/cross-profile\/compare-against-job/, 'compareCandidatesAgainstJob must call /api/v1/search/cross-profile/compare-against-job');
    assert.match(apiContent, /getCompetencyFramework\s*\(/, 'search.api.js must export getCompetencyFramework');
    assert.match(apiContent, /\/api\/v1\/search\/cross-profile\/competency-framework/, 'getCompetencyFramework must call /api/v1/search/cross-profile/competency-framework');
});

test('Module 69 - 2. Cross-Profile Modal & Comparison Bar DOM Structure in search.html', () => {
    // Floating comparison bar
    assert.match(htmlContent, /id=["']srch-compare-bar["']/i, 'search.html must define floating comparison action bar');
    assert.match(htmlContent, /id=["']srch-compare-count-text["']/i, 'search.html must define comparison count indicator');
    assert.match(htmlContent, /id=["']srch-compare-clear-btn["']/i, 'search.html must define clear selection button');
    assert.match(htmlContent, /id=["']srch-compare-trigger-btn["']/i, 'search.html must define compare trigger button');

    // Cross-Profile Modal
    assert.match(htmlContent, /id=["']srch-cross-profile-modal["']/i, 'search.html must define cross-profile modal');
    assert.match(htmlContent, /role=["']dialog["']/i, 'Cross-profile modal must have role=dialog');
    assert.match(htmlContent, /aria-modal=["']true["']/i, 'Cross-profile modal must have aria-modal=true');
    assert.match(htmlContent, /id=["']srch-cross-modal-title["']/i, 'search.html must define modal title');
    assert.match(htmlContent, /id=["']srch-cross-close["']/i, 'search.html must define close button');
    assert.match(htmlContent, /id=["']srch-cross-cohort-chips["']/i, 'search.html must define cohort chips container');

    // Stat Summary Cards
    assert.match(htmlContent, /id=["']srch-cross-stat-shared["']/i, 'search.html must define shared skills stat card');
    assert.match(htmlContent, /id=["']srch-cross-stat-subset["']/i, 'search.html must define shared subset stat card');
    assert.match(htmlContent, /id=["']srch-cross-stat-unique["']/i, 'search.html must define unique strengths stat card');
    assert.match(htmlContent, /id=["']srch-cross-stat-comp-pct["']/i, 'search.html must define competency coverage stat card');

    // Matrix Table & Tabs
    assert.match(htmlContent, /id=["']srch-cp-matrix-table["']/i, 'search.html must define comparison matrix table');
    assert.match(htmlContent, /id=["']tab-cp-matrix["']/i, 'search.html must define matrix tab button');
    assert.match(htmlContent, /id=["']tab-cp-competencies["']/i, 'search.html must define competencies tab button');
    assert.match(htmlContent, /id=["']tab-cp-candidates["']/i, 'search.html must define candidate breakdown tab button');
});

test('Module 69 - 3. CSS Styling Rules in search.css', () => {
    assert.match(cssContent, /\.srch-compare-bar/, 'search.css must style floating compare bar');
    assert.match(cssContent, /\.srch-cand-select-cb/, 'search.css must style candidate selection checkbox');
    assert.match(cssContent, /\.srch-cp-trigger-btn/, 'search.css must style cross-profile trigger button');
    assert.match(cssContent, /\.srch-cross-modal-card/, 'search.css must style modal card');
    assert.match(cssContent, /\.srch-cp-stat-grid/, 'search.css must style stat grid');
    assert.match(cssContent, /\.srch-cp-matrix-table/, 'search.css must style comparison matrix table');
    assert.match(cssContent, /\.srch-cp-status-pill/, 'search.css must style comparison status pills');
    assert.match(cssContent, /\.srch-cp-pill-shared/, 'search.css must style shared pill');
    assert.match(cssContent, /\.srch-cp-pill-unique/, 'search.css must style unique pill');
});

test('Module 69 - 4. JavaScript Logic in search.js', () => {
    assert.match(jsContent, /initCrossProfileModal\s*\(/, 'search.js must define initCrossProfileModal');
    assert.match(jsContent, /openCrossProfileModal\s*\(/, 'search.js must define openCrossProfileModal');
    assert.match(jsContent, /updateCompareBarUI\s*\(/, 'search.js must define updateCompareBarUI');
    assert.match(jsContent, /renderCrossProfileMatrix\s*\(/, 'search.js must define renderCrossProfileMatrix');
    assert.match(jsContent, /srch-cand-select-cb/, 'search.js must wire srch-cand-select-cb checkboxes');
    assert.match(jsContent, /srch-cp-trigger-btn/, 'search.js must wire srch-cp-trigger-btn buttons');
});

