import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();
const CATALOG_PATH = path.join(ROOT_DIR, 'src/main/resources/architecture/guided-troubleshooting-self-service-catalog.json');
const MIGRATION_PATH = path.join(ROOT_DIR, 'src/main/resources/db/manual/V270_1__support_guided_troubleshooting_and_self_service_resolution.sql');

const FLOW_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/entity/SupportTroubleshootingFlowEntity.java');
const SESSION_ENTITY_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/entity/SupportTroubleshootingSessionEntity.java');

const FLOW_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/repository/SupportTroubleshootingFlowRepository.java');
const SESSION_REPO_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/repository/SupportTroubleshootingSessionRepository.java');

const DTO_FLOW_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/TroubleshootingFlowDto.java');
const DTO_NODE_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/TroubleshootingNodeDto.java');
const DTO_OPTION_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/TroubleshootingOptionDto.java');
const DTO_CREATE_FLOW_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/CreateTroubleshootingFlowRequest.java');
const DTO_UPDATE_FLOW_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/UpdateTroubleshootingFlowRequest.java');
const DTO_SESSION_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/TroubleshootingSessionDto.java');
const DTO_START_SESSION_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/StartTroubleshootingSessionRequest.java');
const DTO_SUBMIT_ANSWER_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/SubmitSessionAnswerRequest.java');
const DTO_RECORD_RES_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/RecordResolutionRequest.java');
const DTO_ESCALATE_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/EscalateSessionRequest.java');
const DTO_METRICS_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/SupportDeflectionMetricsDto.java');
const DTO_VALIDATION_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/dto/TroubleshootingValidationResultDto.java');

const SEC_EVALUATOR_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
const SERVICE_IFACE_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/service/TroubleshootingService.java');
const SERVICE_IMPL_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/service/impl/TroubleshootingServiceImpl.java');
const PUBLIC_CONTROLLER_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/controller/TroubleshootingController.java');
const ADMIN_CONTROLLER_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/selfservice/controller/TroubleshootingAdminController.java');

const HTML_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.html');
const API_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
const DASHBOARD_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');

test('AC-01: Architecture Catalog Specification for Module 59', () => {
    assert.ok(fs.existsSync(CATALOG_PATH), 'Catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(CATALOG_PATH, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_59');
    assert.equal(catalog.phase, 'PHASE_12_KNOWLEDGE_BASE_AND_SELF_SERVICE');
    assert.ok(Array.isArray(catalog.capabilities));
    assert.ok(catalog.capabilities.includes('GUIDED_TROUBLESHOOTING_JOURNEYS'));
    assert.ok(catalog.capabilities.includes('CONFIGURABLE_TROUBLESHOOTING_FLOWS'));
    assert.ok(catalog.capabilities.includes('CONDITIONAL_BRANCHING_ENGINE'));
    assert.ok(catalog.capabilities.includes('KNOWLEDGE_ARTICLE_INTEGRATION'));
    assert.ok(catalog.capabilities.includes('SAFE_SUPPORT_ESCALATION'));
    assert.ok(catalog.capabilities.includes('SUPPORT_DEFLECTION_METRICS'));
    assert.ok(catalog.nodeTypes.includes('QUESTION'));
    assert.ok(catalog.nodeTypes.includes('ACTION_GUIDANCE'));
    assert.ok(catalog.nodeTypes.includes('ARTICLE_REFERENCE'));
    assert.ok(catalog.nodeTypes.includes('RESOLVED'));
    assert.ok(catalog.nodeTypes.includes('ESCALATION'));
    assert.ok(catalog.invariants.some(i => i.includes('SERVER_CONTROLLED_STEP_TRANSITIONS')));
    assert.ok(catalog.invariants.some(i => i.includes('PUBLISHED_ONLY_USER_EXECUTION')));
    assert.ok(catalog.invariants.some(i => i.includes('CYCLE_FREE_OR_BOUNDED_EXECUTION')));
    assert.ok(catalog.invariants.some(i => i.includes('SAFE_IDEMPOTENT_ESCALATION')));
    assert.ok(catalog.invariants.some(i => i.includes('AUDITOR_ZERO_MUTATION_GUARD')));
    assert.ok(catalog.invariants.some(i => i.includes('DEFINED_DEFLECTION_METRIC')));
});

test('AC-02: Database Schema & Migration V270_1', () => {
    assert.ok(fs.existsSync(MIGRATION_PATH), 'V270_1 migration must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_troubleshooting_flows'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_troubleshooting_sessions'));
    assert.ok(sql.includes('flow_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('entry_node_id VARCHAR(64) NOT NULL'));
    assert.ok(sql.includes('lifecycle_state VARCHAR(32) NOT NULL DEFAULT \'DRAFT\''));
    assert.ok(sql.includes('nodes_json TEXT NOT NULL'));
    assert.ok(sql.includes('session_id VARCHAR(64) NOT NULL UNIQUE'));
    assert.ok(sql.includes('ticket_reference VARCHAR(64)'));
    assert.ok(sql.includes('FLOW-LOGIN-MFA'));
    assert.ok(sql.includes('FLOW-BILLING-INVOICE'));
});

test('AC-03: Troubleshooting Flow & Session Entities', () => {
    assert.ok(fs.existsSync(FLOW_ENTITY_PATH), 'Flow Entity must exist');
    assert.ok(fs.existsSync(SESSION_ENTITY_PATH), 'Session Entity must exist');

    const flowCode = fs.readFileSync(FLOW_ENTITY_PATH, 'utf8');
    assert.ok(flowCode.includes('@Entity'));
    assert.ok(flowCode.includes('name = "support_troubleshooting_flows"'));
    assert.ok(flowCode.includes('flowId'));
    assert.ok(flowCode.includes('entryNodeId'));
    assert.ok(flowCode.includes('lifecycleState'));
    assert.ok(flowCode.includes('nodesJson'));
    assert.ok(flowCode.includes('flowVersion'));

    const sessionCode = fs.readFileSync(SESSION_ENTITY_PATH, 'utf8');
    assert.ok(sessionCode.includes('@Entity'));
    assert.ok(sessionCode.includes('name = "support_troubleshooting_sessions"'));
    assert.ok(sessionCode.includes('sessionId'));
    assert.ok(sessionCode.includes('currentNodeId'));
    assert.ok(sessionCode.includes('sessionStatus'));
    assert.ok(sessionCode.includes('finalOutcome'));
    assert.ok(sessionCode.includes('ticketReference'));
});

test('AC-04: Flow & Session Repositories', () => {
    assert.ok(fs.existsSync(FLOW_REPO_PATH));
    assert.ok(fs.existsSync(SESSION_REPO_PATH));

    const flowRepo = fs.readFileSync(FLOW_REPO_PATH, 'utf8');
    assert.ok(flowRepo.includes('interface SupportTroubleshootingFlowRepository'));
    assert.ok(flowRepo.includes('findByFlowId'));
    assert.ok(flowRepo.includes('existsByFlowId'));

    const sessionRepo = fs.readFileSync(SESSION_REPO_PATH, 'utf8');
    assert.ok(sessionRepo.includes('interface SupportTroubleshootingSessionRepository'));
    assert.ok(sessionRepo.includes('findBySessionId'));
    assert.ok(sessionRepo.includes('countByFinalOutcome'));
});

test('AC-05: DTOs Definition & Request Validation', () => {
    assert.ok(fs.existsSync(DTO_FLOW_PATH));
    assert.ok(fs.existsSync(DTO_NODE_PATH));
    assert.ok(fs.existsSync(DTO_OPTION_PATH));
    assert.ok(fs.existsSync(DTO_CREATE_FLOW_PATH));
    assert.ok(fs.existsSync(DTO_UPDATE_FLOW_PATH));
    assert.ok(fs.existsSync(DTO_SESSION_PATH));
    assert.ok(fs.existsSync(DTO_START_SESSION_PATH));
    assert.ok(fs.existsSync(DTO_SUBMIT_ANSWER_PATH));
    assert.ok(fs.existsSync(DTO_RECORD_RES_PATH));
    assert.ok(fs.existsSync(DTO_ESCALATE_PATH));
    assert.ok(fs.existsSync(DTO_METRICS_PATH));
    assert.ok(fs.existsSync(DTO_VALIDATION_PATH));

    const createReq = fs.readFileSync(DTO_CREATE_FLOW_PATH, 'utf8');
    assert.ok(createReq.includes('@NotBlank'));
    assert.ok(createReq.includes('@NotEmpty'));
});

test('AC-06: Security Evaluator & Auditor Zero-Mutation Guard', () => {
    assert.ok(fs.existsSync(SEC_EVALUATOR_PATH));
    const sec = fs.readFileSync(SEC_EVALUATOR_PATH, 'utf8');
    assert.ok(sec.includes('canManageTroubleshootingFlows'));
    assert.ok(sec.includes('SUPPORT_QUALITY_AUDITOR'));
});

test('AC-07: Troubleshooting Service Interface Contract', () => {
    assert.ok(fs.existsSync(SERVICE_IFACE_PATH));
    const iface = fs.readFileSync(SERVICE_IFACE_PATH, 'utf8');
    assert.ok(iface.includes('getEligibleFlows'));
    assert.ok(iface.includes('startSession'));
    assert.ok(iface.includes('submitAnswer'));
    assert.ok(iface.includes('resumeSession'));
    assert.ok(iface.includes('completeSession'));
    assert.ok(iface.includes('recordResolution'));
    assert.ok(iface.includes('escalateToSupport'));
    assert.ok(iface.includes('validateFlow'));
    assert.ok(iface.includes('publishFlow'));
    assert.ok(iface.includes('archiveFlow'));
    assert.ok(iface.includes('getDeflectionMetrics'));
});

test('AC-08: Node Type & Option Validation', () => {
    assert.ok(fs.existsSync(SERVICE_IMPL_PATH));
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('QUESTION'));
    assert.ok(impl.includes('ACTION_GUIDANCE'));
    assert.ok(impl.includes('ARTICLE_REFERENCE'));
    assert.ok(impl.includes('RESOLVED'));
    assert.ok(impl.includes('ESCALATION'));
    assert.ok(impl.includes('requires diagnosticQuestion text'));
});

test('AC-09: Cycle & Infinite Loop Detection', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('hasCycleDFS'));
    assert.ok(impl.includes('recursionStack.contains(current)'));
    assert.ok(impl.includes('Unintended infinite cycle detected in flow branching paths'));
});

test('AC-10: Server-Side Branching & State Progression', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('submitAnswer'));
    assert.ok(impl.includes('Invalid option key'));
    assert.ok(impl.includes('Transition error: target node'));
    assert.ok(impl.includes('session.setCurrentNodeId(nextNodeId)'));
    assert.ok(impl.includes('session.setStepsCompleted'));
});

test('AC-11: Knowledge Article Reference Verification', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('articleRepository.findByArticleId'));
    assert.ok(impl.includes('references non-existent article'));
});

test('AC-12: Session Resumption & History Persistence', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('resumeSession'));
    assert.ok(impl.includes('history.add(historyEntry)'));
    assert.ok(impl.includes('session.setHistoryJson'));
});

test('AC-13: Confirmed Resolution Outcome Recording', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('recordResolution'));
    assert.ok(impl.includes('session.setFinalOutcome("RESOLVED")'));
    assert.ok(impl.includes('session.setSessionStatus("COMPLETED")'));
});

test('AC-14: Support Ticket Escalation & Context Preservation', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('escalateToSupport'));
    assert.ok(impl.includes('ticketService.createTicket'));
    assert.ok(impl.includes('session.setTicketReference'));
    assert.ok(impl.includes('session.setSessionStatus("ESCALATED")'));
});

test('AC-15: Escalation Idempotency Guard (No Duplicate Tickets)', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('session.getTicketReference() != null && !session.getTicketReference().isBlank()'));
    assert.ok(impl.includes('Idempotent escalation check'));
});

test('AC-16: Operational Support Deflection Metrics Calculation', () => {
    const impl = fs.readFileSync(SERVICE_IMPL_PATH, 'utf8');
    assert.ok(impl.includes('getDeflectionMetrics'));
    assert.ok(impl.includes('sessionRepository.countByFinalOutcome'));
    assert.ok(impl.includes('deflectionRate'));
});

test('AC-17: REST Controllers & Endpoint Protection', () => {
    assert.ok(fs.existsSync(PUBLIC_CONTROLLER_PATH));
    assert.ok(fs.existsSync(ADMIN_CONTROLLER_PATH));

    const pub = fs.readFileSync(PUBLIC_CONTROLLER_PATH, 'utf8');
    assert.ok(pub.includes('@RequestMapping("/api/v1/support/self-service")'));
    assert.ok(pub.includes('/flows'));
    assert.ok(pub.includes('/sessions'));
    assert.ok(pub.includes('/answers'));
    assert.ok(pub.includes('/resolution'));
    assert.ok(pub.includes('/escalate'));

    const admin = fs.readFileSync(ADMIN_CONTROLLER_PATH, 'utf8');
    assert.ok(admin.includes('@RequestMapping("/api/v1/support/admin/self-service")'));
    assert.ok(admin.includes('@supportSecurity.canManageTroubleshootingFlows()'));
    assert.ok(admin.includes('/flows/{flowId}/publish'));
    assert.ok(admin.includes('/flows/{flowId}/archive'));
    assert.ok(admin.includes('/metrics/deflection'));
});

test('AC-18: Frontend UI Controls & Troubleshooting Drawer', () => {
    assert.ok(fs.existsSync(HTML_PATH));
    const html = fs.readFileSync(HTML_PATH, 'utf8');
    assert.ok(html.includes('id="kb-subtab-troubleshooting"'));
    assert.ok(html.includes('id="kb-view-troubleshooting"'));
    assert.ok(html.includes('id="drawer-troubleshooter"'));
    assert.ok(html.includes('id="ts-metric-deflected"'));
    assert.ok(html.includes('id="ts-metric-rate"'));
    assert.ok(html.includes('id="ts-flows-container"'));
    assert.ok(html.includes('id="form-ts-flow"'));
    assert.ok(html.includes('id="btn-ts-save-flow"'));
    assert.ok(html.includes('id="btn-ts-validate-flow"'));
    assert.ok(html.includes('id="btn-ts-publish-flow"'));
    assert.ok(html.includes('id="btn-ts-submit-step"'));
    assert.ok(html.includes('id="btn-ts-mark-resolved"'));
    assert.ok(html.includes('id="btn-ts-escalate"'));
    assert.ok(html.includes('id="ts-escalation-feedback"'));
});

test('AC-19: Frontend API Client Layer Verification', () => {
    assert.ok(fs.existsSync(API_JS_PATH));
    const api = fs.readFileSync(API_JS_PATH, 'utf8');
    assert.ok(api.includes('getTroubleshootingFlows'));
    assert.ok(api.includes('startTroubleshootingSession'));
    assert.ok(api.includes('submitTroubleshootingAnswer'));
    assert.ok(api.includes('recordTroubleshootingResolution'));
    assert.ok(api.includes('escalateTroubleshootingSession'));
    assert.ok(api.includes('createTroubleshootingFlow'));
    assert.ok(api.includes('validateTroubleshootingFlow'));
    assert.ok(api.includes('publishTroubleshootingFlow'));
    assert.ok(api.includes('getSupportDeflectionMetrics'));
    assert.ok(api.includes('export const fetchTroubleshootingFlows'));
    assert.ok(api.includes('export const startTroubleshootingSession'));
    assert.ok(api.includes('export const fetchSupportDeflectionMetrics'));
});

test('AC-20: Frontend Event Controller & Auditor Mutation Guard', () => {
    assert.ok(fs.existsSync(DASHBOARD_JS_PATH));
    const js = fs.readFileSync(DASHBOARD_JS_PATH, 'utf8');
    assert.ok(js.includes('loadTroubleshootingFlows'));
    assert.ok(js.includes('selectTroubleshootingFlowForEdit'));
    assert.ok(js.includes('saveTroubleshootingFlowAction'));
    assert.ok(js.includes('validateTroubleshootingFlowAction'));
    assert.ok(js.includes('publishTroubleshootingFlowAction'));
    assert.ok(js.includes('archiveTroubleshootingFlowAction'));
    assert.ok(js.includes('loadDeflectionMetrics'));
    assert.ok(js.includes('openTroubleshooterRunner'));
    assert.ok(js.includes('startTroubleshootingSessionAction'));
    assert.ok(js.includes('renderTroubleshootingStep'));
    assert.ok(js.includes('submitTroubleshootingStepAction'));
    assert.ok(js.includes('markTroubleshootingResolvedAction'));
    assert.ok(js.includes('escalateTroubleshootingAction'));
    assert.ok(js.includes('Auditor Zero-Mutation Guard enforced'));
});
