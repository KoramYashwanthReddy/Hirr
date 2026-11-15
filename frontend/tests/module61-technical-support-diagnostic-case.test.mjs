import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();
const CATALOG_PATH = path.join(ROOT_DIR, 'src/main/resources/architecture/technical-support-diagnostic-case-catalog.json');
const MIGRATION_PATH = path.join(ROOT_DIR, 'src/main/resources/db/manual/V272_1__support_technical_workspace_and_diagnostic_case_management.sql');

const ENTITY_DIR = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/technical/entity');
const REPO_DIR = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/technical/repository');
const DTO_DIR = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/technical/dto');
const SERVICE_DIR = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/technical/service');
const CONTROLLER_DIR = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/technical/controller');
const SEC_EVALUATOR_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');

const HTML_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.html');
const API_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
const DASHBOARD_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');

test('AC-01: Architecture Catalog Specification for Module 61', () => {
    assert.ok(fs.existsSync(CATALOG_PATH), 'Catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(CATALOG_PATH, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_61');
    assert.equal(catalog.phase, 'PHASE_13_TECHNICAL_SUPPORT_AND_PROBLEM_MANAGEMENT');
    assert.ok(Array.isArray(catalog.capabilities));
    assert.ok(catalog.capabilities.includes('DIAGNOSTIC_CASE_MANAGEMENT'));
    assert.ok(catalog.capabilities.includes('STRUCTURED_INVESTIGATION_WORKFLOW'));
    assert.ok(catalog.capabilities.includes('TECHNICAL_EVIDENCE_REPOSITORY'));
    assert.ok(catalog.capabilities.includes('CASE_RELATIONSHIPS_AND_BLOCKERS'));
    assert.ok(catalog.capabilities.includes('CONTROLLED_TECHNICAL_HANDOFFS'));
    assert.ok(catalog.capabilities.includes('TECHNICAL_RESOLUTION_GOVERNANCE'));
    assert.ok(catalog.capabilities.includes('TECHNICAL_WORKSPACE_DASHBOARD'));
    assert.ok(catalog.capabilities.includes('AUDIT_TRAIL_AND_ACTIVITY_HISTORY'));

    assert.ok(catalog.invariants.TICKET_REFERENCE_INTEGRITY);
    assert.ok(catalog.invariants.CONCURRENT_SAFE_REFERENCE_GENERATION);
    assert.ok(catalog.invariants.LIFECYCLE_STATE_MACHINE_VALIDATION);
    assert.ok(catalog.invariants.RESOLUTION_DOCUMENTATION_COMPLETENESS);
    assert.ok(catalog.invariants.AUDITOR_ZERO_MUTATION_GUARD);
    assert.ok(catalog.invariants.INTERNAL_NOTE_VISIBILITY_ISOLATION);
    assert.ok(catalog.invariants.ACYCLIC_DEPENDENCY_GUARD);
});

test('AC-02: Database Migration V272_1 Schema & Integrity', () => {
    assert.ok(fs.existsSync(MIGRATION_PATH), 'V272_1 migration file must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');

    assert.ok(sql.includes('support_diagnostic_cases'));
    assert.ok(sql.includes('support_diagnostic_investigation_entries'));
    assert.ok(sql.includes('support_diagnostic_evidence_references'));
    assert.ok(sql.includes('support_diagnostic_case_relationships'));
    assert.ok(sql.includes('support_diagnostic_handoff_records'));
    assert.ok(sql.includes('support_diagnostic_case_activities'));

    // Unique constraints
    assert.ok(sql.includes('case_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('case_reference VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('uq_sdcr_source_target_type UNIQUE (source_case_id, target_case_id, relationship_type)'));

    // Seed data
    assert.ok(sql.includes('CASE-TECH-1001'));
    assert.ok(sql.includes('TC-2026-00001'));
});

test('AC-03: Diagnostic Case Entity & Optimistic Locking', () => {
    const caseEntityPath = path.join(ENTITY_DIR, 'SupportDiagnosticCaseEntity.java');
    assert.ok(fs.existsSync(caseEntityPath), 'Case entity must exist');
    const code = fs.readFileSync(caseEntityPath, 'utf8');

    assert.ok(code.includes('@Entity'));
    assert.ok(code.includes('support_diagnostic_cases'));
    assert.ok(code.includes('@Version'));
    assert.ok(code.includes('version'));
    assert.ok(code.includes('caseReference'));
    assert.ok(code.includes('ticketReference'));
    assert.ok(code.includes('reproductionStatus'));
    assert.ok(code.includes('resolutionCauseType'));
    assert.ok(code.includes('reopenCount'));
});

test('AC-04: Structured Investigation Notes & Evidence Entities', () => {
    const entryEntityPath = path.join(ENTITY_DIR, 'SupportDiagnosticInvestigationEntryEntity.java');
    const evidenceEntityPath = path.join(ENTITY_DIR, 'SupportDiagnosticEvidenceEntity.java');
    const relEntityPath = path.join(ENTITY_DIR, 'SupportDiagnosticCaseRelationshipEntity.java');
    const handoffEntityPath = path.join(ENTITY_DIR, 'SupportDiagnosticHandoffEntity.java');
    const activityEntityPath = path.join(ENTITY_DIR, 'SupportDiagnosticCaseActivityEntity.java');

    assert.ok(fs.existsSync(entryEntityPath), 'Entry entity must exist');
    assert.ok(fs.existsSync(evidenceEntityPath), 'Evidence entity must exist');
    assert.ok(fs.existsSync(relEntityPath), 'Relationship entity must exist');
    assert.ok(fs.existsSync(handoffEntityPath), 'Handoff entity must exist');
    assert.ok(fs.existsSync(activityEntityPath), 'Activity entity must exist');

    const entryCode = fs.readFileSync(entryEntityPath, 'utf8');
    assert.ok(entryCode.includes('entryType'));
    assert.ok(entryCode.includes('visibility'));

    const evidCode = fs.readFileSync(evidenceEntityPath, 'utf8');
    assert.ok(evidCode.includes('evidenceType'));
    assert.ok(evidCode.includes('contentPayload'));
    assert.ok(evidCode.includes('isSensitive'));

    const relCode = fs.readFileSync(relEntityPath, 'utf8');
    assert.ok(relCode.includes('relationshipType'));
    assert.ok(relCode.includes('sourceCaseId'));
    assert.ok(relCode.includes('targetCaseId'));
});

test('AC-05: Technical Repositories Interface Contracts', () => {
    const repos = [
        'SupportDiagnosticCaseRepository.java',
        'SupportDiagnosticInvestigationEntryRepository.java',
        'SupportDiagnosticEvidenceRepository.java',
        'SupportDiagnosticCaseRelationshipRepository.java',
        'SupportDiagnosticHandoffRepository.java',
        'SupportDiagnosticCaseActivityRepository.java'
    ];

    repos.forEach(repo => {
        const repoPath = path.join(REPO_DIR, repo);
        assert.ok(fs.existsSync(repoPath), `Repository ${repo} must exist`);
        const code = fs.readFileSync(repoPath, 'utf8');
        assert.ok(code.includes('JpaRepository'));
    });

    const caseRepoCode = fs.readFileSync(path.join(REPO_DIR, 'SupportDiagnosticCaseRepository.java'), 'utf8');
    assert.ok(caseRepoCode.includes('findByCaseId'));
    assert.ok(caseRepoCode.includes('findByCaseReference'));
    assert.ok(caseRepoCode.includes('searchCases'));
});

test('AC-06: Data Transfer Objects & Validation Constraints', () => {
    const dtos = [
        'CreateDiagnosticCaseRequest.java',
        'UpdateDiagnosticCaseRequest.java',
        'DiagnosticCaseDto.java',
        'DiagnosticCaseSummaryDto.java',
        'CreateInvestigationEntryRequest.java',
        'InvestigationEntryDto.java',
        'AddEvidenceReferenceRequest.java',
        'EvidenceReferenceDto.java',
        'CreateCaseRelationshipRequest.java',
        'CaseRelationshipDto.java',
        'InitiateHandoffRequest.java',
        'CompleteHandoffRequest.java',
        'HandoffRecordDto.java',
        'ResolveDiagnosticCaseRequest.java',
        'ReopenDiagnosticCaseRequest.java',
        'AssignDiagnosticCaseRequest.java',
        'TechnicalWorkspaceMetricsDto.java',
        'DiagnosticCaseActivityDto.java'
    ];

    dtos.forEach(dto => {
        const dtoPath = path.join(DTO_DIR, dto);
        assert.ok(fs.existsSync(dtoPath), `DTO ${dto} must exist`);
    });

    const createReq = fs.readFileSync(path.join(DTO_DIR, 'CreateDiagnosticCaseRequest.java'), 'utf8');
    assert.ok(createReq.includes('@NotBlank'));

    const resolveReq = fs.readFileSync(path.join(DTO_DIR, 'ResolveDiagnosticCaseRequest.java'), 'utf8');
    assert.ok(resolveReq.includes('resolutionCauseType'));
    assert.ok(resolveReq.includes('resolutionNotes'));
});

test('AC-07: Security Evaluator Extensions & Auditor Zero-Mutation Guard', () => {
    assert.ok(fs.existsSync(SEC_EVALUATOR_PATH), 'Security evaluator must exist');
    const code = fs.readFileSync(SEC_EVALUATOR_PATH, 'utf8');

    assert.ok(code.includes('canViewTechnicalSupportWorkspace()'));
    assert.ok(code.includes('canManageDiagnosticCases()'));
    assert.ok(code.includes('canResolveDiagnosticCase()'));
    assert.ok(code.includes('canReopenDiagnosticCase()'));

    // Auditor Zero-Mutation Guard check
    assert.ok(code.includes('Auditor Zero-Mutation Guard: Auditor attempted diagnostic case mutation'));
    assert.ok(code.includes('Auditor Zero-Mutation Guard: Auditor attempted diagnostic case resolution'));
    assert.ok(code.includes('Auditor Zero-Mutation Guard: Auditor attempted diagnostic case reopening'));
});

test('AC-08: Diagnostic Case Service Interface Contract', () => {
    const ifacePath = path.join(SERVICE_DIR, 'DiagnosticCaseService.java');
    assert.ok(fs.existsSync(ifacePath), 'DiagnosticCaseService must exist');
    const code = fs.readFileSync(ifacePath, 'utf8');

    assert.ok(code.includes('getWorkspaceMetrics'));
    assert.ok(code.includes('searchCases'));
    assert.ok(code.includes('createCase'));
    assert.ok(code.includes('updateCase'));
    assert.ok(code.includes('assignCase'));
    assert.ok(code.includes('transitionStatus'));
    assert.ok(code.includes('addInvestigationEntry'));
    assert.ok(code.includes('addEvidence'));
    assert.ok(code.includes('addRelationship'));
    assert.ok(code.includes('initiateHandoff'));
    assert.ok(code.includes('completeHandoff'));
    assert.ok(code.includes('resolveCase'));
    assert.ok(code.includes('reopenCase'));
    assert.ok(code.includes('getActivities'));
});

test('AC-09: Diagnostic Case Service Implementation & Lifecycle Machine', () => {
    const implPath = path.join(SERVICE_DIR, 'impl/DiagnosticCaseServiceImpl.java');
    assert.ok(fs.existsSync(implPath), 'DiagnosticCaseServiceImpl must exist');
    const code = fs.readFileSync(implPath, 'utf8');

    assert.ok(code.includes('@Service'));
    assert.ok(code.includes('@Transactional'));
    assert.ok(code.includes('validateTransitionAllowed'));
    assert.ok(code.includes('supportTicketService.findTicketByReference'));
});

test('AC-10: Collision-Safe Reference Generation Invariant', () => {
    const implPath = path.join(SERVICE_DIR, 'impl/DiagnosticCaseServiceImpl.java');
    const code = fs.readFileSync(implPath, 'utf8');

    assert.ok(code.includes('generateUniqueCaseReference()'));
    assert.ok(code.includes('TC-%d-%05d'));
});

test('AC-11: Acyclic Dependency Guard for Case Blockers', () => {
    const implPath = path.join(SERVICE_DIR, 'impl/DiagnosticCaseServiceImpl.java');
    const code = fs.readFileSync(implPath, 'utf8');

    assert.ok(code.includes('wouldCreateCycle'));
    assert.ok(code.includes('Cycle detected'));
    assert.ok(code.includes('Cannot link a diagnostic case to itself'));
});

test('AC-12: Controlled Technical Handoff State Transitions', () => {
    const implPath = path.join(SERVICE_DIR, 'impl/DiagnosticCaseServiceImpl.java');
    const code = fs.readFileSync(implPath, 'utf8');

    assert.ok(code.includes('initiateHandoff'));
    assert.ok(code.includes('WAITING_FOR_INTERNAL_HANDOFF'));
    assert.ok(code.includes('completeHandoff'));
    assert.ok(code.includes('ACCEPTED'));
    assert.ok(code.includes('REJECTED'));
});

test('AC-13: Resolution Governance & Reopen Tracking', () => {
    const implPath = path.join(SERVICE_DIR, 'impl/DiagnosticCaseServiceImpl.java');
    const code = fs.readFileSync(implPath, 'utf8');

    assert.ok(code.includes('resolveCase'));
    assert.ok(code.includes('reopenCase'));
    assert.ok(code.includes('VALID_RESOLUTION_CAUSE_TYPES'));
    assert.ok(code.includes('reopenCount'));
    assert.ok(code.includes('reopenReason'));
});

test('AC-14: Audit Activity History Logging', () => {
    const implPath = path.join(SERVICE_DIR, 'impl/DiagnosticCaseServiceImpl.java');
    const code = fs.readFileSync(implPath, 'utf8');

    assert.ok(code.includes('logActivity'));
    assert.ok(code.includes('CREATED'));
    assert.ok(code.includes('STATUS_CHANGED'));
    assert.ok(code.includes('NOTE_ADDED'));
    assert.ok(code.includes('EVIDENCE_ADDED'));
    assert.ok(code.includes('HANDOFF_INITIATED'));
    assert.ok(code.includes('RESOLVED'));
    assert.ok(code.includes('REOPENED'));
});

test('AC-15: Technical Workspace & Case REST Controllers', () => {
    const wsCtrlPath = path.join(CONTROLLER_DIR, 'TechnicalWorkspaceController.java');
    const caseCtrlPath = path.join(CONTROLLER_DIR, 'DiagnosticCaseController.java');

    assert.ok(fs.existsSync(wsCtrlPath), 'TechnicalWorkspaceController must exist');
    assert.ok(fs.existsSync(caseCtrlPath), 'DiagnosticCaseController must exist');

    const wsCode = fs.readFileSync(wsCtrlPath, 'utf8');
    assert.ok(wsCode.includes('@PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")'));
    assert.ok(wsCode.includes('/api/v1/support/technical/workspace'));

    const caseCode = fs.readFileSync(caseCtrlPath, 'utf8');
    assert.ok(caseCode.includes('/api/v1/support/technical/cases'));
    assert.ok(caseCode.includes('@PreAuthorize("@supportSecurity.canManageDiagnosticCases()")'));
    assert.ok(caseCode.includes('@PreAuthorize("@supportSecurity.canResolveDiagnosticCase()")'));
    assert.ok(caseCode.includes('@PreAuthorize("@supportSecurity.canReopenDiagnosticCase()")'));
});

test('AC-16: Frontend API Client Methods & Named Exports', () => {
    assert.ok(fs.existsSync(API_JS_PATH), 'dashboard.api.js must exist');
    const code = fs.readFileSync(API_JS_PATH, 'utf8');

    const requiredMethods = [
        'getTechnicalWorkspaceMetrics',
        'getTechnicalMyCases',
        'getTechnicalUnassignedCases',
        'searchDiagnosticCases',
        'getDiagnosticCase',
        'createDiagnosticCase',
        'updateDiagnosticCase',
        'assignDiagnosticCase',
        'transitionDiagnosticCaseStatus',
        'addDiagnosticInvestigationEntry',
        'getDiagnosticInvestigationEntries',
        'addDiagnosticEvidence',
        'getDiagnosticEvidence',
        'addDiagnosticCaseRelationship',
        'getDiagnosticCaseRelationships',
        'removeDiagnosticCaseRelationship',
        'initiateDiagnosticHandoff',
        'completeDiagnosticHandoff',
        'getDiagnosticHandoffs',
        'resolveDiagnosticCase',
        'reopenDiagnosticCase',
        'getDiagnosticCaseActivities'
    ];

    requiredMethods.forEach(method => {
        assert.ok(code.includes(method), `dashboard.api.js must include ${method}`);
    });

    assert.ok(code.includes('export const fetchTechnicalWorkspaceMetrics'));
    assert.ok(code.includes('export const fetchDiagnosticCase'));
    assert.ok(code.includes('export const createDiagnosticCase'));
    assert.ok(code.includes('export const resolveDiagnosticCase'));
});

test('AC-17: Frontend HTML Structure & Technical Support Workspace Tab', () => {
    assert.ok(fs.existsSync(HTML_PATH), 'dashboard.html must exist');
    const html = fs.readFileSync(HTML_PATH, 'utf8');

    assert.ok(html.includes('id="tab-nav-technical-support"'));
    assert.ok(html.includes('data-tab-target="section-technical-support"'));
    assert.ok(html.includes('id="section-technical-support"'));
    assert.ok(html.includes('id="tech-kpi-total"'));
    assert.ok(html.includes('id="tech-kpi-active"'));
    assert.ok(html.includes('id="tech-kpi-my"'));
    assert.ok(html.includes('id="tech-kpi-unassigned"'));
    assert.ok(html.includes('id="tech-kpi-critical"'));
    assert.ok(html.includes('id="tech-cases-table-body"'));
    assert.ok(html.includes('id="tech-case-detail-panel"'));
});

test('AC-18: Frontend HTML Modals & Action Controls', () => {
    const html = fs.readFileSync(HTML_PATH, 'utf8');

    assert.ok(html.includes('id="modal-create-tech-case"'));
    assert.ok(html.includes('id="tech-form-create-case"'));
    assert.ok(html.includes('id="modal-resolve-tech-case"'));
    assert.ok(html.includes('id="tech-form-resolve-case"'));
    assert.ok(html.includes('id="modal-reopen-tech-case"'));
    assert.ok(html.includes('id="tech-form-reopen-case"'));
    assert.ok(html.includes('id="modal-handoff-tech-case"'));
    assert.ok(html.includes('id="tech-form-handoff-case"'));
    assert.ok(html.includes('id="modal-assign-tech-case"'));
    assert.ok(html.includes('id="tech-form-assign-case"'));
});

test('AC-19: Frontend Workspace Controller Implementation', () => {
    assert.ok(fs.existsSync(DASHBOARD_JS_PATH), 'dashboard.js must exist');
    const js = fs.readFileSync(DASHBOARD_JS_PATH, 'utf8');

    assert.ok(js.includes('setupTechnicalSupportWorkspace()'));
    assert.ok(js.includes('loadTechnicalWorkspaceMetrics'));
    assert.ok(js.includes('loadDiagnosticCases'));
    assert.ok(js.includes('selectDiagnosticCase'));
    assert.ok(js.includes('loadDiagnosticCaseNotes'));
    assert.ok(js.includes('loadDiagnosticCaseEvidence'));
    assert.ok(js.includes('loadDiagnosticCaseRelationships'));
    assert.ok(js.includes('loadDiagnosticCaseHandoffs'));
    assert.ok(js.includes('loadDiagnosticCaseActivities'));
});

test('AC-20: Security Isolation of Internal Notes & Sensitive Evidence', () => {
    const serviceCode = fs.readFileSync(path.join(SERVICE_DIR, 'impl/DiagnosticCaseServiceImpl.java'), 'utf8');
    const controllerCode = fs.readFileSync(path.join(CONTROLLER_DIR, 'DiagnosticCaseController.java'), 'utf8');

    assert.ok(serviceCode.includes('customerFacingOnly'));
    assert.ok(serviceCode.includes('CUSTOMER_VISIBLE'));
    assert.ok(serviceCode.includes('INTERNAL_ONLY'));
    assert.ok(controllerCode.includes('customerFacingOnly'));
    assert.ok(serviceCode.includes('isSensitive'));
});
