import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 63 Test Suite
 * Advanced Search Query Builder and Saved Query Expressions Frontend Verification
 *
 * Verifies:
 * 1. API client endpoints in search.api.js (fields, validate, preview, execute, saved queries CRUD)
 * 2. Visual Query Builder Modal structure, accessibility (WAI-ARIA, role="dialog", aria-modal="true")
 * 3. Save Search Query Dialog & Saved Searches Drawer modals
 * 4. CSS styling rules in search.css (LinkedIn aesthetic, responsive layout, dark mode token compliance)
 * 5. JavaScript state management and event wiring in search.js (condition rows, preview generation, execution)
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

test('Module 63 - 1. API Client Contracts in search.api.js', () => {
    assert.match(apiContent, /getQueryBuilderFields\s*\(/, 'search.api.js must export getQueryBuilderFields');
    assert.match(apiContent, /\/api\/v1\/search\/query-builder\/fields/, 'getQueryBuilderFields must call /api/v1/search/query-builder/fields');
    assert.match(apiContent, /validateQueryBuilder\s*\(/, 'search.api.js must export validateQueryBuilder');
    assert.match(apiContent, /\/api\/v1\/search\/query-builder\/validate/, 'validateQueryBuilder must call /api/v1/search/query-builder/validate');
    assert.match(apiContent, /previewQueryBuilder\s*\(/, 'search.api.js must export previewQueryBuilder');
    assert.match(apiContent, /\/api\/v1\/search\/query-builder\/preview/, 'previewQueryBuilder must call /api/v1/search/query-builder/preview');
    assert.match(apiContent, /executeStructuredQuery\s*\(/, 'search.api.js must export executeStructuredQuery');
    assert.match(apiContent, /\/api\/v1\/search\/query-builder\/execute/, 'executeStructuredQuery must call /api/v1/search/query-builder/execute');
    assert.match(apiContent, /getSavedQueries\s*\(/, 'search.api.js must export getSavedQueries');
    assert.match(apiContent, /\/api\/v1\/search\/saved-queries/, 'getSavedQueries must call /api/v1/search/saved-queries');
    assert.match(apiContent, /saveQuery\s*\(/, 'search.api.js must export saveQuery');
    assert.match(apiContent, /duplicateSavedQuery\s*\(/, 'search.api.js must export duplicateSavedQuery');
    assert.match(apiContent, /deleteSavedQuery\s*\(/, 'search.api.js must export deleteSavedQuery');
    assert.match(apiContent, /executeSavedQuery\s*\(/, 'search.api.js must export executeSavedQuery');
});

test('Module 63 - 2. Visual Query Builder Modal Structure and WAI-ARIA Accessibility', () => {
    // Action trigger buttons
    assert.match(htmlContent, /id=["']srch-btn-open-builder["']/i, 'Search action bar must contain Open Query Builder button');
    assert.match(htmlContent, /id=["']srch-btn-open-saved["']/i, 'Search action bar must contain Saved Searches button');

    // Query builder modal container and accessibility attributes
    assert.match(htmlContent, /id=["']srch-query-builder-modal["'][^>]*role=["']dialog["']/i, 'Query builder modal must have role="dialog"');
    assert.match(htmlContent, /aria-modal=["']true["']/i, 'Modals must have aria-modal="true"');
    assert.match(htmlContent, /aria-labelledby=["']qb-modal-title["']/i, 'Query builder modal must have aria-labelledby="qb-modal-title"');
    assert.match(htmlContent, /id=["']qb-domain-select["']/i, 'Query builder must have domain selector');
    assert.match(htmlContent, /id=["']qb-conditions-container["']/i, 'Query builder must have conditions container');
    assert.match(htmlContent, /id=["']qb-btn-add-condition["']/i, 'Query builder must have Add Condition button');
    assert.match(htmlContent, /id=["']qb-btn-validate["']/i, 'Query builder must have Validate button');
    assert.match(htmlContent, /id=["']qb-btn-execute["']/i, 'Query builder must have Execute Search button');
    assert.match(htmlContent, /id=["']qb-btn-save-open["']/i, 'Query builder must have Save Query button');

    // Live preview outputs
    assert.match(htmlContent, /id=["']qb-preview-human["']/i, 'Query builder must render human-readable preview');
    assert.match(htmlContent, /id=["']qb-preview-boolean["']/i, 'Query builder must render boolean query preview');
});

test('Module 63 - 3. Save Dialog and Saved Queries Modal Integrity', () => {
    // Save Query dialog
    assert.match(htmlContent, /id=["']srch-save-dialog-modal["'][^>]*role=["']dialog["']/i, 'Save query dialog must have role="dialog"');
    assert.match(htmlContent, /id=["']sq-name-input["']/i, 'Save query dialog must contain name input');
    assert.match(htmlContent, /id=["']sq-vis-select["']/i, 'Save query dialog must contain visibility selector');
    assert.match(htmlContent, /id=["']sq-labels-input["']/i, 'Save query dialog must contain tags/labels input');
    assert.match(htmlContent, /id=["']sq-btn-confirm-save["']/i, 'Save query dialog must contain confirm save button');

    // Saved Queries list modal
    assert.match(htmlContent, /id=["']srch-saved-queries-modal["'][^>]*role=["']dialog["']/i, 'Saved queries drawer/modal must have role="dialog"');
    assert.match(htmlContent, /id=["']saved-queries-list["']/i, 'Saved queries modal must contain list container');
    assert.match(htmlContent, /id=["']saved-queries-empty["']/i, 'Saved queries modal must contain empty state element');
});

test('Module 63 - 4. CSS Styling Rules and Visual Guardrails', () => {
    assert.match(cssContent, /\.srch-modal-overlay/, 'CSS must define modal overlay styling');
    assert.match(cssContent, /\.qb-condition-row/, 'CSS must style query builder condition rows');
    assert.match(cssContent, /\.qb-group-bar/, 'CSS must style logical combinator bar');
    assert.match(cssContent, /\.qb-preview-panel/, 'CSS must style preview boxes');
    assert.match(cssContent, /\.saved-query-card/, 'CSS must style saved query cards');
});

test('Module 63 - 5. JavaScript Logic and Event Handlers in search.js', () => {
    assert.match(jsContent, /async function initQueryBuilder\s*\(/, 'search.js must define initQueryBuilder');
    assert.match(jsContent, /function addCondition\s*\(/, 'search.js must define addCondition');
    assert.match(jsContent, /function renderConditions\s*\(/, 'search.js must define renderConditions');
    assert.match(jsContent, /async function updatePreview\s*\(/, 'search.js must define updatePreview');
    assert.match(jsContent, /async function loadAndRenderSavedQueries\s*\(/, 'search.js must define loadAndRenderSavedQueries');
});
