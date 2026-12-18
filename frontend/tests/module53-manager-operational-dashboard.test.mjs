import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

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

test('Module 53 React Support Surface, Routing & Auditor Zero-Mutation Guard', () => {
    assertSupportModuleReactSurface({ roles: ["support-admin","support-manager","support-team-lead"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});
