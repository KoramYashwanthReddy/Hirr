import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const ROOT_DIR = process.cwd();
const CATALOG_PATH = path.join(ROOT_DIR, 'src/main/resources/architecture/diagnostic-evidence-reproduction-handoff-catalog.json');
const MIGRATION_PATH = path.join(ROOT_DIR, 'src/main/resources/db/manual/V274_1__support_diagnostic_evidence_bug_reproduction_and_engineering_handoffs.sql');

const REPRODUCTION_DIR = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/technical/reproduction');
const ENTITY_DIR = path.join(REPRODUCTION_DIR, 'entity');
const REPO_DIR = path.join(REPRODUCTION_DIR, 'repository');
const DTO_DIR = path.join(REPRODUCTION_DIR, 'dto');
const SERVICE_DIR = path.join(REPRODUCTION_DIR, 'service');
const CONTROLLER_DIR = path.join(REPRODUCTION_DIR, 'controller');

const EVIDENCE_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/technical/entity/SupportDiagnosticEvidenceEntity.java');
const SEC_EVALUATOR_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');


const API_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
const DASHBOARD_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');

test('AC-01: Architecture Catalog Specification for Module 63', () => {
    assert.ok(fs.existsSync(CATALOG_PATH), 'Catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(CATALOG_PATH, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_63');
    assert.equal(catalog.phase, 'PHASE_13_TECHNICAL_SUPPORT_AND_PROBLEM_MANAGEMENT');
    assert.ok(Array.isArray(catalog.capabilities));
    assert.ok(catalog.capabilities.includes('DIAGNOSTIC_EVIDENCE_MANAGEMENT'));
    assert.ok(catalog.capabilities.includes('SECURE_EVIDENCE_INGESTION'));
    assert.ok(catalog.capabilities.includes('BUG_REPRODUCTION_REPORTING'));
    assert.ok(catalog.capabilities.includes('STRUCTURED_REPRODUCTION_STEPS'));
    assert.ok(catalog.capabilities.includes('REPRODUCTION_ATTEMPT_HISTORY'));
    assert.ok(catalog.capabilities.includes('ENGINEERING_HANDOFF_GOVERNANCE'));
    assert.ok(catalog.capabilities.includes('HANDOFF_READINESS_SCORING'));
    assert.ok(catalog.capabilities.includes('ENGINEERING_CLARIFICATION_WORKFLOW'));

    assert.ok(catalog.invariants.STRICT_SECRET_REDACTION);
    assert.ok(catalog.invariants.READINESS_SCORE_DETERMINISM);
    assert.ok(catalog.invariants.AUDITOR_ZERO_MUTATION_GUARD);
    assert.ok(catalog.invariants.CASE_LINKAGE_INTEGRITY);
});

test('AC-02: Database Migration V274_1 Schema & Integrity', () => {
    assert.ok(fs.existsSync(MIGRATION_PATH), 'V274_1 migration file must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');

    assert.ok(sql.includes('support_bug_reproduction_reports'));
    assert.ok(sql.includes('support_bug_reproduction_steps'));
    assert.ok(sql.includes('support_bug_reproduction_attempts'));
    assert.ok(sql.includes('support_engineering_handoffs'));
    assert.ok(sql.includes('support_engineering_handoff_clarifications'));
    assert.ok(sql.includes('support_diagnostic_evidence_references'));

    assert.ok(sql.includes('idx_sder_report_id'));
    assert.ok(sql.includes('idx_sbrr_report_id'));
    assert.ok(sql.includes('idx_sbrs_step_id'));
    assert.ok(sql.includes('idx_sbra_attempt_id'));
    assert.ok(sql.includes('idx_seh_handoff_id'));
    assert.ok(sql.includes('idx_sehc_clarif_id'));

    // Check seed data
    assert.ok(sql.includes('REP-2026-0001'));
    assert.ok(sql.includes('ENG-HO-2026-0001'));
    assert.ok(sql.includes('RSTEP-2026-0001-01'));
});

test('AC-03: Domain Entities Implementation', () => {
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportBugReproductionReportEntity.java')));
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportBugReproductionStepEntity.java')));
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportBugReproductionAttemptEntity.java')));
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportEngineeringHandoffEntity.java')));
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportEngineeringHandoffClarificationEntity.java')));

    // Check evidence entity enrichment
    const evidenceEntity = fs.readFileSync(EVIDENCE_ENTITY_PATH, 'utf8');
    assert.ok(evidenceEntity.includes('reportId'));
    assert.ok(evidenceEntity.includes('fileName'));
    assert.ok(evidenceEntity.includes('fileSize'));
    assert.ok(evidenceEntity.includes('checksum'));
    assert.ok(evidenceEntity.includes('sanitizationStatus'));
    assert.ok(evidenceEntity.includes('lifecycleStatus'));
});

test('AC-04: JPA Repositories Validation', () => {
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportBugReproductionReportRepository.java')));
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportBugReproductionStepRepository.java')));
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportBugReproductionAttemptRepository.java')));
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportEngineeringHandoffRepository.java')));
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportEngineeringHandoffClarificationRepository.java')));

    const handoffRepo = fs.readFileSync(path.join(REPO_DIR, 'SupportEngineeringHandoffRepository.java'), 'utf8');
    assert.ok(handoffRepo.includes('findByHandoffId'));
    assert.ok(handoffRepo.includes('findByCaseIdOrderByCreatedAtDesc'));
    assert.ok(handoffRepo.includes('findByTargetEngineeringTeamOrderByCreatedAtDesc'));
});

test('AC-05: DTOs Definitions and Validation', () => {
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'UploadEvidenceRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'EvidenceDetailDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'CreateReproductionReportRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'ReproductionReportDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'CreateReproductionStepRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'ReproductionStepDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'RecordReproductionAttemptRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'ReproductionAttemptDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'CreateEngineeringHandoffRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'EngineeringHandoffDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'HandoffReadinessDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'RequestClarificationRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'RespondClarificationRequest.java')));
});

test('AC-06: Diagnostic Evidence Service Implementation', () => {
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'DiagnosticEvidenceService.java')));
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'DiagnosticEvidenceServiceImpl.java')));

    const impl = fs.readFileSync(path.join(SERVICE_DIR, 'DiagnosticEvidenceServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('MAX_FILE_SIZE_BYTES'));
    assert.ok(impl.includes('DISALLOWED_EXTENSIONS'));
    assert.ok(impl.includes('calculateSha256'));
    assert.ok(impl.includes('secretSanitizer.sanitize'));
    assert.ok(impl.includes('uploadEvidence'));
    assert.ok(impl.includes('reviewEvidence'));
    assert.ok(impl.includes('restrictEvidence'));
});

test('AC-07: Bug Reproduction Service & Attempt Tracking', () => {
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'BugReproductionService.java')));
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'BugReproductionServiceImpl.java')));

    const impl = fs.readFileSync(path.join(SERVICE_DIR, 'BugReproductionServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('createReproductionReport'));
    assert.ok(impl.includes('addReproductionStep'));
    assert.ok(impl.includes('recordReproductionAttempt'));
    assert.ok(impl.includes('evaluateOutcome'));
    assert.ok(impl.includes('syncCaseReproductionStatus'));
});

test('AC-08: Engineering Handoff Service & Readiness Scoring Engine', () => {
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'EngineeringHandoffService.java')));
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'EngineeringHandoffServiceImpl.java')));

    const impl = fs.readFileSync(path.join(SERVICE_DIR, 'EngineeringHandoffServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('createEngineeringHandoff'));
    assert.ok(impl.includes('evaluateEntityReadiness'));
    assert.ok(impl.includes('submitHandoff'));
    assert.ok(impl.includes('acceptHandoff'));
    assert.ok(impl.includes('rejectHandoff'));
    assert.ok(impl.includes('requestClarification'));
    assert.ok(impl.includes('respondToClarification'));
    assert.ok(impl.includes('completeHandoff'));
});

test('AC-09: Readiness Blocker Detection & Threshold Guard', () => {
    const impl = fs.readFileSync(path.join(SERVICE_DIR, 'EngineeringHandoffServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('score >= 70 && blockers.isEmpty()'));
    assert.ok(impl.includes('Handoff readiness requirement not met'));
});

test('AC-10: Auditor Zero-Mutation Guard in Security Evaluator', () => {
    const sec = fs.readFileSync(SEC_EVALUATOR_PATH, 'utf8');
    assert.ok(sec.includes('canViewDiagnosticEvidence'));
    assert.ok(sec.includes('canManageDiagnosticEvidence'));
    assert.ok(sec.includes('canViewReproductionReports'));
    assert.ok(sec.includes('canManageReproductionReports'));
    assert.ok(sec.includes('canViewEngineeringHandoffs'));
    assert.ok(sec.includes('canManageEngineeringHandoffs'));
    assert.ok(sec.includes('canAcceptOrRespondEngineeringHandoff'));

    // Verify Auditor Zero-Mutation Guard on manage methods
    const guardSnippets = [
        'isAuditorOnly(principal)',
        'Auditor Zero-Mutation Guard: Auditor attempted diagnostic evidence mutation',
        'Auditor Zero-Mutation Guard: Auditor attempted bug reproduction report mutation',
        'Auditor Zero-Mutation Guard: Auditor attempted engineering handoff mutation'
    ];
    for (const snip of guardSnippets) {
        assert.ok(sec.includes(snip), `Security evaluator must include '${snip}'`);
    }
});

test('AC-11: REST Controllers and PreAuthorize Bindings', () => {
    assert.ok(fs.existsSync(path.join(CONTROLLER_DIR, 'DiagnosticEvidenceController.java')));
    assert.ok(fs.existsSync(path.join(CONTROLLER_DIR, 'BugReproductionController.java')));
    assert.ok(fs.existsSync(path.join(CONTROLLER_DIR, 'EngineeringHandoffController.java')));

    const evCtrl = fs.readFileSync(path.join(CONTROLLER_DIR, 'DiagnosticEvidenceController.java'), 'utf8');
    assert.ok(evCtrl.includes('@PreAuthorize("@supportSecurityEvaluator.canManageDiagnosticEvidence()")'));
    assert.ok(evCtrl.includes('@PreAuthorize("@supportSecurityEvaluator.canViewDiagnosticEvidence()")'));

    const repCtrl = fs.readFileSync(path.join(CONTROLLER_DIR, 'BugReproductionController.java'), 'utf8');
    assert.ok(repCtrl.includes('@PreAuthorize("@supportSecurityEvaluator.canManageReproductionReports()")'));
    assert.ok(repCtrl.includes('@PreAuthorize("@supportSecurityEvaluator.canViewReproductionReports()")'));

    const hoCtrl = fs.readFileSync(path.join(CONTROLLER_DIR, 'EngineeringHandoffController.java'), 'utf8');
    assert.ok(hoCtrl.includes('@PreAuthorize("@supportSecurityEvaluator.canManageEngineeringHandoffs()")'));
    assert.ok(hoCtrl.includes('@PreAuthorize("@supportSecurityEvaluator.canViewEngineeringHandoffs()")'));
    assert.ok(hoCtrl.includes('@PreAuthorize("@supportSecurityEvaluator.canAcceptOrRespondEngineeringHandoff()")'));
});

test('Module 63 React Support Surface, Routing & Auditor Zero-Mutation Guard', () => {
    assertSupportModuleReactSurface({ roles: ["technical-support-specialist"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});
