import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 67 Test Suite
 * Candidate Experience, Qualification, and Eligibility Matching Frontend Verification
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

test('Module 67 - 1. API Client Contracts in search.api.js', () => {
    assert.match(apiContent, /evaluateCandidateEligibility\s*\(/, 'search.api.js must export evaluateCandidateEligibility');
    assert.match(apiContent, /\/api\/v1\/search\/eligibility\/evaluate/, 'evaluateCandidateEligibility must call /api/v1/search/eligibility/evaluate');
    assert.match(apiContent, /evaluateBatchCandidateEligibility\s*\(/, 'search.api.js must export evaluateBatchCandidateEligibility');
    assert.match(apiContent, /\/api\/v1\/search\/eligibility\/batch/, 'evaluateBatchCandidateEligibility must call /api/v1/search/eligibility/batch');
    assert.match(apiContent, /evaluateCombinedCandidate\s*\(/, 'search.api.js must export evaluateCombinedCandidate');
    assert.match(apiContent, /\/api\/v1\/search\/eligibility\/combined/, 'evaluateCombinedCandidate must call /api/v1/search/eligibility/combined');
    assert.match(apiContent, /getQualificationLevels\s*\(/, 'search.api.js must export getQualificationLevels');
    assert.match(apiContent, /\/api\/v1\/search\/eligibility\/levels/, 'getQualificationLevels must call /api/v1/search/eligibility/levels');
});

test('Module 67 - 2. Eligibility Modal DOM Elements and Structure in search.html', () => {
    assert.match(htmlContent, /id=["']srch-eligibility-modal["']/i, 'search.html must define Eligibility modal');
    assert.match(htmlContent, /role=["']dialog["']/i, 'Eligibility modal must have role=dialog');
    assert.match(htmlContent, /aria-modal=["']true["']/i, 'Eligibility modal must have aria-modal=true');
    assert.match(htmlContent, /id=["']srch-el-modal-title["']/i, 'search.html must have eligibility modal title');
    assert.match(htmlContent, /id=["']srch-el-close["']/i, 'search.html must have eligibility close button');
    assert.match(htmlContent, /id=["']srch-el-candidate-name["']/i, 'search.html must have candidate name container');
    assert.match(htmlContent, /id=["']srch-el-job-title["']/i, 'search.html must have job title container');
    assert.match(htmlContent, /id=["']srch-el-overall-status["']/i, 'search.html must have overall status badge');
    assert.match(htmlContent, /id=["']srch-el-status-desc["']/i, 'search.html must have status description element');
    assert.match(htmlContent, /id=["']srch-el-total-exp-val["']/i, 'search.html must have total experience value container');
    assert.match(htmlContent, /id=["']srch-el-rel-exp-val["']/i, 'search.html must have relevant experience value container');
    assert.match(htmlContent, /id=["']srch-el-edu-level["']/i, 'search.html must have highest education level container');
    assert.match(htmlContent, /id=["']srch-el-cert-count["']/i, 'search.html must have certification count container');
    assert.match(htmlContent, /id=["']srch-el-missing-box["']/i, 'search.html must have missing info warning container');
    assert.match(htmlContent, /id=["']srch-el-evidence-list["']/i, 'search.html must have evidence list container');
});

test('Module 67 - 3. CSS Styling Rules in search.css', () => {
    assert.match(cssContent, /\.srch-el-modal-card/, 'CSS must style srch-el-modal-card');
    assert.match(cssContent, /\.srch-el-status-box/, 'CSS must style srch-el-status-box');
    assert.match(cssContent, /\.srch-el-status-badge/, 'CSS must style srch-el-status-badge');
    assert.match(cssContent, /\.srch-el-metrics-grid/, 'CSS must style srch-el-metrics-grid');
    assert.match(cssContent, /\.srch-el-tag-badge/, 'CSS must style srch-el-tag-badge');
    assert.match(cssContent, /\.srch-el-warning-box/, 'CSS must style srch-el-warning-box');
    assert.match(cssContent, /\.srch-el-trigger-btn/, 'CSS must style srch-el-trigger-btn');
});

test('Module 67 - 4. JavaScript Logic in search.js', () => {
    assert.match(jsContent, /initEligibilityModal\s*\(/, 'search.js must define initEligibilityModal');
    assert.match(jsContent, /openEligibilityModal\s*\(/, 'search.js must define openEligibilityModal');
    assert.match(jsContent, /srch-el-trigger-btn/, 'search.js must wire srch-el-trigger-btn on candidate cards');
    assert.match(jsContent, /evaluateCandidateEligibility/, 'search.js must invoke evaluateCandidateEligibility from searchApi');
});

