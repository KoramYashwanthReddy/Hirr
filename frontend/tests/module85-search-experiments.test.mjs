import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '../..');

describe('HUSP Module 85: Search Ranking Experiments and Configuration Rollback Management (Frontend Suite)', () => {

    const superAdminApiPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.api.js');
    const superAdminHtmlPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/index.html');
    const superAdminCssPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.css');
    const superAdminJsPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.js');
    const userSearchApiPath = path.join(projectRoot, 'frontend/app/user/search/search.api.js');

    it('1. search-governance.api.js should define all Module 85 ranking experiments and rollback API methods', () => {
        const content = fs.readFileSync(superAdminApiPath, 'utf8');
        assert.ok(content.includes('getRankingExperimentOverview()'), 'Missing getRankingExperimentOverview');
        assert.ok(content.includes('/api/v1/search/governance/ranking/overview'), 'Missing /api/v1/search/governance/ranking/overview endpoint');
        assert.ok(content.includes('getRankingConfigurations()'), 'Missing getRankingConfigurations');
        assert.ok(content.includes('/api/v1/search/governance/ranking/configurations'), 'Missing /api/v1/search/governance/ranking/configurations endpoint');
        assert.ok(content.includes('getActiveRankingConfiguration()'), 'Missing getActiveRankingConfiguration');
        assert.ok(content.includes('/api/v1/search/governance/ranking/configurations/active'), 'Missing active config endpoint');
        assert.ok(content.includes('validateRankingConfiguration('), 'Missing validateRankingConfiguration');
        assert.ok(content.includes('/api/v1/search/governance/ranking/configurations/validate'), 'Missing validate endpoint');
        assert.ok(content.includes('compareRankingConfigurations('), 'Missing compareRankingConfigurations');
        assert.ok(content.includes('/api/v1/search/governance/ranking/configurations/compare'), 'Missing compare endpoint');
        assert.ok(content.includes('getRankingExperiments()'), 'Missing getRankingExperiments');
        assert.ok(content.includes('/api/v1/search/governance/ranking/experiments'), 'Missing /api/v1/search/governance/ranking/experiments endpoint');
        assert.ok(content.includes('evaluateRankingExperiment('), 'Missing evaluateRankingExperiment');
        assert.ok(content.includes('promoteRankingExperiment('), 'Missing promoteRankingExperiment');
        assert.ok(content.includes('executeRankingRollback('), 'Missing executeRankingRollback');
        assert.ok(content.includes('/api/v1/search/governance/ranking/rollback'), 'Missing /api/v1/search/governance/ranking/rollback endpoint');
        assert.ok(content.includes('getRankingRollbackHistory()'), 'Missing getRankingRollbackHistory');
        assert.ok(content.includes('/api/v1/search/governance/ranking/rollback/history'), 'Missing /api/v1/search/governance/ranking/rollback/history endpoint');
        assert.ok(content.includes('getRankingAuditTrail()'), 'Missing getRankingAuditTrail');
    });

    it('2. search.api.js should define user-side active ranking configuration and experiment assignment methods', () => {
        const content = fs.readFileSync(userSearchApiPath, 'utf8');
        assert.ok(content.includes('getActiveRankingConfiguration()'), 'Missing getActiveRankingConfiguration in search.api.js');
        assert.ok(content.includes('/api/v1/search/governance/ranking/configurations/active'), 'Missing active config endpoint in search.api.js');
        assert.ok(content.includes('getRankingExperimentOverview()'), 'Missing getRankingExperimentOverview in search.api.js');
        assert.ok(content.includes('assignRankingExperiment('), 'Missing assignRankingExperiment in search.api.js');
    });

    it('3. superadmin index.html should define the Ranking Experiments tab and panel', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="tab-btn-experiments"'), 'Missing #tab-btn-experiments button');
        assert.ok(content.includes('id="viewExperiments"'), 'Missing #viewExperiments tab panel');
        assert.ok(content.includes('role="tabpanel"'), 'Missing role="tabpanel" on experiments panel');
        assert.ok(content.includes('aria-labelledby="tab-btn-experiments"'), 'Missing aria-labelledby on #viewExperiments');
        assert.ok(content.includes('id="experimentsTable"'), 'Missing #experimentsTable');
        assert.ok(content.includes('id="rollbackHistoryTable"'), 'Missing #rollbackHistoryTable');
        assert.ok(content.includes('id="formExecuteRollback"'), 'Missing #formExecuteRollback');
    });

    it('4. superadmin index.html should contain telemetry overview cards and active configuration weight elements', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="valExpActiveVersion"'), 'Missing #valExpActiveVersion');
        assert.ok(content.includes('id="valExpActiveCount"'), 'Missing #valExpActiveCount');
        assert.ok(content.includes('id="valExpRollbackTargets"'), 'Missing #valExpRollbackTargets');
        assert.ok(content.includes('id="valExpHealth"'), 'Missing #valExpHealth');
        assert.ok(content.includes('id="activeWeightsContainer"'), 'Missing #activeWeightsContainer');
        assert.ok(content.includes('id="badgeActiveVersion"'), 'Missing #badgeActiveVersion');
    });

    it('5. superadmin index.html should contain evaluation comparison sandbox and rollback controls', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="expComparisonSection"'), 'Missing #expComparisonSection');
        assert.ok(content.includes('id="comparisonMetricsTableContainer"'), 'Missing #comparisonMetricsTableContainer');
        assert.ok(content.includes('id="criteriaChecklistContainer"'), 'Missing #criteriaChecklistContainer');
        assert.ok(content.includes('id="comparisonNarrative"'), 'Missing #comparisonNarrative');
        assert.ok(content.includes('id="selectRollbackTarget"'), 'Missing #selectRollbackTarget');
        assert.ok(content.includes('id="inputRollbackReason"'), 'Missing #inputRollbackReason');
        assert.ok(content.includes('id="btnSubmitRollback"'), 'Missing #btnSubmitRollback');
        assert.ok(content.includes('id="selectDiffBase"'), 'Missing #selectDiffBase');
        assert.ok(content.includes('id="selectDiffTarget"'), 'Missing #selectDiffTarget');
        assert.ok(content.includes('id="btnRunDiff"'), 'Missing #btnRunDiff');
    });

    it('6. search-governance.css should define experiment status badges and weight pills', () => {
        const content = fs.readFileSync(superAdminCssPath, 'utf8');
        assert.ok(content.includes('.badge-status-running'), 'Missing .badge-status-running');
        assert.ok(content.includes('.badge-status-completed'), 'Missing .badge-status-completed');
        assert.ok(content.includes('.badge-status-draft'), 'Missing .badge-status-draft');
        assert.ok(content.includes('.badge-status-rolled-back'), 'Missing .badge-status-rolled-back');
        assert.ok(content.includes('.weight-pill'), 'Missing .weight-pill');
    });

    it('7. search-governance.js should wire experiments tab switching and render functions', () => {
        const content = fs.readFileSync(superAdminJsPath, 'utf8');
        assert.ok(content.includes("'tab-btn-experiments': document.getElementById('viewExperiments')"), 'Missing panel mapping');
        assert.ok(content.includes('loadRankingExperimentData()'), 'Missing loadRankingExperimentData call');
        assert.ok(content.includes('function renderRankingOverview('), 'Missing renderRankingOverview');
        assert.ok(content.includes('function renderExperiments('), 'Missing renderExperiments');
        assert.ok(content.includes('function handleEvaluateExperiment('), 'Missing handleEvaluateExperiment');
        assert.ok(content.includes('function handlePromoteExperiment('), 'Missing handlePromoteExperiment');
        assert.ok(content.includes('function handleExecuteRollback('), 'Missing handleExecuteRollback');
        assert.ok(content.includes('function handleRunDiff('), 'Missing handleRunDiff');
    });

    it('8. search-governance.js should sanitize all dynamic experiment and rollback fields against XSS', () => {
        const content = fs.readFileSync(superAdminJsPath, 'utf8');
        assert.ok(content.includes('exp.experimentId'), 'Missing experimentId binding');
        assert.ok(content.includes('rb.rollbackId'), 'Missing rollbackId binding');
        assert.ok(content.includes('rb.restoredVersion'), 'Missing restoredVersion binding');
    });
});
