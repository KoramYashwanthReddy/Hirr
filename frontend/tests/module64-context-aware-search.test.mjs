import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 64 Test Suite
 * Context-Aware Search Query Understanding and Interpretation Frontend Verification
 *
 * Verifies:
 * 1. API client endpoints in search.api.js (interpretContextualQuery, executeContextualQuery, etc.)
 * 2. Active Search Context Bar structure and accessibility in search.html
 * 3. CSS styling rules for context chips, badges, and clarification alert in search.css
 * 4. JavaScript session context management and reactive chip event handlers in search.js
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

test('Module 64 - 1. API Client Contracts in search.api.js', () => {
    assert.match(apiContent, /interpretContextualQuery\s*\(/, 'search.api.js must export interpretContextualQuery');
    assert.match(apiContent, /\/api\/v1\/search\/context\/interpret/, 'interpretContextualQuery must call /api/v1/search/context/interpret');
    assert.match(apiContent, /executeContextualQuery\s*\(/, 'search.api.js must export executeContextualQuery');
    assert.match(apiContent, /\/api\/v1\/search\/context\/execute/, 'executeContextualQuery must call /api/v1/search/context/execute');
    assert.match(apiContent, /getSessionContext\s*\(/, 'search.api.js must export getSessionContext');
    assert.match(apiContent, /\/api\/v1\/search\/context\/session/, 'getSessionContext must call /api/v1/search/context/session');
    assert.match(apiContent, /resetSessionContext\s*\(/, 'search.api.js must export resetSessionContext');
    assert.match(apiContent, /\/api\/v1\/search\/context\/reset/, 'resetSessionContext must call /api/v1/search/context/reset');
    assert.match(apiContent, /restoreSessionContext\s*\(/, 'search.api.js must export restoreSessionContext');
    assert.match(apiContent, /\/api\/v1\/search\/context\/restore/, 'restoreSessionContext must call /api/v1/search/context/restore');
    assert.match(apiContent, /removeContextCondition\s*\(/, 'search.api.js must export removeContextCondition');
    assert.match(apiContent, /\/api\/v1\/search\/context\/conditions/, 'removeContextCondition must call /api/v1/search/context/conditions');
});

test('Module 64 - 2. Active Search Context Bar DOM Structure and Accessibility', () => {
    assert.match(htmlContent, /id=["']srch-context-bar["']/i, 'search.html must contain srch-context-bar');
    assert.match(htmlContent, /id=["']srch-context-label["']/i, 'search.html must contain srch-context-label');
    assert.match(htmlContent, /id=["']srch-context-op-badge["']/i, 'search.html must contain srch-context-op-badge');
    assert.match(htmlContent, /id=["']srch-btn-context-undo["']/i, 'search.html must contain srch-btn-context-undo');
    assert.match(htmlContent, /id=["']srch-btn-context-reset["']/i, 'search.html must contain srch-btn-context-reset');
    assert.match(htmlContent, /id=["']srch-context-chips["']/i, 'search.html must contain srch-context-chips');
    assert.match(htmlContent, /id=["']srch-context-clarification["']/i, 'search.html must contain srch-context-clarification');
});

test('Module 64 - 3. CSS Styling Rules in search.css', () => {
    assert.match(cssContent, /\.srch-context-bar/, 'CSS must style srch-context-bar');
    assert.match(cssContent, /\.srch-context-chip/, 'CSS must style srch-context-chip');
    assert.match(cssContent, /\.srch-context-op-badge/, 'CSS must style srch-context-op-badge');
    assert.match(cssContent, /\.srch-context-clarification/, 'CSS must style srch-context-clarification');
});

test('Module 64 - 4. JavaScript Context Wiring and Event Handlers in search.js', () => {
    assert.match(jsContent, /async function initContextAwareSearch\s*\(/, 'search.js must define initContextAwareSearch');
    assert.match(jsContent, /function renderContextChips\s*\(/, 'search.js must define renderContextChips');
    assert.match(jsContent, /function createChip\s*\(/, 'search.js must define createChip');
});

