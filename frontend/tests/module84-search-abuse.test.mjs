import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '../..');

describe('HUSP Module 84: Search Abuse Detection and Intelligent Query Protection (Frontend Suite)', () => {

    const superAdminApiPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.api.js');
    const superAdminHtmlPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/index.html');
    const superAdminCssPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.css');
    const superAdminJsPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.js');
    const userSearchApiPath = path.join(projectRoot, 'frontend/app/user/search/search.api.js');

    it('1. search-governance.api.js should define all Module 84 abuse and protection API methods', () => {
        const content = fs.readFileSync(superAdminApiPath, 'utf8');
        assert.ok(content.includes('getSearchAbuseOverview()'), 'Missing getSearchAbuseOverview');
        assert.ok(content.includes('/api/v1/search/governance/abuse/overview'), 'Missing /api/v1/search/governance/abuse/overview endpoint');
        assert.ok(content.includes('getSearchIncidents('), 'Missing getSearchIncidents');
        assert.ok(content.includes('/api/v1/search/governance/abuse/incidents'), 'Missing /api/v1/search/governance/abuse/incidents endpoint');
        assert.ok(content.includes('getSearchRestrictions()'), 'Missing getSearchRestrictions');
        assert.ok(content.includes('/api/v1/search/governance/abuse/restrictions'), 'Missing /api/v1/search/governance/abuse/restrictions endpoint');
        assert.ok(content.includes('createSearchRestriction('), 'Missing createSearchRestriction');
        assert.ok(content.includes('releaseSearchRestriction('), 'Missing releaseSearchRestriction');
        assert.ok(content.includes('validateQuerySecurity('), 'Missing validateQuerySecurity');
        assert.ok(content.includes('/api/v1/search/governance/abuse/validate-query'), 'Missing /api/v1/search/governance/abuse/validate-query endpoint');
        assert.ok(content.includes('getSearchAbuseConfig()'), 'Missing getSearchAbuseConfig');
        assert.ok(content.includes('updateSearchAbuseConfig('), 'Missing updateSearchAbuseConfig');
    });

    it('2. search.api.js should define user-side search abuse overview and pre-flight validation methods', () => {
        const content = fs.readFileSync(userSearchApiPath, 'utf8');
        assert.ok(content.includes('getSearchAbuseOverview()'), 'Missing getSearchAbuseOverview in search.api.js');
        assert.ok(content.includes('/api/v1/search/governance/abuse/overview'), 'Missing /api/v1/search/governance/abuse/overview in search.api.js');
        assert.ok(content.includes('validateQuerySecurity(queryRequest)'), 'Missing validateQuerySecurity in search.api.js');
        assert.ok(content.includes('/api/v1/search/governance/abuse/validate-query'), 'Missing /api/v1/search/governance/abuse/validate-query in search.api.js');
    });

    it('3. superadmin index.html should define the Search Abuse tab and panel', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="tab-btn-abuse"'), 'Missing #tab-btn-abuse button');
        assert.ok(content.includes('id="viewAbuse"'), 'Missing #viewAbuse tab panel');
        assert.ok(content.includes('role="tabpanel"'), 'Missing role="tabpanel" on abuse panel');
        assert.ok(content.includes('aria-labelledby="tab-btn-abuse"'), 'Missing aria-labelledby on #viewAbuse');
    });

    it('4. superadmin index.html should contain search security telemetry overview elements', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="valAbuseTotalEvaluated"'), 'Missing #valAbuseTotalEvaluated');
        assert.ok(content.includes('id="valAbuseRateViolations"'), 'Missing #valAbuseRateViolations');
        assert.ok(content.includes('id="valAbuseSuspiciousCount"'), 'Missing #valAbuseSuspiciousCount');
        assert.ok(content.includes('id="valAbuseBlockedCount"'), 'Missing #valAbuseBlockedCount');
        assert.ok(content.includes('id="valAbuseComplexityRejections"'), 'Missing #valAbuseComplexityRejections');
        assert.ok(content.includes('id="valAbuseRedisStatus"'), 'Missing #valAbuseRedisStatus');
    });

    it('5. superadmin index.html should contain query complexity sandbox and restriction management controls', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="inputSandboxQuery"'), 'Missing #inputSandboxQuery');
        assert.ok(content.includes('id="selectSandboxCategory"'), 'Missing #selectSandboxCategory');
        assert.ok(content.includes('id="inputSandboxPageSize"'), 'Missing #inputSandboxPageSize');
        assert.ok(content.includes('id="inputSandboxPageNumber"'), 'Missing #inputSandboxPageNumber');
        assert.ok(content.includes('id="btnValidateQueryAction"'), 'Missing #btnValidateQueryAction');
        assert.ok(content.includes('id="sandboxResultBox"'), 'Missing #sandboxResultBox');
        assert.ok(content.includes('id="searchRestrictionsTable"'), 'Missing #searchRestrictionsTable');
        assert.ok(content.includes('id="searchRestrictionsTbody"'), 'Missing #searchRestrictionsTbody');
        assert.ok(content.includes('id="searchIncidentsTable"'), 'Missing #searchIncidentsTable');
        assert.ok(content.includes('id="searchIncidentsTbody"'), 'Missing #searchIncidentsTbody');
        assert.ok(content.includes('id="btnOpenAddRestrictionModal"'), 'Missing #btnOpenAddRestrictionModal');
        assert.ok(content.includes('id="modalAddRestriction"'), 'Missing #modalAddRestriction');
    });

    it('6. search-governance.css should contain styling for risk levels, enforcement pills, and evidence tags', () => {
        const content = fs.readFileSync(superAdminCssPath, 'utf8');
        assert.ok(content.includes('.badge-risk-normal'), 'Missing .badge-risk-normal');
        assert.ok(content.includes('.badge-risk-low'), 'Missing .badge-risk-low');
        assert.ok(content.includes('.badge-risk-suspicious'), 'Missing .badge-risk-suspicious');
        assert.ok(content.includes('.badge-risk-high'), 'Missing .badge-risk-high');
        assert.ok(content.includes('.badge-risk-confirmed'), 'Missing .badge-risk-confirmed');
        assert.ok(content.includes('.pill-action-allow'), 'Missing .pill-action-allow');
        assert.ok(content.includes('.pill-action-throttle'), 'Missing .pill-action-throttle');
        assert.ok(content.includes('.pill-action-restrict'), 'Missing .pill-action-restrict');
        assert.ok(content.includes('.pill-action-block'), 'Missing .pill-action-block');
        assert.ok(content.includes('.evidence-signal-tag'), 'Missing .evidence-signal-tag');
    });

    it('7. search-governance.js should integrate abuse tab, data loading, rendering, sandbox, and restrictions', () => {
        const content = fs.readFileSync(superAdminJsPath, 'utf8');
        assert.ok(content.includes("'tab-btn-abuse': document.getElementById('viewAbuse')"), 'Missing tab registration in initTabs');
        assert.ok(content.includes('loadAbuseData()'), 'Missing loadAbuseData in tab switch');
        assert.ok(content.includes('renderAbuseOverview('), 'Missing renderAbuseOverview');
        assert.ok(content.includes('filterAndRenderIncidents('), 'Missing filterAndRenderIncidents');
        assert.ok(content.includes('renderAbuseRestrictions('), 'Missing renderAbuseRestrictions');
        assert.ok(content.includes('handleValidateQuerySecurity()'), 'Missing handleValidateQuerySecurity');
        assert.ok(content.includes('handleCreateRestriction('), 'Missing handleCreateRestriction');
        assert.ok(content.includes('handleReleaseRestriction('), 'Missing handleReleaseRestriction');
    });

    it('8. search-governance.js should sanitize all dynamic incident and restriction fields against XSS', () => {
        const content = fs.readFileSync(superAdminJsPath, 'utf8');
        assert.ok(content.includes('escapeHtml(inc.incidentId)'), 'Missing escapeHtml on incidentId');
        assert.ok(content.includes('escapeHtml(inc.category)'), 'Missing escapeHtml on category');
        assert.ok(content.includes('escapeHtml(r.restrictionId)'), 'Missing escapeHtml on restrictionId');
        assert.ok(content.includes('escapeHtml(r.reason)'), 'Missing escapeHtml on reason');
    });
});

