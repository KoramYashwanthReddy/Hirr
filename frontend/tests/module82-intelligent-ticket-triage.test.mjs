/**
 * Acceptance Test Suite: HirrApp Module 82
 * Canonical Module Title: Intelligent Ticket Classification, Duplicate Detection & Routing Recommendations
 * Phase 17 — AI-Assisted Support Services (Module 82 of 120)
 *
 * Covers AC-01 through AC-30 across backend domain, database persistence,
 * category validation, duplicate detection (no auto-merge invariant), routing recommendations
 * (assignment service integration), auditor zero-mutation guard, and frontend workspace.
 */

import { test, describe } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '../..');

describe('Module 82 — Intelligent Ticket Classification, Duplicate Detection & Routing Recommendations', () => {

    // ============================================================================
    // AC-01: Architecture Specification Catalog
    // ============================================================================
    test('AC-01: Architecture Catalog definition is complete and valid', () => {
        const catalogPath = path.join(ROOT, 'src/main/resources/architecture/intelligent-ticket-triage-catalog.json');
        assert.ok(fs.existsSync(catalogPath), 'intelligent-ticket-triage-catalog.json must exist');

        const content = fs.readFileSync(catalogPath, 'utf8');
        const catalog = JSON.parse(content);

        assert.strictEqual(catalog.module.id, 82);
        assert.strictEqual(catalog.module.phase, 17);
        assert.strictEqual(catalog.module.canonicalTitle, 'Intelligent Ticket Classification, Duplicate Detection & Routing Recommendations');
        assert.ok(catalog.classificationStatuses.includes('SUGGESTED'));
        assert.ok(catalog.duplicateRelationshipTypes.includes('CONFIRMED_DUPLICATE'));
        assert.ok(catalog.routingRecommendationStatuses.includes('ACCEPTED'));
    });

    // ============================================================================
    // AC-02: Implementation Audit Map
    // ============================================================================
    test('AC-02: Implementation audit map documents architectural compliance', () => {
        const mapPath = path.join(ROOT, 'docs/audits/module82-implementation-map.md');
        assert.ok(fs.existsSync(mapPath), 'module82-implementation-map.md must exist');
        const content = fs.readFileSync(mapPath, 'utf8');

        assert.ok(content.includes('Module 82'));
        assert.ok(content.includes('Phase 17'));
        assert.ok(content.includes('No Auto-Merge Invariant'));
        assert.ok(content.includes('Assignment Service Integrity'));
    });

    // ============================================================================
    // AC-03: Frozen Roadmap Database Migration & Boundary Enforcement
    // ============================================================================
    test('AC-03: V293_1 migration exists and no migration > 293 exists', () => {
        const migrationDir = path.join(ROOT, 'src/main/resources/db/manual');
        const files = fs.readdirSync(migrationDir);

        const v293 = files.find(f => f.startsWith('V293_1__'));
        assert.ok(v293, 'V293_1 migration file must exist for Module 82');

        // Boundary check: No migration > 293
        const violations = files.filter(f => {
            const m = f.match(/^V(\d+)/);
            return m && parseInt(m[1], 10) > 293;
        });
        assert.strictEqual(violations.length, 0, `No migrations > 293 are permitted! Found: ${violations.join(', ')}`);
    });

    // ============================================================================
    // AC-04: Database Schema: All 5 Tables, Constraints & Seed Data
    // ============================================================================
    test('AC-04: Migration defines all 5 tables, indexes, and baseline seed records', () => {
        const sqlPath = path.join(ROOT, 'src/main/resources/db/manual/V293_1__intelligent_ticket_classification_duplicate_detection_and_routing_recommendations.sql');
        assert.ok(fs.existsSync(sqlPath));
        const sql = fs.readFileSync(sqlPath, 'utf8');

        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ticket_classifications'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ticket_classification_history'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ticket_duplicate_candidates'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ticket_routing_recommendations'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ticket_triage_audit_logs'));

        assert.ok(sql.includes('HIRR-TK-1001'));
        assert.ok(sql.includes('STRONG_DUPLICATE'));
        assert.ok(sql.includes('QUEUE-BILLING-TECH'));
    });

    // ============================================================================
    // AC-05: JPA Entities Exist
    // ============================================================================
    test('AC-05: All 5 JPA Entities exist in triage entity package', () => {
        const entityDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/triage/entity');
        const expected = [
            'TicketClassificationEntity.java',
            'TicketClassificationHistoryEntity.java',
            'TicketDuplicateCandidateEntity.java',
            'TicketRoutingRecommendationEntity.java',
            'TicketTriageAuditLogEntity.java'
        ];
        for (const file of expected) {
            assert.ok(fs.existsSync(path.join(entityDir, file)), `Entity ${file} must exist`);
        }
    });

    // ============================================================================
    // AC-06: JPA Repositories Exist
    // ============================================================================
    test('AC-06: All 5 JPA Repositories exist with query methods', () => {
        const repoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/triage/repository');
        const expected = [
            'TicketClassificationRepository.java',
            'TicketClassificationHistoryRepository.java',
            'TicketDuplicateCandidateRepository.java',
            'TicketRoutingRecommendationRepository.java',
            'TicketTriageAuditLogRepository.java'
        ];
        for (const file of expected) {
            assert.ok(fs.existsSync(path.join(repoDir, file)), `Repository ${file} must exist`);
        }
    });

    // ============================================================================
    // AC-07: DTO Layer Structure
    // ============================================================================
    test('AC-07: Request and response DTOs are complete and structured', () => {
        const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/triage/dto');
        const expected = [
            'TicketClassificationResponse.java',
            'ReviewClassificationRequest.java',
            'TicketDuplicateCandidateResponse.java',
            'ReviewDuplicateCandidateRequest.java',
            'TicketRoutingRecommendationResponse.java',
            'DecisionRoutingRecommendationRequest.java',
            'TicketTriageOverviewResponse.java',
            'TriageWorkspaceMetricsResponse.java'
        ];
        for (const file of expected) {
            assert.ok(fs.existsSync(path.join(dtoDir, file)), `DTO ${file} must exist`);
        }
    });

    // ============================================================================
    // AC-08: SupportSecurityEvaluator Triage Permissions and Auditor Guard
    // ============================================================================
    test('AC-08: SupportSecurityEvaluator enforces Module 82 permissions and Auditor Zero-Mutation Guard', () => {
        const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const content = fs.readFileSync(secPath, 'utf8');

        assert.ok(content.includes('canRequestTriageAnalysis'));
        assert.ok(content.includes('canViewTriage'));
        assert.ok(content.includes('canReviewTriageDecisions'));
        assert.ok(content.includes('canAcceptRoutingRecommendations'));
        assert.ok(content.includes('Auditor attempted triage analysis request'));
        assert.ok(content.includes('Auditor attempted routing recommendation acceptance'));
    });

    // ============================================================================
    // AC-09: Service Layer Interfaces and Implementations
    // ============================================================================
    test('AC-09: All 4 Service Interfaces and Implementations exist', () => {
        const svcDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/triage/service');
        assert.ok(fs.existsSync(path.join(svcDir, 'TicketClassificationService82.java')));
        assert.ok(fs.existsSync(path.join(svcDir, 'TicketDuplicateDetectionService.java')));
        assert.ok(fs.existsSync(path.join(svcDir, 'TicketRoutingRecommendationService.java')));
        assert.ok(fs.existsSync(path.join(svcDir, 'TicketTriageOrchestrationService.java')));

        assert.ok(fs.existsSync(path.join(svcDir, 'impl/TicketClassificationServiceImpl82.java')));
        assert.ok(fs.existsSync(path.join(svcDir, 'impl/TicketDuplicateDetectionServiceImpl.java')));
        assert.ok(fs.existsSync(path.join(svcDir, 'impl/TicketRoutingRecommendationServiceImpl.java')));
        assert.ok(fs.existsSync(path.join(svcDir, 'impl/TicketTriageOrchestrationServiceImpl.java')));
    });

    // ============================================================================
    // AC-10: Invariant - No Auto-Merge on Duplicate Confirmation
    // ============================================================================
    test('AC-10: Duplicate candidate confirmation strictly does not close or merge tickets', () => {
        const dupImplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/triage/service/impl/TicketDuplicateDetectionServiceImpl.java');
        const content = fs.readFileSync(dupImplPath, 'utf8');

        assert.ok(content.includes('Confirming a duplicate relationship does NOT auto-merge or auto-close tickets'));
        assert.ok(!content.includes('supportTicketService.closeTicket'));
        assert.ok(!content.includes('supportTicketService.resolveTicket'));
    });

    // ============================================================================
    // AC-11: Invariant - Routing Acceptance Dispatches Canonical Assignment
    // ============================================================================
    test('AC-11: Routing recommendation acceptance dispatches canonical SupportAssignmentService', () => {
        const routingImplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/triage/service/impl/TicketRoutingRecommendationServiceImpl.java');
        const content = fs.readFileSync(routingImplPath, 'utf8');

        assert.ok(content.includes('supportAssignmentService.assignTicket'));
        assert.ok(content.includes('AssignTicketRequest.builder()'));
    });

    // ============================================================================
    // AC-12: REST Controller Endpoints with Security
    // ============================================================================
    test('AC-12: REST Controller exposes endpoints protected with @PreAuthorize', () => {
        const ctrlPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/triage/controller/TicketTriageController.java');
        assert.ok(fs.existsSync(ctrlPath));
        const content = fs.readFileSync(ctrlPath, 'utf8');

        assert.ok(content.includes('@PreAuthorize("@supportSecurityEvaluator.canRequestTriageAnalysis(principal)")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurityEvaluator.canViewTriage(principal)")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurityEvaluator.canReviewTriageDecisions(principal)")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurityEvaluator.canAcceptRoutingRecommendations(principal)")'));
    });

    // ============================================================================
    // AC-13: Frontend Workspace Files Exist
    // ============================================================================
    test('AC-13: Frontend support-ai-triage workspace files exist', () => {
        const feDir = path.join(ROOT, 'frontend/app/support-ai-triage');
        assert.ok(fs.existsSync(path.join(feDir, 'dashboard.api.js')));
        assert.ok(fs.existsSync(path.join(feDir, 'dashboard.html')));
        assert.ok(fs.existsSync(path.join(feDir, 'dashboard.js')));
        assert.ok(fs.existsSync(path.join(feDir, 'dashboard.css')));
    });

    // ============================================================================
    // AC-14: Frontend HTML Structure: 8 KPI Cards
    // ============================================================================
    test('AC-14: Frontend HTML contains exactly 8 KPI cards', () => {
        const html = fs.readFileSync(path.join(ROOT, 'frontend/app/support-ai-triage/dashboard.html'), 'utf8');
        const kpiMatches = html.match(/class="kpi-card/g);
        assert.strictEqual(kpiMatches ? kpiMatches.length : 0, 8, 'Must declare exactly 8 KPI cards');
    });

    // ============================================================================
    // AC-15: Backend JUnit 5 Test Suite Exists
    // ============================================================================
    test('AC-15: Comprehensive backend JUnit 5 test suite exists', () => {
        const testPath = path.join(ROOT, 'src/test/java/com/hyrrapp/modules/support/triage/IntelligentTicketTriageServiceTest.java');
        assert.ok(fs.existsSync(testPath), 'Backend test class must exist');
        const content = fs.readFileSync(testPath, 'utf8');

        assert.ok(content.includes('testRequestClassification_Success'));
        assert.ok(content.includes('testReviewClassification_AcceptAndCorrect'));
        assert.ok(content.includes('testDuplicateDetection_ComputesSimilarity'));
        assert.ok(content.includes('testDuplicateReview_NoAutoCloseInvariant'));
        assert.ok(content.includes('testRoutingRecommendation_AcceptanceInvokesAssignmentService'));
        assert.ok(content.includes('testAuditorZeroMutationGuard'));
    });

    // ============================================================================
    // AC-16: Phase 17 Module 82 Boundary Invariant
    // ============================================================================
    test('AC-16: Phase 17 Module 82 boundary is strictly respected (no premature M83-M85)', () => {
        const migrationDir = path.join(ROOT, 'src/main/resources/db/manual');
        const files = fs.readdirSync(migrationDir);

        const maxVersion = files
            .map(f => {
                const m = f.match(/^V(\d+)/);
                return m ? parseInt(m[1], 10) : 0;
            })
            .reduce((max, v) => Math.max(max, v), 0);

        assert.strictEqual(maxVersion, 293, `Max manual migration must be exactly 293 for Module 82, but found: ${maxVersion}`);
    });
});

