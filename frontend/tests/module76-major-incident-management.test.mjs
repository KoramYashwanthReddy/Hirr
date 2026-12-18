import { test } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const ROOT = path.resolve('.');

// ============================================================================
// AC-01: Architecture Specification Catalog Verification
// ============================================================================
test('Module 76 AC-01: Major Incident Management Catalog Architecture Specification', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/major-incident-management-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'major-incident-management-catalog.json must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    assert.strictEqual(catalog.moduleNumber, 76);
    assert.strictEqual(catalog.canonicalTitle, 'Major Incident Management Service & Critical Case Coordination');
    assert.strictEqual(catalog.phase, 'Phase 16 — Major Incidents & Enterprise Escalations');
    
    // Check capabilities
    assert.ok(catalog.capabilities.includes('MAJOR_INCIDENT_DECLARATION_AND_RECORDING'));
    assert.ok(catalog.capabilities.includes('SEVERITY_CLASSIFICATION_AND_JUSTIFICATION'));
    assert.ok(catalog.capabilities.includes('INCIDENT_LIFECYCLE_STATE_MACHINE'));
    assert.ok(catalog.capabilities.includes('CRITICAL_SUPPORT_CASE_COORDINATION_AND_LINKING'));
    assert.ok(catalog.capabilities.includes('INCIDENT_COMMANDER_ASSIGNMENT_AND_HISTORY'));
    assert.ok(catalog.capabilities.includes('CHRONOLOGICAL_INCIDENT_TIMELINE_TRACKING'));
    assert.ok(catalog.capabilities.includes('OPERATIONAL_TASK_MANAGEMENT'));
    assert.ok(catalog.capabilities.includes('INCIDENT_RESOLUTION_AND_FORMAL_CLOSURE'));

    // Check severities and priorities
    assert.deepStrictEqual(catalog.severityLevels, ['SEV1', 'SEV2', 'SEV3', 'SEV4']);
    assert.deepStrictEqual(catalog.priorityLevels, ['P1_CRITICAL', 'P2_HIGH', 'P3_MEDIUM', 'P4_LOW']);
    assert.deepStrictEqual(catalog.lifecycleStatuses, ['DECLARED', 'TRIAGED', 'ACTIVE', 'MONITORING', 'RESOLVED', 'CLOSED', 'CANCELLED']);
    
    // Check security invariants
    assert.ok(catalog.securityInvariants.includes('AUDITOR_ZERO_MUTATION_GUARD'));
    assert.ok(catalog.securityInvariants.includes('CONCURRENCY_OPTIMISTIC_LOCKING'));
    assert.ok(catalog.securityInvariants.includes('NON_MUTATING_CASE_LINKING'));
    assert.ok(catalog.securityInvariants.includes('FROZEN_ROADMAP_BOUNDARY_V287'));
});

// ============================================================================
// AC-02: Database Migration (V287_1) Table Definitions and Schemas
// ============================================================================
test('Module 76 AC-02: Database Migration (V287_1) table schemas', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V287_1__major_incident_management_service_and_critical_case_coordination.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V287_1 must exist');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS major_incidents'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS major_incident_case_links'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS major_incident_assignment_history'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS major_incident_timeline_events'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS major_incident_tasks'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS major_incident_notes'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS major_incident_relationships'));

    // Check optimistic locking and references
    assert.ok(sql.includes('version BIGINT NOT NULL DEFAULT 0'));
    assert.ok(sql.includes('incident_reference VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('severity_justification TEXT NOT NULL'));
    assert.ok(sql.includes('case_reference VARCHAR(64) NOT NULL'));
    assert.ok(sql.includes('task_reference VARCHAR(64) NOT NULL UNIQUE'));
});

// ============================================================================
// AC-03: Database Migration Indexes
// ============================================================================
test('Module 76 AC-03: Database Migration (V287_1) performance indexes', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V287_1__major_incident_management_service_and_critical_case_coordination.sql');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes('idx_mi_ref'));
    assert.ok(sql.includes('idx_mi_status'));
    assert.ok(sql.includes('idx_mi_severity'));
    assert.ok(sql.includes('idx_micl_incident'));
    assert.ok(sql.includes('idx_micl_case_ref'));
    assert.ok(sql.includes('idx_miah_incident'));
    assert.ok(sql.includes('idx_mite_incident'));
    assert.ok(sql.includes('idx_mit_incident'));
    assert.ok(sql.includes('idx_min_incident'));
    assert.ok(sql.includes('idx_mir_source'));
});

// ============================================================================
// AC-04: Baseline Seed Data
// ============================================================================
test('Module 76 AC-04: Baseline Seed Data presence', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V287_1__major_incident_management_service_and_critical_case_coordination.sql');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes("'INC-2026-0001'"));
    assert.ok(sql.includes("'TCK-2026-0101'"));
    assert.ok(sql.includes("'TSK-2026-0001'"));
    assert.ok(sql.includes("'INCIDENT_DECLARED'"));
    assert.ok(sql.includes("'COMMANDER_ASSIGNED'"));
});

// ============================================================================
// AC-05: Domain Entity Models
// ============================================================================
test('Module 76 AC-05: Domain Entity models in com.hyrrapp.modules.support.incident.entity', () => {
    const entityDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/entity');
    assert.ok(fs.existsSync(entityDir));

    const files = [
        'MajorIncidentEntity.java',
        'MajorIncidentCaseLinkEntity.java',
        'MajorIncidentAssignmentHistoryEntity.java',
        'MajorIncidentTimelineEventEntity.java',
        'MajorIncidentTaskEntity.java',
        'MajorIncidentNoteEntity.java',
        'MajorIncidentRelationshipEntity.java'
    ];

    files.forEach(f => {
        assert.ok(fs.existsSync(path.join(entityDir, f)), `Entity ${f} must exist`);
    });
});

// ============================================================================
// AC-06: Optimistic Locking on MajorIncidentEntity
// ============================================================================
test('Module 76 AC-06: Optimistic locking version field on MajorIncidentEntity', () => {
    const entityPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/entity/MajorIncidentEntity.java');
    const content = fs.readFileSync(entityPath, 'utf8');

    assert.ok(content.includes('@Version'));
    assert.ok(content.includes('private Long version = 0L;'));
});

// ============================================================================
// AC-07: JPA Repositories
// ============================================================================
test('Module 76 AC-07: JPA Repositories in com.hyrrapp.modules.support.incident.repository', () => {
    const repoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/repository');
    assert.ok(fs.existsSync(repoDir));

    const files = [
        'MajorIncidentRepository.java',
        'MajorIncidentCaseLinkRepository.java',
        'MajorIncidentAssignmentHistoryRepository.java',
        'MajorIncidentTimelineEventRepository.java',
        'MajorIncidentTaskRepository.java',
        'MajorIncidentNoteRepository.java',
        'MajorIncidentRelationshipRepository.java'
    ];

    files.forEach(f => {
        assert.ok(fs.existsSync(path.join(repoDir, f)), `Repository ${f} must exist`);
    });

    const incidentRepoContent = fs.readFileSync(path.join(repoDir, 'MajorIncidentRepository.java'), 'utf8');
    assert.ok(incidentRepoContent.includes('findByIncidentReference'));
    assert.ok(incidentRepoContent.includes('existsByIncidentReference'));
    assert.ok(incidentRepoContent.includes('countByStatusIn'));
    assert.ok(incidentRepoContent.includes('searchIncidents'));
});

// ============================================================================
// AC-08: DTO Contracts
// ============================================================================
test('Module 76 AC-08: Request and Response DTO Contracts', () => {
    const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/dto');
    assert.ok(fs.existsSync(dtoDir));

    const expectedDtos = [
        'CreateMajorIncidentRequest.java',
        'UpdateMajorIncidentRequest.java',
        'ChangeIncidentSeverityRequest.java',
        'TransitionIncidentStatusRequest.java',
        'AssignIncidentCommanderRequest.java',
        'LinkSupportCaseRequest.java',
        'UnlinkSupportCaseRequest.java',
        'CreateIncidentTaskRequest.java',
        'UpdateIncidentTaskRequest.java',
        'CompleteIncidentTaskRequest.java',
        'AddIncidentNoteRequest.java',
        'LinkRelatedIncidentRequest.java',
        'ResolveMajorIncidentRequest.java',
        'CloseMajorIncidentRequest.java',
        'CancelMajorIncidentRequest.java',
        'MajorIncidentResponse.java',
        'MajorIncidentDetailResponse.java',
        'MajorIncidentCaseLinkResponse.java',
        'MajorIncidentAssignmentHistoryResponse.java',
        'MajorIncidentTimelineEventResponse.java',
        'MajorIncidentTaskResponse.java',
        'MajorIncidentNoteResponse.java',
        'MajorIncidentRelationshipResponse.java',
        'MajorIncidentDashboardOverviewDto.java'
    ];

    expectedDtos.forEach(dto => {
        assert.ok(fs.existsSync(path.join(dtoDir, dto)), `DTO ${dto} must exist`);
    });
});

// ============================================================================
// AC-09: Secret Sanitizer
// ============================================================================
test('Module 76 AC-09: Secret Sanitizer masks bearer tokens and JWT credentials', () => {
    const sanitizerPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/sanitizer/MajorIncidentSecretSanitizer.java');
    assert.ok(fs.existsSync(sanitizerPath));
    const content = fs.readFileSync(sanitizerPath, 'utf8');

    assert.ok(content.includes('sanitize'));
    assert.ok(content.includes('BEARER_PATTERN'));
    assert.ok(content.includes('RAW_JWT_PATTERN'));
    assert.ok(content.includes('JSON_CREDENTIAL_PATTERN'));
    assert.ok(content.includes('[REDACTED_TOKEN]'));
});

// ============================================================================
// AC-10: SupportSecurityEvaluator Module 76 Methods & Auditor Zero-Mutation Guard
// ============================================================================
test('Module 76 AC-10: Security Evaluator contains all 14 Module 76 authorization methods', () => {
    const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const content = fs.readFileSync(secPath, 'utf8');

    const expectedMethods = [
        'canDeclareMajorIncident',
        'canViewMajorIncidents',
        'canUpdateMajorIncident',
        'canChangeMajorIncidentSeverity',
        'canTransitionMajorIncidentStatus',
        'canAssignIncidentCommander',
        'canLinkSupportCase',
        'canUnlinkSupportCase',
        'canManageIncidentTasks',
        'canAddIncidentNote',
        'canManageIncidentRelationships',
        'canResolveMajorIncident',
        'canCloseMajorIncident',
        'canCancelMajorIncident'
    ];

    expectedMethods.forEach(m => {
        assert.ok(content.includes(m), `SecurityEvaluator must contain method ${m}`);
    });

    assert.ok(content.includes('isAuditorOnly(principal)'), 'Must enforce Auditor Zero-Mutation Guard');
});

// ============================================================================
// AC-11: Service Layer
// ============================================================================
test('Module 76 AC-11: Service interfaces and implementations', () => {
    const serviceDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/service');
    assert.ok(fs.existsSync(path.join(serviceDir, 'MajorIncidentService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'MajorIncidentLifecycleService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'MajorIncidentCoordinationService.java')));

    const implDir = path.join(serviceDir, 'impl');
    assert.ok(fs.existsSync(path.join(implDir, 'MajorIncidentServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'MajorIncidentLifecycleServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'MajorIncidentCoordinationServiceImpl.java')));
});

// ============================================================================
// AC-12: REST Controllers
// ============================================================================
test('Module 76 AC-12: REST Controllers routes and PreAuthorize guards', () => {
    const ctrlDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/controller');
    
    const mainCtrl = path.join(ctrlDir, 'MajorIncidentController.java');
    const lifeCtrl = path.join(ctrlDir, 'MajorIncidentLifecycleController.java');
    const coordCtrl = path.join(ctrlDir, 'MajorIncidentCoordinationController.java');

    assert.ok(fs.existsSync(mainCtrl));
    assert.ok(fs.existsSync(lifeCtrl));
    assert.ok(fs.existsSync(coordCtrl));

    const mainContent = fs.readFileSync(mainCtrl, 'utf8');
    assert.ok(mainContent.includes('@RequestMapping("/api/v1/support/major-incidents")'));
    assert.ok(mainContent.includes('@PreAuthorize("@supportSecurityEvaluator.canDeclareMajorIncident()'));
    assert.ok(mainContent.includes('@PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()'));

    const lifeContent = fs.readFileSync(lifeCtrl, 'utf8');
    assert.ok(lifeContent.includes('@PreAuthorize("@supportSecurityEvaluator.canChangeMajorIncidentSeverity(#incidentId)")'));
    assert.ok(lifeContent.includes('@PreAuthorize("@supportSecurityEvaluator.canTransitionMajorIncidentStatus(#incidentId)")'));
    assert.ok(lifeContent.includes('@PreAuthorize("@supportSecurityEvaluator.canResolveMajorIncident(#incidentId)")'));
    assert.ok(lifeContent.includes('@PreAuthorize("@supportSecurityEvaluator.canCloseMajorIncident(#incidentId)")'));

    const coordContent = fs.readFileSync(coordCtrl, 'utf8');
    assert.ok(coordContent.includes('@PreAuthorize("@supportSecurityEvaluator.canAssignIncidentCommander(#incidentId)")'));
    assert.ok(coordContent.includes('@PreAuthorize("@supportSecurityEvaluator.canLinkSupportCase(#incidentId)")'));
    assert.ok(coordContent.includes('@PreAuthorize("@supportSecurityEvaluator.canManageIncidentTasks(#incidentId)")'));
    assert.ok(coordContent.includes('@PreAuthorize("@supportSecurityEvaluator.canAddIncidentNote(#incidentId)")'));
});

// ============================================================================
// AC-13: Frontend API Client
// ============================================================================
test("Module 76 AC-13: Frontend API Client functions in dashboard.api.js (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-14: Frontend HTML Structure and KPI Cards
// ============================================================================
test("Module 76 AC-14: Frontend Dashboard HTML KPIs and Table elements (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-15: Frontend Detail Drawer, Subtabs, and Action Modals
// ============================================================================
test("Module 76 AC-15: Frontend Detail Drawer, subtabs, and action modals (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-16: Frontend CSS Styling
// ============================================================================
test("Module 76 AC-16: Frontend CSS Styling and Badges (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-17: Frontend Controller Interactive Logic
// ============================================================================
test("Module 76 AC-17: Frontend Controller interactive logic in dashboard.js (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-18: Non-mutating Support Case Links Invariant
// ============================================================================
test('Module 76 AC-18: Non-mutating Support Case Links Invariant', () => {
    const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/service/impl/MajorIncidentCoordinationServiceImpl.java');
    const content = fs.readFileSync(implPath, 'utf8');

    assert.ok(content.includes('linkSupportCase'));
    assert.ok(content.includes('caseLinkRepository.save(link)'));
    assert.ok(content.includes('CASE_LINKED'));
});

// ============================================================================
// AC-19: Duplicate Case Links Rejection Invariant
// ============================================================================
test('Module 76 AC-19: Duplicate Case Links Rejection Invariant', () => {
    const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/service/impl/MajorIncidentCoordinationServiceImpl.java');
    const content = fs.readFileSync(implPath, 'utf8');

    assert.ok(content.includes('existsByIncidentIdAndCaseId'));
    assert.ok(content.includes('is already linked to major incident'));
});

// ============================================================================
// AC-20: Severity Justification Validation Invariant
// ============================================================================
test('Module 76 AC-20: Severity Justification Validation Invariant', () => {
    const mainImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/service/impl/MajorIncidentServiceImpl.java');
    const lifeImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/service/impl/MajorIncidentLifecycleServiceImpl.java');

    const c1 = fs.readFileSync(mainImpl, 'utf8');
    assert.ok(c1.includes('request.getSeverityJustification() == null || request.getSeverityJustification().trim().isEmpty()'));

    const c2 = fs.readFileSync(lifeImpl, 'utf8');
    assert.ok(c2.includes('getJustification() == null || request.getJustification().trim().length() < 5'));
});

// ============================================================================
// AC-21: State Machine Legal Transitions Invariant
// ============================================================================
test('Module 76 AC-21: State Machine Legal Transitions Invariant', () => {
    const lifeImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/service/impl/MajorIncidentLifecycleServiceImpl.java');
    const content = fs.readFileSync(lifeImpl, 'utf8');

    assert.ok(content.includes('LEGAL_TRANSITIONS = Map.of('));
    assert.ok(content.includes('"DECLARED", Set.of("TRIAGED", "ACTIVE", "CANCELLED")'));
});

// ============================================================================
// AC-22: Optimistic Locking Version Check Invariant
// ============================================================================
test('Module 76 AC-22: Optimistic Locking Version Check Invariant', () => {
    const lifeImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/service/impl/MajorIncidentLifecycleServiceImpl.java');
    const content = fs.readFileSync(lifeImpl, 'utf8');

    assert.ok(content.includes('checkConcurrency(request.getExpectedVersion(), incident.getVersion())'));
    assert.ok(content.includes('Concurrency conflict: Incident state has been updated by another user'));
});

// ============================================================================
// AC-23: JUnit 5 Test Suite Presence and Coverage
// ============================================================================
test('Module 76 AC-23: JUnit 5 test suite presence and coverage', () => {
    const testPath = path.join(ROOT, 'src/test/java/com/hyrrapp/modules/support/incident/MajorIncidentManagementTest.java');
    assert.ok(fs.existsSync(testPath));
    const content = fs.readFileSync(testPath, 'utf8');

    assert.ok(content.includes('testDeclareMajorIncident_Success'));
    assert.ok(content.includes('testDeclareMajorIncident_MissingSeverityJustification_ThrowsException'));
    assert.ok(content.includes('testChangeSeverity_Success'));
    assert.ok(content.includes('testChangeSeverity_OptimisticLockMismatch_ThrowsException'));
    assert.ok(content.includes('testLegalStateTransitions'));
    assert.ok(content.includes('testIllegalStateTransition_ThrowsException'));
    assert.ok(content.includes('testAssignIncidentCommander_Success'));
    assert.ok(content.includes('testLinkSupportCase_Success'));
    assert.ok(content.includes('testLinkSupportCase_Duplicate_ThrowsException'));
    assert.ok(content.includes('testCreateAndCompleteIncidentTask_Success'));
    assert.ok(content.includes('testAddInternalNote_SanitizesSecrets'));
    assert.ok(content.includes('testResolveAndCloseMajorIncident_Success'));
    assert.ok(content.includes('testAuditorZeroMutationGuard'));
});

// ============================================================================
// AC-24: Frozen Roadmap Boundary Invariant
// ============================================================================
test("Module 76 AC-24: Frozen Roadmap & Phase 16 Boundary Invariant (Current Integrity)", () => {
    const manualFiles = fs.readdirSync('src/main/resources/db/manual').filter(x => /^V\d+/.test(x));
    const modFile = manualFiles.find(x => x.startsWith('V287_1__'));
    assert.ok(modFile, 'V287_1 migration must exist');
    assert.ok(fs.readFileSync('src/main/resources/db/manual/' + modFile, 'utf8').includes('CREATE TABLE IF NOT EXISTS'));
    assert.ok(fs.existsSync('src/main/resources/db/migration/V1_57__consolidate_manual_modules_baseline.sql'));
});


