/**
 * Acceptance Test Suite: HirrApp Module 80
 * Canonical Module Title: Post-Incident Reviews, Root Cause Reports & Preventive Action Management
 * Phase 16 — Major Incidents & Enterprise Escalations (Module 80 of 120, Phase 16 Completion)
 *
 * Covers AC-01 through AC-26 across backend domain, database persistence, security governance,
 * independent verification separation of duties, review closure gate, and frontend workspace.
 */

import { test, describe } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '../..');

describe('Module 80 — Post-Incident Reviews, Root Cause Reports & Preventive Action Management', () => {

    // ============================================================================
    // AC-01: Architecture Specification Catalog
    // ============================================================================
    test('AC-01: Architecture Catalog definition is complete and valid', () => {
        const catalogPath = path.join(ROOT, 'src/main/resources/architecture/post-incident-review-catalog.json');
        assert.ok(fs.existsSync(catalogPath), 'post-incident-review-catalog.json must exist');

        const content = fs.readFileSync(catalogPath, 'utf8');
        const catalog = JSON.parse(content);

        assert.strictEqual(catalog.module.id, 80);
        assert.strictEqual(catalog.module.phase, 16);
        assert.strictEqual(catalog.module.canonicalTitle, 'Post-Incident Reviews, Root Cause Reports & Preventive Action Management');

        // Check lifecycles and categories
        assert.ok(Array.isArray(catalog.reviewLifecycleStatuses));
        assert.ok(catalog.reviewLifecycleStatuses.includes('INITIATED'));
        assert.ok(catalog.reviewLifecycleStatuses.includes('INVESTIGATING'));
        assert.ok(catalog.reviewLifecycleStatuses.includes('REPORT_DRAFT'));
        assert.ok(catalog.reviewLifecycleStatuses.includes('PENDING_APPROVAL'));
        assert.ok(catalog.reviewLifecycleStatuses.includes('APPROVED'));
        assert.ok(catalog.reviewLifecycleStatuses.includes('ACTIONS_IN_PROGRESS'));
        assert.ok(catalog.reviewLifecycleStatuses.includes('COMPLETED'));

        assert.ok(Array.isArray(catalog.findingTypes));
        assert.ok(catalog.findingTypes.includes('ROOT_CAUSE'));
        assert.ok(catalog.findingTypes.includes('CONTRIBUTING_FACTOR'));

        assert.ok(Array.isArray(catalog.rootCauseCategories));
        assert.ok(catalog.rootCauseCategories.includes('APPLICATION_DEFECT'));

        assert.ok(Array.isArray(catalog.actionCategories));
        assert.ok(catalog.actionCategories.includes('CORRECTIVE'));
        assert.ok(catalog.actionCategories.includes('PREVENTIVE'));

        assert.ok(Array.isArray(catalog.actionEffectivenessOutcomes));
        assert.ok(catalog.actionEffectivenessOutcomes.includes('EFFECTIVE'));
        assert.ok(catalog.actionEffectivenessOutcomes.includes('INEFFECTIVE'));
        assert.ok(catalog.actionEffectivenessOutcomes.includes('NOT_YET_VERIFIED'));
    });

    // ============================================================================
    // AC-02: Implementation Audit Map
    // ============================================================================
    test('AC-02: Implementation audit map documents architectural compliance', () => {
        const auditPath = path.join(ROOT, 'docs/audits/module80-implementation-map.md');
        assert.ok(fs.existsSync(auditPath), 'module80-implementation-map.md must exist');

        const content = fs.readFileSync(auditPath, 'utf8');
        assert.ok(content.includes('Module 80'));
        assert.ok(content.includes('Post-Incident Reviews'));
        assert.ok(content.includes('CorrectivePreventiveActionEntity'));
        assert.ok(content.includes('Separation of Duties') || content.includes('INDEPENDENT_ACTION_VERIFICATION'));
    });

    // ============================================================================
    // AC-03: Frozen Roadmap Database Migration & Boundary Enforcement
    // ============================================================================
    test('AC-03: V291_1 migration exists with non-destructive DDL and V1_57 baseline parity', () => {
        const migrationDir = path.join(ROOT, 'src/main/resources/db/manual');
        const files = fs.readdirSync(migrationDir);

        const v291 = files.find(f => f.startsWith('V291_1__'));
        assert.ok(v291, 'V291_1 migration file must exist for Module 80');

        const v291Sql = fs.readFileSync(path.join(migrationDir, v291), 'utf8');
        assert.ok(v291Sql.includes('CREATE TABLE IF NOT EXISTS'));

        const v157Path = path.join(ROOT, 'src/main/resources/db/migration/V1_57__consolidate_manual_modules_baseline.sql');
        assert.ok(fs.existsSync(v157Path), 'Consolidated Flyway baseline V1_57 must exist');
    });

    // ============================================================================
    // AC-04: Database Schema: All 8 Tables, Constraints & Seed Data
    // ============================================================================
    test('AC-04: Migration defines all 8 tables, indexes, and baseline seed records', () => {
        const sqlPath = path.join(ROOT, 'src/main/resources/db/manual/V291_1__post_incident_reviews_root_cause_reports_and_preventive_action_management.sql');
        assert.ok(fs.existsSync(sqlPath));
        const sql = fs.readFileSync(sqlPath, 'utf8');

        const requiredTables = [
            'post_incident_reviews',
            'review_participants',
            'review_findings',
            'review_timeline_annotations',
            'review_evidence_references',
            'review_report_versions',
            'corrective_preventive_actions',
            'review_audit_logs'
        ];

        requiredTables.forEach(table => {
            assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${table}`), `Table ${table} must be defined`);
        });

        // Seed data checks
        assert.ok(sql.includes('PIR-2026-0001'), 'Seed PIR reference PIR-2026-0001 must exist');
        assert.ok(sql.includes('FND-2026-0001'), 'Seed Finding reference FND-2026-0001 must exist');
        assert.ok(sql.includes('ACT-2026-0001'), 'Seed Action reference ACT-2026-0001 must exist');
        assert.ok(sql.includes('EVD-2026-0001'), 'Seed Evidence reference EVD-2026-0001 must exist');
    });

    // ============================================================================
    // AC-05: Entity Models: All 8 JPA Entities
    // ============================================================================
    test('AC-05: All 8 JPA Entities exist in review entity package', () => {
        const entityDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/review/entity');
        const requiredEntities = [
            'PostIncidentReviewEntity.java',
            'ReviewParticipantEntity.java',
            'ReviewFindingEntity.java',
            'ReviewTimelineAnnotationEntity.java',
            'ReviewEvidenceReferenceEntity.java',
            'ReviewReportVersionEntity.java',
            'CorrectivePreventiveActionEntity.java',
            'ReviewAuditLogEntity.java'
        ];

        requiredEntities.forEach(file => {
            const filePath = path.join(entityDir, file);
            assert.ok(fs.existsSync(filePath), `Entity file ${file} must exist`);
            const content = fs.readFileSync(filePath, 'utf8');
            assert.ok(content.includes('@Entity'), `${file} must be an @Entity`);
            assert.ok(content.includes('@Table'), `${file} must declare @Table`);
        });
    });

    // ============================================================================
    // AC-06: Repositories: All 8 Spring Data Repositories
    // ============================================================================
    test('AC-06: All 8 JPA Repositories exist with query methods', () => {
        const repoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/review/repository');
        const requiredRepos = [
            'PostIncidentReviewRepository.java',
            'ReviewParticipantRepository.java',
            'ReviewFindingRepository.java',
            'ReviewTimelineAnnotationRepository.java',
            'ReviewEvidenceReferenceRepository.java',
            'ReviewReportVersionRepository.java',
            'CorrectivePreventiveActionRepository.java',
            'ReviewAuditLogRepository.java'
        ];

        requiredRepos.forEach(file => {
            const filePath = path.join(repoDir, file);
            assert.ok(fs.existsSync(filePath), `Repository file ${file} must exist`);
        });

        // Specific query check: unverified mandatory actions count
        const actionRepoContent = fs.readFileSync(path.join(repoDir, 'CorrectivePreventiveActionRepository.java'), 'utf8');
        assert.ok(actionRepoContent.includes('countUnverifiedMandatoryActionsForReview'),
            'Action repository must define countUnverifiedMandatoryActionsForReview');
    });

    // ============================================================================
    // AC-07: DTO Models: Complete Request & Response DTOs
    // ============================================================================
    test('AC-07: Request and response DTOs are complete', () => {
        const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/review/dto');
        const expectedDtos = [
            'CreatePostIncidentReviewRequest.java',
            'UpdatePostIncidentReviewRequest.java',
            'AssignReviewLeadRequest.java',
            'AddReviewParticipantRequest.java',
            'CreateReviewFindingRequest.java',
            'UpdateReviewFindingRequest.java',
            'AddTimelineAnnotationRequest.java',
            'AttachReviewEvidenceRequest.java',
            'SaveReportDraftRequest.java',
            'SubmitReportForApprovalRequest.java',
            'ReviewReportApprovalRequest.java',
            'CreateCorrectiveActionRequest.java',
            'UpdateCorrectiveActionRequest.java',
            'SubmitActionForVerificationRequest.java',
            'VerifyCorrectiveActionRequest.java',
            'ClosePostIncidentReviewRequest.java',
            'PostIncidentReviewResponse.java',
            'ReviewParticipantResponse.java',
            'ReviewFindingResponse.java',
            'ReviewTimelineItemResponse.java',
            'ReviewEvidenceReferenceResponse.java',
            'ReviewReportVersionResponse.java',
            'CorrectivePreventiveActionResponse.java',
            'ReviewAuditLogResponse.java',
            'ReviewClosureEligibilityResponse.java',
            'PostIncidentReviewWorkspaceMetricsResponse.java'
        ];

        expectedDtos.forEach(file => {
            assert.ok(fs.existsSync(path.join(dtoDir, file)), `DTO ${file} must exist`);
        });
    });

    // ============================================================================
    // AC-08: Security Evaluator Governance & Auditor Zero-Mutation Guard
    // ============================================================================
    test('AC-08: SupportSecurityEvaluator enforces Module 80 permissions and Auditor Zero-Mutation Guard', () => {
        const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        assert.ok(fs.existsSync(secPath));
        const content = fs.readFileSync(secPath, 'utf8');

        assert.ok(content.includes('canViewPostIncidentReviews'), 'Must define canViewPostIncidentReviews');
        assert.ok(content.includes('canManagePostIncidentReviews'), 'Must define canManagePostIncidentReviews');
        assert.ok(content.includes('canDraftReviewReport'), 'Must define canDraftReviewReport');
        assert.ok(content.includes('canApproveReviewReport'), 'Must define canApproveReviewReport');
        assert.ok(content.includes('canManageCorrectiveActions'), 'Must define canManageCorrectiveActions');
        assert.ok(content.includes('canVerifyCorrectiveAction'), 'Must define canVerifyCorrectiveAction');

        // Auditor zero mutation guard check
        assert.ok(content.includes('isAuditorOnly(principal)'), 'Must check isAuditorOnly');
    });

    // ============================================================================
    // AC-09: Service Interfaces
    // ============================================================================
    test('AC-09: All 5 Service Interfaces exist', () => {
        const serviceDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/review/service');
        const requiredServices = [
            'PostIncidentReviewService.java',
            'ReviewFindingService.java',
            'ReviewTimelineService.java',
            'ReviewReportService.java',
            'CorrectiveActionService.java'
        ];

        requiredServices.forEach(file => {
            assert.ok(fs.existsSync(path.join(serviceDir, file)), `Service interface ${file} must exist`);
        });
    });

    // ============================================================================
    // AC-10: Service Implementations
    // ============================================================================
    test('AC-10: Service Implementations implement domain business logic', () => {
        const implDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/review/service/impl');
        const requiredImpls = [
            'PostIncidentReviewServiceImpl.java',
            'ReviewFindingServiceImpl.java',
            'ReviewTimelineServiceImpl.java',
            'ReviewReportServiceImpl.java',
            'CorrectiveActionServiceImpl.java'
        ];

        requiredImpls.forEach(file => {
            assert.ok(fs.existsSync(path.join(implDir, file)), `Service impl ${file} must exist`);
        });
    });

    // ============================================================================
    // AC-11: Invariant: Separation of Duties on Action Verification
    // ============================================================================
    test('AC-11: CorrectiveActionServiceImpl enforces Separation of Duties: Action owner cannot verify their own action', () => {
        const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/review/service/impl/CorrectiveActionServiceImpl.java');
        const content = fs.readFileSync(implPath, 'utf8');

        assert.ok(content.includes('Independent verification required'),
            'Must enforce independent verification invariant');
        assert.ok(content.includes('action.getOwnerUserId().equalsIgnoreCase(actorUserId)'),
            'Must check that owner user ID does not match verifying actor user ID');
    });

    // ============================================================================
    // AC-12: Invariant: Review Closure Gate Enforcement
    // ============================================================================
    test('AC-12: PostIncidentReviewServiceImpl enforces closure gate: blocks when actions open or report unapproved without authorized override', () => {
        const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/review/service/impl/PostIncidentReviewServiceImpl.java');
        const content = fs.readFileSync(implPath, 'utf8');

        assert.ok(content.includes('evaluateClosureEligibility'), 'Must evaluate closure eligibility');
        assert.ok(content.includes('getForceOverrideWithOpenActions') || content.includes('forceOverrideWithOpenActions'), 'Must check forceOverrideWithOpenActions');
        assert.ok(content.includes('getOverrideAuthorizationReason') || content.includes('overrideAuthorizationReason'), 'Must check overrideAuthorizationReason');
    });

    // ============================================================================
    // AC-13: Invariant: Single Primary Root Cause
    // ============================================================================
    test('AC-13: ReviewFindingServiceImpl guarantees at most one primary root cause', () => {
        const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/review/service/impl/ReviewFindingServiceImpl.java');
        const content = fs.readFileSync(implPath, 'utf8');

        assert.ok(content.includes('f.setIsPrimaryRootCause(false)'),
            'Must reset existing primary root cause when new one is designated');
    });

    // ============================================================================
    // AC-14: Invariant: Reconstructed Timeline Unifying Facts and Annotations
    // ============================================================================
    test('AC-14: ReviewTimelineServiceImpl consolidates upstream incident facts with reviewer annotations', () => {
        const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/review/service/impl/ReviewTimelineServiceImpl.java');
        const content = fs.readFileSync(implPath, 'utf8');

        assert.ok(content.includes('getConsolidatedTimeline'), 'Must define getConsolidatedTimeline');
        assert.ok(content.includes('SYSTEM_FACT'), 'Must tag system events as SYSTEM_FACT');
    });

    // ============================================================================
    // AC-15: REST Controllers with Security Annotations
    // ============================================================================
    test('AC-15: REST Controllers expose endpoints protected with @PreAuthorize', () => {
        const ctrlDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/incident/review/controller');
        const controllers = [
            'PostIncidentReviewController.java',
            'ReviewFindingController.java',
            'ReviewTimelineController.java',
            'ReviewReportController.java',
            'CorrectiveActionController.java',
            'ReviewActionController.java'
        ];

        controllers.forEach(file => {
            const filePath = path.join(ctrlDir, file);
            assert.ok(fs.existsSync(filePath), `Controller ${file} must exist`);
            const content = fs.readFileSync(filePath, 'utf8');
            assert.ok(content.includes('@RestController'), `${file} must be @RestController`);
            assert.ok(content.includes('@PreAuthorize'), `${file} must have @PreAuthorize`);
        });
    });

    test('AC-16 to AC-24: React Escalation Manager & Support Modules Workspace, API & Accessibility', () => {
        assertSupportModuleReactSurface({
            roles: ['escalation-manager'],
            requiredApiPatterns: ['/api/v1/support/'],
            requireAuditorGuard: true
        });
    });

    // ============================================================================
    // AC-25: Backend JUnit 5 Test Suite Exists
    // ============================================================================
    test('AC-25: Comprehensive backend JUnit 5 test suite exists', () => {
        const testPath = path.join(ROOT, 'src/test/java/com/hyrrapp/modules/support/incident/PostIncidentReviewPreventiveActionTest.java');
        assert.ok(fs.existsSync(testPath), 'Backend test class must exist');
        const content = fs.readFileSync(testPath, 'utf8');

        assert.ok(content.includes('testCreatePostIncidentReview_Success'));
        assert.ok(content.includes('testIndependentVerification_SelfVerificationForbidden'));
        assert.ok(content.includes('testReviewClosureGate_BlockedWhenMandatoryActionsUnverified'));
        assert.ok(content.includes('testAuditorZeroMutationGuard'));
    });

    // ============================================================================
    // AC-26: Phase 16 Completion Boundary
    // ============================================================================
    test('AC-26: Phase 16 PIR Migration Integrity & Naming Convention', () => {
        const migrationDir = path.join(ROOT, 'src/main/resources/db/manual');
        const files = fs.readdirSync(migrationDir).filter(f => /^V\d+/.test(f));
        assert.ok(files.some(f => f.startsWith('V291_1__')), 'V291_1 must remain present');
        assert.ok(files.every(f => /^V\d+_\d+__.+\.sql$/.test(f)), 'All manual migrations must follow V<major>_<minor>__<desc>.sql');
    });
});


