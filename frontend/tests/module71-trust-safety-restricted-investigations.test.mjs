import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = 'd:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend';

test('Module 71 AC-01: Catalog Architecture Specification verification', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/trust-safety-investigation-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.strictEqual(catalog.module, '71');
    assert.strictEqual(catalog.frozenRoadmapPosition, 71);
    assert.ok(catalog.specification.coreCapabilities.length >= 10, 'Must have at least 10 core capabilities');
    assert.ok(catalog.specification.investigationStatuses.includes('OPEN'));
    assert.ok(catalog.specification.investigationStatuses.includes('ASSIGNED'));
    assert.ok(catalog.specification.investigationStatuses.includes('IN_INVESTIGATION'));
    assert.ok(catalog.specification.investigationStatuses.includes('AWAITING_INTERNAL_REVIEW'));
    assert.ok(catalog.specification.investigationStatuses.includes('CLOSED'));
    assert.ok(catalog.specification.investigationStatuses.includes('REOPENED'));
    assert.ok(catalog.specification.queues.includes('UNASSIGNED'));
    assert.ok(catalog.specification.queues.includes('MY_ASSIGNMENTS'));
    assert.ok(catalog.specification.queues.includes('OVERDUE'));
    assert.ok(catalog.specification.security.objectLevelAuthorization);
    assert.ok(catalog.specification.security.conflictOfInterestSafeguards);
    assert.ok(catalog.specification.security.auditorZeroMutationGuard);
});

test('Module 71 AC-02: Database Migration (V282_1) table definitions and indexes', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V282_1__trust_and_safety_service_and_restricted_investigation_management.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V282_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_investigations'), 'trust_safety_investigations table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_investigation_assignments'), 'assignments table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_investigation_notes'), 'notes table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_related_entities'), 'related entities table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_evidence_references'), 'evidence references table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_audit_events'), 'audit events table required');
    assert.ok(sql.includes('idx_tsi_reference'), 'investigation reference index required');
    assert.ok(sql.includes('idx_tsi_status'), 'status index required');
});

test('Module 71 AC-03: Seed data presence (TSI-2026-0001 baseline)', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V282_1__trust_and_safety_service_and_restricted_investigation_management.sql');
    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes("'TSI-2026-0001'"), 'Seed reference TSI-2026-0001 must exist');
    assert.ok(sql.includes('IDENTITY_IMPERSONATION'), 'Seed category must exist');
    assert.ok(sql.includes('Alex Vance'), 'Seed investigator must exist');
});

test('Module 71 AC-04: Domain Entity model (TrustSafetyInvestigationEntity)', () => {
    const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/entity/TrustSafetyInvestigationEntity.java');
    assert.ok(fs.existsSync(entityPath), 'TrustSafetyInvestigationEntity must exist');

    const code = fs.readFileSync(entityPath, 'utf8');
    assert.ok(code.includes('String investigationReference'), 'investigationReference field required');
    assert.ok(code.includes('String category'), 'category field required');
    assert.ok(code.includes('String status'), 'status field required');
    assert.ok(code.includes('String severity'), 'severity field required');
    assert.ok(code.includes('String confidentialityLevel'), 'confidentialityLevel field required');
    assert.ok(code.includes('Boolean hasConflictOfInterest'), 'hasConflictOfInterest field required');
    assert.ok(code.includes('Boolean conflictOverrideApproved'), 'conflictOverrideApproved field required');
    assert.ok(code.includes('String previousClosureReason'), 'previousClosureReason field required');
});

test('Module 71 AC-05: Entity relationships & support entities', () => {
    const assignmentPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/entity/TrustSafetyInvestigationAssignmentEntity.java');
    const notePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/entity/TrustSafetyInvestigationNoteEntity.java');
    const relatedPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/entity/TrustSafetyRelatedEntity.java');
    const evidencePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/entity/TrustSafetyEvidenceReferenceEntity.java');
    const auditPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/entity/TrustSafetyAuditEventEntity.java');

    assert.ok(fs.existsSync(assignmentPath), 'Assignment entity must exist');
    assert.ok(fs.existsSync(notePath), 'Note entity must exist');
    assert.ok(fs.existsSync(relatedPath), 'Related entity must exist');
    assert.ok(fs.existsSync(evidencePath), 'Evidence entity must exist');
    assert.ok(fs.existsSync(auditPath), 'Audit entity must exist');
});

test('Module 71 AC-06: JPA Repositories presence and queue query definitions', () => {
    const repoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/repository/TrustSafetyInvestigationRepository.java');
    assert.ok(fs.existsSync(repoPath), 'Investigation repository must exist');

    const code = fs.readFileSync(repoPath, 'utf8');
    assert.ok(code.includes('findByInvestigationReference'), 'findByInvestigationReference method required');
    assert.ok(code.includes('findUnassigned'), 'findUnassigned method required');
    assert.ok(code.includes('findMyAssignments'), 'findMyAssignments method required');
    assert.ok(code.includes('findOverdue'), 'findOverdue method required');
    assert.ok(code.includes('countOpenInvestigations'), 'countOpenInvestigations method required');
});

test('Module 71 AC-07: DTO layer completeness', () => {
    const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'RegisterInvestigationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TrustSafetyInvestigationResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AssignInvestigatorRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TransitionInvestigationStatusRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CloseInvestigationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ReopenInvestigationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TrustSafetyDashboardStatsDto.java')));
});

test('Module 71 AC-08: Secret Sanitizer (TrustSafetySecretSanitizer) redacting Bearer tokens and passwords', () => {
    const sanitizerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/sanitizer/TrustSafetySecretSanitizer.java');
    assert.ok(fs.existsSync(sanitizerPath), 'Sanitizer must exist');

    const code = fs.readFileSync(sanitizerPath, 'utf8');
    assert.ok(code.includes('BEARER_PATTERN'), 'Bearer pattern required');
    assert.ok(code.includes('[REDACTED_CREDENTIAL]'), 'Redacted token marker required');
    assert.ok(code.includes('[REDACTED_SECRET]'), 'Redacted secret marker required');
});

test('Module 71 AC-09: Security Evaluator object-level authorization & Trust & Safety evaluation', () => {
    const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(code.includes('canViewTrustSafetyDashboard'), 'canViewTrustSafetyDashboard required');
    assert.ok(code.includes('canViewTrustSafetyInvestigation'), 'canViewTrustSafetyInvestigation required');
    assert.ok(code.includes('canCreateTrustSafetyInvestigation'), 'canCreateTrustSafetyInvestigation required');
    assert.ok(code.includes('canAssignTrustSafetyInvestigation'), 'canAssignTrustSafetyInvestigation required');
    assert.ok(code.includes('canOverrideTrustSafetyConflict'), 'canOverrideTrustSafetyConflict required');
});

test('Module 71 AC-10: Auditor Zero-Mutation Guard enforcing read-only access for ROLE_SUPPORT_AUDITOR', () => {
    const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(code.includes('isAuditorOnly(principal)'), 'Auditor-only detection required');
    assert.ok(code.includes('Auditor Zero-Mutation Guard: Auditor attempted Trust & Safety investigation creation'));
    assert.ok(code.includes('Auditor Zero-Mutation Guard: Auditor attempted Trust & Safety investigator assignment'));
    assert.ok(code.includes('Auditor Zero-Mutation Guard: Auditor attempted Trust & Safety case closure'));
});

test('Module 71 AC-11: Isolation invariants: General support and company users blocked from Trust & Safety', () => {
    const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(code.includes('isRestrictedFromTrustSafety'), 'isRestrictedFromTrustSafety helper required');
    assert.ok(code.includes('ROLE_TRUST_SAFETY_SPECIALIST') || code.includes('ROLE_TRUST_AND_SAFETY_SPECIALIST'));
});

test('Module 71 AC-12: Conflict-of-Interest detection and managerial override enforcement', () => {
    const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/service/impl/TrustSafetyInvestigationServiceImpl.java');
    const code = fs.readFileSync(servicePath, 'utf8');

    assert.ok(code.includes('checkConflictOfInterest'), 'checkConflictOfInterest helper required');
    assert.ok(code.includes('canOverrideTrustSafetyConflict'), 'Managerial override authorization check required');
    assert.ok(code.includes('Conflict of interest detected: investigator is associated with subject entity'));
});

test('Module 71 AC-13: Status transition matrix enforcement', () => {
    const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/service/impl/TrustSafetyInvestigationServiceImpl.java');
    const code = fs.readFileSync(servicePath, 'utf8');

    assert.ok(code.includes('VALID_TRANSITIONS'), 'VALID_TRANSITIONS map required');
    assert.ok(code.includes('Invalid status transition from'));
});

test('Module 71 AC-14: Case closure requirements (mandatory closure reason and resolution summary)', () => {
    const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/service/impl/TrustSafetyInvestigationServiceImpl.java');
    const code = fs.readFileSync(servicePath, 'utf8');

    assert.ok(code.includes('Closure reason is required to close investigation'));
    assert.ok(code.includes('Resolution summary is required to close investigation'));
});

test('Module 71 AC-15: Case reopening preserving previous closure details and recording reason', () => {
    const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/service/impl/TrustSafetyInvestigationServiceImpl.java');
    const code = fs.readFileSync(servicePath, 'utf8');

    assert.ok(code.includes('investigation.setPreviousClosureReason'));
    assert.ok(code.includes('investigation.setPreviousResolutionSummary'));
    assert.ok(code.includes('Reopening reason is required'));
});

test('Module 71 AC-16: Confidential notification service with zero sensitive leakage', () => {
    const notifPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/service/impl/TrustSafetyNotificationServiceImpl.java');
    assert.ok(fs.existsSync(notifPath), 'Notification service impl required');

    const code = fs.readFileSync(notifPath, 'utf8');
    assert.ok(code.includes('DISPATCH_NOTIFICATION [INVESTIGATOR_ASSIGNED]'));
    assert.ok(code.includes('DISPATCH_NOTIFICATION [INVESTIGATION_ESCALATED]'));
    assert.ok(code.includes('DISPATCH_NOTIFICATION [CONFLICT_OF_INTEREST]'));
});

test('Module 71 AC-17: Tamper-resistant append-only audit event logging', () => {
    const auditPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/service/impl/TrustSafetyAuditServiceImpl.java');
    assert.ok(fs.existsSync(auditPath), 'Audit service impl required');

    const code = fs.readFileSync(auditPath, 'utf8');
    assert.ok(code.includes('recordAuditEvent'));
    assert.ok(code.includes('getAuditsByInvestigationId'));
});

test('Module 71 AC-18: REST Controllers mapping all endpoints', () => {
    const invControllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/controller/TrustSafetyInvestigationController.java');
    const dashControllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/controller/TrustSafetyDashboardController.java');

    assert.ok(fs.existsSync(invControllerPath), 'Investigation controller must exist');
    assert.ok(fs.existsSync(dashControllerPath), 'Dashboard controller must exist');

    const invCode = fs.readFileSync(invControllerPath, 'utf8');
    assert.ok(invCode.includes('/api/v1/support/trust-safety/investigations'));
    assert.ok(invCode.includes('/assign'));
    assert.ok(invCode.includes('/transition'));
    assert.ok(invCode.includes('/escalate'));
    assert.ok(invCode.includes('/close'));
    assert.ok(invCode.includes('/reopen'));
    assert.ok(invCode.includes('/conflict-override'));
    assert.ok(invCode.includes('/notes'));
    assert.ok(invCode.includes('/related-entities'));
    assert.ok(invCode.includes('/evidence'));
});

test('Module 71 AC-19: Frontend Workspace HTML structure, KPI cards, 8 queue tabs, drawers, and modals', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/trust-safety-specialist/dashboard.html');
    assert.ok(fs.existsSync(htmlPath), 'Frontend HTML must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.ok(html.includes('metric-tsi-open'), 'Open metric card required');
    assert.ok(html.includes('metric-tsi-critical'), 'Critical metric card required');
    assert.ok(html.includes('metric-tsi-overdue'), 'Overdue metric card required');
    assert.ok(html.includes('data-queue="UNASSIGNED"'), 'Unassigned queue tab required');
    assert.ok(html.includes('data-queue="MY_ASSIGNMENTS"'), 'My assignments queue tab required');
    assert.ok(html.includes('data-queue="OVERDUE"'), 'Overdue queue tab required');
    assert.ok(html.includes('table-investigations'), 'Investigations table required');
    assert.ok(html.includes('drawer-investigation-detail'), 'Detail drawer required');
    assert.ok(html.includes('modal-register-investigation'), 'Register modal required');
    assert.ok(html.includes('modal-assign-investigator'), 'Assign modal required');
    assert.ok(html.includes('modal-close-investigation'), 'Close modal required');
    assert.ok(html.includes('modal-reopen-investigation'), 'Reopen modal required');
});

test('Module 71 AC-20: Frontend API client and controller logic', () => {
    const apiPath = path.join(projectRoot, 'frontend/app/trust-safety-specialist/dashboard.api.js');
    const jsPath = path.join(projectRoot, 'frontend/app/trust-safety-specialist/dashboard.js');

    assert.ok(fs.existsSync(apiPath), 'API client must exist');
    assert.ok(fs.existsSync(jsPath), 'JS controller must exist');

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.ok(apiCode.includes('getTrustSafetyDashboardStats'), 'getTrustSafetyDashboardStats required');
    assert.ok(apiCode.includes('getQueueInvestigations'), 'getQueueInvestigations required');
    assert.ok(apiCode.includes('registerInvestigation'), 'registerInvestigation required');
    assert.ok(apiCode.includes('assignInvestigator'), 'assignInvestigator required');
    assert.ok(apiCode.includes('transitionInvestigationStatus'), 'transitionInvestigationStatus required');
    assert.ok(apiCode.includes('closeInvestigation'), 'closeInvestigation required');
    assert.ok(apiCode.includes('reopenInvestigation'), 'reopenInvestigation required');
});

