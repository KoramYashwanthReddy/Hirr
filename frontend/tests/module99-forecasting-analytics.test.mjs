// frontend/tests/module99-forecasting-analytics.test.mjs
// Acceptance test suite for HirrApp Module 99 - Support Demand Forecasting, Capacity Planning & Recurring Problem Analytics

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-08: Architecture Catalog & Implementation Map specify valid forecasting invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/demand-forecasting-capacity-recurring-problem-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Forecasting Catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, '99');
    assert.equal(content.summary.moduleCode, 'MOD-99');
    assert.ok(content.phase.includes('Phase 20'));
    assert.ok(content.summary.domains.includes('DEMAND_FORECASTING'));
    assert.ok(content.summary.domains.includes('CAPACITY_PLANNING'));
    assert.ok(content.summary.domains.includes('RECURRING_PROBLEMS'));

    assert.ok(content.invariants.some(i => i.includes('Authoritative Demand Only')));
    assert.ok(content.invariants.some(i => i.includes('No Fabricated Historical Data')));
    assert.ok(content.invariants.some(i => i.includes('Chronological Backtesting')));
    assert.ok(content.invariants.some(i => i.includes('Throughput Proxy Disclosure')));
    assert.ok(content.invariants.some(i => i.includes('Hypothetical Scenarios Non-Mutation')));
    assert.ok(content.invariants.some(i => i.includes('Non-Punitive Workload Imbalance')));
    assert.ok(content.invariants.some(i => i.includes('Candidate vs Confirmed Separation')));
    assert.ok(content.invariants.some(i => i.includes('Tenant Isolation Enforcement')));

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module99-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_13'), 'Must reference migration V295_13');
    assert.ok(mapContent.includes('/forecast/demand'), 'Must document demand forecast endpoint');
    assert.ok(mapContent.includes('/forecast/evaluation'), 'Must document evaluation endpoint');
    assert.ok(mapContent.includes('/capacity/overview'), 'Must document capacity overview endpoint');
    assert.ok(mapContent.includes('/capacity/scenarios'), 'Must document scenarios endpoint');
    assert.ok(mapContent.includes('/recurring-issues'), 'Must document recurring issues endpoint');
});

test('AC-09 to AC-15: Database Migration V295_13 & Domain Entities', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_13__support_demand_forecasting_capacity_planning_recurring_problems.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_13 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('idx_st_forecast_created'), 'Must create ticket creation index');
    assert.ok(sql.includes('support_forecasting_capacity_audit_events'), 'Must create forecasting audit events table');
    assert.ok(sql.includes('support_candidate_problem_reviews'), 'Must create candidate problem reviews table');

    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/forecasting/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportForecastingAuditLogEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportCandidateProblemReviewEntity.java')));

    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/forecasting/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportForecastingAuditLogRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportCandidateProblemReviewRepository.java')));
});

test('AC-16 to AC-22: Domain DTOs & Service Contracts', () => {
    const dtoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'DemandForecastRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'DemandForecastResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ForecastEvaluationResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CapacityOverviewResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CapacityScenarioRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CapacityScenarioResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'WorkloadImbalanceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RecurringProblemAnalyticsDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CandidateGroupReviewRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CandidateGroupReviewResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ForecastingMetricDefinitionDto.java')));

    const srvDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/forecasting/service');
    assert.ok(fs.existsSync(path.join(srvDir, 'SupportDemandForecastingService.java')));
    assert.ok(fs.existsSync(path.join(srvDir, 'impl/SupportDemandForecastingServiceImpl.java')));

    const srvCode = fs.readFileSync(path.join(srvDir, 'impl/SupportDemandForecastingServiceImpl.java'), 'utf8');
    assert.ok(srvCode.includes('generateDemandForecast'), 'Must implement generateDemandForecast');
    assert.ok(srvCode.includes('evaluateForecast'), 'Must implement evaluateForecast');
    assert.ok(srvCode.includes('getCapacityOverview'), 'Must implement getCapacityOverview');
    assert.ok(srvCode.includes('simulateCapacityScenario'), 'Must implement simulateCapacityScenario');
    assert.ok(srvCode.includes('getWorkloadImbalance'), 'Must implement getWorkloadImbalance');
    assert.ok(srvCode.includes('getRecurringProblemAnalytics'), 'Must implement getRecurringProblemAnalytics');
    assert.ok(srvCode.includes('reviewCandidateGroup'), 'Must implement reviewCandidateGroup');
    assert.ok(srvCode.includes('resolveEffectiveCompanyScope'), 'Must enforce tenant isolation');
});

test('AC-23 to AC-28: REST API Controller & Security Evaluator', () => {
    const ctlPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java');
    assert.ok(fs.existsSync(ctlPath), 'SupportDemandForecastingController must exist');

    const ctlCode = fs.readFileSync(ctlPath, 'utf8');
    assert.ok(ctlCode.includes('@GetMapping("/forecast/demand")'));
    assert.ok(ctlCode.includes('@GetMapping("/forecast/evaluation")'));
    assert.ok(ctlCode.includes('@GetMapping("/capacity/overview")'));
    assert.ok(ctlCode.includes('@PostMapping("/capacity/scenarios")'));
    assert.ok(ctlCode.includes('@GetMapping("/capacity/imbalance")'));
    assert.ok(ctlCode.includes('@GetMapping("/recurring-issues")'));
    assert.ok(ctlCode.includes('@GetMapping("/recurring-issues/candidates")'));
    assert.ok(ctlCode.includes('@PostMapping("/recurring-issues/candidates/review")'));
    assert.ok(ctlCode.includes('@GetMapping("/forecast/metric-definitions")'));

    const secPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secCode = fs.readFileSync(secPath, 'utf8');
    assert.ok(secCode.includes('canViewDemandForecast'), 'Must include canViewDemandForecast');
    assert.ok(secCode.includes('canViewCapacityAnalytics'), 'Must include canViewCapacityAnalytics');
    assert.ok(secCode.includes('canRunCapacityScenarios'), 'Must include canRunCapacityScenarios');
    assert.ok(secCode.includes('canViewRecurringProblemAnalytics'), 'Must include canViewRecurringProblemAnalytics');
    assert.ok(secCode.includes('canReviewCandidateProblems'), 'Must include canReviewCandidateProblems');
});

test('AC-29 to AC-35: Functional Frontend UI in frontend/app/support-forecasting/', () => {
    const appDir = path.join(REPO_ROOT, 'frontend/app/support-forecasting');
    assert.ok(fs.existsSync(path.join(appDir, 'index.html')));
    assert.ok(fs.existsSync(path.join(appDir, 'support-forecasting.html')));
    assert.ok(fs.existsSync(path.join(appDir, 'support-forecasting.css')));
    assert.ok(fs.existsSync(path.join(appDir, 'support-forecasting.api.js')));
    assert.ok(fs.existsSync(path.join(appDir, 'support-forecasting.js')));

    const htmlContent = fs.readFileSync(path.join(appDir, 'index.html'), 'utf8');
    assert.ok(htmlContent.includes('Module 99'), 'UI must show Module 99 badge');
    assert.ok(htmlContent.includes('Phase 20: Analytics & BI'), 'UI must show Phase 20 badge');
    assert.ok(htmlContent.includes('data-tab="forecast"'), 'UI must contain Forecast tab');
    assert.ok(htmlContent.includes('data-tab="accuracy"'), 'UI must contain Accuracy tab');
    assert.ok(htmlContent.includes('data-tab="capacity"'), 'UI must contain Capacity tab');
    assert.ok(htmlContent.includes('data-tab="scenarios"'), 'UI must contain Scenarios tab');
    assert.ok(htmlContent.includes('data-tab="recurring"'), 'UI must contain Recurring Issues tab');
    assert.ok(htmlContent.includes('Notice: Demand projections are probabilistic estimates'), 'UI must contain non-guarantee disclaimer');
    assert.ok(htmlContent.includes('Throughput Proxy Notice:'), 'UI must contain throughput proxy notice');

    const apiContent = fs.readFileSync(path.join(appDir, 'support-forecasting.api.js'), 'utf8');
    assert.ok(apiContent.includes('/forecast/demand'));
    assert.ok(apiContent.includes('/forecast/evaluation'));
    assert.ok(apiContent.includes('/capacity/overview'));
    assert.ok(apiContent.includes('/capacity/scenarios'));
    assert.ok(apiContent.includes('/recurring-issues'));
    assert.ok(apiContent.includes('/recurring-issues/candidates/review'));
    assert.ok(apiContent.includes('/forecast/metric-definitions'));
});

