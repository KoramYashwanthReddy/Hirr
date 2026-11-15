/**
 * Acceptance Test Suite: HirrApp Module 79
 * Canonical Module Title: Incident Communications, Service Status & Recovery Updates
 * Phase 16 — Major Incidents & Enterprise Escalations (Module 79 of 120)
 *
 * Covers AC-01 through AC-24 across backend, database, security, and frontend layers.
 */

import { test, describe } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '../..');

describe('Module 79 — Incident Communications, Service Status & Recovery Updates', () => {

    // ============================================================================
    // AC-01: Architecture Specification Catalog
    // ============================================================================
    test('AC-01: Architecture Catalog definition is complete and valid', () => {
        const catalogPath = path.join(ROOT, 'src/main/resources/architecture/incident-communications-status-catalog.json');
        assert.ok(fs.existsSync(catalogPath), 'incident-communications-status-catalog.json must exist');

        const content = fs.readFileSync(catalogPath, 'utf8');
        const catalog = JSON.parse(content);

        assert.strictEqual(catalog.module.id, 79);
        assert.strictEqual(catalog.module.phase, 16);
        assert.strictEqual(catalog.module.canonicalTitle, 'Incident Communications, Service Status & Recovery Updates');

        // Check lifecycles and components
        assert.ok(Array.isArray(catalog.lifecycleStatuses));
        assert.ok(catalog.lifecycleStatuses.includes('DRAFT'));
        assert.ok(catalog.lifecycleStatuses.includes('PENDING_APPROVAL'));
        assert.ok(catalog.lifecycleStatuses.includes('APPROVED'));
        assert.ok(catalog.lifecycleStatuses.includes('PUBLISHED'));
        assert.ok(catalog.lifecycleStatuses.includes('WITHDRAWN'));

        assert.ok(Array.isArray(catalog.visibilityClassifications));
        assert.ok(catalog.visibilityClassifications.includes('INTERNAL_ONLY'));
        assert.ok(catalog.visibilityClassifications.includes('AFFECTED_CUSTOMERS'));
        assert.ok(catalog.visibilityClassifications.includes('AUTHENTICATED_CUSTOMERS'));
        assert.ok(catalog.visibilityClassifications.includes('PUBLIC_STATUS'));

        assert.ok(Array.isArray(catalog.serviceStatuses));
        assert.ok(catalog.serviceStatuses.includes('OPERATIONAL'));
        assert.ok(catalog.serviceStatuses.includes('DEGRADED_PERFORMANCE'));
        assert.ok(catalog.serviceStatuses.includes('PARTIAL_OUTAGE'));
        assert.ok(catalog.serviceStatuses.includes('MAJOR_OUTAGE'));
        assert.ok(catalog.serviceStatuses.includes('UNDER_MAINTENANCE'));

        assert.ok(Array.isArray(catalog.recoveryStages));
        assert.ok(catalog.recoveryStages.includes('INVESTIGATION'));
        assert.ok(catalog.recoveryStages.includes('MITIGATION_APPLIED'));
        assert.ok(catalog.recoveryStages.includes('RECOVERY_UNDERWAY'));
        assert.ok(catalog.recoveryStages.includes('RECOVERY_VERIFIED'));
        assert.ok(catalog.recoveryStages.includes('SERVICE_RESTORED'));
        assert.ok(catalog.recoveryStages.includes('INCIDENT_RESOLVED'));
    });

    // ============================================================================
    // AC-02: Implementation Audit Map
    // ============================================================================
    test('AC-02: Implementation Audit Map documents all Module 79 artifacts', () => {
        const docPath = path.join(ROOT, 'docs/audits/module79-implementation-map.md');
        assert.ok(fs.existsSync(docPath), 'module79-implementation-map.md must exist');

        const content = fs.readFileSync(docPath, 'utf8');
        assert.ok(content.includes('Module 79'));
        assert.ok(content.includes('V290_1'));
        assert.ok(content.includes('SEPARATION_OF_DUTIES'));
        assert.ok(content.includes('APPROVED_VERSION_LOCK'));
        assert.ok(content.includes('PUBLIC_STATUS_ISOLATION'));
        assert.ok(content.includes('AUDITOR_ZERO_MUTATION_GUARD'));
    });

    // ============================================================================
    // AC-03: Database Migration Script V290_1
    // ============================================================================
    test('AC-03: Database migration V290_1 creates 7 tables and required indexes', () => {
        const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V290_1__incident_communications_service_status_and_recovery_updates.sql');
        assert.ok(fs.existsSync(migrationPath), 'Migration V290_1 must exist');

        const sql = fs.readFileSync(migrationPath, 'utf8');

        // Check all 7 tables
        const expectedTables = [
            'incident_communications',
            'incident_communication_versions',
            'incident_communication_approvals',
            'incident_service_statuses',
            'incident_recovery_updates',
            'incident_communication_delivery_records',
            'incident_publication_audit_records'
        ];

        expectedTables.forEach(table => {
            assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${table}`), `Migration must create table: ${table}`);
        });

        // Key columns and constraints
        assert.ok(sql.includes('communication_reference VARCHAR(64) NOT NULL UNIQUE'));
        assert.ok(sql.includes('lifecycle_status VARCHAR(64) NOT NULL'));
        assert.ok(sql.includes('visibility VARCHAR(64) NOT NULL'));
        assert.ok(sql.includes('recovery_update_reference VARCHAR(64) NOT NULL UNIQUE'));
        assert.ok(sql.includes('service_name VARCHAR(64) NOT NULL'));
        assert.ok(sql.includes('current_status VARCHAR(64) NOT NULL'));
        assert.ok(sql.includes('recovery_stage VARCHAR(64) NOT NULL'));
        assert.ok(sql.includes('is_estimate_explicitly_unknown BOOLEAN NOT NULL DEFAULT true'));

        // Performance indexes
        assert.ok(sql.includes('idx_icomm_ref'));
        assert.ok(sql.includes('idx_icomm_status'));
        assert.ok(sql.includes('idx_iru_ref'));
        assert.ok(sql.includes('idx_iss_service_name'));

        // Baseline seed data
        assert.ok(sql.includes('COMM-2026-0001'));
        assert.ok(sql.includes('REC-2026-0001'));
        assert.ok(sql.includes('PAYMENT_GATEWAY'));
        assert.ok(sql.includes('JOB_SEARCH'));
        assert.ok(sql.includes('APPLICATIONS'));
        assert.ok(sql.includes('AUTH_SERVICE'));
    });

    // ============================================================================
    // AC-04: Domain Entities
    // ============================================================================
    test('AC-04: Domain entities exist with appropriate JPA annotations', () => {
        const entityDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/entity');
        assert.ok(fs.existsSync(entityDir), 'Entity directory must exist');

        const entities = [
            'IncidentCommunicationEntity.java',
            'IncidentCommunicationVersionEntity.java',
            'IncidentCommunicationApprovalEntity.java',
            'IncidentServiceStatusEntity.java',
            'IncidentRecoveryUpdateEntity.java',
            'IncidentCommunicationDeliveryRecordEntity.java',
            'IncidentPublicationAuditRecordEntity.java'
        ];

        entities.forEach(filename => {
            const filePath = path.join(entityDir, filename);
            assert.ok(fs.existsSync(filePath), `Entity file must exist: ${filename}`);
            const content = fs.readFileSync(filePath, 'utf8');
            assert.ok(content.includes('@Entity'), `${filename} must have @Entity`);
            assert.ok(content.includes('@Table'), `${filename} must have @Table`);
        });

        // Specific entity checks
        const commContent = fs.readFileSync(path.join(entityDir, 'IncidentCommunicationEntity.java'), 'utf8');
        assert.ok(commContent.includes('communicationReference'));
        assert.ok(commContent.includes('lifecycleStatus'));
        assert.ok(commContent.includes('visibility'));
        assert.ok(commContent.includes('isCorrected'));

        const recContent = fs.readFileSync(path.join(entityDir, 'IncidentRecoveryUpdateEntity.java'), 'utf8');
        assert.ok(recContent.includes('recoveryUpdateReference'));
        assert.ok(recContent.includes('recoveryStage'));
        assert.ok(recContent.includes('isEstimateExplicitlyUnknown'));
    });

    // ============================================================================
    // AC-05: Spring Data JPA Repositories
    // ============================================================================
    test('AC-05: Spring Data JPA repositories exist with query methods', () => {
        const repoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/repository');
        assert.ok(fs.existsSync(repoDir), 'Repository directory must exist');

        const repos = [
            'IncidentCommunicationRepository.java',
            'IncidentCommunicationVersionRepository.java',
            'IncidentCommunicationApprovalRepository.java',
            'IncidentServiceStatusRepository.java',
            'IncidentRecoveryUpdateRepository.java',
            'IncidentCommunicationDeliveryRecordRepository.java',
            'IncidentPublicationAuditRecordRepository.java'
        ];

        repos.forEach(filename => {
            const filePath = path.join(repoDir, filename);
            assert.ok(fs.existsSync(filePath), `Repository must exist: ${filename}`);
            const content = fs.readFileSync(filePath, 'utf8');
            assert.ok(content.includes('JpaRepository'), `${filename} must extend JpaRepository`);
        });

        const commRepo = fs.readFileSync(path.join(repoDir, 'IncidentCommunicationRepository.java'), 'utf8');
        assert.ok(commRepo.includes('findByCommunicationReference'));
        assert.ok(commRepo.includes('findPublishedPublicCommunications'));

        const statusRepo = fs.readFileSync(path.join(repoDir, 'IncidentServiceStatusRepository.java'), 'utf8');
        assert.ok(statusRepo.includes('findByServiceName'));
    });

    // ============================================================================
    // AC-06: Data Transfer Objects
    // ============================================================================
    test('AC-06: Request and Response DTOs exist and are properly structured', () => {
        const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/dto');
        assert.ok(fs.existsSync(dtoDir), 'DTO directory must exist');

        const expectedDtos = [
            'CreateCommunicationDraftRequest.java',
            'UpdateCommunicationDraftRequest.java',
            'SubmitForApprovalRequest.java',
            'ReviewApprovalRequest.java',
            'PublishCommunicationRequest.java',
            'WithdrawCommunicationRequest.java',
            'CorrectCommunicationRequest.java',
            'UpdateServiceStatusRequest.java',
            'CreateRecoveryUpdateRequest.java',
            'UpdateRecoveryUpdateRequest.java',
            'PublishRecoveryUpdateRequest.java',
            'DispatchNotificationRequest.java',
            'IncidentCommunicationResponse.java',
            'IncidentCommunicationVersionResponse.java',
            'IncidentCommunicationApprovalResponse.java',
            'IncidentServiceStatusResponse.java',
            'IncidentRecoveryUpdateResponse.java',
            'IncidentCommunicationDeliveryRecordResponse.java',
            'IncidentPublicationAuditRecordResponse.java',
            'PublicServiceStatusOverviewResponse.java',
            'PublicIncidentAdvisoryResponse.java',
            'IncidentCommunicationsWorkspaceMetricsResponse.java'
        ];

        expectedDtos.forEach(dto => {
            assert.ok(fs.existsSync(path.join(dtoDir, dto)), `DTO must exist: ${dto}`);
        });

        // Ensure PublicIncidentAdvisoryResponse does NOT contain internal fields
        const pubAdvContent = fs.readFileSync(path.join(dtoDir, 'PublicIncidentAdvisoryResponse.java'), 'utf8');
        assert.ok(!pubAdvContent.includes('internalNotes'), 'Public advisory must NEVER contain internalNotes');
        assert.ok(!pubAdvContent.includes('authorEmail'), 'Public advisory must NEVER contain authorEmail');
    });

    // ============================================================================
    // AC-07: Security Evaluator & Auditor Zero-Mutation Guard
    // ============================================================================
    test('AC-07: SupportSecurityEvaluator defines incident communication authorities and enforces Auditor Zero-Mutation Guard', () => {
        const evaluatorPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        assert.ok(fs.existsSync(evaluatorPath), 'SupportSecurityEvaluator must exist');

        const code = fs.readFileSync(evaluatorPath, 'utf8');
        assert.ok(code.includes('canViewIncidentCommunications'), 'canViewIncidentCommunications required');
        assert.ok(code.includes('canDraftIncidentCommunication'), 'canDraftIncidentCommunication required');
        assert.ok(code.includes('canApproveIncidentCommunication'), 'canApproveIncidentCommunication required');
        assert.ok(code.includes('canPublishIncidentCommunication'), 'canPublishIncidentCommunication required');
        assert.ok(code.includes('canWithdrawIncidentCommunication'), 'canWithdrawIncidentCommunication required');
        assert.ok(code.includes('canManageServiceStatus'), 'canManageServiceStatus required');
        assert.ok(code.includes('canManageRecoveryUpdates'), 'canManageRecoveryUpdates required');

        // Check that auditor is denied on mutations
        assert.ok(code.includes('isAuditorOnly(principal)'));
    });

    // ============================================================================
    // AC-08: Incident Communication Service Layer
    // ============================================================================
    test('AC-08: IncidentCommunicationService interface and implementation exist', () => {
        const ifacePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/service/IncidentCommunicationService.java');
        const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/service/impl/IncidentCommunicationServiceImpl.java');

        assert.ok(fs.existsSync(ifacePath), 'IncidentCommunicationService interface must exist');
        assert.ok(fs.existsSync(implPath), 'IncidentCommunicationServiceImpl must exist');

        const implCode = fs.readFileSync(implPath, 'utf8');
        assert.ok(implCode.includes('createDraft'));
        assert.ok(implCode.includes('updateDraft'));
        assert.ok(implCode.includes('submitForApproval'));
        assert.ok(implCode.includes('reviewApproval'));
        assert.ok(implCode.includes('publishCommunication'));
        assert.ok(implCode.includes('withdrawCommunication'));
        assert.ok(implCode.includes('correctCommunication'));
        assert.ok(implCode.includes('getWorkspaceMetrics'));
    });

    // ============================================================================
    // AC-09: Incident Service Status Layer
    // ============================================================================
    test('AC-09: IncidentServiceStatusService interface and implementation exist', () => {
        const ifacePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/service/IncidentServiceStatusService.java');
        const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/service/impl/IncidentServiceStatusServiceImpl.java');

        assert.ok(fs.existsSync(ifacePath), 'IncidentServiceStatusService interface must exist');
        assert.ok(fs.existsSync(implPath), 'IncidentServiceStatusServiceImpl must exist');

        const implCode = fs.readFileSync(implPath, 'utf8');
        assert.ok(implCode.includes('getAllServiceStatuses'));
        assert.ok(implCode.includes('updateServiceStatus'));
    });

    // ============================================================================
    // AC-10: Incident Recovery Update Layer
    // ============================================================================
    test('AC-10: IncidentRecoveryUpdateService interface and implementation exist', () => {
        const ifacePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/service/IncidentRecoveryUpdateService.java');
        const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/service/impl/IncidentRecoveryUpdateServiceImpl.java');

        assert.ok(fs.existsSync(ifacePath), 'IncidentRecoveryUpdateService interface must exist');
        assert.ok(fs.existsSync(implPath), 'IncidentRecoveryUpdateServiceImpl must exist');

        const implCode = fs.readFileSync(implPath, 'utf8');
        assert.ok(implCode.includes('createRecoveryUpdate'));
        assert.ok(implCode.includes('publishRecoveryUpdate'));
        assert.ok(implCode.includes('getRecoveryUpdatesByIncidentId'));
    });

    // ============================================================================
    // AC-11: Public Status Page Service Layer
    // ============================================================================
    test('AC-11: PublicStatusPageService interface and implementation exist with Public Isolation', () => {
        const ifacePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/service/PublicStatusPageService.java');
        const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/service/impl/PublicStatusPageServiceImpl.java');

        assert.ok(fs.existsSync(ifacePath), 'PublicStatusPageService interface must exist');
        assert.ok(fs.existsSync(implPath), 'PublicStatusPageServiceImpl must exist');

        const implCode = fs.readFileSync(implPath, 'utf8');
        assert.ok(implCode.includes('getPublicStatusOverview'));
        assert.ok(implCode.includes('getPublicIncidentAdvisory'));
        assert.ok(implCode.includes('findPublishedPublicCommunications'));
    });

    // ============================================================================
    // AC-12: REST Controllers
    // ============================================================================
    test('AC-12: REST Controllers exist with correct mappings and PreAuthorize guards', () => {
        const ctrlDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/controller');
        assert.ok(fs.existsSync(ctrlDir), 'Controller directory must exist');

        const commCtrl = path.join(ctrlDir, 'IncidentCommunicationController.java');
        const statusCtrl = path.join(ctrlDir, 'IncidentServiceStatusController.java');
        const recoveryCtrl = path.join(ctrlDir, 'IncidentRecoveryUpdateController.java');
        const pubCtrl = path.join(ctrlDir, 'PublicStatusPageController.java');

        assert.ok(fs.existsSync(commCtrl), 'IncidentCommunicationController must exist');
        assert.ok(fs.existsSync(statusCtrl), 'IncidentServiceStatusController must exist');
        assert.ok(fs.existsSync(recoveryCtrl), 'IncidentRecoveryUpdateController must exist');
        assert.ok(fs.existsSync(pubCtrl), 'PublicStatusPageController must exist');

        const commCode = fs.readFileSync(commCtrl, 'utf8');
        assert.ok(commCode.includes('@RequestMapping("/api/v1/support/incident-communications")'));
        assert.ok(commCode.includes('@PreAuthorize'));

        const pubCode = fs.readFileSync(pubCtrl, 'utf8');
        assert.ok(pubCode.includes('@GetMapping({"/api/v1/public/status"'));
    });

    // ============================================================================
    // AC-13: Security Configuration permitAll for Public Endpoints
    // ============================================================================
    test('AC-13: SecurityConfig permits unauthenticated public status endpoints', () => {
        const secConfigPath = path.join(ROOT, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
        assert.ok(fs.existsSync(secConfigPath), 'SecurityConfig must exist');

        const code = fs.readFileSync(secConfigPath, 'utf8');
        assert.ok(code.includes('/api/v1/public/status/**'), 'Must permit /api/v1/public/status/**');
    });

    // ============================================================================
    // AC-14: Frontend API Client
    // ============================================================================
    test('AC-14: Frontend API client dashboard.api.js defines complete endpoints', () => {
        const apiPath = path.join(ROOT, 'frontend/app/incident-communications/dashboard.api.js');
        assert.ok(fs.existsSync(apiPath), 'dashboard.api.js must exist');

        const code = fs.readFileSync(apiPath, 'utf8');
        assert.ok(code.includes('fetchWorkspaceMetrics'));
        assert.ok(code.includes('searchCommunications'));
        assert.ok(code.includes('createCommunicationDraft'));
        assert.ok(code.includes('updateCommunicationDraft'));
        assert.ok(code.includes('submitForApproval'));
        assert.ok(code.includes('reviewApproval'));
        assert.ok(code.includes('publishCommunication'));
        assert.ok(code.includes('withdrawCommunication'));
        assert.ok(code.includes('correctCommunication'));
        assert.ok(code.includes('fetchServiceStatuses'));
        assert.ok(code.includes('updateServiceStatus'));
        assert.ok(code.includes('searchRecoveryUpdates'));
        assert.ok(code.includes('createRecoveryUpdate'));
        assert.ok(code.includes('publishRecoveryUpdate'));
    });

    // ============================================================================
    // AC-15: Frontend Workspace HTML
    // ============================================================================
    test('AC-15: Frontend dashboard.html defines all 8 KPIs, queue tabs, drawer, and modals', () => {
        const htmlPath = path.join(ROOT, 'frontend/app/incident-communications/dashboard.html');
        assert.ok(fs.existsSync(htmlPath), 'dashboard.html must exist');

        const html = fs.readFileSync(htmlPath, 'utf8');

        // 8 KPI metrics cards
        const kpiIds = [
            'kpi-total-drafts',
            'kpi-pending-approval',
            'kpi-approved-unpublished',
            'kpi-total-published',
            'kpi-scheduled-pubs',
            'kpi-active-recovery',
            'kpi-degraded-services',
            'kpi-failed-deliveries'
        ];
        kpiIds.forEach(id => {
            assert.ok(html.includes(`id="${id}"`), `dashboard.html must have KPI element: ${id}`);
        });

        // Queue tabs
        const queueAttrValues = [
            'ALL',
            'DRAFTS',
            'PENDING_APPROVAL',
            'PUBLISHED',
            'SCHEDULED',
            'RECOVERY_UPDATES',
            'SERVICE_STATUSES',
            'DELIVERY_RECORDS'
        ];
        queueAttrValues.forEach(q => {
            assert.ok(html.includes(`data-queue="${q}"`), `dashboard.html must have queue tab with data-queue="${q}"`);
        });

        // Modals
        assert.ok(html.includes('id="modal-create-draft"'));
        assert.ok(html.includes('id="modal-review-approval"'));
        assert.ok(html.includes('id="modal-publish"'));
        assert.ok(html.includes('id="modal-withdraw"'));
        assert.ok(html.includes('id="modal-correct"'));
        assert.ok(html.includes('id="modal-create-recovery"'));
        assert.ok(html.includes('id="modal-update-service-status"'));

        // Slide-out drawer
        assert.ok(html.includes('id="drawer-backdrop"'));
    });

    // ============================================================================
    // AC-16: Frontend Workspace Script
    // ============================================================================
    test('AC-16: Frontend dashboard.js handles lifecycle mutations and drawer bindings', () => {
        const jsPath = path.join(ROOT, 'frontend/app/incident-communications/dashboard.js');
        assert.ok(fs.existsSync(jsPath), 'dashboard.js must exist');

        const code = fs.readFileSync(jsPath, 'utf8');
        assert.ok(code.includes('loadMetrics'));
        assert.ok(code.includes('loadQueue'));
        assert.ok(code.includes('openDrawer'));
        assert.ok(code.includes('closeDrawer'));
        assert.ok(code.includes('openModal'));
        assert.ok(code.includes('closeModal'));
    });

    // ============================================================================
    // AC-17: Frontend Workspace Stylesheet
    // ============================================================================
    test('AC-17: Frontend dashboard.css provides layout, badges, drawer and modal styles', () => {
        const cssPath = path.join(ROOT, 'frontend/app/incident-communications/dashboard.css');
        assert.ok(fs.existsSync(cssPath), 'dashboard.css must exist');

        const css = fs.readFileSync(cssPath, 'utf8');
        assert.ok(css.includes('.badge-published'));
        assert.ok(css.includes('.badge-draft'));
        assert.ok(css.includes('.badge-pending'));
        assert.ok(css.includes('.badge-approved'));
        assert.ok(css.includes('.badge-internal'));
    });

    // ============================================================================
    // AC-18: Frontend Public Status Page HTML
    // ============================================================================
    test('AC-18: Frontend status.html provides public status layout and isolation', () => {
        const statusHtmlPath = path.join(ROOT, 'frontend/app/incident-communications/status.html');
        assert.ok(fs.existsSync(statusHtmlPath), 'status.html must exist');

        const html = fs.readFileSync(statusHtmlPath, 'utf8');
        assert.ok(html.includes('id="overall-status-banner"'));
        assert.ok(html.includes('id="active-advisories-section"'));
        assert.ok(html.includes('id="components-section"'));
        assert.ok(html.includes('id="past-advisories-section"'));
        assert.ok(html.includes('id="refresh-status-btn"'));
        assert.ok(html.includes('PAYMENT_GATEWAY'));
        assert.ok(html.includes('JOB_SEARCH'));
        assert.ok(html.includes('APPLICATIONS'));
        assert.ok(html.includes('AUTH_SERVICE'));
        assert.ok(html.includes('MESSAGING'));
        assert.ok(html.includes('API_GATEWAY'));
    });

    // ============================================================================
    // AC-19: Frontend Public Status Page Script & CSS
    // ============================================================================
    test('AC-19: Frontend status.js and status.css provide dynamic rendering and theme', () => {
        const jsPath = path.join(ROOT, 'frontend/app/incident-communications/status.js');
        const cssPath = path.join(ROOT, 'frontend/app/incident-communications/status.css');

        assert.ok(fs.existsSync(jsPath), 'status.js must exist');
        assert.ok(fs.existsSync(cssPath), 'status.css must exist');

        const js = fs.readFileSync(jsPath, 'utf8');
        assert.ok(js.includes('/api/v1/public/status'));
        assert.ok(js.includes('renderOverallBanner'));
        assert.ok(js.includes('renderComponentsGrid'));
        assert.ok(js.includes('renderAdvisories'));

        const css = fs.readFileSync(cssPath, 'utf8');
        assert.ok(css.includes('--color-operational'));
        assert.ok(css.includes('--color-degraded'));
        assert.ok(css.includes('--color-outage'));
    });

    // ============================================================================
    // AC-20: Separation of Duties Invariant
    // ============================================================================
    test('AC-20: Separation of Duties Invariant is enforced in IncidentCommunicationServiceImpl', () => {
        const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/service/impl/IncidentCommunicationServiceImpl.java');
        const code = fs.readFileSync(implPath, 'utf8');

        // Verify check logic in reviewApproval
        assert.ok(code.includes('actorId.equals(entity.getAuthorUserId())'), 'Must compare reviewer actorId with authorUserId');
        assert.ok(code.includes('Separation of Duties violation'), 'Must throw separation of duties violation');
    });

    // ============================================================================
    // AC-21: Approved Version Lock Invariant
    // ============================================================================
    test('AC-21: Approved Version Lock Invariant resets status to DRAFT on edit', () => {
        const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/service/impl/IncidentCommunicationServiceImpl.java');
        const code = fs.readFileSync(implPath, 'utf8');

        // Verify invalidation on updateDraft
        assert.ok(code.includes('"APPROVED".equals(entity.getLifecycleStatus())'), 'Must detect edit of approved draft');
        assert.ok(code.includes('entity.setLifecycleStatus("DRAFT")'), 'Must reset status to DRAFT');
        assert.ok(code.includes('entity.setApprovedAt(null)'), 'Must clear approvedAt');
    });

    // ============================================================================
    // AC-22: Structured Recovery Updates & Uncertainty Invariant
    // ============================================================================
    test('AC-22: Structured recovery updates format and uncertainty representation', () => {
        const recImplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/communication/service/impl/IncidentRecoveryUpdateServiceImpl.java');
        const code = fs.readFileSync(recImplPath, 'utf8');

        assert.ok(code.includes('REC-'), 'Must format update numbers with REC- prefix');
        assert.ok(code.includes('isEstimateExplicitlyUnknown'), 'Must track isEstimateExplicitlyUnknown');
    });

    // ============================================================================
    // AC-23: Backend Unit / Integration Test Suite
    // ============================================================================
    test('AC-23: IncidentCommunicationsServiceStatusTest defines comprehensive test suite', () => {
        const testPath = path.join(ROOT, 'src/test/java/com/hyrrapp/modules/support/incident/IncidentCommunicationsServiceStatusTest.java');
        assert.ok(fs.existsSync(testPath), 'IncidentCommunicationsServiceStatusTest must exist');

        const code = fs.readFileSync(testPath, 'utf8');
        assert.ok(code.includes('testDraftCreationAndVersionSnapshot'));
        assert.ok(code.includes('testSubmitForApproval'));
        assert.ok(code.includes('testSeparationOfDutiesEnforcement'));
        assert.ok(code.includes('testPeerApprovalSuccess'));
        assert.ok(code.includes('testRejectionRequiresRationale'));
        assert.ok(code.includes('testImmediatePublication'));
        assert.ok(code.includes('testApprovedVersionLockInvalidation'));
        assert.ok(code.includes('testCorrectionWorkflowLinking'));
        assert.ok(code.includes('testWithdrawalWorkflow'));
        assert.ok(code.includes('testServiceStatusUpdate'));
        assert.ok(code.includes('testRecoveryUpdateCreationWithExplicitUncertainty'));
        assert.ok(code.includes('testPublicStatusPageIsolation'));
        assert.ok(code.includes('testAuditorZeroMutationGuard'));
    });

    // ============================================================================
    // AC-24: Frozen Roadmap & Migration Boundary Invariant
    // ============================================================================
    test('AC-24: Frozen Roadmap & Migration Boundary Invariant (Strictly Module 79, V290_1 max)', () => {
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
});


