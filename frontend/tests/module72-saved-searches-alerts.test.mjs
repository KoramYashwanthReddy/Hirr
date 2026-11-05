import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 72 Test Suite
 * Saved Searches and Automated Search Alerts Frontend Verification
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

test('Module 72 - 1. API Client Contracts in search.api.js', () => {
    assert.match(apiContent, /getSavedSearches\s*\(/, 'search.api.js must export getSavedSearches');
    assert.match(apiContent, /\/api\/v1\/search\/saved/, 'getSavedSearches must query /api/v1/search/saved');
    
    assert.match(apiContent, /createSavedSearch\s*\(/, 'search.api.js must export createSavedSearch');
    assert.match(apiContent, /getSavedSearch\s*\(/, 'search.api.js must export getSavedSearch');
    assert.match(apiContent, /updateSavedSearch\s*\(/, 'search.api.js must export updateSavedSearch');
    assert.match(apiContent, /duplicateSavedSearch\s*\(/, 'search.api.js must export duplicateSavedSearch');
    assert.match(apiContent, /\/api\/v1\/search\/saved\/\$\{encodeURIComponent\((?:savedSearchId|searchId)\)\}\/duplicate/, 'duplicateSavedSearch must call duplicate endpoint');
    
    assert.match(apiContent, /deleteSavedSearch\s*\(/, 'search.api.js must export deleteSavedSearch');
    assert.match(apiContent, /executeSavedSearch\s*\(/, 'search.api.js must export executeSavedSearch');
    assert.match(apiContent, /\/api\/v1\/search\/saved\/\$\{encodeURIComponent\((?:savedSearchId|searchId)\)\}\/execute/, 'executeSavedSearch must call execute endpoint');
    
    assert.match(apiContent, /updateSearchAlert\s*\(/, 'search.api.js must export updateSearchAlert');
    assert.match(apiContent, /\/api\/v1\/search\/saved\/\$\{encodeURIComponent\((?:savedSearchId|searchId)\)\}\/alert/, 'updateSearchAlert must call alert endpoint');
    
    assert.match(apiContent, /getSearchAlertHistory\s*\(/, 'search.api.js must export getSearchAlertHistory');
    assert.match(apiContent, /\/api\/v1\/search\/saved\/\$\{encodeURIComponent\((?:savedSearchId|searchId)\)\}\/history/, 'getSearchAlertHistory must call history endpoint');
    
    assert.match(apiContent, /evaluateSearchAlertNow\s*\(/, 'search.api.js must export evaluateSearchAlertNow');
    assert.match(apiContent, /\/api\/v1\/search\/saved\/\$\{encodeURIComponent\((?:savedSearchId|searchId)\)\}\/evaluate-now/, 'evaluateSearchAlertNow must call evaluate-now endpoint');
});

test('Module 72 - 2. DOM Elements and Modals in search.html', () => {
    // Toolbar trigger button
    assert.match(htmlContent, /id=["']srch-btn-save-search["']/i, 'search.html must define Save Search trigger button');
    
    // Left sidebar automated alert toggle
    assert.match(htmlContent, /id=["']srch-toggle-alert["']/i, 'search.html must define search alert toggle in sidebar');

    // Save Search Modal
    assert.match(htmlContent, /id=["']srch-save-search-modal["']/i, 'search.html must define save search modal dialog');
    assert.match(htmlContent, /id=["']srch-save-search-title["']/i, 'search.html must define modal title');
    assert.match(htmlContent, /id=["']srch-save-search-close["']/i, 'search.html must define close button');
    assert.match(htmlContent, /id=["']srch-save-search-name["']/i, 'search.html must define name input field');
    assert.match(htmlContent, /id=["']srch-save-search-desc["']/i, 'search.html must define notes/description textarea');

    // Search Definition Snapshot Preview
    assert.match(htmlContent, /id=["']srch-save-search-preview["']/i, 'search.html must define search definition preview container');
    assert.match(htmlContent, /id=["']srch-save-preview-domain["']/i, 'search.html must define preview domain pill');
    assert.match(htmlContent, /id=["']srch-save-preview-query["']/i, 'search.html must define preview query pill');
    assert.match(htmlContent, /id=["']srch-save-preview-loc["']/i, 'search.html must define preview location pill');
    assert.match(htmlContent, /id=["']srch-save-preview-mode["']/i, 'search.html must define preview mode pill');

    // Alert Configuration Controls
    assert.match(htmlContent, /id=["']srch-save-search-alert-toggle["']/i, 'search.html must define automated alert toggle in modal');
    assert.match(htmlContent, /id=["']srch-save-alert-details["']/i, 'search.html must define alert details container');
    assert.match(htmlContent, /id=["']srch-save-search-alert-freq["']/i, 'search.html must define alert frequency select');
    assert.match(htmlContent, /id=["']srch-save-search-alert-channel["']/i, 'search.html must define notification channel select');
    assert.match(htmlContent, /id=["']srch-save-search-submit["']/i, 'search.html must define submit save button');
    assert.match(htmlContent, /id=["']srch-save-search-cancel["']/i, 'search.html must define cancel button');

    // Saved Searches & Alerts Workspace Modal
    assert.match(htmlContent, /id=["']srch-saved-queries-modal["']/i, 'search.html must define saved searches workspace modal');
    assert.match(htmlContent, /id=["']saved-searches-list["']/i, 'search.html must define saved searches list container');
    assert.match(htmlContent, /id=["']saved-domain-filter["']/i, 'search.html must define saved search domain filter dropdown');
    assert.match(htmlContent, /id=["']saved-searches-count-badge["']/i, 'search.html must define saved searches count badge');

    // Alert History Modal
    assert.match(htmlContent, /id=["']srch-alert-history-modal["']/i, 'search.html must define alert execution history modal');
    assert.match(htmlContent, /id=["']srch-alert-history-close["']/i, 'search.html must define history close button');
    assert.match(htmlContent, /id=["']srch-alert-history-table-container["']/i, 'search.html must define history table container');
    assert.match(htmlContent, /id=["']srch-alert-history-tbody["']/i, 'search.html must define history table tbody');
    assert.match(htmlContent, /id=["']srch-alert-history-empty["']/i, 'search.html must define history empty state placeholder');
});

test('Module 72 - 3. CSS Styling Rules in search.css', () => {
    assert.match(cssContent, /\.srch-save-preview-box/, 'search.css must style search definition preview box');
    assert.match(cssContent, /\.srch-save-preview-pill/, 'search.css must style preview snapshot pill');
    assert.match(cssContent, /\.saved-searches-list/, 'search.css must style saved searches list');
    assert.match(cssContent, /\.srch-saved-card/, 'search.css must style individual saved search card');
    assert.match(cssContent, /\.srch-saved-header-row/, 'search.css must style card header row');
    assert.match(cssContent, /\.srch-saved-title/, 'search.css must style saved search title');
    assert.match(cssContent, /\.srch-saved-domain-badge/, 'search.css must style saved search domain badge');
    assert.match(cssContent, /\.srch-badge-alert-active/, 'search.css must style active alert badge');
    assert.match(cssContent, /\.srch-badge-alert-paused/, 'search.css must style paused alert badge');
    assert.match(cssContent, /\.srch-saved-desc-text/, 'search.css must style saved search description text');
    assert.match(cssContent, /\.srch-saved-query-text/, 'search.css must style query summary block');
    assert.match(cssContent, /\.srch-saved-meta-row/, 'search.css must style meta information row');
    assert.match(cssContent, /\.srch-saved-actions/, 'search.css must style card action buttons');
    assert.match(cssContent, /\.srch-status-pill/, 'search.css must style history status pill');
});

test('Module 72 - 4. JavaScript Logic in search.js', () => {
    assert.match(jsContent, /initSavedSearchAndAlerts\s*\(/, 'search.js must define initSavedSearchAndAlerts');
    assert.match(jsContent, /openSaveSearchModal\s*\(/, 'search.js must define openSaveSearchModal');
    assert.match(jsContent, /handleSaveSearchSubmit\s*\(/, 'search.js must define handleSaveSearchSubmit');
    assert.match(jsContent, /loadAndRenderSavedSearches\s*\(/, 'search.js must define loadAndRenderSavedSearches');
    assert.match(jsContent, /loadAndRenderAlertHistory\s*\(/, 'search.js must define loadAndRenderAlertHistory');
    assert.match(jsContent, /searchApi\.createSavedSearch/, 'search.js must call searchApi.createSavedSearch');
    assert.match(jsContent, /searchApi\.getSavedSearches/, 'search.js must call searchApi.getSavedSearches');
    assert.match(jsContent, /searchApi\.executeSavedSearch/, 'search.js must call searchApi.executeSavedSearch');
    assert.match(jsContent, /searchApi\.updateSearchAlert/, 'search.js must call searchApi.updateSearchAlert');
    assert.match(jsContent, /searchApi\.getSearchAlertHistory/, 'search.js must call searchApi.getSearchAlertHistory');
    assert.match(jsContent, /searchApi\.evaluateSearchAlertNow/, 'search.js must call searchApi.evaluateSearchAlertNow');
    assert.match(jsContent, /searchApi\.duplicateSavedSearch/, 'search.js must call searchApi.duplicateSavedSearch');
    assert.match(jsContent, /searchApi\.deleteSavedSearch/, 'search.js must call searchApi.deleteSavedSearch');
});
