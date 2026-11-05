import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '../..');

describe('HUSP Module 81: Advanced Search Performance Profiling and Query Optimization (Frontend Suite)', () => {

    const superAdminApiPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.api.js');
    const superAdminHtmlPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/index.html');
    const superAdminCssPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.css');
    const superAdminJsPath = path.join(projectRoot, 'frontend/app/superadmin/search-governance/search-governance.js');
    const userSearchApiPath = path.join(projectRoot, 'frontend/app/user/search/search.api.js');

    it('1. search-governance.api.js should define all 8 Module 81 performance profiling API methods', () => {
        const content = fs.readFileSync(superAdminApiPath, 'utf8');
        assert.ok(content.includes('getPerformanceOverview()'), 'Missing getPerformanceOverview in searchGovernanceApi');
        assert.ok(content.includes('/api/v1/search/performance-profiling/overview'), 'Missing overview endpoint');
        assert.ok(content.includes('getDependencyBreakdown()'), 'Missing getDependencyBreakdown in searchGovernanceApi');
        assert.ok(content.includes('/api/v1/search/performance-profiling/dependencies'), 'Missing dependencies endpoint');
        assert.ok(content.includes('getSlowQueries(limit = 20)'), 'Missing getSlowQueries in searchGovernanceApi');
        assert.ok(content.includes('/api/v1/search/performance-profiling/slow-queries'), 'Missing slow-queries endpoint');
        assert.ok(content.includes('analyzeQueryComplexity(query)'), 'Missing analyzeQueryComplexity in searchGovernanceApi');
        assert.ok(content.includes('/api/v1/search/performance-profiling/analyze-complexity'), 'Missing analyze-complexity endpoint');
        assert.ok(content.includes('getOptimizationFindings()'), 'Missing getOptimizationFindings in searchGovernanceApi');
        assert.ok(content.includes('/api/v1/search/performance-profiling/findings'), 'Missing findings endpoint');
        assert.ok(content.includes('runSearchBenchmarks()'), 'Missing runSearchBenchmarks in searchGovernanceApi');
        assert.ok(content.includes('/api/v1/search/performance-profiling/benchmark'), 'Missing benchmark endpoint');
        assert.ok(content.includes('getProfilingConfig()'), 'Missing getProfilingConfig in searchGovernanceApi');
        assert.ok(content.includes('updateProfilingConfig(config)'), 'Missing updateProfilingConfig in searchGovernanceApi');
        assert.ok(content.includes('/api/v1/search/performance-profiling/config'), 'Missing config endpoint');
    });

    it('2. search.api.js should define user-side search performance and complexity methods', () => {
        const content = fs.readFileSync(userSearchApiPath, 'utf8');
        assert.ok(content.includes('getSearchPerformanceOverview()'), 'Missing getSearchPerformanceOverview in search.api.js');
        assert.ok(content.includes('analyzeQueryComplexity(query)'), 'Missing analyzeQueryComplexity in search.api.js');
        assert.ok(content.includes('getSearchOptimizationFindings()'), 'Missing getSearchOptimizationFindings in search.api.js');
    });

    it('3. superadmin index.html should define the Performance Profiling tab and panel', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="tab-btn-performance"'), 'Missing #tab-btn-performance button');
        assert.ok(content.includes('id="viewPerformance"'), 'Missing #viewPerformance tab panel');
        assert.ok(content.includes('role="tabpanel"'), 'Missing role="tabpanel"');
        assert.ok(content.includes('aria-labelledby="tab-btn-performance"'), 'Missing aria-labelledby on #viewPerformance');
    });

    it('4. superadmin index.html should contain latency KPI metrics and dependency breakdown elements', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="valPerfAvgLatency"'), 'Missing #valPerfAvgLatency');
        assert.ok(content.includes('id="valPerfP50"'), 'Missing #valPerfP50');
        assert.ok(content.includes('id="valPerfP95"'), 'Missing #valPerfP95');
        assert.ok(content.includes('id="valPerfP99"'), 'Missing #valPerfP99');
        assert.ok(content.includes('id="valPerfTotalRequests"'), 'Missing #valPerfTotalRequests');
        assert.ok(content.includes('id="valPerfThroughput"'), 'Missing #valPerfThroughput');
        assert.ok(content.includes('id="valPerfCacheHitRatio"'), 'Missing #valPerfCacheHitRatio');
        assert.ok(content.includes('id="valPerfErrors"'), 'Missing #valPerfErrors');
        assert.ok(content.includes('id="dependencyBarsContainer"'), 'Missing #dependencyBarsContainer');
    });

    it('5. superadmin index.html should contain interactive query complexity analyzer, findings, slow queries, and benchmarks', () => {
        const content = fs.readFileSync(superAdminHtmlPath, 'utf8');
        assert.ok(content.includes('id="inputComplexityQuery"'), 'Missing #inputComplexityQuery');
        assert.ok(content.includes('id="btnAnalyzeComplexity"'), 'Missing #btnAnalyzeComplexity');
        assert.ok(content.includes('id="complexityResultBox"'), 'Missing #complexityResultBox');
        assert.ok(content.includes('id="optimizationFindingsContainer"'), 'Missing #optimizationFindingsContainer');
        assert.ok(content.includes('id="slowQueriesTable"'), 'Missing #slowQueriesTable');
        assert.ok(content.includes('id="slowQueriesTableBody"'), 'Missing #slowQueriesTableBody');
        assert.ok(content.includes('id="benchmarksTable"'), 'Missing #benchmarksTable');
        assert.ok(content.includes('id="benchmarksTableBody"'), 'Missing #benchmarksTableBody');
        assert.ok(content.includes('id="btnRunBenchmarks"'), 'Missing #btnRunBenchmarks');
        assert.ok(content.includes('id="btnRefreshPerformance"'), 'Missing #btnRefreshPerformance');
    });

    it('6. search-governance.css should contain responsive styling for latency metrics, dependencies, findings, and benchmarks', () => {
        const content = fs.readFileSync(superAdminCssPath, 'utf8');
        assert.ok(content.includes('.perf-dep-bar-row'), 'Missing .perf-dep-bar-row class');
        assert.ok(content.includes('.perf-dep-bar-label'), 'Missing .perf-dep-bar-label class');
        assert.ok(content.includes('.perf-dep-bar-track'), 'Missing .perf-dep-bar-track class');
        assert.ok(content.includes('.perf-dep-bar-fill'), 'Missing .perf-dep-bar-fill class');
        assert.ok(content.includes('.fill-db'), 'Missing .fill-db class');
        assert.ok(content.includes('.fill-os'), 'Missing .fill-os class');
        assert.ok(content.includes('.fill-redis'), 'Missing .fill-redis class');
        assert.ok(content.includes('.fill-app'), 'Missing .fill-app class');
        assert.ok(content.includes('.finding-card'), 'Missing .finding-card class');
        assert.ok(content.includes('.finding-card.severity-critical'), 'Missing .finding-card.severity-critical class');
        assert.ok(content.includes('.badge-pathological'), 'Missing .badge-pathological class');
        assert.ok(content.includes('.badge-optimized'), 'Missing .badge-optimized class');
        assert.ok(content.includes('.complexity-stat-box'), 'Missing .complexity-stat-box class');
    });

    it('7. search-governance.js should bind performance handlers, rendering, and complexity analyzer', () => {
        const content = fs.readFileSync(superAdminJsPath, 'utf8');
        assert.ok(content.includes('loadPerformanceData()'), 'Missing loadPerformanceData');
        assert.ok(content.includes('renderPerformanceOverview('), 'Missing renderPerformanceOverview');
        assert.ok(content.includes('renderDependencyBreakdown('), 'Missing renderDependencyBreakdown');
        assert.ok(content.includes('renderOptimizationFindings('), 'Missing renderOptimizationFindings');
        assert.ok(content.includes('renderSlowQueries('), 'Missing renderSlowQueries');
        assert.ok(content.includes('renderBenchmarks('), 'Missing renderBenchmarks');
        assert.ok(content.includes('wireComplexityAnalyzer('), 'Missing wireComplexityAnalyzer');
    });

    it('8. search-governance.js should sanitize display tokens and escape HTML', () => {
        const content = fs.readFileSync(superAdminJsPath, 'utf8');
        assert.ok(content.includes('escapeHtml('), 'Missing escapeHtml sanitization helper in search-governance.js');
    });
});
