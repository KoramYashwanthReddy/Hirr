// frontend/tests/module97-performance-analytics.test.mjs
// Acceptance test suite for HirrApp Module 97 - Agent, Team, Queue & Department Performance Analytics

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-08: Architecture Catalog & Implementation Map specify valid performance analytics invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/performance-analytics-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Performance Catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, '97');
    assert.equal(content.summary.moduleCode, 'MOD-97');
    assert.ok(content.phase.includes('Phase 20'));
    assert.ok(content.summary.dimensions.includes('AGENT'));
    assert.ok(content.summary.dimensions.includes('TEAM'));
    assert.ok(content.summary.dimensions.includes('QUEUE'));
    assert.ok(content.summary.dimensions.includes('DEPARTMENT'));

    assert.ok(content.invariants.some(i => i.includes('Authoritative Data Only')));
    assert.ok(content.invariants.some(i => i.includes('No Artificial Composite Scores')));
    assert.ok(content.invariants.some(i => i.includes('Current vs Historical Ownership Distinction')));
    assert.ok(content.invariants.some(i => i.includes('Disclosure of Missing History')));
    assert.ok(content.invariants.some(i => i.includes('Tenant Isolation')));

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module97-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_11'), 'Must reference migration V295_11');
    assert.ok(mapContent.includes('/agents/performance'), 'Must document agent performance endpoint');
    assert.ok(mapContent.includes('/performance/comparison'), 'Must document comparison endpoint');
});

test('AC-09 to AC-15: Database Migration V295_11 & Domain Entities', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_11__agent_team_queue_department_performance_analytics.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_11 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('idx_st_perf_agent_status'), 'Must create agent status index');
    assert.ok(sql.includes('idx_st_perf_team_status'), 'Must create team status index');
    assert.ok(sql.includes('idx_st_perf_queue_status'), 'Must create queue status index');
    assert.ok(sql.includes('support_performance_analytics_audit_events'), 'Must create performance audit events table');

    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/performance/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportPerformanceAuditLogEntity.java')));

    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/performance/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportPerformanceAuditLogRepository.java')));
});

test('AC-16 to AC-22: Domain DTOs & Service Contracts', () => {
    const dtoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/performance/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'AgentPerformanceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AgentDetailPerformanceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TeamPerformanceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TeamDetailPerformanceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'QueuePerformanceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'QueueDetailPerformanceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'DepartmentPerformanceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'DepartmentDetailPerformanceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'PerformanceComparisonRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'PerformanceComparisonResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'PerformanceMetricDefinitionDto.java')));

    const srvDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/performance/service');
    assert.ok(fs.existsSync(path.join(srvDir, 'SupportPerformanceAnalyticsService.java')));
    assert.ok(fs.existsSync(path.join(srvDir, 'impl/SupportPerformanceAnalyticsServiceImpl.java')));

    const srvCode = fs.readFileSync(path.join(srvDir, 'impl/SupportPerformanceAnalyticsServiceImpl.java'), 'utf8');
    assert.ok(srvCode.includes('comparePerformance'), 'Must implement comparison logic');
    assert.ok(srvCode.includes('resolveEffectiveCompanyScope'), 'Must enforce tenant isolation');
    assert.ok(srvCode.includes('computeAgingBuckets'), 'Must compute aging buckets');
});

test('AC-23 to AC-28: REST API Controller & Security Evaluator', () => {
    const ctlPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/performance/controller/SupportPerformanceAnalyticsController.java');
    assert.ok(fs.existsSync(ctlPath), 'SupportPerformanceAnalyticsController must exist');

    const ctlCode = fs.readFileSync(ctlPath, 'utf8');
    assert.ok(ctlCode.includes('@GetMapping("/agents/performance")'));
    assert.ok(ctlCode.includes('@GetMapping("/teams/performance")'));
    assert.ok(ctlCode.includes('@GetMapping("/queues/performance")'));
    assert.ok(ctlCode.includes('@GetMapping("/departments/performance")'));
    assert.ok(ctlCode.includes('@GetMapping("/performance/comparison")'));
    assert.ok(ctlCode.includes('@GetMapping("/performance/metric-definitions")'));

    const secPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secCode = fs.readFileSync(secPath, 'utf8');
    assert.ok(secCode.includes('canViewAgentPerformance'), 'Must include canViewAgentPerformance');
    assert.ok(secCode.includes('canViewTeamPerformance'), 'Must include canViewTeamPerformance');
    assert.ok(secCode.includes('canViewQueuePerformance'), 'Must include canViewQueuePerformance');
    assert.ok(secCode.includes('canViewDepartmentPerformance'), 'Must include canViewDepartmentPerformance');
    assert.ok(secCode.includes('canViewPerformanceComparison'), 'Must include canViewPerformanceComparison');
});

test('AC-29 to AC-35: Functional Frontend UI in frontend/app/support-performance-analytics/', () => {
    const uiDir = path.join(REPO_ROOT, 'frontend/app/support-performance-analytics');
    assert.ok(fs.existsSync(uiDir), 'Frontend UI directory must exist');

    const indexHtml = fs.readFileSync(path.join(uiDir, 'index.html'), 'utf8');
    const mirrorHtml = fs.readFileSync(path.join(uiDir, 'support-performance-analytics.html'), 'utf8');
    assert.ok(indexHtml.includes('Agent, Team, Queue & Department Performance Analytics'));
    assert.ok(indexHtml.includes('id="tab-agents"'));
    assert.ok(indexHtml.includes('id="tab-teams"'));
    assert.ok(indexHtml.includes('id="tab-queues"'));
    assert.ok(indexHtml.includes('id="tab-departments"'));
    assert.ok(indexHtml.includes('id="tab-comparisons"'));
    assert.equal(indexHtml, mirrorHtml, 'Index and mirror HTML must match');

    const css = fs.readFileSync(path.join(uiDir, 'support-performance-analytics.css'), 'utf8');
    assert.ok(css.includes('--bg-primary: #0f172a'));
    assert.ok(css.includes('.tabs-nav'));

    const apiJs = fs.readFileSync(path.join(uiDir, 'support-performance-analytics.api.js'), 'utf8');
    assert.ok(apiJs.includes('getAgents'));
    assert.ok(apiJs.includes('getTeams'));
    assert.ok(apiJs.includes('getQueues'));
    assert.ok(apiJs.includes('comparePerformance'));

    const appJs = fs.readFileSync(path.join(uiDir, 'support-performance-analytics.js'), 'utf8');
    assert.ok(appJs.includes('loadAgents'));
    assert.ok(appJs.includes('loadTeams'));
    assert.ok(appJs.includes('loadQueues'));
    assert.ok(appJs.includes('loadComparison'));
});

