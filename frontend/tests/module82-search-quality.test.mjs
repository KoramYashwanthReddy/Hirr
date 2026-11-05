import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '../..');

describe('HUSP Module 82: Search Quality Monitoring and Continuous Evaluation (Frontend Suite)', () => {

    const superAdminApiPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.api.js');
    const superAdminHtmlPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/index.html');
    const superAdminCssPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.css');
    const superAdminJsPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.js');
    const userSearchApiPath = path.join(projectRoot, 'frontend/app/user/search/search.api.js');

    it('1. search-governance.api.js should define all Module 82 quality monitoring and evaluation API methods', () => {
        const content = fs.readFileSync(superAdminApiPath, 'utf8');
        assert.ok(content.includes('getSearchQualityOverview()'), 'Missing getSearchQualityOverview');
        assert.ok(content.includes('/api/v1/search/quality/overview'), 'Missing /api/v1/search/quality/overview endpoint');
        assert.ok(content.includes('getSearchRelevanceMetrics('), 'Missing getSearchRelevanceMetrics');
        assert.ok(content.includes('/api/v1/search/quality/relevance'), 'Missing /api/v1/search/quality/relevance endpoint');
        assert.ok(content.includes('getEvaluationDatasets()'), 'Missing getEvaluationDatasets');
        assert.ok(content.includes('/api/v1/search/quality/datasets'), 'Missing /api/v1/search/quality/datasets endpoint');
        assert.ok(content.includes('triggerContinuousEvaluation('), 'Missing triggerContinuousEvaluation');
        assert.ok(content.includes('/api/v1/search/quality/evaluate'), 'Missing /api/v1/search/quality/evaluate endpoint');
        assert.ok(content.includes('getSearchQualityRegressions('), 'Missing getSearchQualityRegressions');
        assert.ok(content.includes('/api/v1/search/quality/regressions'), 'Missing /api/v1/search/quality/regressions endpoint');
        assert.ok(content.includes('getRankingConsistency('), 'Missing getRankingConsistency');
        assert.ok(content.includes('/api/v1/search/quality/ranking-consistency'), 'Missing /api/v1/search/quality/ranking-consistency endpoint');
        assert.ok(content.includes('getSearchExperienceMetrics('), 'Missing getSearchExperienceMetrics');
        assert.ok(content.includes('/api/v1/search/quality/experience'), 'Missing /api/v1/search/quality/experience endpoint');
        assert.ok(content.includes('recordSearchQualityEvent('), 'Missing recordSearchQualityEvent');
        assert.ok(content.includes('/api/v1/search/quality/events'), 'Missing /api/v1/search/quality/events endpoint');
        assert.ok(content.includes('getSearchEvaluationHistory('), 'Missing getSearchEvaluationHistory');
        assert.ok(content.includes('/api/v1/search/quality/history'), 'Missing /api/v1/search/quality/history endpoint');
    });

    it('2. search.api.js should define user-side search quality event recording and overview methods', () => {
        const content = fs.readFileSync(userSearchApiPath, 'utf8');
        assert.ok(content.includes('recordSearchQualityEvent(event)'), 'Missing recordSearchQualityEvent in search.api.js');
        assert.ok(content.includes('/api/v1/search/quality/events'), 'Missing /api/v1/search/quality/events in search.api.js');
        assert.ok(content.includes('getSearchQualityOverview()'), 'Missing getSearchQualityOverview in search.api.js');
        assert.ok(content.includes('/api/v1/search/quality/overview'), 'Missing /api/v1/search/quality/overview in search.api.js');
    });

    it('3. superadmin index.html should define the Search Quality tab and panel', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="tab-btn-quality"'), 'Missing #tab-btn-quality button');
        assert.ok(content.includes('id="viewQuality"'), 'Missing #viewQuality tab panel');
        assert.ok(content.includes('role="tabpanel"'), 'Missing role="tabpanel" on quality panel');
        assert.ok(content.includes('aria-labelledby="tab-btn-quality"'), 'Missing aria-labelledby on #viewQuality');
    });

    it('4. superadmin index.html should contain search quality overview KPIs and telemetry elements', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="valQualityTotalSearches"'), 'Missing #valQualityTotalSearches');
        assert.ok(content.includes('id="valQualitySuccessRate"'), 'Missing #valQualitySuccessRate');
        assert.ok(content.includes('id="valQualityZeroRate"'), 'Missing #valQualityZeroRate');
        assert.ok(content.includes('id="valQualityLowRate"'), 'Missing #valQualityLowRate');
        assert.ok(content.includes('id="valQualityAvgNdcg"'), 'Missing #valQualityAvgNdcg');
        assert.ok(content.includes('id="valQualityAvgMetrics"'), 'Missing #valQualityAvgMetrics');
        assert.ok(content.includes('id="valQualityEngagementRate"'), 'Missing #valQualityEngagementRate');
        assert.ok(content.includes('id="valQualityRefineRate"'), 'Missing #valQualityRefineRate');
    });

    it('5. superadmin index.html should contain continuous evaluation runner, scorecard, regressions, consistency, and history', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="selectEvalDataset"'), 'Missing #selectEvalDataset');
        assert.ok(content.includes('id="btnRunContinuousEvalAction"'), 'Missing #btnRunContinuousEvalAction');
        assert.ok(content.includes('id="evalExecutionNotice"'), 'Missing #evalExecutionNotice');
        assert.ok(content.includes('id="qualityRelevanceTable"'), 'Missing #qualityRelevanceTable');
        assert.ok(content.includes('id="qualityRelevanceTbody"'), 'Missing #qualityRelevanceTbody');
        assert.ok(content.includes('id="valActiveRegressionsBadge"'), 'Missing #valActiveRegressionsBadge');
        assert.ok(content.includes('id="qualityRegressionsContainer"'), 'Missing #qualityRegressionsContainer');
        assert.ok(content.includes('id="valOrderConsistency"'), 'Missing #valOrderConsistency');
        assert.ok(content.includes('id="valScoreVariance"'), 'Missing #valScoreVariance');
        assert.ok(content.includes('id="valTieBreakingStability"'), 'Missing #valTieBreakingStability');
        assert.ok(content.includes('id="valConsistencyConfigVersion"'), 'Missing #valConsistencyConfigVersion');
        assert.ok(content.includes('id="valExpRefinement"'), 'Missing #valExpRefinement');
        assert.ok(content.includes('id="valExpFilterChanges"'), 'Missing #valExpFilterChanges');
        assert.ok(content.includes('id="valExpRecoveryAcceptance"'), 'Missing #valExpRecoveryAcceptance');
        assert.ok(content.includes('id="valExpOpenRate"'), 'Missing #valExpOpenRate');
        assert.ok(content.includes('id="valExpDwellTime"'), 'Missing #valExpDwellTime');
        assert.ok(content.includes('id="qualityHistoryTable"'), 'Missing #qualityHistoryTable');
        assert.ok(content.includes('id="qualityHistoryTbody"'), 'Missing #qualityHistoryTbody');
    });

    it('6. search-governance.css should contain styling for regression classifications and relevance deltas', () => {
        const content = fs.readFileSync(superAdminCssPath, 'utf8');
        assert.ok(content.includes('.badge-regression-confirmed'), 'Missing .badge-regression-confirmed');
        assert.ok(content.includes('.badge-regression-potential'), 'Missing .badge-regression-potential');
        assert.ok(content.includes('.badge-regression-insufficient'), 'Missing .badge-regression-insufficient');
        assert.ok(content.includes('.badge-regression-normal'), 'Missing .badge-regression-normal');
        assert.ok(content.includes('.relevance-delta-positive'), 'Missing .relevance-delta-positive');
        assert.ok(content.includes('.relevance-delta-negative'), 'Missing .relevance-delta-negative');
        assert.ok(content.includes('.quality-regression-card'), 'Missing .quality-regression-card');
    });

    it('7. search-governance.js should bind quality tab switching, evaluation execution, and rendering handlers', () => {
        const content = fs.readFileSync(superAdminJsPath, 'utf8');
        assert.ok(content.includes('tab-btn-quality'), 'Missing tab-btn-quality binding');
        assert.ok(content.includes('loadQualityData()'), 'Missing loadQualityData');
        assert.ok(content.includes('renderQualityOverview('), 'Missing renderQualityOverview');
        assert.ok(content.includes('renderRelevanceMetrics('), 'Missing renderRelevanceMetrics');
        assert.ok(content.includes('renderQualityRegressions('), 'Missing renderQualityRegressions');
        assert.ok(content.includes('renderRankingConsistency('), 'Missing renderRankingConsistency');
        assert.ok(content.includes('renderExperienceMetrics('), 'Missing renderExperienceMetrics');
        assert.ok(content.includes('renderEvaluationHistory('), 'Missing renderEvaluationHistory');
        assert.ok(content.includes('executeContinuousEval('), 'Missing executeContinuousEval');
    });

    it('8. search-governance.js should sanitize display tokens and escape HTML against XSS', () => {
        const content = fs.readFileSync(superAdminJsPath, 'utf8');
        assert.ok(content.includes('escapeHtml('), 'Missing escapeHtml helper');
    });
});

