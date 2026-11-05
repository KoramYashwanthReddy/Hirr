import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '../..');

describe('HUSP Module 83: Search Index Freshness and Data Quality Monitoring (Frontend Suite)', () => {

    const superAdminApiPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.api.js');
    const superAdminHtmlPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/index.html');
    const superAdminCssPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.css');
    const superAdminJsPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.js');
    const userSearchApiPath = path.join(projectRoot, 'frontend/app/user/search/search.api.js');

    it('1. search-governance.api.js should define all Module 83 freshness and reconciliation API methods', () => {
        const content = fs.readFileSync(superAdminApiPath, 'utf8');
        assert.ok(content.includes('getFreshnessOverview()'), 'Missing getFreshnessOverview');
        assert.ok(content.includes('/api/v1/search/governance/freshness/overview'), 'Missing /api/v1/search/governance/freshness/overview endpoint');
        assert.ok(content.includes('compareSourceToIndex('), 'Missing compareSourceToIndex');
        assert.ok(content.includes('/api/v1/search/governance/freshness/compare'), 'Missing /api/v1/search/governance/freshness/compare endpoint');
        assert.ok(content.includes('runVerification('), 'Missing runVerification');
        assert.ok(content.includes('/api/v1/search/governance/freshness/verify'), 'Missing /api/v1/search/governance/freshness/verify endpoint');
        assert.ok(content.includes('getFindings('), 'Missing getFindings');
        assert.ok(content.includes('/api/v1/search/governance/freshness/findings'), 'Missing /api/v1/search/governance/freshness/findings endpoint');
        assert.ok(content.includes('getSyncFailures('), 'Missing getSyncFailures');
        assert.ok(content.includes('/api/v1/search/governance/freshness/failures'), 'Missing /api/v1/search/governance/freshness/failures endpoint');
        assert.ok(content.includes('executeReconciliation('), 'Missing executeReconciliation');
        assert.ok(content.includes('/api/v1/search/governance/freshness/reconcile'), 'Missing /api/v1/search/governance/freshness/reconcile endpoint');
        assert.ok(content.includes('getVerificationHistory('), 'Missing getVerificationHistory');
        assert.ok(content.includes('/api/v1/search/governance/freshness/history'), 'Missing /api/v1/search/governance/freshness/history endpoint');
    });

    it('2. search.api.js should define user-side search index freshness overview method', () => {
        const content = fs.readFileSync(userSearchApiPath, 'utf8');
        assert.ok(content.includes('getSearchIndexFreshnessOverview()'), 'Missing getSearchIndexFreshnessOverview in search.api.js');
        assert.ok(content.includes('/api/v1/search/governance/freshness/overview'), 'Missing /api/v1/search/governance/freshness/overview in search.api.js');
    });

    it('3. superadmin index.html should define the Search Freshness tab and panel', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="tab-btn-freshness"'), 'Missing #tab-btn-freshness button');
        assert.ok(content.includes('id="viewFreshness"'), 'Missing #viewFreshness tab panel');
        assert.ok(content.includes('role="tabpanel"'), 'Missing role="tabpanel" on freshness panel');
        assert.ok(content.includes('aria-labelledby="tab-btn-freshness"'), 'Missing aria-labelledby on #viewFreshness');
    });

    it('4. superadmin index.html should contain search index freshness telemetry overview elements', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="valFreshnessHealth"'), 'Missing #valFreshnessHealth');
        assert.ok(content.includes('id="valFreshnessHealthSub"'), 'Missing #valFreshnessHealthSub');
        assert.ok(content.includes('id="valSyncDelays"'), 'Missing #valSyncDelays');
        assert.ok(content.includes('id="valCountsComparison"'), 'Missing #valCountsComparison');
        assert.ok(content.includes('id="valActiveInconsistencies"'), 'Missing #valActiveInconsistencies');
        assert.ok(content.includes('id="valSyncFailures"'), 'Missing #valSyncFailures');
        assert.ok(content.includes('id="valReconciledItems"'), 'Missing #valReconciledItems');
    });

    it('5. superadmin index.html should contain verification trigger controls and tables', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="selectFreshnessCategory"'), 'Missing #selectFreshnessCategory');
        assert.ok(content.includes('id="selectVerificationMode"'), 'Missing #selectVerificationMode');
        assert.ok(content.includes('id="inputVerifyDocId"'), 'Missing #inputVerifyDocId');
        assert.ok(content.includes('id="btnRunVerificationAction"'), 'Missing #btnRunVerificationAction');
        assert.ok(content.includes('id="verificationNotice"'), 'Missing #verificationNotice');
        assert.ok(content.includes('id="selectFindingFilter"'), 'Missing #selectFindingFilter');
        assert.ok(content.includes('id="freshnessFindingsTable"'), 'Missing #freshnessFindingsTable');
        assert.ok(content.includes('id="freshnessFindingsTbody"'), 'Missing #freshnessFindingsTbody');
        assert.ok(content.includes('id="syncFailuresTable"'), 'Missing #syncFailuresTable');
        assert.ok(content.includes('id="syncFailuresTbody"'), 'Missing #syncFailuresTbody');
        assert.ok(content.includes('id="verificationHistoryTable"'), 'Missing #verificationHistoryTable');
        assert.ok(content.includes('id="verificationHistoryTbody"'), 'Missing #verificationHistoryTbody');
    });

    it('6. search-governance.css should contain styling for freshness health, discrepancy badges, and reconcile actions', () => {
        const content = fs.readFileSync(superAdminCssPath, 'utf8');
        assert.ok(content.includes('.badge-freshness-healthy'), 'Missing .badge-freshness-healthy');
        assert.ok(content.includes('.badge-freshness-warning'), 'Missing .badge-freshness-warning');
        assert.ok(content.includes('.badge-freshness-degraded'), 'Missing .badge-freshness-degraded');
        assert.ok(content.includes('.badge-inconsistency-stale'), 'Missing .badge-inconsistency-stale');
        assert.ok(content.includes('.badge-inconsistency-missing'), 'Missing .badge-inconsistency-missing');
        assert.ok(content.includes('.badge-inconsistency-unexpected'), 'Missing .badge-inconsistency-unexpected');
        assert.ok(content.includes('.badge-inconsistency-duplicate'), 'Missing .badge-inconsistency-duplicate');
        assert.ok(content.includes('.badge-inconsistency-mismatch'), 'Missing .badge-inconsistency-mismatch');
        assert.ok(content.includes('.btn-reconcile-action'), 'Missing .btn-reconcile-action');
    });

    it('7. search-governance.js should integrate freshness tab, data loading, rendering, and safe reconciliation', () => {
        const content = fs.readFileSync(superAdminJsPath, 'utf8');
        assert.ok(content.includes("'tab-btn-freshness': document.getElementById('viewFreshness')"), 'Missing tab registration in initTabs');
        assert.ok(content.includes('loadFreshnessData()'), 'Missing loadFreshnessData in tab switch');
        assert.ok(content.includes('renderFreshnessOverview('), 'Missing renderFreshnessOverview');
        assert.ok(content.includes('filterAndRenderFindings()'), 'Missing filterAndRenderFindings');
        assert.ok(content.includes('renderSyncFailures('), 'Missing renderSyncFailures');
        assert.ok(content.includes('renderVerificationHistory('), 'Missing renderVerificationHistory');
        assert.ok(content.includes('handleRunVerification()'), 'Missing handleRunVerification');
        assert.ok(content.includes('handleReconcileFinding('), 'Missing handleReconcileFinding');
        assert.ok(content.includes('handleRetrySyncFailure('), 'Missing handleRetrySyncFailure');
    });

    it('8. search-governance.js should ensure XSS prevention via escapeHtml on dynamic rendering', () => {
        const content = fs.readFileSync(superAdminJsPath, 'utf8');
        assert.ok(content.includes('escapeHtml(f.findingId)'), 'Missing escapeHtml on findingId');
        assert.ok(content.includes('escapeHtml(f.category)'), 'Missing escapeHtml on category');
        assert.ok(content.includes('escapeHtml(f.documentId)'), 'Missing escapeHtml on documentId');
        assert.ok(content.includes('escapeHtml(fail.failureId)'), 'Missing escapeHtml on failureId');
        assert.ok(content.includes('escapeHtml(fail.failureReason)'), 'Missing escapeHtml on failureReason');
    });
});

