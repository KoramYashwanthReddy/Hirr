import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 70 Test Suite
 * Recruitment Search Result Comparison and Evaluation Frontend Verification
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

test('Module 70 - 1. API Client Contracts in search.api.js', () => {
    assert.match(apiContent, /evaluateCandidateComparison\s*\(/, 'search.api.js must export evaluateCandidateComparison');
    assert.match(apiContent, /\/api\/v1\/search\/comparison\/evaluate/, 'evaluateCandidateComparison must call /api/v1/search/comparison/evaluate');
    assert.match(apiContent, /saveCandidateComparison\s*\(/, 'search.api.js must export saveCandidateComparison');
    assert.match(apiContent, /\/api\/v1\/search\/comparison\/save/, 'saveCandidateComparison must call /api/v1/search/comparison/save');
    assert.match(apiContent, /getSavedCandidateComparisons\s*\(/, 'search.api.js must export getSavedCandidateComparisons');
    assert.match(apiContent, /\/api\/v1\/search\/comparison\/saved/, 'getSavedCandidateComparisons must call /api/v1/search/comparison/saved');
    assert.match(apiContent, /getSavedCandidateComparisonById\s*\(/, 'search.api.js must export getSavedCandidateComparisonById');
    assert.match(apiContent, /deleteSavedCandidateComparison\s*\(/, 'search.api.js must export deleteSavedCandidateComparison');
    assert.match(apiContent, /exportCandidateComparisonCsv\s*\(/, 'search.api.js must export exportCandidateComparisonCsv');
    assert.match(apiContent, /\/api\/v1\/search\/comparison\/export/, 'exportCandidateComparisonCsv must call /api/v1/search/comparison/export');
});

test('Module 70 - 2. Comparison Evaluation Modal DOM Structure in search.html', () => {
    // Action Trigger Button on floating comparison bar
    assert.match(htmlContent, /id=["']srch-eval-compare-trigger-btn["']/i, 'search.html must define evaluate comparison trigger button');

    // Comparison Evaluation Modal Dialog
    assert.match(htmlContent, /id=["']srch-comparison-eval-modal["']/i, 'search.html must define comparison evaluation modal');
    assert.match(htmlContent, /id=["']srch-eval-modal-title["']/i, 'search.html must define modal title');
    assert.match(htmlContent, /id=["']srch-eval-close["']/i, 'search.html must define modal close button');
    assert.match(htmlContent, /id=["']srch-eval-job-badge["']/i, 'search.html must define job requisition badge');
    assert.match(htmlContent, /id=["']srch-eval-cohort-chips["']/i, 'search.html must define cohort chips element');

    // Stat Summary Cards
    assert.match(htmlContent, /id=["']srch-eval-stat-candidates["']/i, 'search.html must define candidates count card');
    assert.match(htmlContent, /id=["']srch-eval-stat-avg-score["']/i, 'search.html must define avg score card');
    assert.match(htmlContent, /id=["']srch-eval-stat-eligible["']/i, 'search.html must define eligible count card');
    assert.match(htmlContent, /id=["']srch-eval-stat-review["']/i, 'search.html must define review count card');
    assert.match(htmlContent, /id=["']srch-eval-summary-banner["']/i, 'search.html must define summary banner');

    // Tabs & Panels
    assert.match(htmlContent, /id=["']tab-eval-matrix["']/i, 'search.html must define matrix tab');
    assert.match(htmlContent, /id=["']tab-eval-insights["']/i, 'search.html must define insights tab');
    assert.match(htmlContent, /id=["']tab-eval-candidates["']/i, 'search.html must define candidates tab');
    assert.match(htmlContent, /id=["']tab-eval-saved["']/i, 'search.html must define saved tab');

    assert.match(htmlContent, /id=["']srch-eval-matrix-table["']/i, 'search.html must define evaluation matrix table');
    assert.match(htmlContent, /id=["']srch-eval-insights-list["']/i, 'search.html must define comparative insights list');
    assert.match(htmlContent, /id=["']srch-eval-candidates-grid["']/i, 'search.html must define candidate cards grid');
    assert.match(htmlContent, /id=["']srch-eval-saved-list["']/i, 'search.html must define saved snapshots list');

    // Actions & Dialog
    assert.match(htmlContent, /id=["']srch-eval-save-btn["']/i, 'search.html must define save snapshot button');
    assert.match(htmlContent, /id=["']srch-eval-export-btn["']/i, 'search.html must define export CSV button');
    assert.match(htmlContent, /id=["']srch-save-comp-dialog["']/i, 'search.html must define save comparison dialog');
    assert.match(htmlContent, /id=["']srch-save-comp-name["']/i, 'search.html must define save comparison name input');
    assert.match(htmlContent, /id=["']srch-save-comp-submit["']/i, 'search.html must define save comparison submit button');
});

test('Module 70 - 3. CSS Styling Rules in search.css', () => {
    assert.match(cssContent, /\.srch-eval-modal-card/, 'search.css must style evaluation modal card');
    assert.match(cssContent, /\.srch-eval-context-bar/, 'search.css must style evaluation context bar');
    assert.match(cssContent, /\.srch-eval-job-pill/, 'search.css must style target job pill');
    assert.match(cssContent, /\.srch-eval-matrix-table/, 'search.css must style side-by-side matrix table');
    assert.match(cssContent, /\.srch-eval-insights-grid/, 'search.css must style insights grid');
    assert.match(cssContent, /\.srch-insight-card/, 'search.css must style insight cards');
    assert.match(cssContent, /\.srch-insight-pill/, 'search.css must style insight type pills');
    assert.match(cssContent, /\.srch-eval-saved-container/, 'search.css must style saved comparisons container');
    assert.match(cssContent, /\.srch-saved-comp-card/, 'search.css must style saved comparison card');
});

test('Module 70 - 4. JavaScript Logic in search.js', () => {
    assert.match(jsContent, /initComparisonEvaluationModal\s*\(/, 'search.js must define initComparisonEvaluationModal');
    assert.match(jsContent, /openComparisonEvaluationModal\s*\(/, 'search.js must define openComparisonEvaluationModal');
    assert.match(jsContent, /populateEvaluationModal\s*\(/, 'search.js must define populateEvaluationModal');
    assert.match(jsContent, /renderComparisonMatrix\s*\(/, 'search.js must define renderComparisonMatrix');
    assert.match(jsContent, /renderComparativeInsights\s*\(/, 'search.js must define renderComparativeInsights');
    assert.match(jsContent, /renderComparisonCandidateCards\s*\(/, 'search.js must define renderComparisonCandidateCards');
    assert.match(jsContent, /loadAndRenderSavedComparisons\s*\(/, 'search.js must define loadAndRenderSavedComparisons');
    assert.match(jsContent, /handleSaveComparisonSubmit\s*\(/, 'search.js must define handleSaveComparisonSubmit');
    assert.match(jsContent, /handleExportCsv\s*\(/, 'search.js must define handleExportCsv');
});

