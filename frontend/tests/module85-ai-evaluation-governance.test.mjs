import test from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '../../');

test('Module 85 — AI Evaluation, Confidence Thresholds, Human Review & Safe Fallbacks Acceptance Suite', async (t) => {

    // ============================================================================
    // AC-01: Architecture Catalog Verification
    // ============================================================================
    test('AC-01: Architecture Catalog definition is complete and valid', () => {
        const catalogPath = path.join(ROOT, 'src/main/resources/architecture/ai-evaluation-governance-catalog.json');
        assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

        const raw = fs.readFileSync(catalogPath, 'utf8');
        const catalog = JSON.parse(raw);

        assert.strictEqual(catalog.module.id, 85);
        assert.strictEqual(catalog.module.code, 'MODULE-85');
        assert.strictEqual(catalog.module.phase, 17);
        assert.strictEqual(catalog.module.name, 'AI Evaluation, Confidence Thresholds, Human Review & Safe Fallback Mechanisms');
        assert.strictEqual(catalog.capabilities.aiEvaluationPipeline.distinguishConfidenceAndRelevance, true);
        assert.strictEqual(catalog.capabilities.confidenceThresholdGovernance.separationOfDuties, true);
        assert.strictEqual(catalog.capabilities.humanReviewWorkflow.safeNonAutoDispatch, true);
        assert.strictEqual(catalog.capabilities.safeFallbackMechanisms.failClosedOnPrivacyFailure, true);
        assert.strictEqual(catalog.privacyAndSecurity.auditorZeroMutation, true);
    });

    // ============================================================================
    // AC-02: Implementation Audit Map
    // ============================================================================
    test('AC-02: Implementation audit map documents architectural compliance', () => {
        const mapPath = path.join(ROOT, 'docs/audits/module85-implementation-map.md');
        assert.ok(fs.existsSync(mapPath), 'Audit map must exist');

        const content = fs.readFileSync(mapPath, 'utf8');
        assert.ok(content.includes('Module 85'));
        assert.ok(content.includes('V293_4'));
        assert.ok(content.includes('Auditor Zero-Mutation Guard'));
        assert.ok(content.includes('AI Output as Proposal Invariant'));
        assert.ok(content.includes('No-Auto-Dispatch Invariant'));
        assert.ok(content.includes('Separation of Duties'));
    });

    // ============================================================================
    // AC-03: Database Migration Existence & Numbering Integrity
    // ============================================================================
    test('AC-03: V293_4 migration exists and no migration > 293 exists', () => {
        const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V293_4__ai_evaluation_confidence_thresholds_human_review_and_safe_fallback_mechanisms.sql');
        assert.ok(fs.existsSync(migrationPath), 'Migration V293_4 must exist');

        const manualDir = path.join(ROOT, 'src/main/resources/db/manual');
        const files = fs.readdirSync(manualDir);

        const versions = files
            .filter(f => /^V\d+(_\d+)?__.*\.sql$/.test(f))
            .map(f => {
                const match = f.match(/^V(\d+)(?:_(\d+))?__/);
                return {
                    file: f,
                    major: parseInt(match[1], 10),
                    minor: match[2] ? parseInt(match[2], 10) : 0
                };
            });

        const maxMajor = versions.reduce((max, v) => (v.major > max ? v.major : max), 0);
        assert.strictEqual(maxMajor, 293, `Max manual migration major must be exactly 293 for Phase 17, but found: ${maxMajor}`);
    });

    // ============================================================================
    // AC-04: Migration Table & Constraint Coverage
    // ============================================================================
    test('AC-04: Migration defines all 4 tables, indexes, and baseline seed records', () => {
        const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V293_4__ai_evaluation_confidence_thresholds_human_review_and_safe_fallback_mechanisms.sql');
        const sql = fs.readFileSync(migrationPath, 'utf8');

        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ai_evaluation_policies'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ai_evaluations'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ai_review_requests'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ai_review_decisions'));

        assert.ok(sql.includes('idx_saep_policy_id'));
        assert.ok(sql.includes('idx_sae_eval_id'));
        assert.ok(sql.includes('idx_sarr_review_id'));
        assert.ok(sql.includes('idx_sardec_decision_id'));

        assert.ok(sql.includes('POL-REPLY-01'));
        assert.ok(sql.includes('EVAL-1001'));
        assert.ok(sql.includes('REV-1001'));
    });

    // ============================================================================
    // AC-05: Domain Entities Coverage
    // ============================================================================
    test('AC-05: All 4 Entities exist in evaluation entity package', () => {
        const entityDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/evaluation/entity');
        const expected = [
            'AiEvaluationPolicyEntity.java',
            'AiEvaluationEntity.java',
            'AiReviewRequestEntity.java',
            'AiReviewDecisionEntity.java'
        ];

        for (const f of expected) {
            const p = path.join(entityDir, f);
            assert.ok(fs.existsSync(p), `Entity ${f} must exist`);
            const content = fs.readFileSync(p, 'utf8');
            assert.ok(content.includes('@Entity'), `${f} must be annotated with @Entity`);
            assert.ok(content.includes('@Table'), `${f} must be annotated with @Table`);
        }
    });

    // ============================================================================
    // AC-06: Repositories Coverage
    // ============================================================================
    test('AC-06: Repositories exist with query methods', () => {
        const repoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/evaluation/repository');
        const expected = [
            'AiEvaluationPolicyRepository.java',
            'AiEvaluationRepository.java',
            'AiReviewRequestRepository.java',
            'AiReviewDecisionRepository.java'
        ];

        for (const f of expected) {
            const p = path.join(repoDir, f);
            assert.ok(fs.existsSync(p), `Repository ${f} must exist`);
            const content = fs.readFileSync(p, 'utf8');
            assert.ok(content.includes('JpaRepository'), `${f} must extend JpaRepository`);
        }
    });

    // ============================================================================
    // AC-07: DTO Structure
    // ============================================================================
    test('AC-07: Request and response DTOs are complete and structured', () => {
        const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/evaluation/dto');
        const expected = [
            'EvaluateAiOutputRequest.java',
            'AiEvaluationResponse.java',
            'AiEvaluationPolicyDto.java',
            'CreateEvaluationPolicyRequest.java',
            'UpdateEvaluationPolicyRequest.java',
            'AiReviewRequestDto.java',
            'AssignReviewerRequest.java',
            'SubmitReviewDecisionRequest.java',
            'AiReviewDecisionDto.java',
            'AiFallbackPolicyDto.java',
            'AiGovernanceMetricsDto.java'
        ];

        for (const f of expected) {
            const p = path.join(dtoDir, f);
            assert.ok(fs.existsSync(p), `DTO ${f} must exist`);
        }
    });

    // ============================================================================
    // AC-08: Security Evaluator & Auditor Zero-Mutation Guard
    // ============================================================================
    test('AC-08: SupportSecurityEvaluator enforces Module 85 permissions and Auditor Zero-Mutation Guard', () => {
        const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const content = fs.readFileSync(secPath, 'utf8');

        assert.ok(content.includes('canManageAiEvaluationPolicies'), 'Must contain canManageAiEvaluationPolicies');
        assert.ok(content.includes('canViewAiEvaluationPolicies'), 'Must contain canViewAiEvaluationPolicies');
        assert.ok(content.includes('canViewAiEvaluations'), 'Must contain canViewAiEvaluations');
        assert.ok(content.includes('canExecuteAiEvaluation'), 'Must contain canExecuteAiEvaluation');
        assert.ok(content.includes('canViewAiReviews'), 'Must contain canViewAiReviews');
        assert.ok(content.includes('canDecideAiReviews'), 'Must contain canDecideAiReviews');
        assert.ok(content.includes('canManageAiFallbackPolicies'), 'Must contain canManageAiFallbackPolicies');
        assert.ok(content.includes('canViewAiFallbackPolicies'), 'Must contain canViewAiFallbackPolicies');

        assert.ok(content.includes('Auditor attempted AI evaluation policy mutation'), 'Must enforce Auditor Zero-Mutation guard on policy management');
        assert.ok(content.includes('Auditor attempted AI human review decision'), 'Must enforce Auditor Zero-Mutation guard on review decision');
    });

    // ============================================================================
    // AC-09: Service Interfaces and Implementations
    // ============================================================================
    test('AC-09: Service Interfaces and Implementations exist', () => {
        const srvDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/evaluation/service');
        const implDir = path.join(srvDir, 'impl');

        const services = [
            'AiEvaluationService.java',
            'AiConfidencePolicyService.java',
            'AiHumanReviewService.java',
            'AiFallbackOrchestrationService.java',
            'AiGovernanceIntegrationService.java'
        ];

        const impls = [
            'AiEvaluationServiceImpl.java',
            'AiConfidencePolicyServiceImpl.java',
            'AiHumanReviewServiceImpl.java',
            'AiFallbackOrchestrationServiceImpl.java',
            'AiGovernanceIntegrationServiceImpl.java'
        ];

        for (const s of services) {
            assert.ok(fs.existsSync(path.join(srvDir, s)), `Service interface ${s} must exist`);
        }
        for (const i of impls) {
            assert.ok(fs.existsSync(path.join(implDir, i)), `Service impl ${i} must exist`);
        }
    });

    // ============================================================================
    // AC-10: Invariant - AI Output as Proposal
    // ============================================================================
    test('AC-10: Invariant - AI output is treated strictly as proposal, not verified fact', () => {
        const implPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/evaluation/service/impl/AiEvaluationServiceImpl.java');
        const content = fs.readFileSync(implPath, 'utf8');

        assert.ok(content.includes('structuralValidity'), 'Must validate structural bounds');
        assert.ok(content.includes('evidenceValidity'), 'Must validate evidence grounding');
        assert.ok(content.includes('operationCheckValidity'), 'Must perform operation-specific checks');
        assert.ok(content.includes('REQUIRES_REVIEW'), 'Must require review when confidence is inadequate');
        assert.ok(content.includes('containsDestructiveKeywords'), 'Must catch destructive keywords');
    });

    // ============================================================================
    // AC-11: Invariant - Separation of Duties
    // ============================================================================
    test('AC-11: Invariant - Separation of duties: creator cannot independently approve own policy', () => {
        const policyImplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/evaluation/service/impl/AiConfidencePolicyServiceImpl.java');
        const content = fs.readFileSync(policyImplPath, 'utf8');

        assert.ok(content.includes('Separation of duties violation: Creator cannot approve their own policy'),
            'Must enforce creator cannot approve policy');
        assert.ok(content.includes('Separation of duties violation: Creator cannot activate their own policy'),
            'Must enforce creator cannot activate policy');
    });

    // ============================================================================
    // AC-12: Invariant - Human Review No-Auto-Dispatch
    // ============================================================================
    test('AC-12: Invariant - Human review approval does not bypass explicit message sending workflow', () => {
        const reviewImplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/evaluation/service/impl/AiHumanReviewServiceImpl.java');
        const content = fs.readFileSync(reviewImplPath, 'utf8');

        assert.ok(!content.includes('postMessage('), 'Must not call postMessage on review decision');
        assert.ok(content.includes('No-Auto-Dispatch invariant enforced'), 'Must log and enforce no-auto-dispatch');
    });

    // ============================================================================
    // AC-13: REST Controller & Security
    // ============================================================================
    test('AC-13: REST Controller exposes endpoints protected with @PreAuthorize', () => {
        const ctrlPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/evaluation/controller/AiEvaluationGovernanceController.java');
        assert.ok(fs.existsSync(ctrlPath), 'Controller file must exist');

        const content = fs.readFileSync(ctrlPath, 'utf8');
        assert.ok(content.includes('@RestController'), 'Must be @RestController');
        assert.ok(content.includes('@PreAuthorize("@supportSecurityEvaluator.canExecuteAiEvaluation()")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurityEvaluator.canManageAiEvaluationPolicies()")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurityEvaluator.canDecideAiReviews()")'));
        assert.ok(content.includes('/support/ai/evaluations'));
        assert.ok(content.includes('/admin/support/ai/policies'));
        assert.ok(content.includes('/support/ai/reviews'));
        assert.ok(content.includes('/admin/support/ai/fallback-policies'));
    });

    // ============================================================================
    // AC-14: Frontend Workspace
    // ============================================================================
    test('AC-14: Frontend support-ai-governance workspace files exist', () => {
        const uiDir = path.join(ROOT, 'frontend/app/support-ai-governance');
        assert.ok(fs.existsSync(path.join(uiDir, 'governance.html')), 'governance.html must exist');
        assert.ok(fs.existsSync(path.join(uiDir, 'governance.css')), 'governance.css must exist');
        assert.ok(fs.existsSync(path.join(uiDir, 'governance.js')), 'governance.js must exist');
        assert.ok(fs.existsSync(path.join(uiDir, 'governance.api.js')), 'governance.api.js must exist');
    });

    // ============================================================================
    // AC-15: Frontend KPI Cards
    // ============================================================================
    test('AC-15: Frontend HTML contains exactly 8 KPI cards', () => {
        const htmlPath = path.join(ROOT, 'frontend/app/support-ai-governance/governance.html');
        const content = fs.readFileSync(htmlPath, 'utf8');

        const kpiMatches = content.match(/class="kpi-card"/g);
        assert.ok(kpiMatches, 'Must contain KPI cards');
        assert.strictEqual(kpiMatches.length, 8, 'Must contain exactly 8 KPI cards');

        assert.ok(content.includes('m-total-evaluations'));
        assert.ok(content.includes('m-acceptance-rate'));
        assert.ok(content.includes('m-pending-reviews'));
        assert.ok(content.includes('m-fallback-events'));
        assert.ok(content.includes('m-active-policies'));
        assert.ok(content.includes('m-structural-rate'));
        assert.ok(content.includes('m-evidence-rate'));
        assert.ok(content.includes('Proposal Invariant'));
    });

    // ============================================================================
    // AC-16: Backend Test Suite
    // ============================================================================
    test('AC-16: Comprehensive backend JUnit 5 test suite exists', () => {
        const testPath = path.join(ROOT, 'src/test/java/com/hyrrapp/modules/support/ai/evaluation/AiEvaluationGovernanceServiceTest.java');
        assert.ok(fs.existsSync(testPath), 'Backend test class must exist');
    });

    // ============================================================================
    // AC-17: Phase 17 Module 85 Boundary (No premature Phase 18 / Module 86)
    // ============================================================================
    test('AC-17: Phase 17 Module 85 boundary is strictly respected (no premature M86 / Phase 18)', () => {
        const manualDir = path.join(ROOT, 'src/main/resources/db/manual');
        const files = fs.readdirSync(manualDir);

        for (const f of files) {
            const match = f.match(/^V(\d+)/);
            if (match) {
                const ver = parseInt(match[1], 10);
                assert.ok(ver <= 293, `No migration > 293 permitted. Found ${f}`);
            }
        }

        // Verify no premature Phase 18 (Omnichannel Telephony, Voice, etc.) files exist
        const prematureDirs = [
            'src/main/java/com/hyrrapp/modules/support/omnichannel',
            'src/main/java/com/hyrrapp/modules/support/voice'
        ];

        for (const p of prematureDirs) {
            assert.ok(!fs.existsSync(path.join(ROOT, p)), `Premature directory ${p} must not exist`);
        }
    });
});

