import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 65 Test Suite
 * Advanced Dynamic Filters and Multi-Criteria Query Composition Frontend Verification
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

test('Module 65 - 1. API Client Contracts in search.api.js', () => {
    assert.match(apiContent, /getFilterDefinitions\s*\(/, 'search.api.js must export getFilterDefinitions');
    assert.match(apiContent, /\/api\/v1\/search\/filters\/definitions/, 'getFilterDefinitions must call /api/v1/search/filters/definitions');
    assert.match(apiContent, /validateFilterExpression\s*\(/, 'search.api.js must export validateFilterExpression');
    assert.match(apiContent, /\/api\/v1\/search\/filters\/validate/, 'validateFilterExpression must call /api/v1/search/filters/validate');
    assert.match(apiContent, /previewFilterExpression\s*\(/, 'search.api.js must export previewFilterExpression');
    assert.match(apiContent, /\/api\/v1\/search\/filters\/preview/, 'previewFilterExpression must call /api/v1/search/filters/preview');
    assert.match(apiContent, /executeDynamicFilterSearch\s*\(/, 'search.api.js must export executeDynamicFilterSearch');
    assert.match(apiContent, /\/api\/v1\/search\/filters\/execute/, 'executeDynamicFilterSearch must call /api/v1/search/filters/execute');
    assert.match(apiContent, /getFilterFacets\s*\(/, 'search.api.js must export getFilterFacets');
    assert.match(apiContent, /\/api\/v1\/search\/filters\/facets/, 'getFilterFacets must call /api/v1/search/filters/facets');
});

test('Module 65 - 2. Dynamic Filters DOM Elements and Controls in search.html', () => {
    assert.match(htmlContent, /id=["']srch-btn-open-dynamic-filters["']/i, 'search.html must have Dynamic Filters button');
    assert.match(htmlContent, /id=["']srch-active-filters-bar["']/i, 'search.html must have active filters bar');
    assert.match(htmlContent, /id=["']srch-active-filters-chips["']/i, 'search.html must have active filter chips container');
    assert.match(htmlContent, /id=["']srch-btn-clear-all-filters["']/i, 'search.html must have Clear All button');
    assert.match(htmlContent, /id=["']srch-dynamic-filters-modal["']/i, 'search.html must have Dynamic Filters modal');
    assert.match(htmlContent, /id=["']srch-df-combinator["']/i, 'search.html must have group combinator select');
    assert.match(htmlContent, /id=["']srch-df-field["']/i, 'search.html must have field select');
    assert.match(htmlContent, /id=["']srch-df-operator["']/i, 'search.html must have operator select');
    assert.match(htmlContent, /id=["']srch-df-value["']/i, 'search.html must have value input');
    assert.match(htmlContent, /id=["']srch-df-add-rule["']/i, 'search.html must have add rule button');
    assert.match(htmlContent, /id=["']srch-df-rules-container["']/i, 'search.html must have rules container');
    assert.match(htmlContent, /id=["']srch-df-preview-text["']/i, 'search.html must have preview text container');
    assert.match(htmlContent, /id=["']srch-df-preview-boolean["']/i, 'search.html must have preview boolean container');
    assert.match(htmlContent, /id=["']srch-df-apply["']/i, 'search.html must have apply filters button');
    assert.match(htmlContent, /id=["']srch-df-reset["']/i, 'search.html must have reset filters button');
});

test('Module 65 - 3. CSS Styling Rules in search.css', () => {
    assert.match(cssContent, /\.srch-active-filters-bar/, 'CSS must style srch-active-filters-bar');
    assert.match(cssContent, /\.srch-active-filter-chip/, 'CSS must style srch-active-filter-chip');
    assert.match(cssContent, /\.srch-df-modal-card/, 'CSS must style srch-df-modal-card');
    assert.match(cssContent, /\.srch-df-rule-composer/, 'CSS must style srch-df-rule-composer');
    assert.match(cssContent, /\.srch-df-preview-box/, 'CSS must style srch-df-preview-box');
});

test('Module 65 - 4. JavaScript Logic in search.js', () => {
    assert.match(jsContent, /initDynamicFilters\s*\(/, 'search.js must define initDynamicFilters');
    assert.match(jsContent, /loadFilterDefinitionsForDomain\s*\(/, 'search.js must define loadFilterDefinitionsForDomain');
    assert.match(jsContent, /renderDynamicFilterRules\s*\(/, 'search.js must define renderDynamicFilterRules');
    assert.match(jsContent, /updateFilterPreview\s*\(/, 'search.js must define updateFilterPreview');
    assert.match(jsContent, /renderActiveDynamicFilterChips\s*\(/, 'search.js must define renderActiveDynamicFilterChips');
    assert.match(jsContent, /executeDynamicFilterSearchWorkflow\s*\(/, 'search.js must define executeDynamicFilterSearchWorkflow');
});

