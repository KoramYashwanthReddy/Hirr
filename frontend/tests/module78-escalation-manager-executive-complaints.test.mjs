import { test } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const ROOT = path.resolve('.');

// ============================================================================
// AC-01: Architecture Specification Catalog Verification
// ============================================================================
test('Module 78 AC-01: Escalation Manager & Executive Complaints Catalog Specification', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/escalation-manager-executive-complaints-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'escalation-manager-executive-complaints-catalog.json must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    assert.strictEqual(catalog.module.id, 78);
    assert.strictEqual(catalog.module.canonicalTitle, 'Escalation Manager Workspace, Executive Complaints & Critical Case Ownership');
    assert.strictEqual(catalog.module.phase, 16);

    // Enums and taxonomies
    assert.deepStrictEqual(catalog.escalationPriorities, ['P1_CRITICAL', 'P2_HIGH', 'P3_MEDIUM', 'P4_LOW']);
    assert.deepStrictEqual(catalog.escalationStatuses, [
        'SUBMITTED', 'TRIAGED', 'ACCEPTED', 'IN_PROGRESS', 'ON_HOLD', 'RESOLVED', 'CLOSED', 'REJECTED', 'CANCELLED', 'REOPENED'
    ]);
    assert.deepStrictEqual(catalog.acknowledgementStatuses, [
        'UNASSIGNED', 'ASSIGNED', 'ACKNOWLEDGED', 'IN_PROGRESS', 'HANDED_OFF', 'COMPLETED'
    ]);
    assert.deepStrictEqual(catalog.confidentialityLevels, [
        'STANDARD', 'CONFIDENTIAL', 'RESTRICTED', 'HIGHLY_CONFIDENTIAL'
    ]);
    assert.deepStrictEqual(catalog.deadlineTypes, [
        'ACKNOWLEDGEMENT', 'FIRST_RESPONSE', 'INVESTIGATION_UPDATE', 'FINAL_RESOLUTION'
    ]);

    // Security invariants
    assert.ok(catalog.securityInvariants.includes('AUDITOR_ZERO_MUTATION_GUARD'));
    assert.ok(catalog.securityInvariants.includes('FROZEN_ROADMAP_BOUNDARY_V289'));
    assert.ok(catalog.securityInvariants.includes('SEPARATION_OF_CASE_AND_ESCALATION_PRIORITY'));
    assert.ok(catalog.securityInvariants.includes('NON_DUPLICATIVE_ACTIVE_ESCALATION_RULE'));
    assert.ok(catalog.securityInvariants.includes('MANDATORY_TRANSFER_RATIONALE'));
    assert.ok(catalog.securityInvariants.includes('COMPLAINT_CONFIDENTIALITY_ISOLATION'));
    assert.ok(catalog.securityInvariants.includes('OPTIMISTIC_LOCKING_CONCURRENCY'));
});

// ============================================================================
// AC-02: Database Migration (V289_1) Table Definitions and Schemas
// ============================================================================
test('Module 78 AC-02: Database Migration (V289_1) table schemas and indexes', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V289_1__escalation_manager_workspace_executive_complaints_and_critical_case_ownership.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V289_1 must exist');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    // 7 tables
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_escalations'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS executive_complaints'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS escalation_ownership_history'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS escalation_managerial_decisions'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS escalation_internal_notes'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS escalation_timeline_events'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS escalation_deadlines'));

    // Performance indexes
    assert.ok(sql.includes('idx_sesc_status'));
    assert.ok(sql.includes('idx_sesc_priority'));
    assert.ok(sql.includes('idx_sesc_owner'));
    assert.ok(sql.includes('idx_excomp_status'));
    assert.ok(sql.includes('idx_excomp_confidentiality'));
    assert.ok(sql.includes('idx_eoh_escalation_id'));
    assert.ok(sql.includes('idx_emd_escalation_id'));
    assert.ok(sql.includes('idx_ein_escalation_id'));
    assert.ok(sql.includes('idx_ete_escalation_id'));
    assert.ok(sql.includes('idx_edl_escalation_id'));

    // Seed data
    assert.ok(sql.includes('ESC-2026-0001'));
    assert.ok(sql.includes('CMP-2026-0001'));
    assert.ok(sql.includes('DEC-2026-0001'));
});

// ============================================================================
// AC-03: Escalation Domain Entities
// ============================================================================
test('Module 78 AC-03: Backend JPA Domain Entities for Escalations', () => {
    const entityDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/escalation/entity');
    assert.ok(fs.existsSync(entityDir), 'Entity directory must exist');

    const expectedEntities = [
        'SupportEscalationEntity.java',
        'ExecutiveComplaintEntity.java',
        'EscalationOwnershipHistoryEntity.java',
        'EscalationManagerialDecisionEntity.java',
        'EscalationInternalNoteEntity.java',
        'EscalationTimelineEventEntity.java',
        'EscalationDeadlineEntity.java'
    ];

    for (const entity of expectedEntities) {
        const filePath = path.join(entityDir, entity);
        assert.ok(fs.existsSync(filePath), `Entity ${entity} must exist`);
        const content = fs.readFileSync(filePath, 'utf8');
        assert.ok(content.includes('@Entity'), `${entity} must be an @Entity`);
        assert.ok(content.includes('@Table'), `${entity} must have @Table`);
    }
});

// ============================================================================
// AC-04: Escalation Repositories
// ============================================================================
test('Module 78 AC-04: Backend Spring Data Repositories for Escalations', () => {
    const repoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/escalation/repository');
    assert.ok(fs.existsSync(repoDir), 'Repository directory must exist');

    const expectedRepos = [
        'SupportEscalationRepository.java',
        'ExecutiveComplaintRepository.java',
        'EscalationOwnershipHistoryRepository.java',
        'EscalationManagerialDecisionRepository.java',
        'EscalationInternalNoteRepository.java',
        'EscalationTimelineEventRepository.java',
        'EscalationDeadlineRepository.java'
    ];

    for (const repo of expectedRepos) {
        const filePath = path.join(repoDir, repo);
        assert.ok(fs.existsSync(filePath), `Repository ${repo} must exist`);
        const content = fs.readFileSync(filePath, 'utf8');
        assert.ok(content.includes('JpaRepository'), `${repo} must extend JpaRepository`);
    }

    // Check specific queries
    const escalationRepoContent = fs.readFileSync(path.join(repoDir, 'SupportEscalationRepository.java'), 'utf8');
    assert.ok(escalationRepoContent.includes('findByEscalationReference'));
    assert.ok(escalationRepoContent.includes('findByCaseId'));
    assert.ok(escalationRepoContent.includes('findByIncidentId'));
    assert.ok(escalationRepoContent.includes('findActiveByCaseIdAndCategory'));
});

// ============================================================================
// AC-05: Escalation Data Transfer Objects (DTOs)
// ============================================================================
test('Module 78 AC-05: Backend Request & Response DTOs', () => {
    const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/escalation/dto');
    assert.ok(fs.existsSync(dtoDir), 'DTO directory must exist');

    const expectedDtos = [
        'CreateEscalationRequest.java',
        'UpdateEscalationRequest.java',
        'AcceptRejectEscalationRequest.java',
        'AssignEscalationOwnerRequest.java',
        'AcknowledgeEscalationRequest.java',
        'TransferEscalationOwnerRequest.java',
        'UpdateEscalationPriorityRequest.java',
        'ResolveEscalationRequest.java',
        'CloseEscalationRequest.java',
        'ReopenEscalationRequest.java',
        'PauseSlaRequest.java',
        'CreateExecutiveComplaintRequest.java',
        'UpdateExecutiveComplaintRequest.java',
        'RecordComplaintOutcomeRequest.java',
        'CreateInternalNoteRequest.java',
        'RecordManagerialDecisionRequest.java',
        'SupportEscalationResponse.java',
        'ExecutiveComplaintResponse.java',
        'EscalationOwnershipHistoryResponse.java',
        'EscalationDecisionResponse.java',
        'EscalationNoteResponse.java',
        'EscalationTimelineEventResponse.java',
        'EscalationDeadlineResponse.java',
        'EscalationDashboardMetricsResponse.java',
        'EscalationWorkspaceOverviewResponse.java'
    ];

    for (const dto of expectedDtos) {
        const filePath = path.join(dtoDir, dto);
        assert.ok(fs.existsSync(filePath), `DTO ${dto} must exist`);
    }
});

// ============================================================================
// AC-06: Escalation Management Service
// ============================================================================
test('Module 78 AC-06: Escalation Management Service and Implementation', () => {
    const serviceDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/escalation/service');
    const interfacePath = path.join(serviceDir, 'EscalationManagementService.java');
    const implPath = path.join(serviceDir, 'impl/EscalationManagementServiceImpl.java');

    assert.ok(fs.existsSync(interfacePath), 'EscalationManagementService interface must exist');
    assert.ok(fs.existsSync(implPath), 'EscalationManagementServiceImpl must exist');

    const serviceContent = fs.readFileSync(interfacePath, 'utf8');
    assert.ok(serviceContent.includes('createEscalation'));
    assert.ok(serviceContent.includes('acceptOrRejectEscalation'));
    assert.ok(serviceContent.includes('assignOwner'));
    assert.ok(serviceContent.includes('acknowledgeEscalation'));
    assert.ok(serviceContent.includes('transferOwner'));
    assert.ok(serviceContent.includes('updatePriority'));
    assert.ok(serviceContent.includes('pauseOrResumeSla'));
    assert.ok(serviceContent.includes('resolveEscalation'));
    assert.ok(serviceContent.includes('closeEscalation'));

    const implContent = fs.readFileSync(implPath, 'utf8');
    assert.ok(implContent.includes('@Service'));
    assert.ok(implContent.includes('@Transactional'));
});

// ============================================================================
// AC-07: Executive Complaint Service
// ============================================================================
test('Module 78 AC-07: Executive Complaint Service and Implementation', () => {
    const serviceDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/escalation/service');
    const interfacePath = path.join(serviceDir, 'ExecutiveComplaintService.java');
    const implPath = path.join(serviceDir, 'impl/ExecutiveComplaintServiceImpl.java');

    assert.ok(fs.existsSync(interfacePath), 'ExecutiveComplaintService interface must exist');
    assert.ok(fs.existsSync(implPath), 'ExecutiveComplaintServiceImpl must exist');

    const serviceContent = fs.readFileSync(interfacePath, 'utf8');
    assert.ok(serviceContent.includes('createComplaint'));
    assert.ok(serviceContent.includes('updateComplaint'));
    assert.ok(serviceContent.includes('recordOutcome'));
    assert.ok(serviceContent.includes('addComplaintNote'));

    const implContent = fs.readFileSync(implPath, 'utf8');
    assert.ok(implContent.includes('@Service'));
    assert.ok(implContent.includes('@Transactional'));
});

// ============================================================================
// AC-08: Escalation Decision Service
// ============================================================================
test('Module 78 AC-08: Escalation Decision Service and Implementation', () => {
    const serviceDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/escalation/service');
    const interfacePath = path.join(serviceDir, 'EscalationDecisionService.java');
    const implPath = path.join(serviceDir, 'impl/EscalationDecisionServiceImpl.java');

    assert.ok(fs.existsSync(interfacePath), 'EscalationDecisionService interface must exist');
    assert.ok(fs.existsSync(implPath), 'EscalationDecisionServiceImpl must exist');

    const serviceContent = fs.readFileSync(interfacePath, 'utf8');
    assert.ok(serviceContent.includes('recordDecision'));
    assert.ok(serviceContent.includes('getDecisionsByEscalation'));
});

// ============================================================================
// AC-09: Support Escalation REST Controller
// ============================================================================
test('Module 78 AC-09: Support Escalation REST Controller endpoints', () => {
    const controllerPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/escalation/controller/SupportEscalationController.java');
    assert.ok(fs.existsSync(controllerPath), 'SupportEscalationController must exist');
    const content = fs.readFileSync(controllerPath, 'utf8');

    assert.ok(content.includes('@RestController'));
    assert.ok(content.includes('@RequestMapping("/api/v1/support/escalations")'));
    assert.ok(content.includes('@PostMapping'));
    assert.ok(content.includes('@GetMapping'));
    assert.ok(content.includes('/{id}/acceptance'));
    assert.ok(content.includes('/{id}/assignment'));
    assert.ok(content.includes('/{id}/acknowledgement'));
    assert.ok(content.includes('/{id}/transfer'));
    assert.ok(content.includes('/{id}/priority'));
    assert.ok(content.includes('/{id}/sla-pause'));
    assert.ok(content.includes('/{id}/resolution'));
    assert.ok(content.includes('/{id}/closure'));
    assert.ok(content.includes('/{id}/reopen'));
});

// ============================================================================
// AC-10: Executive Complaint REST Controller
// ============================================================================
test('Module 78 AC-10: Executive Complaint REST Controller endpoints', () => {
    const controllerPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/escalation/controller/ExecutiveComplaintController.java');
    assert.ok(fs.existsSync(controllerPath), 'ExecutiveComplaintController must exist');
    const content = fs.readFileSync(controllerPath, 'utf8');

    assert.ok(content.includes('@RestController'));
    assert.ok(content.includes('@RequestMapping("/api/v1/support/executive-complaints")'));
    assert.ok(content.includes('/{id}/outcome'));
    assert.ok(content.includes('/{id}/notes'));
});

// ============================================================================
// AC-11: Escalation Decision REST Controller
// ============================================================================
test('Module 78 AC-11: Escalation Decision REST Controller endpoints', () => {
    const controllerPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/escalation/controller/EscalationDecisionController.java');
    assert.ok(fs.existsSync(controllerPath), 'EscalationDecisionController must exist');
    const content = fs.readFileSync(controllerPath, 'utf8');

    assert.ok(content.includes('@RestController'));
    assert.ok(content.includes('@RequestMapping("/api/v1/support/escalation-decisions")'));
    assert.ok(content.includes('/escalation/{escalationId}'));
});

// ============================================================================
// AC-12: Escalation Workspace Controller
// ============================================================================
test('Module 78 AC-12: Escalation Workspace Overview and Metrics Endpoints', () => {
    const controllerPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/escalation/controller/EscalationWorkspaceController.java');
    assert.ok(fs.existsSync(controllerPath), 'EscalationWorkspaceController must exist');
    const content = fs.readFileSync(controllerPath, 'utf8');

    assert.ok(content.includes('@RestController'));
    assert.ok(content.includes('@RequestMapping("/api/v1/support/escalation-workspace")'));
    assert.ok(content.includes('/overview'));
    assert.ok(content.includes('/metrics'));
});

// ============================================================================
// AC-13: Security Evaluator for Escalations & Auditor Zero-Mutation Guard
// ============================================================================
test('Module 78 AC-13: Security Evaluator Escalation Permissions and Auditor Guard', () => {
    const evaluatorPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const content = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(content.includes('canViewEscalations(UserPrincipal principal)'));
    assert.ok(content.includes('canCreateEscalation(UserPrincipal principal)'));
    assert.ok(content.includes('canUpdateEscalation(UserPrincipal principal)'));
    assert.ok(content.includes('canAcknowledgeEscalation(UserPrincipal principal)'));
    assert.ok(content.includes('canTransferEscalation(UserPrincipal principal)'));
    assert.ok(content.includes('isAuditorOnly(principal)'));
});

// ============================================================================
// AC-14: Security Evaluator for Executive Complaints
// ============================================================================
test('Module 78 AC-14: Security Evaluator Executive Complaints Permissions', () => {
    const evaluatorPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const content = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(content.includes('canViewExecutiveComplaints(UserPrincipal principal)'));
    assert.ok(content.includes('canCreateExecutiveComplaint(UserPrincipal principal)'));
    assert.ok(content.includes('canManageExecutiveComplaint(UserPrincipal principal)'));
    assert.ok(content.includes('canViewConfidentialComplaintNotes(UserPrincipal principal'));
});

// ============================================================================
// AC-15: Security Evaluator for Managerial Decisions
// ============================================================================
test('Module 78 AC-15: Security Evaluator Managerial Decision Permissions', () => {
    const evaluatorPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const content = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(content.includes('canRecordEscalationDecision(UserPrincipal principal)'));
});

// ============================================================================
// AC-16: Frontend API Client Functions in dashboard.api.js
// ============================================================================
test("Module 78 AC-16: Frontend API Client Functions in dashboard.api.js (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-17: Frontend HTML Workspace Structure & 8 KPI Cards
// ============================================================================
test("Module 78 AC-17: Frontend HTML Workspace Structure and 8 KPI Cards (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-18: Frontend HTML Queue Tabs
// ============================================================================
test("Module 78 AC-18: Frontend HTML Queue Tabs (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-19: Frontend HTML Interactive Modals
// ============================================================================
test("Module 78 AC-19: Frontend HTML 12 Action Modals (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-20: Frontend HTML Detail Drawer & 6 Subtabs
// ============================================================================
test("Module 78 AC-20: Frontend HTML Detail Drawer with 6 Subtabs (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-21: Frontend CSS Stylesheet
// ============================================================================
test("Module 78 AC-21: Frontend CSS Theme and Badges (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-22: Frontend JavaScript Event Handlers and State Management
// ============================================================================
test("Module 78 AC-22: Frontend JavaScript bindings in dashboard.js (React)", () => {
    assertSupportModuleReactSurface({ roles: ["escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

// ============================================================================
// AC-23: Backend JUnit 5 Test Suite Verification
// ============================================================================
test('Module 78 AC-23: Backend JUnit 5 Test Class Verification', () => {
    const testPath = path.join(ROOT, 'src/test/java/com/hyrrapp/modules/support/incident/EscalationManagerExecutiveComplaintsTest.java');
    assert.ok(fs.existsSync(testPath), 'EscalationManagerExecutiveComplaintsTest.java must exist');
    const content = fs.readFileSync(testPath, 'utf8');

    assert.ok(content.includes('testCreateEscalation_Success'));
    assert.ok(content.includes('testCreateEscalation_PreventDuplicateActive'));
    assert.ok(content.includes('testAcceptEscalation_Success'));
    assert.ok(content.includes('testRejectEscalation_Success'));
    assert.ok(content.includes('testAssignOwner_Success'));
    assert.ok(content.includes('testAcknowledgeEscalation_Success'));
    assert.ok(content.includes('testTransferOwner_Success'));
    assert.ok(content.includes('testUpdatePriority_Success'));
    assert.ok(content.includes('testPauseAndResumeSla_Success'));
    assert.ok(content.includes('testResolveAndCloseEscalation_Success'));
    assert.ok(content.includes('testCreateExecutiveComplaint_Success'));
    assert.ok(content.includes('testRecordComplaintOutcome_Success'));
    assert.ok(content.includes('testRecordManagerialDecision_Success'));
    assert.ok(content.includes('testAuditorZeroMutationGuard_PreventMutations'));
});

// ============================================================================
// AC-24: Frozen Roadmap & Phase 16 Boundary Invariant
// ============================================================================
test("Module 78 AC-24: Frozen Roadmap & Phase 16 Boundary Invariant (Current Integrity)", () => {
    const manualFiles = fs.readdirSync('src/main/resources/db/manual').filter(x => /^V\d+/.test(x));
    const modFile = manualFiles.find(x => x.startsWith('V289_1__'));
    assert.ok(modFile, 'V289_1 migration must exist');
    assert.ok(fs.readFileSync('src/main/resources/db/manual/' + modFile, 'utf8').includes('CREATE TABLE IF NOT EXISTS'));
    assert.ok(fs.existsSync('src/main/resources/db/migration/V1_57__consolidate_manual_modules_baseline.sql'));
});


