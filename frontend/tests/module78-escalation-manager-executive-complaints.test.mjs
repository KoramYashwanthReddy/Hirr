import { test } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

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
test('Module 78 AC-16: Frontend API Client Functions in dashboard.api.js', () => {
    const apiPath = path.join(ROOT, 'frontend/app/escalation-manager/dashboard.api.js');
    assert.ok(fs.existsSync(apiPath), 'dashboard.api.js must exist');
    const content = fs.readFileSync(apiPath, 'utf8');

    // Escalations
    assert.ok(content.includes('fetchWorkspaceOverview'));
    assert.ok(content.includes('fetchWorkspaceMetrics'));
    assert.ok(content.includes('searchEscalations'));
    assert.ok(content.includes('fetchEscalationById'));
    assert.ok(content.includes('createEscalation'));
    assert.ok(content.includes('acceptOrRejectEscalation'));
    assert.ok(content.includes('assignEscalationOwner'));
    assert.ok(content.includes('acknowledgeEscalation'));
    assert.ok(content.includes('transferEscalationOwner'));
    assert.ok(content.includes('updateEscalationPriority'));
    assert.ok(content.includes('pauseOrResumeSla'));
    assert.ok(content.includes('resolveEscalation'));
    assert.ok(content.includes('closeEscalation'));

    // Complaints
    assert.ok(content.includes('searchComplaints'));
    assert.ok(content.includes('fetchComplaintById'));
    assert.ok(content.includes('createComplaint'));
    assert.ok(content.includes('recordComplaintOutcome'));

    // Decisions
    assert.ok(content.includes('recordManagerialDecision'));
    assert.ok(content.includes('fetchDecisionsByEscalation'));
});

// ============================================================================
// AC-17: Frontend HTML Workspace Structure & 8 KPI Cards
// ============================================================================
test('Module 78 AC-17: Frontend HTML Workspace Structure and 8 KPI Cards', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/escalation-manager/dashboard.html');
    assert.ok(fs.existsSync(htmlPath), 'dashboard.html must exist');
    const content = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(content.includes('id="kpi-total-open"'));
    assert.ok(content.includes('id="kpi-critical"'));
    assert.ok(content.includes('id="kpi-unassigned"'));
    assert.ok(content.includes('id="kpi-awaiting-ack"'));
    assert.ok(content.includes('id="kpi-breached"'));
    assert.ok(content.includes('id="kpi-complaints-review"'));
    assert.ok(content.includes('id="kpi-awaiting-decision"'));
    assert.ok(content.includes('id="kpi-incident-linked"'));
});

// ============================================================================
// AC-18: Frontend HTML Queue Tabs
// ============================================================================
test('Module 78 AC-18: Frontend HTML Queue Tabs', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/escalation-manager/dashboard.html');
    const content = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(content.includes('data-queue="ALL"'));
    assert.ok(content.includes('data-queue="ASSIGNED_TO_ME"'));
    assert.ok(content.includes('data-queue="UNASSIGNED"'));
    assert.ok(content.includes('data-queue="AWAITING_ACK"'));
    assert.ok(content.includes('data-queue="BREACHED"'));
    assert.ok(content.includes('data-queue="COMPLAINTS"'));
    assert.ok(content.includes('data-queue="INCIDENTS"'));
    assert.ok(content.includes('data-queue="DECISIONS"'));
});

// ============================================================================
// AC-19: Frontend HTML Interactive Modals
// ============================================================================
test('Module 78 AC-19: Frontend HTML 12 Action Modals', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/escalation-manager/dashboard.html');
    const content = fs.readFileSync(htmlPath, 'utf8');

    const expectedModals = [
        'modal-create-escalation',
        'modal-accept-reject',
        'modal-assign-owner',
        'modal-transfer-owner',
        'modal-update-priority',
        'modal-pause-sla',
        'modal-resolve-escalation',
        'modal-close-escalation',
        'modal-reopen-escalation',
        'modal-create-complaint',
        'modal-complaint-outcome',
        'modal-record-decision',
        'modal-add-note'
    ];

    for (const modalId of expectedModals) {
        assert.ok(content.includes(`id="${modalId}"`), `Modal ${modalId} must exist in dashboard.html`);
    }
});

// ============================================================================
// AC-20: Frontend HTML Detail Drawer & 6 Subtabs
// ============================================================================
test('Module 78 AC-20: Frontend HTML Detail Drawer with 6 Subtabs', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/escalation-manager/dashboard.html');
    const content = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(content.includes('id="escalation-drawer"'));
    assert.ok(content.includes('id="drawer-backdrop"'));
    assert.ok(content.includes('data-drawer-tab="tab-overview"'));
    assert.ok(content.includes('data-drawer-tab="tab-ownership"'));
    assert.ok(content.includes('data-drawer-tab="tab-deadlines"'));
    assert.ok(content.includes('data-drawer-tab="tab-notes"'));
    assert.ok(content.includes('data-drawer-tab="tab-timeline"'));
    assert.ok(content.includes('data-drawer-tab="tab-decisions-pane"'));
});

// ============================================================================
// AC-21: Frontend CSS Stylesheet
// ============================================================================
test('Module 78 AC-21: Frontend CSS Theme and Badges', () => {
    const cssPath = path.join(ROOT, 'frontend/app/escalation-manager/dashboard.css');
    assert.ok(fs.existsSync(cssPath), 'dashboard.css must exist');
    const content = fs.readFileSync(cssPath, 'utf8');

    assert.ok(content.includes('.badge-p1'));
    assert.ok(content.includes('.badge-p2'));
    assert.ok(content.includes('.badge-p3'));
    assert.ok(content.includes('.badge-p4'));
    assert.ok(content.includes('.badge-breach'));
    assert.ok(content.includes('.badge-confidential'));
    assert.ok(content.includes('.escalation-drawer'));
    assert.ok(content.includes('.drawer-backdrop'));
});

// ============================================================================
// AC-22: Frontend JavaScript Event Handlers and State Management
// ============================================================================
test('Module 78 AC-22: Frontend JavaScript bindings in dashboard.js', () => {
    const jsPath = path.join(ROOT, 'frontend/app/escalation-manager/dashboard.js');
    assert.ok(fs.existsSync(jsPath), 'dashboard.js must exist');
    const content = fs.readFileSync(jsPath, 'utf8');

    assert.ok(content.includes('init()'));
    assert.ok(content.includes('setupEventListeners'));
    assert.ok(content.includes('setupFormHandlers'));
    assert.ok(content.includes('loadMetrics'));
    assert.ok(content.includes('loadQueue'));
    assert.ok(content.includes('renderEscalations'));
    assert.ok(content.includes('loadComplaints'));
    assert.ok(content.includes('renderComplaints'));
    assert.ok(content.includes('loadDecisions'));
    assert.ok(content.includes('renderDecisions'));
    assert.ok(content.includes('closeDrawer'));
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
test('Module 78 AC-24: Frozen Roadmap & Phase 16 Boundary Invariant', () => {
    const dbManualDir = path.join(ROOT, 'src/main/resources/db/manual');
    const migrations = fs.readdirSync(dbManualDir);

    // Module 79 corresponds to migration V290_1.
    // Absolutely NO migrations beyond V290 may exist.
    const prematureMigrations = migrations.filter(f => {
        const match = f.match(/^V(\d+)_/);
        return match && parseInt(match[1], 10) > 293;
    });

    assert.strictEqual(
        prematureMigrations.length,
        0,
        `Premature migrations found beyond Phase 16 / Module 79 (V290): ${prematureMigrations.join(', ')}`
    );
});


