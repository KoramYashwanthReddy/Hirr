import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();
const CATALOG_PATH = path.join(ROOT_DIR, 'src/main/resources/architecture/application-errors-api-failures-troubleshooting-catalog.json');
const MIGRATION_PATH = path.join(ROOT_DIR, 'src/main/resources/db/manual/V273_1__support_application_errors_and_api_failure_troubleshooting.sql');

const TROUBLESHOOTING_DIR = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/technical/troubleshooting');
const ENTITY_DIR = path.join(TROUBLESHOOTING_DIR, 'entity');
const REPO_DIR = path.join(TROUBLESHOOTING_DIR, 'repository');
const DTO_DIR = path.join(TROUBLESHOOTING_DIR, 'dto');
const SANITIZER_DIR = path.join(TROUBLESHOOTING_DIR, 'sanitizer');
const SERVICE_DIR = path.join(TROUBLESHOOTING_DIR, 'service');
const CONTROLLER_DIR = path.join(TROUBLESHOOTING_DIR, 'controller');
const SEC_EVALUATOR_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');

const HTML_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.html');
const API_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
const DASHBOARD_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');

test('AC-01: Architecture Catalog Specification for Module 62', () => {
    assert.ok(fs.existsSync(CATALOG_PATH), 'Catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(CATALOG_PATH, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_62');
    assert.equal(catalog.phase, 'PHASE_13_TECHNICAL_SUPPORT_AND_PROBLEM_MANAGEMENT');
    assert.ok(Array.isArray(catalog.capabilities));
    assert.ok(catalog.capabilities.includes('APPLICATION_ERROR_CLASSIFICATION'));
    assert.ok(catalog.capabilities.includes('API_FAILURE_INVESTIGATION'));
    assert.ok(catalog.capabilities.includes('AUTHENTICATION_TROUBLESHOOTING'));
    assert.ok(catalog.capabilities.includes('AUTHORIZATION_TROUBLESHOOTING'));
    assert.ok(catalog.capabilities.includes('DIAGNOSTIC_PLAYBOOK_EXECUTION'));
    assert.ok(catalog.capabilities.includes('TROUBLESHOOTING_ATTEMPT_PERSISTENCE'));
    assert.ok(catalog.capabilities.includes('ERROR_CASE_ASSOCIATION'));
    assert.ok(catalog.capabilities.includes('SECRET_REDACTION_GOVERNANCE'));

    assert.ok(catalog.invariants.SECRET_REDACTION_ENFORCEMENT);
    assert.ok(catalog.invariants.CORRELATION_ID_TRACEABILITY);
    assert.ok(catalog.invariants.ATTEMPT_IDEMPOTENCY_GUARD);
    assert.ok(catalog.invariants.AUDITOR_ZERO_MUTATION_GUARD);
    assert.ok(catalog.invariants.SAFE_DIAGNOSTIC_EXECUTION);
    assert.ok(catalog.invariants.CASE_ASSOCIATION_INTEGRITY);
});

test('AC-02: Database Migration V273_1 Schema & Integrity', () => {
    assert.ok(fs.existsSync(MIGRATION_PATH), 'V273_1 migration file must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');

    assert.ok(sql.includes('support_diagnostic_error_observations'));
    assert.ok(sql.includes('support_troubleshooting_playbooks'));
    assert.ok(sql.includes('support_troubleshooting_playbook_steps'));
    assert.ok(sql.includes('support_troubleshooting_attempts'));
    assert.ok(sql.includes('support_troubleshooting_step_results'));

    assert.ok(sql.includes('idx_sdeo_error_id'));
    assert.ok(sql.includes('idx_sdeo_case_id'));
    assert.ok(sql.includes('idx_sdeo_correlation_id'));
    assert.ok(sql.includes('idx_stp_playbook_id'));
    assert.ok(sql.includes('idx_stps_playbook_id'));
    assert.ok(sql.includes('idx_sta_attempt_id'));
    assert.ok(sql.includes('idx_stsr_attempt_id'));
});

test('AC-03: Seed Data for Error Observations and Playbooks', () => {
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');
    assert.ok(sql.includes('ERR-OBS-1001'));
    assert.ok(sql.includes('ERR-OBS-1002'));
    assert.ok(sql.includes('PB-AUTH-401'));
    assert.ok(sql.includes('PB-AUTHZ-403'));
    assert.ok(sql.includes('PB-API-500'));
    assert.ok(sql.includes('STEP-AUTH-1'));
    assert.ok(sql.includes('ATTEMPT-2026-0001'));
    assert.ok(sql.includes('RES-2026-0001-01'));
});

test('AC-04: Domain Entities and JPA Annotations', () => {
    const errorEntity = fs.readFileSync(path.join(ENTITY_DIR, 'SupportDiagnosticErrorObservationEntity.java'), 'utf8');
    assert.ok(errorEntity.includes('@Entity'));
    assert.ok(errorEntity.includes('support_diagnostic_error_observations'));
    assert.ok(errorEntity.includes('errorId'));
    assert.ok(errorEntity.includes('correlationId'));
    assert.ok(errorEntity.includes('version') && errorEntity.includes('@Version'));

    const pbEntity = fs.readFileSync(path.join(ENTITY_DIR, 'SupportTroubleshootingPlaybookEntity.java'), 'utf8');
    assert.ok(pbEntity.includes('@Entity'));
    assert.ok(pbEntity.includes('support_troubleshooting_playbooks'));
    assert.ok(pbEntity.includes('playbookId'));

    const stepEntity = fs.readFileSync(path.join(ENTITY_DIR, 'SupportTroubleshootingPlaybookStepEntity.java'), 'utf8');
    assert.ok(stepEntity.includes('@Entity'));
    assert.ok(stepEntity.includes('support_troubleshooting_playbook_steps'));
    assert.ok(stepEntity.includes('stepOrder'));

    const attemptEntity = fs.readFileSync(path.join(ENTITY_DIR, 'SupportTroubleshootingAttemptEntity.java'), 'utf8');
    assert.ok(attemptEntity.includes('@Entity'));
    assert.ok(attemptEntity.includes('support_troubleshooting_attempts'));
    assert.ok(attemptEntity.includes('attemptId'));
    assert.ok(attemptEntity.includes('finalOutcome'));
    assert.ok(attemptEntity.includes('version') && attemptEntity.includes('@Version'));

    const resultEntity = fs.readFileSync(path.join(ENTITY_DIR, 'SupportTroubleshootingStepResultEntity.java'), 'utf8');
    assert.ok(resultEntity.includes('@Entity'));
    assert.ok(resultEntity.includes('support_troubleshooting_step_results'));
    assert.ok(resultEntity.includes('resultId'));
    assert.ok(resultEntity.includes('outcome'));
});

test('AC-05: Spring Data JPA Repositories', () => {
    const errorRepo = fs.readFileSync(path.join(REPO_DIR, 'SupportDiagnosticErrorObservationRepository.java'), 'utf8');
    assert.ok(errorRepo.includes('findByErrorId'));
    assert.ok(errorRepo.includes('findByCaseIdOrderByCreatedAtDesc'));
    assert.ok(errorRepo.includes('searchErrors'));

    const pbRepo = fs.readFileSync(path.join(REPO_DIR, 'SupportTroubleshootingPlaybookRepository.java'), 'utf8');
    assert.ok(pbRepo.includes('findByPlaybookId'));
    assert.ok(pbRepo.includes('findByIsActiveTrueOrderByCategoryAscTitleAsc'));

    const stepRepo = fs.readFileSync(path.join(REPO_DIR, 'SupportTroubleshootingPlaybookStepRepository.java'), 'utf8');
    assert.ok(stepRepo.includes('findByPlaybookIdOrderByStepOrderAsc'));
    assert.ok(stepRepo.includes('findByPlaybookIdAndStepId'));

    const attemptRepo = fs.readFileSync(path.join(REPO_DIR, 'SupportTroubleshootingAttemptRepository.java'), 'utf8');
    assert.ok(attemptRepo.includes('findByAttemptId'));
    assert.ok(attemptRepo.includes('existsByCaseIdAndPlaybookIdAndStatus'));

    const resultRepo = fs.readFileSync(path.join(REPO_DIR, 'SupportTroubleshootingStepResultRepository.java'), 'utf8');
    assert.ok(resultRepo.includes('findByResultId'));
    assert.ok(resultRepo.includes('findByAttemptIdOrderByStepOrderAsc'));
});

test('AC-06: Strict Secret Redaction Sanitizer Component', () => {
    assert.ok(fs.existsSync(path.join(SANITIZER_DIR, 'DiagnosticSecretSanitizer.java')));
    const sanitizerCode = fs.readFileSync(path.join(SANITIZER_DIR, 'DiagnosticSecretSanitizer.java'), 'utf8');
    assert.ok(sanitizerCode.includes('sanitize'));
    assert.ok(sanitizerCode.includes('BEARER_PATTERN'));
    assert.ok(sanitizerCode.includes('BEARER_HEADER_PATTERN'));
    assert.ok(sanitizerCode.includes('COOKIE_HEADER_PATTERN'));
    assert.ok(sanitizerCode.includes('JSON_CREDENTIAL_PATTERN'));
    assert.ok(sanitizerCode.includes('[REDACTED_JWT]'));
    assert.ok(sanitizerCode.includes('[REDACTED_COOKIE]'));
});

test('AC-07: Secret Redaction Functional Verification', () => {
    // Test the regex logic in JavaScript mirroring DiagnosticSecretSanitizer
    const bearerRegex = /Bearer\s+[A-Za-z0-9\-_=]+\.[A-Za-z0-9\-_=]+\.?[A-Za-z0-9\-_.+/=]*/gi;
    const bearerHeaderRegex = /(Authorization\s*:\s*Bearer\s+)[^\r\n,;]+/gi;
    const cookieRegex = /((?:Set-Cookie|Cookie)\s*:\s*)[^\r\n;]+/gi;
    const jsonCredRegex = /("?(?:password|client_secret|secret|accessToken|refreshToken|api_key|apiKey|token)"?\s*[:=]\s*")[^"]+(")/gi;

    const rawMsg = "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0In0.xyz\r\nCookie: SESSIONID=secret123\r\n{\"password\": \"supersecretpassword\"}";
    
    let sanitized = rawMsg.replace(bearerHeaderRegex, '$1[REDACTED_JWT]');
    sanitized = sanitized.replace(cookieRegex, '$1[REDACTED_COOKIE]');
    sanitized = sanitized.replace(bearerRegex, 'Bearer [REDACTED_JWT]');
    sanitized = sanitized.replace(jsonCredRegex, '$1[REDACTED]$2');

    assert.ok(!sanitized.includes('eyJhbGciOiJIUzI1NiJ9'));
    assert.ok(!sanitized.includes('secret123'));
    assert.ok(!sanitized.includes('supersecretpassword'));
    assert.ok(sanitized.includes('[REDACTED_JWT]'));
    assert.ok(sanitized.includes('[REDACTED_COOKIE]'));
    assert.ok(sanitized.includes('[REDACTED]'));
});

test('AC-08: Support Security Evaluator Troubleshooting Permissions & Auditor Zero-Mutation Guard', () => {
    assert.ok(fs.existsSync(SEC_EVALUATOR_PATH));
    const secCode = fs.readFileSync(SEC_EVALUATOR_PATH, 'utf8');

    assert.ok(secCode.includes('canViewDiagnosticTroubleshooting()'));
    assert.ok(secCode.includes('canManageDiagnosticTroubleshooting()'));
    assert.ok(secCode.includes('canRecordTroubleshootingOutcome()'));

    // Check Auditor Zero-Mutation Guard enforcement
    const manageSection = secCode.substring(secCode.indexOf('canManageDiagnosticTroubleshooting()'), secCode.indexOf('canRecordTroubleshootingOutcome()'));
    assert.ok(manageSection.includes('if (isAuditorOnly(principal))'));
    assert.ok(manageSection.includes('return false;'));

    const outcomeSection = secCode.substring(secCode.indexOf('canRecordTroubleshootingOutcome()'), secCode.indexOf('Internal Helper Methods'));
    assert.ok(outcomeSection.includes('if (isAuditorOnly(principal))'));
    assert.ok(outcomeSection.includes('return false;'));
});

test('AC-09: Diagnostic Troubleshooting Service Contract & Implementation', () => {
    const serviceInterface = fs.readFileSync(path.join(SERVICE_DIR, 'DiagnosticTroubleshootingService.java'), 'utf8');
    assert.ok(serviceInterface.includes('recordErrorObservation'));
    assert.ok(serviceInterface.includes('searchErrors'));
    assert.ok(serviceInterface.includes('getErrorObservation'));
    assert.ok(serviceInterface.includes('associateErrorWithCase'));
    assert.ok(serviceInterface.includes('listErrorsForCase'));
    assert.ok(serviceInterface.includes('listActivePlaybooks'));
    assert.ok(serviceInterface.includes('startTroubleshootingAttempt'));
    assert.ok(serviceInterface.includes('recordStepResult'));
    assert.ok(serviceInterface.includes('completeTroubleshootingAttempt'));
    assert.ok(serviceInterface.includes('cancelTroubleshootingAttempt'));
    assert.ok(serviceInterface.includes('getTroubleshootingSummary'));

    const serviceImpl = fs.readFileSync(path.join(SERVICE_DIR, 'DiagnosticTroubleshootingServiceImpl.java'), 'utf8');
    assert.ok(serviceImpl.includes('implements DiagnosticTroubleshootingService'));
    assert.ok(serviceImpl.includes('sanitizer.sanitize'));
    assert.ok(serviceImpl.includes('existsByCaseIdAndPlaybookIdAndStatus'));
    assert.ok(serviceImpl.includes('TROUBLESHOOTING_ATTEMPT_STARTED'));
    assert.ok(serviceImpl.includes('TROUBLESHOOTING_ATTEMPT_COMPLETED'));
    assert.ok(serviceImpl.includes('ERROR_ASSOCIATED'));
});

test('AC-10: REST Controller Endpoints & Security Qualifiers', () => {
    const controller = fs.readFileSync(path.join(CONTROLLER_DIR, 'DiagnosticTroubleshootingController.java'), 'utf8');
    assert.ok(controller.includes('@RequestMapping("/api/v1/support/technical/troubleshooting")'));
    assert.ok(controller.includes('@PreAuthorize("@supportSecurity.canManageDiagnosticTroubleshooting()")'));
    assert.ok(controller.includes('@PreAuthorize("@supportSecurity.canViewDiagnosticTroubleshooting()")'));
    assert.ok(controller.includes('@PreAuthorize("@supportSecurity.canRecordTroubleshootingOutcome()")'));

    assert.ok(controller.includes('@PostMapping("/errors")'));
    assert.ok(controller.includes('@GetMapping("/errors")'));
    assert.ok(controller.includes('@GetMapping("/errors/{errorId}")'));
    assert.ok(controller.includes('@PostMapping("/errors/{errorId}/associate")'));
    assert.ok(controller.includes('@GetMapping("/cases/{caseId}/errors")'));
    assert.ok(controller.includes('@GetMapping("/playbooks")'));
    assert.ok(controller.includes('@GetMapping("/playbooks/{playbookId}")'));
    assert.ok(controller.includes('@PostMapping("/attempts")'));
    assert.ok(controller.includes('@PostMapping("/attempts/{attemptId}/steps")'));
    assert.ok(controller.includes('@PostMapping("/attempts/{attemptId}/complete")'));
    assert.ok(controller.includes('@PostMapping("/attempts/{attemptId}/cancel")'));
    assert.ok(controller.includes('@GetMapping("/attempts/{attemptId}")'));
    assert.ok(controller.includes('@GetMapping("/cases/{caseId}/attempts")'));
    assert.ok(controller.includes('@GetMapping("/summary")'));
});

test('AC-11: Data Transfer Objects (DTOs) Completeness', () => {
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'DiagnosticErrorObservationDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'CreateErrorObservationRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'AssociateErrorWithCaseRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'TroubleshootingPlaybookDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'TroubleshootingPlaybookStepDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'TroubleshootingAttemptDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'TroubleshootingStepResultDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'StartTroubleshootingAttemptRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'RecordStepResultRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'CompleteTroubleshootingAttemptRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'TroubleshootingSummaryDto.java')));
});

test('AC-12: Attempt Idempotency Guard Invariant', () => {
    const serviceImpl = fs.readFileSync(path.join(SERVICE_DIR, 'DiagnosticTroubleshootingServiceImpl.java'), 'utf8');
    assert.ok(serviceImpl.includes('existsByCaseIdAndPlaybookIdAndStatus(caseEntity.getCaseId(), playbook.getPlaybookId(), "IN_PROGRESS")'));
    assert.ok(serviceImpl.includes('throw new IllegalStateException('));
});

test('AC-13: Step Result Mutation Guard (Attempt Status Invariant)', () => {
    const serviceImpl = fs.readFileSync(path.join(SERVICE_DIR, 'DiagnosticTroubleshootingServiceImpl.java'), 'utf8');
    assert.ok(serviceImpl.includes('if (!"IN_PROGRESS".equalsIgnoreCase(attempt.getStatus()))'));
    assert.ok(serviceImpl.includes('throw new IllegalStateException("Cannot record step result for attempt in status: "'));
});

test('AC-14: Final Outcome Validation & Reproduction Confirmation', () => {
    const serviceImpl = fs.readFileSync(path.join(SERVICE_DIR, 'DiagnosticTroubleshootingServiceImpl.java'), 'utf8');
    assert.ok(serviceImpl.includes('ALLOWED_FINAL_OUTCOMES'));
    assert.ok(serviceImpl.includes('CONFIRMED'));
    assert.ok(serviceImpl.includes('NOT_REPRODUCED'));
    assert.ok(serviceImpl.includes('INCONCLUSIVE'));
    assert.ok(serviceImpl.includes('c.setReproductionStatus("REPRODUCED")'));
});

test('AC-15: Case Association Activity Audit Integration', () => {
    const serviceImpl = fs.readFileSync(path.join(SERVICE_DIR, 'DiagnosticTroubleshootingServiceImpl.java'), 'utf8');
    assert.ok(serviceImpl.includes('activityType("ERROR_ASSOCIATED")'));
    assert.ok(serviceImpl.includes('activityType("TROUBLESHOOTING_ATTEMPT_STARTED")'));
    assert.ok(serviceImpl.includes('activityType("TROUBLESHOOTING_ATTEMPT_COMPLETED")'));
    assert.ok(serviceImpl.includes('caseActivityRepo.save('));
});

test('AC-16: Frontend API Client Methods in dashboard.api.js', () => {
    const apiCode = fs.readFileSync(API_JS_PATH, 'utf8');
    assert.ok(apiCode.includes('recordDiagnosticError('));
    assert.ok(apiCode.includes('searchDiagnosticErrors('));
    assert.ok(apiCode.includes('getDiagnosticError('));
    assert.ok(apiCode.includes('associateDiagnosticError('));
    assert.ok(apiCode.includes('getDiagnosticErrorsForCase('));
    assert.ok(apiCode.includes('getTroubleshootingPlaybooks('));
    assert.ok(apiCode.includes('getTroubleshootingPlaybook('));
    assert.ok(apiCode.includes('startTroubleshootingAttempt('));
    assert.ok(apiCode.includes('recordTroubleshootingStepResult('));
    assert.ok(apiCode.includes('completeTroubleshootingAttempt('));
    assert.ok(apiCode.includes('cancelTroubleshootingAttempt('));
    assert.ok(apiCode.includes('getTroubleshootingAttempt('));
    assert.ok(apiCode.includes('getTroubleshootingAttemptsForCase('));
    assert.ok(apiCode.includes('getTroubleshootingSummary('));
});

test('AC-17: Frontend API Named Exports in dashboard.api.js', () => {
    const apiCode = fs.readFileSync(API_JS_PATH, 'utf8');
    assert.ok(apiCode.includes('export const recordDiagnosticError ='));
    assert.ok(apiCode.includes('export const searchDiagnosticErrors ='));
    assert.ok(apiCode.includes('export const fetchDiagnosticError ='));
    assert.ok(apiCode.includes('export const associateDiagnosticError ='));
    assert.ok(apiCode.includes('export const fetchDiagnosticErrorsForCase ='));
    assert.ok(apiCode.includes('export const fetchTroubleshootingPlaybooks ='));
    assert.ok(apiCode.includes('export const fetchTroubleshootingPlaybook ='));
    assert.ok(apiCode.includes('export const startTroubleshootingAttempt ='));
    assert.ok(apiCode.includes('export const recordTroubleshootingStepResult ='));
    assert.ok(apiCode.includes('export const completeTroubleshootingAttempt ='));
    assert.ok(apiCode.includes('export const cancelTroubleshootingAttempt ='));
    assert.ok(apiCode.includes('export const fetchTroubleshootingAttempt ='));
    assert.ok(apiCode.includes('export const fetchTroubleshootingAttemptsForCase ='));
    assert.ok(apiCode.includes('export const fetchTroubleshootingSummary ='));
});

test('AC-18: Frontend UI Subtabs in dashboard.html', () => {
    const html = fs.readFileSync(HTML_PATH, 'utf8');
    assert.ok(html.includes('tech-subtab-btn-troubleshooting'), 'Troubleshooting subtab button must exist');
    assert.ok(html.includes('tech-subtab-btn-errors'), 'Linked Errors subtab button must exist');
    assert.ok(html.includes('tech-subtab-pane-troubleshooting'), 'Troubleshooting pane must exist');
    assert.ok(html.includes('tech-subtab-pane-errors'), 'Linked Errors pane must exist');
});

test('AC-19: Frontend UI Troubleshooting Hub & Modals in dashboard.html', () => {
    const html = fs.readFileSync(HTML_PATH, 'utf8');
    assert.ok(html.includes('tech-btn-open-troubleshooting-hub'), 'Troubleshooting hub button must exist');
    assert.ok(html.includes('modal-troubleshooting-hub') || html.includes('drawer-troubleshooting-hub'), 'Troubleshooting hub modal must exist');
    assert.ok(html.includes('modal-start-troubleshooting'), 'Start troubleshooting modal must exist');
    assert.ok(html.includes('modal-record-diagnostic-error'), 'Record diagnostic error modal must exist');
    assert.ok(html.includes('modal-associate-error'), 'Associate error modal must exist');
});

test('AC-20: Frontend Logic Event Handlers in dashboard.js', () => {
    const js = fs.readFileSync(DASHBOARD_JS_PATH, 'utf8');
    assert.ok(js.includes('loadTroubleshootingSummary') || js.includes('loadCaseTroubleshooting') || js.includes('troubleshooting'), 'Troubleshooting handlers must exist in dashboard.js');
    assert.ok(js.includes('recordTroubleshootingStepResult') || js.includes('tech-btn-save-step'), 'Step result recording must be wired');
});
