import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

test('AC-01: Module 53 Architecture Catalog (support-manager-dashboard-catalog.json)', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/support-manager-dashboard-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'support-manager-dashboard-catalog.json must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_53');
    assert.equal(catalog.name, 'Support Manager Workspace & Operational Control Dashboard');
    assert.equal(catalog.phase, 'PHASE_11_ADVANCED_SUPPORT_ADMINISTRATION');
    assert.equal(catalog.governanceMode, 'STRICT');
    assert.ok(Array.isArray(catalog.capabilities), 'Capabilities must be an array');
    assert.ok(catalog.capabilities.includes('OPERATIONAL_KPI_AGGREGATION'), 'Must declare OPERATIONAL_KPI_AGGREGATION');
    assert.ok(catalog.capabilities.includes('TEAM_WORKLOAD_MONITORING'), 'Must declare TEAM_WORKLOAD_MONITORING');
    assert.ok(catalog.capabilities.includes('ACTIONABLE_ATTENTION_PRIORITIZATION'), 'Must declare ACTIONABLE_ATTENTION_PRIORITIZATION');

    const roles = catalog.authorizedRoles || [];
    assert.ok(roles.includes('ROLE_SUPPORT_MANAGER'), 'Must authorize ROLE_SUPPORT_MANAGER');
    assert.ok(roles.includes('ROLE_SUPPORT_ADMIN'), 'Must authorize ROLE_SUPPORT_ADMIN');
    assert.ok(roles.includes('ROLE_SUPPORT_QUALITY_AUDITOR'), 'Must authorize ROLE_SUPPORT_QUALITY_AUDITOR (read-only)');
});

test('AC-02: Database Migration Verification (V264_1)', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V264_1__support_manager_workspace_and_operational_control.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V264_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_manager_alert_thresholds'), 'Must create support_manager_alert_thresholds table');
    assert.ok(sql.includes('max_unassigned_minutes'), 'Must define max_unassigned_minutes');
    assert.ok(sql.includes('breach_warning_percentage'), 'Must define breach_warning_percentage');
    assert.ok(sql.includes('backlog_warning_threshold'), 'Must define backlog_warning_threshold');
    assert.ok(sql.includes('support_manager_saved_views'), 'Must create support_manager_saved_views table');
    assert.ok(sql.includes('THRESH-GLOBAL-DEFAULT'), 'Must seed default global threshold');
});

test('AC-03: Entity Models Verification', () => {
    const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/manager/entity');
    const thresholdEntity = path.join(entityDir, 'SupportManagerAlertThresholdEntity.java');
    const savedViewEntity = path.join(entityDir, 'SupportManagerSavedViewEntity.java');

    assert.ok(fs.existsSync(thresholdEntity), 'SupportManagerAlertThresholdEntity exists');
    assert.ok(fs.existsSync(savedViewEntity), 'SupportManagerSavedViewEntity exists');

    const thresholdContent = fs.readFileSync(thresholdEntity, 'utf8');
    assert.ok(thresholdContent.includes('thresholdId'), 'thresholdId field required');
    assert.ok(thresholdContent.includes('maxUnassignedMinutes'), 'maxUnassignedMinutes field required');
    assert.ok(thresholdContent.includes('breachWarningPercentage'), 'breachWarningPercentage field required');
});

test('AC-04: Repository Models Verification', () => {
    const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/manager/repository');
    const thresholdRepo = path.join(repoDir, 'SupportManagerAlertThresholdRepository.java');
    const savedViewRepo = path.join(repoDir, 'SupportManagerSavedViewRepository.java');

    assert.ok(fs.existsSync(thresholdRepo), 'SupportManagerAlertThresholdRepository exists');
    assert.ok(fs.existsSync(savedViewRepo), 'SupportManagerSavedViewRepository exists');

    const repoContent = fs.readFileSync(thresholdRepo, 'utf8');
    assert.ok(repoContent.includes('findByThresholdId'), 'findByThresholdId method required');
    assert.ok(repoContent.includes('findByScopeTypeAndScopeId'), 'findByScopeTypeAndScopeId method required');
});

test('AC-05: DTOs & Data Contracts Verification', () => {
    const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/manager/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SupportManagerDashboardSummaryDto.java')), 'SupportManagerDashboardSummaryDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'TeamOperationalSummaryDto.java')), 'TeamOperationalSummaryDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'QueueOperationalSummaryDto.java')), 'QueueOperationalSummaryDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'ManagerAttentionItemDto.java')), 'ManagerAttentionItemDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'AttentionItemType.java')), 'AttentionItemType exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'OperationalActivityEventDto.java')), 'OperationalActivityEventDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'ManagerAlertThresholdDto.java')), 'ManagerAlertThresholdDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'UpdateManagerThresholdRequest.java')), 'UpdateManagerThresholdRequest exists');
});

test('AC-06: Security Evaluator Integration & Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    assert.ok(fs.existsSync(secPath), 'SupportSecurityEvaluator must exist');

    const secContent = fs.readFileSync(secPath, 'utf8');
    assert.ok(secContent.includes('canViewManagerDashboard()'), 'canViewManagerDashboard required');
    assert.ok(secContent.includes('canManageManagerWorkspace()'), 'canManageManagerWorkspace required');
    assert.ok(secContent.includes('ROLE_SUPPORT_QUALITY_AUDITOR'), 'Auditor role mapped in evaluator');
    assert.ok(secContent.includes('isAuditorOnly'), 'Auditor zero-mutation guard check required');
});

test('AC-07: Manager Service Interface & Implementation', () => {
    const srvDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/manager/service');
    const ifacePath = path.join(srvDir, 'SupportManagerDashboardService.java');
    const implPath = path.join(srvDir, 'impl/SupportManagerDashboardServiceImpl.java');

    assert.ok(fs.existsSync(ifacePath), 'SupportManagerDashboardService exists');
    assert.ok(fs.existsSync(implPath), 'SupportManagerDashboardServiceImpl exists');

    const implContent = fs.readFileSync(implPath, 'utf8');
    assert.ok(implContent.includes('getDashboardSummary'), 'getDashboardSummary implemented');
    assert.ok(implContent.includes('getTeamsOverview'), 'getTeamsOverview implemented');
    assert.ok(implContent.includes('getQueuesOverview'), 'getQueuesOverview implemented');
    assert.ok(implContent.includes('getAttentionItems'), 'getAttentionItems implemented');
    assert.ok(implContent.includes('getRecentOperationalActivity'), 'getRecentOperationalActivity implemented');
    assert.ok(implContent.includes('updateAlertThresholds'), 'updateAlertThresholds implemented');
});

test('AC-08: REST Controller Endpoints Verification', () => {
    const ctrlPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/manager/controller/SupportManagerDashboardController.java');
    assert.ok(fs.existsSync(ctrlPath), 'SupportManagerDashboardController exists');

    const content = fs.readFileSync(ctrlPath, 'utf8');
    assert.ok(content.includes('@RequestMapping("/api/v1/support/manager")'), 'Base mapping correct');
    assert.ok(content.includes('/dashboard/summary'), 'Summary endpoint declared');
    assert.ok(content.includes('/teams/overview'), 'Teams overview endpoint declared');
    assert.ok(content.includes('/queues/overview'), 'Queues overview endpoint declared');
    assert.ok(content.includes('/attention'), 'Attention items endpoint declared');
    assert.ok(content.includes('/activity'), 'Activity feed endpoint declared');
    assert.ok(content.includes('/thresholds'), 'Thresholds endpoint declared');
    assert.ok(content.includes('@PreAuthorize("@supportSecurity.canViewManagerDashboard()")'), 'View authorization enforced');
    assert.ok(content.includes('@PreAuthorize("@supportSecurity.canManageManagerWorkspace()")'), 'Manage authorization enforced');
});

test('AC-09: Dashboard HTML Tab Navigation', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.html');
    assert.ok(fs.existsSync(htmlPath), 'dashboard.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.ok(html.includes('id="tab-nav-manager"'), 'Must have tab-nav-manager button');
    assert.ok(html.includes('data-tab-target="section-manager"'), 'Must target section-manager');
    assert.ok(html.includes('Operational Control'), 'Tab label must be Operational Control');
});

test('AC-10: Dashboard HTML Section & Overview Card', () => {
    const html = fs.readFileSync(path.join(projectRoot, 'frontend/app/support-agent/dashboard.html'), 'utf8');
    assert.ok(html.includes('id="section-manager"'), 'Must have section-manager pane');
    assert.ok(html.includes('id="manager-overview-card"'), 'Must have manager-overview-card');
    assert.ok(html.includes('id="badge-manager-system-status"'), 'Must have badge-manager-system-status');
    assert.ok(html.includes('id="select-manager-scope"'), 'Must have select-manager-scope');
    assert.ok(html.includes('id="btn-refresh-manager-dashboard"'), 'Must have btn-refresh-manager-dashboard');
});

test('AC-11: Dashboard HTML KPI Metric Grid', () => {
    const html = fs.readFileSync(path.join(projectRoot, 'frontend/app/support-agent/dashboard.html'), 'utf8');
    assert.ok(html.includes('id="manager-kpi-grid"'), 'Must have manager-kpi-grid');
    assert.ok(html.includes('id="manager-kpi-active"'), 'Must have manager-kpi-active');
    assert.ok(html.includes('id="manager-kpi-unassigned"'), 'Must have manager-kpi-unassigned');
    assert.ok(html.includes('id="manager-kpi-breached"'), 'Must have manager-kpi-breached');
    assert.ok(html.includes('id="manager-kpi-approaching"'), 'Must have manager-kpi-approaching');
    assert.ok(html.includes('id="manager-kpi-escalations"'), 'Must have manager-kpi-escalations');
    assert.ok(html.includes('id="manager-kpi-critical"'), 'Must have manager-kpi-critical');
});

test('AC-12: Dashboard HTML Thresholds Configuration Panel', () => {
    const html = fs.readFileSync(path.join(projectRoot, 'frontend/app/support-agent/dashboard.html'), 'utf8');
    assert.ok(html.includes('id="btn-toggle-manager-thresholds"'), 'Must have btn-toggle-manager-thresholds');
    assert.ok(html.includes('id="manager-threshold-panel"'), 'Must have manager-threshold-panel');
    assert.ok(html.includes('id="input-threshold-unassigned"'), 'Must have input-threshold-unassigned');
    assert.ok(html.includes('id="input-threshold-breach-pct"'), 'Must have input-threshold-breach-pct');
    assert.ok(html.includes('id="input-threshold-backlog"'), 'Must have input-threshold-backlog');
    assert.ok(html.includes('id="btn-save-manager-thresholds"'), 'Must have btn-save-manager-thresholds');
});

test('AC-13: Dashboard HTML Priority Attention Feed Card', () => {
    const html = fs.readFileSync(path.join(projectRoot, 'frontend/app/support-agent/dashboard.html'), 'utf8');
    assert.ok(html.includes('id="manager-attention-card"'), 'Must have manager-attention-card');
    assert.ok(html.includes('id="badge-attention-count"'), 'Must have badge-attention-count');
    assert.ok(html.includes('id="select-attention-type-filter"'), 'Must have select-attention-type-filter');
    assert.ok(html.includes('id="select-attention-priority-filter"'), 'Must have select-attention-priority-filter');
    assert.ok(html.includes('id="btn-refresh-attention"'), 'Must have btn-refresh-attention');
    assert.ok(html.includes('id="container-manager-attention-list"'), 'Must have container-manager-attention-list');
});

test('AC-14: Dashboard HTML Team Workload Distribution Card', () => {
    const html = fs.readFileSync(path.join(projectRoot, 'frontend/app/support-agent/dashboard.html'), 'utf8');
    assert.ok(html.includes('id="manager-team-workload-card"'), 'Must have manager-team-workload-card');
    assert.ok(html.includes('id="badge-manager-teams-count"'), 'Must have badge-manager-teams-count');
    assert.ok(html.includes('id="select-manager-team-dept-filter"'), 'Must have select-manager-team-dept-filter');
    assert.ok(html.includes('id="btn-refresh-manager-teams"'), 'Must have btn-refresh-manager-teams');
    assert.ok(html.includes('id="container-manager-teams-list"'), 'Must have container-manager-teams-list');
});

test('AC-15: Dashboard HTML Queue Backlog Monitor Card', () => {
    const html = fs.readFileSync(path.join(projectRoot, 'frontend/app/support-agent/dashboard.html'), 'utf8');
    assert.ok(html.includes('id="manager-queue-backlog-card"'), 'Must have manager-queue-backlog-card');
    assert.ok(html.includes('id="badge-manager-queues-count"'), 'Must have badge-manager-queues-count');
    assert.ok(html.includes('id="select-manager-queue-dept-filter"'), 'Must have select-manager-queue-dept-filter');
    assert.ok(html.includes('id="btn-refresh-manager-queues"'), 'Must have btn-refresh-manager-queues');
    assert.ok(html.includes('id="container-manager-queues-list"'), 'Must have container-manager-queues-list');
});

test('AC-16: Dashboard HTML Operational Activity Feed Card', () => {
    const html = fs.readFileSync(path.join(projectRoot, 'frontend/app/support-agent/dashboard.html'), 'utf8');
    assert.ok(html.includes('id="manager-activity-feed-card"'), 'Must have manager-activity-feed-card');
    assert.ok(html.includes('id="btn-refresh-manager-activity"'), 'Must have btn-refresh-manager-activity');
    assert.ok(html.includes('id="container-manager-activity-list"'), 'Must have container-manager-activity-list');
});

test('AC-17: Dashboard API Client Methods and Named Exports', () => {
    const apiPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.api.js');
    assert.ok(fs.existsSync(apiPath), 'dashboard.api.js must exist');

    const apiContent = fs.readFileSync(apiPath, 'utf8');
    assert.ok(apiContent.includes('getManagerDashboardSummary'), 'getManagerDashboardSummary in agentApi');
    assert.ok(apiContent.includes('getManagerTeamsOverview'), 'getManagerTeamsOverview in agentApi');
    assert.ok(apiContent.includes('getManagerQueuesOverview'), 'getManagerQueuesOverview in agentApi');
    assert.ok(apiContent.includes('getManagerAttentionItems'), 'getManagerAttentionItems in agentApi');
    assert.ok(apiContent.includes('getManagerActivity'), 'getManagerActivity in agentApi');
    assert.ok(apiContent.includes('getManagerThresholds'), 'getManagerThresholds in agentApi');
    assert.ok(apiContent.includes('updateManagerThresholds'), 'updateManagerThresholds in agentApi');

    assert.ok(apiContent.includes('export const fetchManagerDashboardSummary'), 'fetchManagerDashboardSummary export required');
    assert.ok(apiContent.includes('export const fetchManagerTeamsOverview'), 'fetchManagerTeamsOverview export required');
    assert.ok(apiContent.includes('export const fetchManagerQueuesOverview'), 'fetchManagerQueuesOverview export required');
    assert.ok(apiContent.includes('export const fetchManagerAttentionItems'), 'fetchManagerAttentionItems export required');
    assert.ok(apiContent.includes('export const fetchManagerActivity'), 'fetchManagerActivity export required');
    assert.ok(apiContent.includes('export const fetchManagerThresholds'), 'fetchManagerThresholds export required');
    assert.ok(apiContent.includes('export const updateManagerThresholds'), 'updateManagerThresholds export required');
});

test('AC-18: Dashboard JS Controller Logic', () => {
    const jsPath = path.join(projectRoot, 'frontend/app/support-agent/dashboard.js');
    assert.ok(fs.existsSync(jsPath), 'dashboard.js must exist');

    const jsContent = fs.readFileSync(jsPath, 'utf8');
    assert.ok(jsContent.includes('setupSupportManagerControls'), 'setupSupportManagerControls declared');
    assert.ok(jsContent.includes('loadManagerDashboard'), 'loadManagerDashboard declared');
    assert.ok(jsContent.includes('loadManagerAttention'), 'loadManagerAttention declared');
    assert.ok(jsContent.includes('loadManagerTeamWorkload'), 'loadManagerTeamWorkload declared');
    assert.ok(jsContent.includes('loadManagerQueueBacklogs'), 'loadManagerQueueBacklogs declared');
    assert.ok(jsContent.includes('loadManagerActivity'), 'loadManagerActivity declared');
    assert.ok(jsContent.includes('loadManagerThresholds'), 'loadManagerThresholds declared');
    assert.ok(jsContent.includes('saveManagerThresholds'), 'saveManagerThresholds declared');
});

test('AC-19: Interactive Ticket Drill-Down Integration', () => {
    const jsContent = fs.readFileSync(path.join(projectRoot, 'frontend/app/support-agent/dashboard.js'), 'utf8');
    assert.ok(jsContent.includes('btn-inspect-ticket'), 'Must wire btn-inspect-ticket click listener');
    assert.ok(jsContent.includes('loadTicketDetail'), 'Must invoke loadTicketDetail on ticket inspection');
    assert.ok(jsContent.includes('tab-nav-conversation'), 'Must switch to customer conversation on drill-down');
});

test('AC-20: Auditor Zero-Mutation Guard on Manager Thresholds', () => {
    const jsContent = fs.readFileSync(path.join(projectRoot, 'frontend/app/support-agent/dashboard.js'), 'utf8');
    assert.ok(jsContent.includes('isQualityAuditor()'), 'Must check isQualityAuditor in saveManagerThresholds');
    assert.ok(jsContent.includes('Auditor Zero-Mutation Guard enforced'), 'Must block auditor mutation with warning');
});

