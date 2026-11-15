import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();
const CATALOG_PATH = path.join(ROOT_DIR, 'src/main/resources/architecture/workflow-configuration-versioning-catalog.json');
const MIGRATION_PATH = path.join(ROOT_DIR, 'src/main/resources/db/manual/V266_1__support_workflow_configuration_versioning_and_administrative_audit.sql');
const ENTITY_CONFIG_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/workflow/entity/SupportWorkflowConfigurationEntity.java');
const ENTITY_VERSION_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/workflow/entity/SupportConfigurationVersionEntity.java');
const REPO_CONFIG_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/workflow/repository/SupportWorkflowConfigurationRepository.java');
const REPO_VERSION_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/workflow/repository/SupportConfigurationVersionRepository.java');
const SEC_EVALUATOR_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
const SERVICE_IFACE_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/workflow/service/WorkflowConfigurationService.java');
const SERVICE_IMPL_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/workflow/service/impl/WorkflowConfigurationServiceImpl.java');
const VALIDATION_SERVICE_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/workflow/service/WorkflowConfigurationValidationService.java');
const CONTROLLER_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/workflow/controller/WorkflowConfigurationController.java');
const AUDIT_CONTROLLER_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/workflow/controller/WorkflowAuditController.java');
const HTML_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.html');
const API_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
const DASHBOARD_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');

test('AC-01: Architecture Catalog Specification for Module 55', () => {
    assert.ok(fs.existsSync(CATALOG_PATH), 'Catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(CATALOG_PATH, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_55');
    assert.equal(catalog.phase, 'PHASE_11_ADVANCED_SUPPORT_ADMINISTRATION');
    assert.ok(Array.isArray(catalog.configurationTypes), 'Configuration types must be an array');
    assert.ok(catalog.configurationTypes.includes('TICKET_LIFECYCLE_WORKFLOW'));
    assert.ok(catalog.configurationTypes.includes('SPECIALIST_ROUTING_WORKFLOW'));
    assert.ok(catalog.configurationTypes.includes('SLA_GOVERNANCE_WORKFLOW'));
    assert.ok(catalog.configurationTypes.includes('SUPPORT_TEAM_GOVERNANCE'));
    assert.ok(catalog.lifecycleStates.includes('DRAFT'));
    assert.ok(catalog.lifecycleStates.includes('PUBLISHED'));
    assert.ok(catalog.lifecycleStates.includes('SUPERSEDED'));
    assert.ok(catalog.lifecycleStates.includes('ARCHIVED'));
    assert.ok(catalog.auditActions.includes('CONFIG_PUBLISH'));
    assert.ok(catalog.auditActions.includes('CONFIG_RESTORE'));
    assert.ok(catalog.auditActions.includes('CONCURRENCY_CONFLICT'));
    assert.ok(catalog.invariants.some(i => i.includes('IMMUTABLE_PUBLISHED_VERSIONS')), 'Immutable published versions invariant required');
    assert.ok(catalog.invariants.some(i => i.includes('AUDITOR_ZERO_MUTATION_GUARD')), 'Auditor zero-mutation guard invariant required');
});

test('AC-02: Database Schema & Migration V266_1', () => {
    assert.ok(fs.existsSync(MIGRATION_PATH), 'V266_1 migration must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_workflow_configurations'), 'Table support_workflow_configurations required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_configuration_versions'), 'Table support_configuration_versions required');
    assert.ok(sql.includes('config_id'), 'config_id column required');
    assert.ok(sql.includes('draft_revision'), 'draft_revision column required');
    assert.ok(sql.includes('current_published_version'), 'current_published_version column required');
    assert.ok(sql.includes('configuration_payload'), 'configuration_payload column required');
    assert.ok(sql.includes('uk_swc_name_scope'), 'Unique constraint on name and scope required');
    assert.ok(sql.includes('uk_scv_config_version'), 'Unique constraint on config and version required');
    assert.ok(sql.includes('CFG-TICKET-LIFECYCLE-DEFAULT'), 'Default seed configurations required');
});

test('AC-03: Configuration Entity & Repository Layer', () => {
    assert.ok(fs.existsSync(ENTITY_CONFIG_PATH), 'Configuration entity must exist');
    assert.ok(fs.existsSync(REPO_CONFIG_PATH), 'Configuration repository must exist');
    const entityCode = fs.readFileSync(ENTITY_CONFIG_PATH, 'utf8');
    const repoCode = fs.readFileSync(REPO_CONFIG_PATH, 'utf8');
    assert.ok(entityCode.includes('support_workflow_configurations'));
    assert.ok(entityCode.includes('int draftRevision'));
    assert.ok(entityCode.includes('int currentPublishedVersion'));
    assert.ok(entityCode.includes('String draftPayload'));
    assert.ok(repoCode.includes('findByConfigId'));
    assert.ok(repoCode.includes('findByConfigType'));
});

test('AC-04: Immutable Version Entity & Repository Layer', () => {
    assert.ok(fs.existsSync(ENTITY_VERSION_PATH), 'Version entity must exist');
    assert.ok(fs.existsSync(REPO_VERSION_PATH), 'Version repository must exist');
    const entityCode = fs.readFileSync(ENTITY_VERSION_PATH, 'utf8');
    const repoCode = fs.readFileSync(REPO_VERSION_PATH, 'utf8');
    assert.ok(entityCode.includes('support_configuration_versions'));
    assert.ok(entityCode.includes('int versionNumber'));
    assert.ok(entityCode.includes('String configurationPayload'));
    assert.ok(repoCode.includes('findByConfigIdOrderByVersionNumberDesc'));
    assert.ok(repoCode.includes('findByConfigIdAndVersionNumber'));
});

test('AC-05: Workflow Configuration DTOs Verification', () => {
    const dtoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/workflow/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'WorkflowConfigurationDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateWorkflowConfigurationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'UpdateDraftConfigurationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ValidateConfigurationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'PublishConfigurationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'PublishConfigurationResultDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'WorkflowAdminOverviewDto.java')));
});

test('AC-06: Versioning & Diff DTOs Verification', () => {
    const dtoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/workflow/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'ConfigurationVersionSummaryDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ConfigurationVersionDetailDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CompareVersionsRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'FieldDifferenceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'VersionComparisonResultDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RestoreVersionRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RestoreVersionResultDto.java')));
});

test('AC-07: Security Evaluator & Auditor Zero-Mutation Guard', () => {
    assert.ok(fs.existsSync(SEC_EVALUATOR_PATH), 'SupportSecurityEvaluator must exist');
    const evaluatorCode = fs.readFileSync(SEC_EVALUATOR_PATH, 'utf8');
    assert.ok(evaluatorCode.includes('canViewWorkflowConfiguration'), 'canViewWorkflowConfiguration must be defined');
    assert.ok(evaluatorCode.includes('canManageWorkflowConfiguration'), 'canManageWorkflowConfiguration must be defined');
    assert.ok(evaluatorCode.includes('if (isAuditorOnly(principal)) {'), 'Auditor must be blocked from manage');
    assert.ok(evaluatorCode.includes('ROLE_SUPPORT_QUALITY_AUDITOR'), 'Auditor role reference required');
});

test('AC-08: Workflow Configuration Service Contract', () => {
    assert.ok(fs.existsSync(SERVICE_IFACE_PATH), 'WorkflowConfigurationService interface must exist');
    const ifaceCode = fs.readFileSync(SERVICE_IFACE_PATH, 'utf8');
    assert.ok(ifaceCode.includes('getOverview'));
    assert.ok(ifaceCode.includes('createConfiguration'));
    assert.ok(ifaceCode.includes('updateDraft'));
    assert.ok(ifaceCode.includes('validateDraft'));
    assert.ok(ifaceCode.includes('publishConfiguration'));
    assert.ok(ifaceCode.includes('compareVersions'));
    assert.ok(ifaceCode.includes('restoreVersion'));
    assert.ok(ifaceCode.includes('archiveConfiguration'));
});

test('AC-09: Workflow Configuration Service Implementation & Concurrency Protection', () => {
    assert.ok(fs.existsSync(SERVICE_IMPL_PATH), 'WorkflowConfigurationServiceImpl must exist');
    const implCode = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(implCode.includes('Optimistic locking revision conflict'), 'Concurrency conflict detection must be present');
    assert.ok(implCode.includes('HttpStatus.CONFLICT'), 'Must return 409 on revision conflict');
    assert.ok(implCode.includes('CONCURRENCY_CONFLICT'), 'Must log concurrency conflict audit');
    assert.ok(implCode.includes('recordAuditLog'), 'Must log administrative audit actions');
});

test('AC-10: Immutable Published Versions Contract', () => {
    const implCode = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(implCode.includes('int newVersion = previousVersion + 1;'), 'Strict increment of version number required');
    assert.ok(implCode.includes('versionRepository.save(versionEntity);'), 'New version record persisted');
    assert.ok(implCode.includes('v.setLifecycleState("SUPERSEDED");'), 'Prior published version superseded');
});

test('AC-11: Structural & Semantic Validation Engine', () => {
    assert.ok(fs.existsSync(VALIDATION_SERVICE_PATH), 'WorkflowConfigurationValidationService must exist');
    const valCode = fs.readFileSync(VALIDATION_SERVICE_PATH, 'utf8');
    assert.ok(valCode.includes('validatePayload'), 'validatePayload method required');
    assert.ok(valCode.includes('computeValidationHash'), 'Checksum computation required');
    assert.ok(valCode.includes('TICKET_LIFECYCLE_WORKFLOW'), 'Specific validation logic per workflow');
    assert.ok(valCode.includes('SPECIALIST_ROUTING_WORKFLOW'), 'Routing workflow rules validation');
    assert.ok(valCode.includes('SLA_GOVERNANCE_WORKFLOW'), 'SLA governance rules validation');
});

test('AC-12: Version Comparison & Diff Engine with Sensitive Field Masking', () => {
    const valCode = fs.readFileSync(VALIDATION_SERVICE_PATH, 'utf8');
    assert.ok(valCode.includes('comparePayloads'), 'comparePayloads method required');
    assert.ok(valCode.includes('isSensitiveKey'), 'Sensitive field detection required');
    assert.ok(valCode.includes('********'), 'Masking pattern required');
    assert.ok(valCode.includes('ADDED') && valCode.includes('REMOVED') && valCode.includes('MODIFIED'), 'Diff action types required');
});

test('AC-13: Controlled Restoration Workflow', () => {
    const implCode = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(implCode.includes('restoreVersion'), 'restoreVersion implementation required');
    assert.ok(implCode.includes('CONFIG_RESTORE'), 'CONFIG_RESTORE audit action logged');
    assert.ok(implCode.includes('request.isPublishImmediately()'), 'Supports restoring as new published version or draft');
});

test('AC-14: Administrative Audit Logging Integration', () => {
    const implCode = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(implCode.includes('CONFIG_CREATE'), 'Audits config creation');
    assert.ok(implCode.includes('DRAFT_UPDATE'), 'Audits draft updates');
    assert.ok(implCode.includes('CONFIG_VALIDATE'), 'Audits validation');
    assert.ok(implCode.includes('CONFIG_PUBLISH'), 'Audits publication');
    assert.ok(implCode.includes('CONFIG_ARCHIVE'), 'Audits archiving');
});

test('AC-15: REST Controllers Contract Verification', () => {
    assert.ok(fs.existsSync(CONTROLLER_PATH), 'WorkflowConfigurationController must exist');
    assert.ok(fs.existsSync(AUDIT_CONTROLLER_PATH), 'WorkflowAuditController must exist');
    const ctrlCode = fs.readFileSync(CONTROLLER_PATH, 'utf8');
    const auditCtrlCode = fs.readFileSync(AUDIT_CONTROLLER_PATH, 'utf8');
    assert.ok(ctrlCode.includes('@RequestMapping("/api/v1/support/admin/configurations")'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurity.canViewWorkflowConfiguration()")'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurity.canManageWorkflowConfiguration()")'));
    assert.ok(auditCtrlCode.includes('@RequestMapping("/api/v1/support/admin/configuration-audit")'));
});

test('AC-16: Frontend Markup Integration in dashboard.html', () => {
    assert.ok(fs.existsSync(HTML_PATH), 'dashboard.html must exist');
    const html = fs.readFileSync(HTML_PATH, 'utf8');
    assert.ok(html.includes('id="tab-nav-workflow-config"'), 'Workflow tab navigation button required');
    assert.ok(html.includes('id="section-workflow-config"'), 'Workflow section container required');
    assert.ok(html.includes('id="workflow-kpi-grid"'), 'KPI metrics grid required');
    assert.ok(html.includes('id="workflow-inventory-card"'), 'Workflow inventory card required');
    assert.ok(html.includes('id="workflow-editor-card"'), 'Draft editor card required');
    assert.ok(html.includes('id="workflow-version-history-card"'), 'Immutable version history card required');
    assert.ok(html.includes('id="workflow-comparison-card"'), 'Comparison diff viewer card required');
    assert.ok(html.includes('id="workflow-audit-card"'), 'Administrative audit trail card required');
});

test('AC-17: Frontend API Client Endpoints in dashboard.api.js', () => {
    assert.ok(fs.existsSync(API_JS_PATH), 'dashboard.api.js must exist');
    const apiCode = fs.readFileSync(API_JS_PATH, 'utf8');
    const requiredMethods = [
        'getWorkflowConfigurationsOverview',
        'getWorkflowConfigurations',
        'getWorkflowConfiguration',
        'createWorkflowConfiguration',
        'updateWorkflowDraft',
        'validateWorkflowDraft',
        'publishWorkflowConfiguration',
        'getWorkflowVersions',
        'getWorkflowVersionDetail',
        'compareWorkflowVersions',
        'restoreWorkflowVersion',
        'archiveWorkflowConfiguration',
        'getWorkflowAuditLogs'
    ];
    for (const method of requiredMethods) {
        assert.ok(apiCode.includes(method), `dashboard.api.js must include ${method}`);
    }
});

test('AC-18: Frontend Controller Logic in dashboard.js', () => {
    assert.ok(fs.existsSync(DASHBOARD_JS_PATH), 'dashboard.js must exist');
    const jsCode = fs.readFileSync(DASHBOARD_JS_PATH, 'utf8');
    const requiredHandlers = [
        'setupWorkflowConfigurationControls',
        'loadWorkflowOverview',
        'loadWorkflowConfigurations',
        'selectWorkflowConfiguration',
        'saveWorkflowDraftAction',
        'validateWorkflowDraftAction',
        'publishWorkflowVersionAction',
        'loadWorkflowVersions',
        'compareWorkflowVersionAction',
        'restoreWorkflowVersionAction',
        'promptCreateWorkflowConfig',
        'loadWorkflowAuditLogs'
    ];
    for (const handler of requiredHandlers) {
        assert.ok(jsCode.includes(handler), `dashboard.js must define ${handler}`);
    }
});

test('AC-19: Frontend Auditor Zero-Mutation Guard Enforcement', () => {
    const jsCode = fs.readFileSync(DASHBOARD_JS_PATH, 'utf8');
    assert.ok(jsCode.includes('ROLE_SUPPORT_QUALITY_AUDITOR'), 'dashboard.js must reference auditor role');
    assert.ok(jsCode.includes('Auditor Zero-Mutation Guard enforced'), 'Must display auditor notification for mutations');
    assert.ok(jsCode.includes('isQualityAuditor()'), 'Checks quality auditor state');
});

test('AC-20: Zero Mock Policy & Authoritative System Integration', () => {
    const implCode = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    const apiCode = fs.readFileSync(API_JS_PATH, 'utf8');
    assert.ok(!implCode.includes('// mock data'), 'Backend must not have mock data');
    assert.ok(!apiCode.includes('return Promise.resolve({ mock: true })'), 'Frontend API client must not return mock stubs');
});
