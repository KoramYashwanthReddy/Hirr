import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();
const CATALOG_PATH = path.join(ROOT_DIR, 'src/main/resources/architecture/problem-management-rca-catalog.json');
const MIGRATION_PATH = path.join(ROOT_DIR, 'src/main/resources/db/manual/V275_1__support_problem_management_rca_and_recurring_issue_detection.sql');

const PROBLEM_DIR = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/technical/problem');
const ENTITY_DIR = path.join(PROBLEM_DIR, 'entity');
const REPO_DIR = path.join(PROBLEM_DIR, 'repository');
const DTO_DIR = path.join(PROBLEM_DIR, 'dto');
const SERVICE_DIR = path.join(PROBLEM_DIR, 'service');
const CONTROLLER_DIR = path.join(PROBLEM_DIR, 'controller');

const SEC_EVALUATOR_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');

const HTML_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.html');
const API_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
const DASHBOARD_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');

test('AC-01: Architecture Catalog Specification for Module 64', () => {
    assert.ok(fs.existsSync(CATALOG_PATH), 'Catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(CATALOG_PATH, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_64');
    assert.equal(catalog.phase, 'PHASE_13_TECHNICAL_SUPPORT_AND_PROBLEM_MANAGEMENT');
    assert.ok(Array.isArray(catalog.capabilities));
    assert.ok(catalog.capabilities.includes('PROBLEM_RECORD_LIFECYCLE'));
    assert.ok(catalog.capabilities.includes('INCIDENT_AND_CASE_CORRELATION'));
    assert.ok(catalog.capabilities.includes('RECURRING_ISSUE_DETECTION'));
    assert.ok(catalog.capabilities.includes('STRUCTURED_ROOT_CAUSE_ANALYSIS'));
    assert.ok(catalog.capabilities.includes('FIVE_WHYS_INVESTIGATION'));
    assert.ok(catalog.capabilities.includes('WORKAROUND_MANAGEMENT'));
    assert.ok(catalog.capabilities.includes('CORRECTIVE_ACTION_TRACKING'));
    assert.ok(catalog.capabilities.includes('PROBLEM_AUDIT_LOGGING'));

    assert.ok(catalog.invariants.AUDITOR_ZERO_MUTATION_GUARD);
    assert.ok(catalog.invariants.CASE_CORRELATION_IDEMPOTENCY);
    assert.ok(catalog.invariants.DETECTION_CANDIDATE_DEDUPLICATION);
    assert.ok(catalog.invariants.SECRET_REDACTION);
    assert.ok(catalog.invariants.ROOT_CAUSE_CONFIRMATION_GOVERNANCE);
});

test('AC-02: Database Migration V275_1 Schema & Integrity', () => {
    assert.ok(fs.existsSync(MIGRATION_PATH), 'V275_1 migration file must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');

    assert.ok(sql.includes('support_problems'));
    assert.ok(sql.includes('support_problem_case_associations'));
    assert.ok(sql.includes('support_problem_detection_candidates'));
    assert.ok(sql.includes('support_problem_hypotheses'));
    assert.ok(sql.includes('support_problem_five_whys'));
    assert.ok(sql.includes('support_problem_workarounds'));
    assert.ok(sql.includes('support_problem_corrective_actions'));
    assert.ok(sql.includes('support_problem_events'));

    assert.ok(sql.includes('idx_sp_reference'));
    assert.ok(sql.includes('idx_spca_problem_id'));
    assert.ok(sql.includes('idx_spdc_key'));
    assert.ok(sql.includes('idx_sph_problem_id'));
    assert.ok(sql.includes('idx_spfw_problem_id'));
    assert.ok(sql.includes('idx_spw_problem_id'));
    assert.ok(sql.includes('idx_spca_problem_id_ca'));
    assert.ok(sql.includes('idx_spe_problem_id'));

    // Check seed data
    assert.ok(sql.includes('PRB-2026-0001'));
    assert.ok(sql.includes('DET-2026-0001'));
    assert.ok(sql.includes('HYP-2026-0001-01'));
    assert.ok(sql.includes('WRK-2026-0001'));
    assert.ok(sql.includes('ACT-2026-0001'));
});

test('AC-03: Domain Entities Implementation', () => {
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportProblemEntity.java')));
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportProblemCaseAssociationEntity.java')));
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportProblemDetectionCandidateEntity.java')));
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportProblemHypothesisEntity.java')));
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportProblemFiveWhysEntity.java')));
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportProblemWorkaroundEntity.java')));
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportProblemCorrectiveActionEntity.java')));
    assert.ok(fs.existsSync(path.join(ENTITY_DIR, 'SupportProblemEventEntity.java')));

    const probEntity = fs.readFileSync(path.join(ENTITY_DIR, 'SupportProblemEntity.java'), 'utf8');
    assert.ok(probEntity.includes('problemReference'));
    assert.ok(probEntity.includes('status'));
    assert.ok(probEntity.includes('severity'));
    assert.ok(probEntity.includes('suspectedRootCause'));
    assert.ok(probEntity.includes('confirmedRootCause'));

    const candidateEntity = fs.readFileSync(path.join(ENTITY_DIR, 'SupportProblemDetectionCandidateEntity.java'), 'utf8');
    assert.ok(candidateEntity.includes('detectionKey'));
    assert.ok(candidateEntity.includes('detectionSignature'));
    assert.ok(candidateEntity.includes('occurrenceCount'));
    assert.ok(candidateEntity.includes('status'));
});

test('AC-04: JPA Repositories Validation', () => {
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportProblemRepository.java')));
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportProblemCaseAssociationRepository.java')));
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportProblemDetectionCandidateRepository.java')));
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportProblemHypothesisRepository.java')));
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportProblemFiveWhysRepository.java')));
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportProblemWorkaroundRepository.java')));
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportProblemCorrectiveActionRepository.java')));
    assert.ok(fs.existsSync(path.join(REPO_DIR, 'SupportProblemEventRepository.java')));

    const probRepo = fs.readFileSync(path.join(REPO_DIR, 'SupportProblemRepository.java'), 'utf8');
    assert.ok(probRepo.includes('findByProblemReference'));
    assert.ok(probRepo.includes('countByStatus'));

    const candRepo = fs.readFileSync(path.join(REPO_DIR, 'SupportProblemDetectionCandidateRepository.java'), 'utf8');
    assert.ok(candRepo.includes('findByDetectionKey'));
});

test('AC-05: DTOs Definitions and Validation', () => {
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'CreateProblemRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'UpdateProblemRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'TransitionProblemStatusRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'ProblemResponse.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'ProblemStatsResponse.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'LinkCaseRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'CaseAssociationResponse.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'HypothesisRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'HypothesisResponse.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'EvaluateHypothesisRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'FiveWhysRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'FiveWhysResponse.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'FiveWhysStepDto.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'ConfirmRootCauseRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'WorkaroundRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'WorkaroundResponse.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'UpdateWorkaroundStatusRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'CorrectiveActionRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'CorrectiveActionResponse.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'UpdateCorrectiveActionRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'ReviewDetectionRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'ConvertDetectionRequest.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'DetectionCandidateResponse.java')));
    assert.ok(fs.existsSync(path.join(DTO_DIR, 'ProblemEventResponse.java')));
});

test('AC-06: Problem Management Service & Lifecycle Transitions', () => {
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'ProblemManagementService.java')));
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'ProblemManagementServiceImpl.java')));

    const impl = fs.readFileSync(path.join(SERVICE_DIR, 'ProblemManagementServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('createProblem'));
    assert.ok(impl.includes('getProblemById'));
    assert.ok(impl.includes('transitionStatus'));
    assert.ok(impl.includes('getStats'));
    assert.ok(impl.includes('secretSanitizer.sanitize'));
    assert.ok(impl.includes('STATUS_TRANSITION'));
});

test('AC-07: Problem Case Correlation Service & Duplicate Prevention', () => {
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'ProblemCorrelationService.java')));
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'ProblemCorrelationServiceImpl.java')));

    const impl = fs.readFileSync(path.join(SERVICE_DIR, 'ProblemCorrelationServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('linkCase'));
    assert.ok(impl.includes('unlinkCase'));
    assert.ok(impl.includes('getLinkedCases'));
    assert.ok(impl.includes('getProblemsForCase'));
    assert.ok(impl.includes('existsByProblemIdAndCaseId'));
});

test('AC-08: Recurring Issue Detection Engine & Candidate Deduplication', () => {
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'RecurringIssueDetectionService.java')));
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'RecurringIssueDetectionServiceImpl.java')));

    const impl = fs.readFileSync(path.join(SERVICE_DIR, 'RecurringIssueDetectionServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('evaluateObservations'));
    assert.ok(impl.includes('listCandidates'));
    assert.ok(impl.includes('reviewCandidate'));
    assert.ok(impl.includes('convertCandidateToProblem'));
    assert.ok(impl.includes('detectionKey'));
    assert.ok(impl.includes('findByDetectionKey'));
});

test('AC-09: Root Cause Analysis Service & Five Whys Chain Integrity', () => {
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'RootCauseAnalysisService.java')));
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'RootCauseAnalysisServiceImpl.java')));

    const impl = fs.readFileSync(path.join(SERVICE_DIR, 'RootCauseAnalysisServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('addHypothesis'));
    assert.ok(impl.includes('evaluateHypothesis'));
    assert.ok(impl.includes('saveFiveWhys'));
    assert.ok(impl.includes('confirmRootCause'));
    assert.ok(impl.includes('ROOT_CAUSE_CONFIRMED'));
});

test('AC-10: Workaround Governance & Activation Elevation', () => {
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'WorkaroundService.java')));
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'WorkaroundServiceImpl.java')));

    const impl = fs.readFileSync(path.join(SERVICE_DIR, 'WorkaroundServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('proposeWorkaround'));
    assert.ok(impl.includes('updateWorkaroundStatus'));
    assert.ok(impl.includes('listWorkarounds'));
    assert.ok(impl.includes('getActiveWorkarounds'));
    assert.ok(impl.includes('WORKAROUND_AVAILABLE'));
});

test('AC-11: Corrective Action Tracking & Handoff Association', () => {
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'CorrectiveActionService.java')));
    assert.ok(fs.existsSync(path.join(SERVICE_DIR, 'CorrectiveActionServiceImpl.java')));

    const impl = fs.readFileSync(path.join(SERVICE_DIR, 'CorrectiveActionServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('createAction'));
    assert.ok(impl.includes('updateAction'));
    assert.ok(impl.includes('listActions'));
    assert.ok(impl.includes('relatedHandoffId'));
});

test('AC-12: Auditor Zero-Mutation Guard in SupportSecurityEvaluator', () => {
    const sec = fs.readFileSync(SEC_EVALUATOR_PATH, 'utf8');
    assert.ok(sec.includes('canViewProblems'));
    assert.ok(sec.includes('canManageProblems'));
    assert.ok(sec.includes('canReviewProblemDetections'));
    assert.ok(sec.includes('canManageProblemDetections'));
    assert.ok(sec.includes('canManageRootCauseAnalysis'));
    assert.ok(sec.includes('canConfirmRootCause'));
    assert.ok(sec.includes('canManageWorkarounds'));
    assert.ok(sec.includes('canApproveWorkaround'));

    // Verify Auditor Zero-Mutation Guard assertions
    const guardSnippets = [
        'Auditor Zero-Mutation Guard: Auditor attempted problem mutation',
        'Auditor Zero-Mutation Guard: Auditor attempted RCA mutation',
        'Auditor Zero-Mutation Guard: Auditor attempted root cause confirmation',
        'Auditor Zero-Mutation Guard: Auditor attempted workaround approval'
    ];
    for (const snip of guardSnippets) {
        assert.ok(sec.includes(snip), `Security evaluator must include '${snip}'`);
    }
});

test('AC-13: REST Controllers and PreAuthorize Annotations Binding', () => {
    assert.ok(fs.existsSync(path.join(CONTROLLER_DIR, 'ProblemManagementController.java')));
    assert.ok(fs.existsSync(path.join(CONTROLLER_DIR, 'RecurringIssueDetectionController.java')));

    const prbCtrl = fs.readFileSync(path.join(CONTROLLER_DIR, 'ProblemManagementController.java'), 'utf8');
    assert.ok(prbCtrl.includes('@PreAuthorize("@supportSecurity.canViewProblems()")'));
    assert.ok(prbCtrl.includes('@PreAuthorize("@supportSecurity.canManageProblems()")'));
    assert.ok(prbCtrl.includes('@PreAuthorize("@supportSecurity.canManageRootCauseAnalysis()")'));
    assert.ok(prbCtrl.includes('@PreAuthorize("@supportSecurity.canConfirmRootCause()")'));
    assert.ok(prbCtrl.includes('@PreAuthorize("@supportSecurity.canManageWorkarounds()")'));
    assert.ok(prbCtrl.includes('@PreAuthorize("@supportSecurity.canApproveWorkaround()")'));

    const detCtrl = fs.readFileSync(path.join(CONTROLLER_DIR, 'RecurringIssueDetectionController.java'), 'utf8');
    assert.ok(detCtrl.includes('@PreAuthorize("@supportSecurity.canReviewProblemDetections()")'));
    assert.ok(detCtrl.includes('@PreAuthorize("@supportSecurity.canManageProblemDetections()")'));
});

test('AC-14: Frontend Dashboard HTML Navigation, Views & KPIs', () => {
    const html = fs.readFileSync(HTML_PATH, 'utf8');
    assert.ok(html.includes('id="tech-btn-open-problems-hub"'));
    assert.ok(html.includes('id="tech-btn-open-detections-hub"'));
    assert.ok(html.includes('id="tech-view-problems-section"'));
    assert.ok(html.includes('id="tech-view-detections-section"'));

    // KPI cards
    assert.ok(html.includes('id="tech-prob-kpi-total"'));
    assert.ok(html.includes('id="tech-prob-kpi-open"'));
    assert.ok(html.includes('id="tech-prob-kpi-rca-confirmed"'));
    assert.ok(html.includes('id="tech-prob-kpi-workaround"'));
    assert.ok(html.includes('id="tech-prob-kpi-severe"'));
    assert.ok(html.includes('id="tech-prob-kpi-candidates"'));
});

test('AC-15: Frontend Dashboard HTML Deep-Dive Inspector & Subtabs', () => {
    const html = fs.readFileSync(HTML_PATH, 'utf8');
    assert.ok(html.includes('id="modal-problem-detail"'));
    assert.ok(html.includes('id="tech-pdetail-ref"'));
    assert.ok(html.includes('id="tech-pdetail-status"'));
    assert.ok(html.includes('id="tech-pdetail-status-select"'));

    // Subtabs
    assert.ok(html.includes('id="ptab-btn-overview"'));
    assert.ok(html.includes('id="ptab-btn-cases"'));
    assert.ok(html.includes('id="ptab-btn-hypotheses"'));
    assert.ok(html.includes('id="ptab-btn-fivewhys"'));
    assert.ok(html.includes('id="ptab-btn-workarounds"'));
    assert.ok(html.includes('id="ptab-btn-actions"'));
    assert.ok(html.includes('id="ptab-btn-events"'));

    // Panes
    assert.ok(html.includes('id="ptab-pane-overview"'));
    assert.ok(html.includes('id="ptab-pane-cases"'));
    assert.ok(html.includes('id="ptab-pane-hypotheses"'));
    assert.ok(html.includes('id="ptab-pane-fivewhys"'));
    assert.ok(html.includes('id="ptab-pane-workarounds"'));
    assert.ok(html.includes('id="ptab-pane-actions"'));
    assert.ok(html.includes('id="ptab-pane-events"'));
});

test('AC-16: Frontend Dashboard HTML Modals', () => {
    const html = fs.readFileSync(HTML_PATH, 'utf8');
    assert.ok(html.includes('id="modal-create-problem"'));
    assert.ok(html.includes('id="modal-link-case-to-problem"'));
    assert.ok(html.includes('id="modal-add-hypothesis"'));
    assert.ok(html.includes('id="modal-confirm-root-cause"'));
    assert.ok(html.includes('id="modal-add-workaround"'));
    assert.ok(html.includes('id="modal-add-corrective-action"'));
    assert.ok(html.includes('id="modal-review-detection"'));
});

test('AC-17: Frontend API Client (dashboard.api.js) Methods', () => {
    const api = fs.readFileSync(API_JS_PATH, 'utf8');
    assert.ok(api.includes('async searchProblems('));
    assert.ok(api.includes('async listProblems('));
    assert.ok(api.includes('async getProblemById('));
    assert.ok(api.includes('async getProblem('));
    assert.ok(api.includes('async createProblem('));
    assert.ok(api.includes('async transitionProblemStatus('));
    assert.ok(api.includes('async linkCaseToProblem('));
    assert.ok(api.includes('async unlinkCaseFromProblem('));
    assert.ok(api.includes('async getProblemsForCase('));
    assert.ok(api.includes('async addProblemHypothesis('));
    assert.ok(api.includes('async evaluateHypothesis('));
    assert.ok(api.includes('async saveFiveWhys('));
    assert.ok(api.includes('async confirmProblemRootCause('));
    assert.ok(api.includes('async proposeWorkaround('));
    assert.ok(api.includes('async approveWorkaround('));
    assert.ok(api.includes('async activateWorkaround('));
    assert.ok(api.includes('async deprecateWorkaround('));
    assert.ok(api.includes('async createProblemCorrectiveAction('));
    assert.ok(api.includes('async updateActionStatus('));
    assert.ok(api.includes('async getProblemDetectionCandidates('));
    assert.ok(api.includes('async runDetectionEvaluation('));
    assert.ok(api.includes('async reviewDetectionCandidate('));
    assert.ok(api.includes('async convertDetectionCandidate('));
    assert.ok(api.includes('async getProblemStats('));
});

test('AC-18: Frontend API Client Named Exports', () => {
    const api = fs.readFileSync(API_JS_PATH, 'utf8');
    assert.ok(api.includes('export const searchProblems'));
    assert.ok(api.includes('export const listProblems'));
    assert.ok(api.includes('export const fetchProblems'));
    assert.ok(api.includes('export const fetchProblemById'));
    assert.ok(api.includes('export const createProblem'));
    assert.ok(api.includes('export const updateProblemStatus'));
    assert.ok(api.includes('export const linkCaseToProblem'));
    assert.ok(api.includes('export const unlinkCaseFromProblem'));
    assert.ok(api.includes('export const fetchProblemsForCase'));
    assert.ok(api.includes('export const addProblemHypothesis'));
    assert.ok(api.includes('export const evaluateHypothesis'));
    assert.ok(api.includes('export const saveFiveWhysChain'));
    assert.ok(api.includes('export const confirmProblemRootCause'));
    assert.ok(api.includes('export const proposeWorkaround'));
    assert.ok(api.includes('export const approveWorkaround'));
    assert.ok(api.includes('export const activateWorkaround'));
    assert.ok(api.includes('export const deprecateWorkaround'));
    assert.ok(api.includes('export const createProblemCorrectiveAction'));
    assert.ok(api.includes('export const updateCorrectiveActionStatus'));
    assert.ok(api.includes('export const fetchDetectionCandidates'));
    assert.ok(api.includes('export const triggerDetectionEvaluation'));
    assert.ok(api.includes('export const reviewDetectionCandidate'));
    assert.ok(api.includes('export const convertDetectionCandidateToProblem'));
    assert.ok(api.includes('export const fetchProblemStats'));
});

test('AC-19: Frontend Dashboard.js Technical Workspace View Switching & KPIs', () => {
    const js = fs.readFileSync(DASHBOARD_JS_PATH, 'utf8');
    assert.ok(js.includes('switchTechMainView'));
    assert.ok(js.includes('tech-view-problems-section'));
    assert.ok(js.includes('tech-view-detections-section'));
    assert.ok(js.includes('export async function loadProblemStats'));
    assert.ok(js.includes('export async function loadProblems'));
    assert.ok(js.includes('export function renderProblems'));
    assert.ok(js.includes('export async function openProblemDetail'));
    assert.ok(js.includes('export async function loadCaseProblemsCount'));
    assert.ok(js.includes('export async function loadCaseLinkedProblems'));
    assert.ok(js.includes('export async function loadDetectionCandidates'));
    assert.ok(js.includes('export function renderDetectionCandidates'));
});

test('AC-20: Frontend Dashboard.js Problem, Candidate & Subtab Event Handlers', () => {
    const js = fs.readFileSync(DASHBOARD_JS_PATH, 'utf8');
    assert.ok(js.includes('formCreateProblem'));
    assert.ok(js.includes('btnApplyProblemFilters'));
    assert.ok(js.includes('btnUpdatePdetailStatus'));
    assert.ok(js.includes('formLinkCase'));
    assert.ok(js.includes('formAddHyp'));
    assert.ok(js.includes('formConfirmRca'));
    assert.ok(js.includes('btnSaveFiveWhys'));
    assert.ok(js.includes('formAddWorkaround'));
    assert.ok(js.includes('formAddAction'));
    assert.ok(js.includes('btnRunScanner'));
    assert.ok(js.includes('formReviewDet'));
    assert.ok(js.includes('btnConvertDetToProb'));
});
