import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 66 Test Suite
 * Recruitment-Specific Skill Matching Engine Frontend Verification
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

test('Module 66 - 1. API Client Contracts in search.api.js', () => {
    assert.match(apiContent, /evaluateSkillMatch\s*\(/, 'search.api.js must export evaluateSkillMatch');
    assert.match(apiContent, /\/api\/v1\/search\/skill-matching\/evaluate/, 'evaluateSkillMatch must call /api/v1/search/skill-matching/evaluate');
    assert.match(apiContent, /evaluateBatchSkillMatch\s*\(/, 'search.api.js must export evaluateBatchSkillMatch');
    assert.match(apiContent, /\/api\/v1\/search\/skill-matching\/batch/, 'evaluateBatchSkillMatch must call /api/v1/search/skill-matching/batch');
    assert.match(apiContent, /getSkillSynonyms\s*\(/, 'search.api.js must export getSkillSynonyms');
    assert.match(apiContent, /\/api\/v1\/search\/skill-matching\/synonyms/, 'getSkillSynonyms must call /api/v1/search/skill-matching/synonyms');
});

test('Module 66 - 2. Skill Matching DOM Elements and Structure in search.html', () => {
    assert.match(htmlContent, /id=["']srch-skill-match-modal["']/i, 'search.html must define Skill Match modal');
    assert.match(htmlContent, /role=["']dialog["']/i, 'Skill Match modal must have role=dialog');
    assert.match(htmlContent, /aria-modal=["']true["']/i, 'Skill Match modal must have aria-modal=true');
    assert.match(htmlContent, /id=["']srch-sm-modal-title["']/i, 'search.html must have modal title');
    assert.match(htmlContent, /id=["']srch-sm-close["']/i, 'search.html must have close button');
    assert.match(htmlContent, /id=["']srch-sm-candidate-name["']/i, 'search.html must have candidate name element');
    assert.match(htmlContent, /id=["']srch-sm-candidate-title["']/i, 'search.html must have candidate title element');
    assert.match(htmlContent, /id=["']srch-sm-job-title["']/i, 'search.html must have job title element');
    assert.match(htmlContent, /id=["']srch-sm-composite-score["']/i, 'search.html must have composite score container');
    assert.match(htmlContent, /id=["']srch-sm-match-verdict["']/i, 'search.html must have match verdict element');
    assert.match(htmlContent, /id=["']srch-sm-req-coverage["']/i, 'search.html must have required skill coverage element');
    assert.match(htmlContent, /id=["']srch-sm-req-badge["']/i, 'search.html must have required skill match count badge');
    assert.match(htmlContent, /id=["']srch-sm-req-bar["']/i, 'search.html must have required skill progress bar');
    assert.match(htmlContent, /id=["']srch-sm-pref-coverage["']/i, 'search.html must have preferred skill coverage element');
    assert.match(htmlContent, /id=["']srch-sm-pref-badge["']/i, 'search.html must have preferred skill match count badge');
    assert.match(htmlContent, /id=["']srch-sm-pref-bar["']/i, 'search.html must have preferred skill progress bar');
    assert.match(htmlContent, /id=["']srch-sm-exp-status["']/i, 'search.html must have experience comparison status element');
    assert.match(htmlContent, /id=["']srch-sm-prof-status["']/i, 'search.html must have proficiency comparison status element');
    assert.match(htmlContent, /id=["']srch-sm-matched-required-tags["']/i, 'search.html must have matched required tags container');
    assert.match(htmlContent, /id=["']srch-sm-missing-required-tags["']/i, 'search.html must have missing required tags container');
    assert.match(htmlContent, /id=["']srch-sm-matched-preferred-tags["']/i, 'search.html must have matched preferred tags container');
    assert.match(htmlContent, /id=["']srch-sm-missing-preferred-tags["']/i, 'search.html must have missing preferred tags container');
    assert.match(htmlContent, /id=["']srch-sm-evidence-list["']/i, 'search.html must have evidence list container');
});

test('Module 66 - 3. CSS Styling Rules in search.css', () => {
    assert.match(cssContent, /\.srch-sm-modal-card/, 'CSS must style srch-sm-modal-card');
    assert.match(cssContent, /\.srch-badge-deterministic/, 'CSS must style srch-badge-deterministic');
    assert.match(cssContent, /\.srch-sm-target-banner/, 'CSS must style srch-sm-target-banner');
    assert.match(cssContent, /\.srch-sm-composite-box/, 'CSS must style srch-sm-composite-box');
    assert.match(cssContent, /\.srch-sm-score-gauge/, 'CSS must style srch-sm-score-gauge');
    assert.match(cssContent, /\.srch-sm-metrics-grid/, 'CSS must style srch-sm-metrics-grid');
    assert.match(cssContent, /\.srch-sm-metric-card/, 'CSS must style srch-sm-metric-card');
    assert.match(cssContent, /\.srch-sm-breakdown-section/, 'CSS must style srch-sm-breakdown-section');
    assert.match(cssContent, /\.srch-sm-tag/, 'CSS must style srch-sm-tag');
    assert.match(cssContent, /\.srch-sm-evidence-section/, 'CSS must style srch-sm-evidence-section');
    assert.match(cssContent, /\.srch-sm-evidence-row/, 'CSS must style srch-sm-evidence-row');
    assert.match(cssContent, /\.srch-sm-quick-btn/, 'CSS must style srch-sm-quick-btn');
});

test('Module 66 - 4. JavaScript Logic in search.js', () => {
    assert.match(jsContent, /initSkillMatching\s*\(/, 'search.js must define initSkillMatching');
    assert.match(jsContent, /openSkillMatchModal\s*\(/, 'search.js must define openSkillMatchModal');
    assert.match(jsContent, /srch-sm-trigger-btn/, 'search.js must wire srch-sm-trigger-btn on candidate cards');
    assert.match(jsContent, /evaluateSkillMatch/, 'search.js must invoke evaluateSkillMatch from searchApi');
});
