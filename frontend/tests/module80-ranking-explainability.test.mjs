import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '../..');

describe('HUSP Module 80: Search Ranking Explainability and Decision Transparency (Frontend Suite)', () => {

    const apiPath = path.join(projectRoot, 'frontend/app/user/search/search.api.js');
    const htmlPath = path.join(projectRoot, 'frontend/app/user/search/search.html');
    const cssPath = path.join(projectRoot, 'frontend/app/user/search/search.css');
    const jsPath = path.join(projectRoot, 'frontend/app/user/search/search.js');

    it('1. search.api.js should define explainRanking, explainBatchRanking, and getRankingExplainabilityConfig', () => {
        const content = fs.readFileSync(apiPath, 'utf8');
        assert.ok(content.includes('explainRanking(request)'), 'Missing explainRanking method in searchApi');
        assert.ok(content.includes('/api/v1/search/ranking-explanation/explain'), 'Missing /api/v1/search/ranking-explanation/explain endpoint');
        assert.ok(content.includes('explainBatchRanking(request)'), 'Missing explainBatchRanking method in searchApi');
        assert.ok(content.includes('/api/v1/search/ranking-explanation/batch'), 'Missing /api/v1/search/ranking-explanation/batch endpoint');
        assert.ok(content.includes('getRankingExplainabilityConfig()'), 'Missing getRankingExplainabilityConfig method in searchApi');
        assert.ok(content.includes('/api/v1/search/ranking-explanation/config'), 'Missing /api/v1/search/ranking-explanation/config endpoint');
    });

    it('2. search.html should define the Ranking Explainability Modal with accessible dialog attributes', () => {
        const content = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(content.includes('id="srch-ranking-explain-modal"'), 'Missing #srch-ranking-explain-modal element');
        assert.ok(content.includes('role="dialog"'), 'Missing role="dialog" on ranking modal');
        assert.ok(content.includes('aria-modal="true"'), 'Missing aria-modal="true" on ranking modal');
        assert.ok(content.includes('aria-labelledby="srch-explain-modal-title"'), 'Missing aria-labelledby attribute');
        assert.ok(content.includes('id="srch-explain-modal-title"'), 'Missing modal title element');
        assert.ok(content.includes('id="srch-explain-modal-close"'), 'Missing close button');
        assert.ok(content.includes('id="srch-explain-modal-done"'), 'Missing Done button in modal footer');
    });

    it('3. search.html should include summary, criteria, factors table, personalization, trace, and audit containers', () => {
        const content = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(content.includes('id="srch-explain-summary-card"'), 'Missing #srch-explain-summary-card');
        assert.ok(content.includes('id="srch-explain-criteria-container"'), 'Missing #srch-explain-criteria-container');
        assert.ok(content.includes('id="srch-explain-factors-table"'), 'Missing #srch-explain-factors-table');
        assert.ok(content.includes('id="srch-explain-factors-tbody"'), 'Missing #srch-explain-factors-tbody');
        assert.ok(content.includes('id="srch-explain-personalization-card"'), 'Missing #srch-explain-personalization-card');
        assert.ok(content.includes('id="srch-explain-trace-container"'), 'Missing #srch-explain-trace-container');
        assert.ok(content.includes('id="srch-explain-audit-notice"'), 'Missing #srch-explain-audit-notice');
        assert.ok(content.includes('id="srch-explain-loading"'), 'Missing #srch-explain-loading spinner container');
    });

    it('4. search.css should contain styling for ranking buttons, factors, criteria badges, and decision trace steps', () => {
        const content = fs.readFileSync(cssPath, 'utf8');
        assert.ok(content.includes('.srch-ranking-explain-btn'), 'Missing .srch-ranking-explain-btn CSS class');
        assert.ok(content.includes('.srch-explain-summary-card'), 'Missing .srch-explain-summary-card CSS class');
        assert.ok(content.includes('.factor-positive'), 'Missing .factor-positive CSS class');
        assert.ok(content.includes('.factor-neutral'), 'Missing .factor-neutral CSS class');
        assert.ok(content.includes('.factor-baseline'), 'Missing .factor-baseline CSS class');
        assert.ok(content.includes('.factor-negative'), 'Missing .factor-negative CSS class');
        assert.ok(content.includes('.status-eligible'), 'Missing .status-eligible CSS class');
        assert.ok(content.includes('.status-below'), 'Missing .status-below CSS class');
        assert.ok(content.includes('.srch-trace-step-row'), 'Missing .srch-trace-step-row CSS class');
        assert.ok(content.includes('.srch-trace-step-num'), 'Missing .srch-trace-step-num CSS class');
    });

    it('5. search.js should define initRankingExplainModal and bind it on DOMContentLoaded', () => {
        const content = fs.readFileSync(jsPath, 'utf8');
        assert.ok(content.includes('function initRankingExplainModal()'), 'Missing initRankingExplainModal function definition');
        assert.ok(content.includes('initRankingExplainModal();'), 'Missing initRankingExplainModal call in DOMContentLoaded handler');
    });

    it('6. search.js should define openRankingExplainModal, buildDeterministicFallbackExplanation, and renderRankingExplanation', () => {
        const content = fs.readFileSync(jsPath, 'utf8');
        assert.ok(content.includes('async function openRankingExplainModal(options)'), 'Missing openRankingExplainModal function definition');
        assert.ok(content.includes('function buildDeterministicFallbackExplanation(request, options)'), 'Missing buildDeterministicFallbackExplanation function definition');
        assert.ok(content.includes('function renderRankingExplanation(resp, options)'), 'Missing renderRankingExplanation function definition');
    });

    it('7. search.js people renderer should render ranking trigger button with candidate metadata', () => {
        const content = fs.readFileSync(jsPath, 'utf8');
        assert.ok(content.includes('rankingExplainBtnHtml'), 'Missing rankingExplainBtnHtml in people renderer');
        assert.ok(content.includes('data-candidate-id='), 'Missing data-candidate-id attribute in button');
        assert.ok(content.includes('data-domain="CANDIDATE"'), 'Missing data-domain attribute for candidate in button');
        assert.ok(content.includes('Why this rank?'), 'Missing "Why this rank?" user-facing label');
    });

    it('8. search.js jobs renderer should render ranking trigger button with job metadata', () => {
        const content = fs.readFileSync(jsPath, 'utf8');
        assert.ok(content.includes('jobRankingExplainBtnHtml'), 'Missing jobRankingExplainBtnHtml in jobs renderer');
        assert.ok(content.includes('data-job-id='), 'Missing data-job-id attribute in button');
        assert.ok(content.includes('data-domain="JOB"'), 'Missing data-domain attribute for job in button');
    });

    it('9. buildDeterministicFallbackExplanation should adhere to non-fabrication rules with 0.85 baseline score', () => {
        const content = fs.readFileSync(jsPath, 'utf8');
        // Verify formula constants in fallback logic
        assert.ok(content.includes('runningScore = 0.85'), 'Fallback must start with 0.85 baseline score');
        assert.ok(content.includes('runningScore += 0.14'), 'Fallback must add +0.14 for name match');
        assert.ok(content.includes('runningScore += 0.10'), 'Fallback must add +0.10 for headline match');
        assert.ok(content.includes('scoringModelVersion: \'v1.0.0\''), 'Scoring model version must be v1.0.0');
    });

    it('10. renderRankingExplanation should distinguish search relevance from recruitment match score and render XSS-safe output', () => {
        const content = fs.readFileSync(jsPath, 'utf8');
        assert.ok(content.includes('Search relevance score reflects query and filter keyword alignment'), 'Missing distinction note between search relevance and recruitment match score');
        assert.ok(content.includes('escapeHtml(options.entityTitle'), 'entityTitle must be escaped with escapeHtml');
        assert.ok(content.includes('escapeHtml(factor.description'), 'factor description must be escaped with escapeHtml');
        assert.ok(content.includes('Transparency Guarantee:</strong> Every factor, score adjustment, and trace step is grounded strictly in execution telemetry'), 'Missing transparency guarantee text');
    });
});
