import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

describe('Module 88: Support Quality Service, Agent Scorecards & Resolution Accuracy Reviews', () => {

    test('AC-01: Architecture metadata catalog exists and defines Module 88 specifications', () => {
        const catalogPath = path.join(rootDir, 'src/main/resources/architecture/support-quality-service-catalog.json');
        assert.ok(fs.existsSync(catalogPath), 'support-quality-service-catalog.json must exist');
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

        assert.strictEqual(catalog.module.id, 88);
        assert.strictEqual(catalog.module.phase, 18);
        assert.strictEqual(catalog.module.phaseName, 'Customer Success & Quality Assurance');
        assert.strictEqual(catalog.module.name, 'Support Quality Service, Agent Scorecards & Resolution Accuracy Reviews');
        assert.ok(catalog.capabilities.qualityEvaluationForms.enabled);
        assert.ok(catalog.capabilities.reviewLifecycle.enabled);
        assert.ok(catalog.capabilities.deterministicScoringEngine.enabled);
        assert.ok(catalog.capabilities.resolutionAccuracy.enabled);
        assert.ok(catalog.capabilities.reviewDisputes.enabled);
        assert.ok(catalog.capabilities.reviewerCalibration.enabled);
        assert.ok(catalog.capabilities.agentScorecards.enabled);
        assert.ok(catalog.capabilities.reviewLifecycle.lifecycleStates.includes('SUBMITTED'));
        assert.ok(catalog.capabilities.reviewLifecycle.lifecycleStates.includes('APPROVED'));
        assert.ok(catalog.capabilities.reviewLifecycle.lifecycleStates.includes('DISPUTED'));
        assert.ok(catalog.capabilities.resolutionAccuracy.outcomes.includes('ACCURATE'));
        assert.ok(catalog.capabilities.resolutionAccuracy.outcomes.includes('INACCURATE'));
        assert.ok(catalog.capabilities.securityAndAuditing.auditorZeroMutationGuard);
    });

    test('AC-02: Implementation map documents invariants, canonical grounding, separation of duties, and auditor zero-mutation guard', () => {
        const docPath = path.join(rootDir, 'docs/audits/module88-implementation-map.md');
        assert.ok(fs.existsSync(docPath), 'module88-implementation-map.md must exist');
        const content = fs.readFileSync(docPath, 'utf8');
        assert.ok(content.includes('Module 88'));
        assert.ok(content.includes('Phase 18'));
        assert.ok(content.includes('Auditor Zero-Mutation Guard'));
        assert.ok(content.includes('Canonical Grounding'));
        assert.ok(content.includes('Separation of Duties'));
        assert.ok(content.includes('Deterministic Server-Side Scoring Engine'));
        assert.ok(content.includes('V295_2'));
    });

    test('AC-03: Migration V295_2 establishes all 10 quality management tables and seed data', () => {
        const migrationPath = path.join(rootDir, 'src/main/resources/db/manual/V295_2__support_quality_service_agent_scorecards_and_resolution_accuracy_reviews.sql');
        assert.ok(fs.existsSync(migrationPath), 'V295_2 migration must exist');
        const sql = fs.readFileSync(migrationPath, 'utf8');

        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS sq_forms'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS sq_form_versions'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS sq_criteria'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS sq_reviews'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS sq_criterion_responses'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS sq_review_disputes'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS sq_calibration_sessions'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS sq_calibration_participants'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS sq_calibration_comparisons'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS sq_audit_events'));

        assert.ok(sql.includes('idx_sqr_ticket_ref'));
        assert.ok(sql.includes('idx_sqr_agent_id'));
        assert.ok(sql.includes('idx_sqr_status'));
        assert.ok(sql.includes('SQF-GENERAL-SUPPORT'));
        assert.ok(sql.includes('SQF-ENTERPRISE-TECHNICAL'));
    });

    test('AC-04: Domain entities exist with full JPA annotations and audit tracking', () => {
        const entityDir = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/quality/entity');
        const entities = [
            'QualityFormEntity.java',
            'QualityFormVersionEntity.java',
            'QualityCriterionEntity.java',
            'QualityReviewEntity.java',
            'QualityCriterionResponseEntity.java',
            'QualityReviewDisputeEntity.java',
            'QualityCalibrationSessionEntity.java',
            'QualityCalibrationParticipantEntity.java',
            'QualityCalibrationComparisonEntity.java',
            'QualityAuditEventEntity.java'
        ];
        entities.forEach(file => {
            const p = path.join(entityDir, file);
            assert.ok(fs.existsSync(p), `Entity ${file} must exist`);
            const content = fs.readFileSync(p, 'utf8');
            assert.ok(content.includes('@Entity'));
            assert.ok(content.includes('@Table(name = "sq_'));
        });
    });

    test('AC-05: Spring Data JPA repositories exist with search and aggregation queries', () => {
        const repoDir = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/quality/repository');
        const repos = [
            'QualityFormRepository.java',
            'QualityFormVersionRepository.java',
            'QualityCriterionRepository.java',
            'QualityReviewRepository.java',
            'QualityCriterionResponseRepository.java',
            'QualityReviewDisputeRepository.java',
            'QualityCalibrationSessionRepository.java',
            'QualityCalibrationParticipantRepository.java',
            'QualityCalibrationComparisonRepository.java',
            'QualityAuditEventRepository.java'
        ];
        repos.forEach(file => {
            const p = path.join(repoDir, file);
            assert.ok(fs.existsSync(p), `Repository ${file} must exist`);
        });

        const reviewRepoContent = fs.readFileSync(path.join(repoDir, 'QualityReviewRepository.java'), 'utf8');
        assert.ok(reviewRepoContent.includes('findEligibleReviewsForAgentScorecard'));
        assert.ok(reviewRepoContent.includes('searchReviews'));
    });

    test('AC-06: DTO definitions cover all request payloads and scorecard aggregations', () => {
        const dtoDir = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/quality/dto');
        const dtos = [
            'QualityFormDto.java',
            'CreateQualityFormRequest.java',
            'UpdateQualityFormRequest.java',
            'QualityReviewDto.java',
            'AssignQualityReviewRequest.java',
            'SaveReviewDraftRequest.java',
            'SubmitQualityReviewRequest.java',
            'ApproveQualityReviewRequest.java',
            'RecordResolutionAccuracyRequest.java',
            'QualityReviewDisputeDto.java',
            'CreateReviewDisputeRequest.java',
            'AdjudicateDisputeRequest.java',
            'QualityCalibrationSessionDto.java',
            'CreateCalibrationSessionRequest.java',
            'RecordCalibrationComparisonRequest.java',
            'AgentScorecardDto.java',
            'QualityDashboardMetricsDto.java'
        ];
        dtos.forEach(file => {
            const p = path.join(dtoDir, file);
            assert.ok(fs.existsSync(p), `DTO ${file} must exist`);
        });
    });

    test('AC-07: Business services implement deterministic scoring, separation of duties, and scorecard rules', () => {
        const serviceImplDir = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/quality/service/impl');
        const reviewServiceImpl = fs.readFileSync(path.join(serviceImplDir, 'QualityReviewServiceImpl.java'), 'utf8');

        // Separation of duties on assignment
        assert.ok(reviewServiceImpl.includes('reviewerId == agentId'));
        // Separation of duties on approval
        assert.ok(reviewServiceImpl.includes('reviewer cannot approve their own review'));
        // N/A exclusion
        assert.ok(reviewServiceImpl.includes('getIsNotApplicable'));
        // Critical failure handling
        assert.ok(reviewServiceImpl.includes('criticalFailureOccurred'));
        // Rounding to 2 decimal places
        assert.ok(reviewServiceImpl.includes('RoundingMode.HALF_UP'));

        const scorecardServiceImpl = fs.readFileSync(path.join(serviceImplDir, 'AgentScorecardServiceImpl.java'), 'utf8');
        // Insufficient data handling
        assert.ok(scorecardServiceImpl.includes('insufficientData(true)'));
    });

    test('AC-08: SupportSecurityEvaluator enforces permissions and Auditor Zero-Mutation Guard', () => {
        const secPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        assert.ok(fs.existsSync(secPath), 'SupportSecurityEvaluator must exist');
        const content = fs.readFileSync(secPath, 'utf8');

        assert.ok(content.includes('canViewSupportQuality'));
        assert.ok(content.includes('canManageQualityForms'));
        assert.ok(content.includes('canAssignQualityReviews'));
        assert.ok(content.includes('canPerformQualityReview'));
        assert.ok(content.includes('canApproveQualityReview'));
        assert.ok(content.includes('canDisputeQualityReview'));
        assert.ok(content.includes('canAdjudicateDispute'));
        assert.ok(content.includes('canManageCalibrationSessions'));
        assert.ok(content.includes('canViewAgentScorecard'));
        assert.ok(content.includes('Auditor Zero-Mutation Guard'));
    });

    test('AC-09: REST API controller provides full suite of endpoints under /api/v1/support/quality/**', () => {
        const ctrlPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/quality/controller/SupportQualityController.java');
        assert.ok(fs.existsSync(ctrlPath), 'SupportQualityController must exist');
        const content = fs.readFileSync(ctrlPath, 'utf8');

        assert.ok(content.includes('@RequestMapping("/api/v1/support/quality")'));
        assert.ok(content.includes('@GetMapping("/dashboard")'));
        assert.ok(content.includes('@GetMapping("/forms")'));
        assert.ok(content.includes('@PostMapping("/forms")'));
        assert.ok(content.includes('/publish'));
        assert.ok(content.includes('/retire'));
        assert.ok(content.includes('@GetMapping("/reviews")'));
        assert.ok(content.includes('@PostMapping("/reviews")'));
        assert.ok(content.includes('/draft'));
        assert.ok(content.includes('/submit'));
        assert.ok(content.includes('/approve'));
        assert.ok(content.includes('/reject'));
        assert.ok(content.includes('/accuracy'));
        assert.ok(content.includes('/disputes'));
        assert.ok(content.includes('/adjudicate'));
        assert.ok(content.includes('/calibration'));
        assert.ok(content.includes('/scorecards/agent/{agentId}'));
    });

    test('AC-10: Frontend workspace contains complete, interactive dashboard UI and API client', () => {
        const feDir = path.join(rootDir, 'frontend/app/support-quality-management');
        const files = ['dashboard.html', 'dashboard.js', 'dashboard.css', 'dashboard.api.js', 'index.html'];
        files.forEach(f => {
            const p = path.join(feDir, f);
            assert.ok(fs.existsSync(p), `Frontend file ${f} must exist`);
        });

        const html = fs.readFileSync(path.join(feDir, 'dashboard.html'), 'utf8');
        assert.ok(html.includes('Support Quality Management &amp; Agent Scorecards'));
        assert.ok(html.includes('metric-awaiting-assignment'));
        assert.ok(html.includes('metric-avg-score'));
        assert.ok(html.includes('btn-tab-reviews'));
        assert.ok(html.includes('btn-tab-forms'));
        assert.ok(html.includes('btn-tab-scorecards'));
        assert.ok(html.includes('btn-tab-disputes'));
        assert.ok(html.includes('btn-tab-calibration'));
        assert.ok(html.includes('drawer-review-workspace'));

        const js = fs.readFileSync(path.join(feDir, 'dashboard.js'), 'utf8');
        assert.ok(js.includes('loadDashboardMetrics'));
        assert.ok(js.includes('loadReviews'));
        assert.ok(js.includes('openDrawerForReview'));
        assert.ok(js.includes('updateScorePreview'));
        assert.ok(js.includes('handleSubmitReview'));
        assert.ok(js.includes('loadAgentScorecard'));
        assert.ok(js.includes('handleDisputeSubmit'));
        assert.ok(js.includes('handleAdjudicateSubmit'));
    });

    test('AC-11: JUnit 5 test suite exists and covers 11 core quality workflows', () => {
        const testPath = path.join(rootDir, 'src/test/java/com/hyrrapp/modules/support/quality/SupportQualityServiceTest.java');
        assert.ok(fs.existsSync(testPath), 'SupportQualityServiceTest.java must exist');
        const content = fs.readFileSync(testPath, 'utf8');

        assert.ok(content.includes('testFormPublishAndImmutability'));
        assert.ok(content.includes('testAssignReview_SeparationOfDuties'));
        assert.ok(content.includes('testDeterministicScoring_ExcludesNotApplicable'));
        assert.ok(content.includes('testCriticalFailureRule'));
        assert.ok(content.includes('testSubmitReview_RequiredCriteriaValidation'));
        assert.ok(content.includes('testApproveReview_SeparationOfDuties'));
        assert.ok(content.includes('testResolutionAccuracyAssessment'));
        assert.ok(content.includes('testReviewDisputeLifecycle'));
        assert.ok(content.includes('testCalibrationAgreementCalculation'));
        assert.ok(content.includes('testAgentScorecard_InsufficientData'));
        assert.ok(content.includes('testAuditorZeroMutationGuard'));
    });
});
