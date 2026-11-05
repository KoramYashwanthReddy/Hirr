import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 71 Test Suite
 * Personalized Search Preferences and Relevance Optimization Frontend Verification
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

test('Module 71 - 1. API Client Contracts in search.api.js', () => {
    assert.match(apiContent, /getSearchPreferences\s*\(/, 'search.api.js must export getSearchPreferences');
    assert.match(apiContent, /\/api\/v1\/search\/preferences/, 'getSearchPreferences must call /api/v1/search/preferences');
    assert.match(apiContent, /updateSearchPreferences\s*\(/, 'search.api.js must export updateSearchPreferences');
    assert.match(apiContent, /updatePreferenceCategory\s*\(/, 'search.api.js must export updatePreferenceCategory');
    assert.match(apiContent, /\/api\/v1\/search\/preferences\/category\//, 'updatePreferenceCategory must call /api/v1/search/preferences/category/{category}');
    assert.match(apiContent, /resetSearchPreferences\s*\(/, 'search.api.js must export resetSearchPreferences');
    assert.match(apiContent, /togglePersonalization\s*\(/, 'search.api.js must export togglePersonalization');
    assert.match(apiContent, /\/api\/v1\/search\/preferences\/toggle/, 'togglePersonalization must call /api/v1/search/preferences/toggle');
    assert.match(apiContent, /previewPersonalization\s*\(/, 'search.api.js must export previewPersonalization');
    assert.match(apiContent, /\/api\/v1\/search\/preferences\/preview/, 'previewPersonalization must call /api/v1/search/preferences/preview');
    assert.match(apiContent, /getEffectivePreferences\s*\(/, 'search.api.js must export getEffectivePreferences');
    assert.match(apiContent, /\/api\/v1\/search\/preferences\/effective/, 'getEffectivePreferences must call /api/v1/search/preferences/effective');
});

test('Module 71 - 2. Preferences Modal DOM Structure in search.html', () => {
    // Toolbar Trigger Button & Indicator
    assert.match(htmlContent, /id=["']srch-btn-open-preferences["']/i, 'search.html must define search preferences open button');
    assert.match(htmlContent, /id=["']srch-pref-status-dot["']/i, 'search.html must define preferences status dot indicator');

    // Personalization Banner
    assert.match(htmlContent, /id=["']srch-personalization-banner["']/i, 'search.html must define personalization banner');

    // Preferences Modal Dialog
    assert.match(htmlContent, /id=["']srch-preferences-modal["']/i, 'search.html must define preferences modal');
    assert.match(htmlContent, /id=["']srch-pref-close["']/i, 'search.html must define modal close button');
    assert.match(htmlContent, /id=["']srch-pref-master-toggle["']/i, 'search.html must define master personalization toggle');

    // Category Tabs
    assert.match(htmlContent, /id=["']tab-pref-location["']/i, 'search.html must define location tab');
    assert.match(htmlContent, /id=["']tab-pref-employment["']/i, 'search.html must define employment & experience tab');
    assert.match(htmlContent, /id=["']tab-pref-skills["']/i, 'search.html must define skills tab');
    assert.match(htmlContent, /id=["']tab-pref-industry["']/i, 'search.html must define industry & department tab');
    assert.match(htmlContent, /id=["']tab-pref-presentation["']/i, 'search.html must define presentation tab');
    assert.match(htmlContent, /id=["']tab-pref-preview["']/i, 'search.html must define preview tab');

    // Location Preference Controls
    assert.match(htmlContent, /id=["']srch-pref-locations-input["']/i, 'search.html must define preferred locations input');
    assert.match(htmlContent, /id=["']srch-pref-remote-only["']/i, 'search.html must define remote only toggle');
    assert.match(htmlContent, /id=["']srch-pref-location-weight["']/i, 'search.html must define location weight slider');

    // Employment & Experience Controls
    assert.match(htmlContent, /class=["'][^"']*srch-pref-emp-cb[^"']*["']/i, 'search.html must define employment types checkboxes');
    assert.match(htmlContent, /id=["']srch-pref-emp-weight["']/i, 'search.html must define employment weight slider');
    assert.match(htmlContent, /id=["']srch-pref-min-exp["']/i, 'search.html must define min experience input');
    assert.match(htmlContent, /id=["']srch-pref-max-exp["']/i, 'search.html must define max experience input');
    assert.match(htmlContent, /id=["']srch-pref-exp-weight["']/i, 'search.html must define experience weight slider');

    // Skills Controls
    assert.match(htmlContent, /id=["']srch-pref-skills-input["']/i, 'search.html must define preferred skills input');
    assert.match(htmlContent, /id=["']srch-pref-req-skills-input["']/i, 'search.html must define required skills input');
    assert.match(htmlContent, /id=["']srch-pref-skills-weight["']/i, 'search.html must define skill weight slider');

    // Industry & Department Controls
    assert.match(htmlContent, /id=["']srch-pref-industries-input["']/i, 'search.html must define industries input');
    assert.match(htmlContent, /id=["']srch-pref-depts-input["']/i, 'search.html must define departments input');
    assert.match(htmlContent, /id=["']srch-pref-industry-weight["']/i, 'search.html must define industry weight slider');

    // Presentation Controls
    assert.match(htmlContent, /id=["']srch-pref-default-sort["']/i, 'search.html must define default sort select');
    assert.match(htmlContent, /id=["']srch-pref-default-pagesize["']/i, 'search.html must define default page size select');
    assert.match(htmlContent, /id=["']srch-pref-default-domain["']/i, 'search.html must define default domain select');
    assert.match(htmlContent, /id=["']srch-pref-sidebar-open["']/i, 'search.html must define sidebar default open checkbox');
    assert.match(htmlContent, /id=["']srch-pref-compact-view["']/i, 'search.html must define compact card view checkbox');

    // Modal Footer Actions
    assert.match(htmlContent, /id=["']srch-pref-reset-btn["']/i, 'search.html must define reset preferences button');
    assert.match(htmlContent, /id=["']srch-pref-save-all-btn["']/i, 'search.html must define save all preferences button');
});

test('Module 71 - 3. CSS Styling Rules in search.css', () => {
    assert.match(cssContent, /\.srch-pref-dot/, 'search.css must style status dot indicator');
    assert.match(cssContent, /\.srch-personalization-banner/, 'search.css must style personalization banner');
    assert.match(cssContent, /\.srch-pref-tabs-bar/, 'search.css must style preference tabs bar');
    assert.match(cssContent, /\.srch-pref-tab/, 'search.css must style preference tab');
    assert.match(cssContent, /\.srch-pref-preview-card/, 'search.css must style preview card');
    assert.match(cssContent, /\.srch-personalized-badge/, 'search.css must style personalized result badge');
});

test('Module 71 - 4. JavaScript Logic in search.js', () => {
    assert.match(jsContent, /initPersonalizationPreferences\s*\(/, 'search.js must implement initPersonalizationPreferences');
    assert.match(jsContent, /loadAndApplySearchPreferences\s*\(/, 'search.js must implement loadAndApplySearchPreferences');
    assert.match(jsContent, /populatePreferencesForm\s*\(/, 'search.js must implement populatePreferencesForm');
    assert.match(jsContent, /updatePersonalizationUiState\s*\(/, 'search.js must implement updatePersonalizationUiState');
    assert.match(jsContent, /wirePreferenceSliders\s*\(/, 'search.js must implement wirePreferenceSliders');
    assert.match(jsContent, /wirePreferenceSaveButtons\s*\(/, 'search.js must implement wirePreferenceSaveButtons');
});
