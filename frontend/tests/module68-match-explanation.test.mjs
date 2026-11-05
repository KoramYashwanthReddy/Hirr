import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 68 Test Suite
 * Candidate Match Explanation and Evidence-Based Scoring Frontend Verification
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

test('Module 68 - 1. API Client Contracts in search.api.js', () => {
    assert.match(apiContent, /evaluateCandidateMatchExplanation\s*\(/, 'search.api.js must export evaluateCandidateMatchExplanation');
    assert.match(apiContent, /\/api\/v1\/search\/match-explanation\/evaluate/, 'evaluateCandidateMatchExplanation must call /api/v1/search/match-explanation/evaluate');
    assert.match(apiContent, /evaluateBatchMatchExplanation\s*\(/, 'search.api.js must export evaluateBatchMatchExplanation');
    assert.match(apiContent, /\/api\/v1\/search\/match-explanation\/batch/, 'evaluateBatchMatchExplanation must call /api/v1/search/match-explanation/batch');
    assert.match(apiContent, /compareCandidateMatchExplanations\s*\(/, 'search.api.js must export compareCandidateMatchExplanations');
    assert.match(apiContent, /\/api\/v1\/search\/match-explanation\/compare/, 'compareCandidateMatchExplanations must call /api/v1/search/match-explanation/compare');
    assert.match(apiContent, /getMatchScoringConfig\s*\(/, 'search.api.js must export getMatchScoringConfig');
    assert.match(apiContent, /\/api\/v1\/search\/match-explanation\/config/, 'getMatchScoringConfig must call /api/v1/search/match-explanation/config');
});

test('Module 68 - 2. Match Explanation Modal DOM Elements and Structure in search.html', () => {
    assert.match(htmlContent, /id=["']srch-match-modal["']/i, 'search.html must define match explanation modal');
    assert.match(htmlContent, /role=["']dialog["']/i, 'Match modal must have role=dialog');
    assert.match(htmlContent, /aria-modal=["']true["']/i, 'Match modal must have aria-modal=true');
    assert.match(htmlContent, /id=["']srch-match-modal-title["']/i, 'search.html must have match explanation modal title');
    assert.match(htmlContent, /id=["']srch-match-close["']/i, 'search.html must have match close button');
    assert.match(htmlContent, /id=["']srch-match-candidate-name["']/i, 'search.html must have candidate name container');
    assert.match(htmlContent, /id=["']srch-match-job-title["']/i, 'search.html must have job title container');
    assert.match(htmlContent, /id=["']srch-match-score-number["']/i, 'search.html must have match score number display');
    assert.match(htmlContent, /id=["']srch-match-tier-badge["']/i, 'search.html must have match quality tier badge');
    assert.match(htmlContent, /id=["']srch-match-eligibility-badge["']/i, 'search.html must have eligibility badge in match modal');
    assert.match(htmlContent, /id=["']srch-match-formula-code["']/i, 'search.html must have calculation formula container');
    assert.match(htmlContent, /id=["']dim-card-req-skills["']/i, 'search.html must have required skills dimension card');
    assert.match(htmlContent, /id=["']dim-card-pref-skills["']/i, 'search.html must have preferred skills dimension card');
    assert.match(htmlContent, /id=["']dim-card-exp["']/i, 'search.html must have experience dimension card');
    assert.match(htmlContent, /id=["']dim-card-edu["']/i, 'search.html must have education dimension card');
    assert.match(htmlContent, /id=["']dim-card-cert["']/i, 'search.html must have certification dimension card');
    assert.match(htmlContent, /id=["']srch-match-mandatory-box["']/i, 'search.html must have mandatory warning box');
    assert.match(htmlContent, /id=["']srch-match-cnt-matched["']/i, 'search.html must have matched count badge');
    assert.match(htmlContent, /id=["']srch-match-cnt-missing["']/i, 'search.html must have missing count badge');
    assert.match(htmlContent, /id=["']srch-match-ev-list-matched["']/i, 'search.html must have matched evidence list');
});

test('Module 68 - 3. CSS Styling Rules in search.css', () => {
    assert.match(cssContent, /\.srch-match-modal-card/, 'CSS must style srch-match-modal-card');
    assert.match(cssContent, /\.srch-match-hero-card/, 'CSS must style srch-match-hero-card');
    assert.match(cssContent, /\.srch-match-score-circle/, 'CSS must style srch-match-score-circle');
    assert.match(cssContent, /\.srch-match-tier-badge/, 'CSS must style srch-match-tier-badge');
    assert.match(cssContent, /\.srch-match-dimensions-grid/, 'CSS must style srch-match-dimensions-grid');
    assert.match(cssContent, /\.srch-match-dim-card/, 'CSS must style srch-match-dim-card');
    assert.match(cssContent, /\.srch-match-progress-bar/, 'CSS must style srch-match-progress-bar');
    assert.match(cssContent, /\.srch-match-mandatory-box/, 'CSS must style srch-match-mandatory-box');
    assert.match(cssContent, /\.srch-match-tab/, 'CSS must style srch-match-tab');
    assert.match(cssContent, /\.srch-match-ev-card/, 'CSS must style srch-match-ev-card');
    assert.match(cssContent, /\.srch-match-trigger-btn/, 'CSS must style srch-match-trigger-btn');
});

test('Module 68 - 4. JavaScript Logic in search.js', () => {
    assert.match(jsContent, /initMatchExplanationModal\s*\(/, 'search.js must define initMatchExplanationModal');
    assert.match(jsContent, /openMatchExplanationModal\s*\(/, 'search.js must define openMatchExplanationModal');
    assert.match(jsContent, /srch-match-trigger-btn/, 'search.js must wire srch-match-trigger-btn on candidate cards');
    assert.match(jsContent, /evaluateCandidateMatchExplanation/, 'search.js must invoke evaluateCandidateMatchExplanation from searchApi');
});

