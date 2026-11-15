// frontend/tests/module96-support-analytics.test.mjs
// Acceptance test suite for HirrApp Module 96 - Support Analytics Service & Operational Reporting

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-08: Architecture Catalog & Implementation Map specify valid analytics invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/support-analytics-operational-reporting-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, '96');
    assert.equal(content.summary.moduleCode, 'MOD-96');
    assert.ok(content.phase.includes('Phase 20'));
    assert.ok(content.invariants.some(i => i.includes('No Fabricated Metrics')));
    assert.ok(content.invariants.some(i => i.includes('State vs Event Temporal Distinction')));
    assert.ok(content.invariants.some(i => i.includes('Missing Timestamp Integrity')));
    assert.ok(content.invariants.some(i => i.includes('Tenant Isolation')));
    assert.ok(content.invariants.some(i => i.includes('Auditor Read-Only Enforcement')));
    assert.ok(content.invariants.some(i => i.includes('Formula Injection Defense')));

    assert.ok(content.metrics.length >= 7, 'Must specify operational metrics');
    assert.ok(content.agingBuckets.length === 4, 'Must specify 4 aging buckets');

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module96-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_10'), 'Must reference migration V295_10');
    assert.ok(mapContent.includes('/api/v1/support/analytics'), 'Must document base REST endpoint');
    assert.ok(mapContent.includes('Formula Injection Sanitization'), 'Must document formula sanitization');
});

test('AC-09 to AC-15: Database Migration V295_10 & Domain Entities', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_10__support_analytics_service_and_operational_reporting.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_10 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('idx_st_analytics_comp_created'), 'Must create company_created index');
    assert.ok(sql.includes('support_analytics_audit_events'), 'Must create support_analytics_audit_events');
    assert.ok(sql.includes('support_analytics_saved_filters'), 'Must create support_analytics_saved_filters');
    assert.ok(sql.includes('SF-GLOBAL-ALL-TICKETS'), 'Must seed default saved view');

    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAnalyticsAuditEventEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAnalyticsSavedFilterEntity.java')));

    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAnalyticsAuditEventRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAnalyticsSavedFilterRepository.java')));
});

test('AC-16 to AC-22: Domain DTOs & Service Contracts', () => {
    const dtoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'AnalyticsFilterRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'OperationalOverviewDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TicketVolumeTrendDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'BacklogAnalyticsDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ResolutionAnalyticsDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'DistributionBreakdownDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TicketReportItemDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TicketReportPageResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'MetricDefinitionDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AnalyticsMetadataDto.java')));

    const srvDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/service');
    assert.ok(fs.existsSync(path.join(srvDir, 'SupportAnalyticsService.java')));
    assert.ok(fs.existsSync(path.join(srvDir, 'impl/SupportAnalyticsServiceImpl.java')));

    const srvCode = fs.readFileSync(path.join(srvDir, 'impl/SupportAnalyticsServiceImpl.java'), 'utf8');
    assert.ok(srvCode.includes('calculateMedian'), 'Must calculate median without skew');
    assert.ok(srvCode.includes('sanitizeCsv'), 'Must sanitize CSV fields against formula injection');
    assert.ok(srvCode.includes('LESS_THAN_24H'), 'Must compute aging buckets');
    assert.ok(srvCode.includes('resolveEffectiveCompanyScope'), 'Must enforce tenant scope');
});

test('AC-23 to AC-28: REST API Controller & Security Evaluator', () => {
    const ctlPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java');
    assert.ok(fs.existsSync(ctlPath), 'SupportAnalyticsController must exist');

    const ctlCode = fs.readFileSync(ctlPath, 'utf8');
    assert.ok(ctlCode.includes('@RequestMapping("/api/v1/support/analytics")'));
    assert.ok(ctlCode.includes('@GetMapping("/overview")'));
    assert.ok(ctlCode.includes('@GetMapping("/ticket-trends")'));
    assert.ok(ctlCode.includes('@GetMapping("/backlog")'));
    assert.ok(ctlCode.includes('@GetMapping("/resolution")'));
    assert.ok(ctlCode.includes('@GetMapping("/distributions")'));
    assert.ok(ctlCode.includes('@GetMapping("/reports/tickets")'));
    assert.ok(ctlCode.includes('@GetMapping("/metric-definitions")'));
    assert.ok(ctlCode.includes('@GetMapping("/export/csv")'));

    const secPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secCode = fs.readFileSync(secPath, 'utf8');
    assert.ok(secCode.includes('canViewGlobalSupportAnalytics'), 'Must have canViewGlobalSupportAnalytics');
    assert.ok(secCode.includes('canViewCompanySupportAnalytics'), 'Must have canViewCompanySupportAnalytics');
    assert.ok(secCode.includes('canExportSupportAnalytics'), 'Must have canExportSupportAnalytics');
});

test('AC-29 to AC-35: Functional Frontend UI in frontend/app/support-analytics/', () => {
    const uiDir = path.join(REPO_ROOT, 'frontend/app/support-analytics');
    assert.ok(fs.existsSync(uiDir), 'Frontend directory must exist');

    const indexHtml = fs.readFileSync(path.join(uiDir, 'index.html'), 'utf8');
    const mirrorHtml = fs.readFileSync(path.join(uiDir, 'support-analytics.html'), 'utf8');
    assert.ok(indexHtml.includes('Support Analytics & Operational Reporting'));
    assert.ok(indexHtml.includes('id="valTotalCreated"'));
    assert.ok(indexHtml.includes('id="valCurrentBacklog"'));
    assert.ok(indexHtml.includes('id="trendContainer"'));
    assert.ok(indexHtml.includes('id="agingContainer"'));
    assert.ok(indexHtml.includes('id="btnExport"'));
    assert.ok(indexHtml.includes('id="btnMetricsModal"'));
    assert.equal(indexHtml, mirrorHtml, 'Index and mirror HTML must match');

    const css = fs.readFileSync(path.join(uiDir, 'support-analytics.css'), 'utf8');
    assert.ok(css.includes('--bg-primary: #0f172a'));
    assert.ok(css.includes('.aging-card'));
    assert.ok(css.includes('.trend-bar'));

    const apiJs = fs.readFileSync(path.join(uiDir, 'support-analytics.api.js'), 'utf8');
    assert.ok(apiJs.includes('getOverview'));
    assert.ok(apiJs.includes('getTicketTrends'));
    assert.ok(apiJs.includes('getBacklog'));
    assert.ok(apiJs.includes('exportCsv'));

    const appJs = fs.readFileSync(path.join(uiDir, 'support-analytics.js'), 'utf8');
    assert.ok(appJs.includes('loadOverview'));
    assert.ok(appJs.includes('loadTrends'));
    assert.ok(appJs.includes('loadBacklog'));
    assert.ok(appJs.includes('loadDistributions'));
    assert.ok(appJs.includes('loadReports'));
});

