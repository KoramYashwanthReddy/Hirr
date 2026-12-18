import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const ROOT_DIR = process.cwd();
const CATALOG_PATH = path.join(ROOT_DIR, 'src/main/resources/architecture/resolution-verification-regression-catalog.json');
const MIGRATION_PATH = path.join(ROOT_DIR, 'src/main/resources/db/manual/V276_1__support_technical_resolution_verification_regression_evidence_and_corrective_actions.sql');

const VERIFICATION_DIR = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/technical/verification');
const ENTITY_DIR = path.join(VERIFICATION_DIR, 'entity');
const REPO_DIR = path.join(VERIFICATION_DIR, 'repository');
const DTO_DIR = path.join(VERIFICATION_DIR, 'dto');
const SERVICE_DIR = path.join(VERIFICATION_DIR, 'service');
const CONTROLLER_DIR = path.join(VERIFICATION_DIR, 'controller');

const SEC_EVALUATOR_PATH = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');


const API_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
const DASHBOARD_JS_PATH = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');

test('AC-01: Architecture Catalog Specification for Module 65', () => {
    assert.ok(fs.existsSync(CATALOG_PATH), 'Catalog JSON must exist');
    const catalog = JSON.parse(fs.readFileSync(CATALOG_PATH, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_65');
    assert.equal(catalog.phase, 'PHASE_13_TECHNICAL_SUPPORT_AND_PROBLEM_MANAGEMENT');
    assert.ok(Array.isArray(catalog.capabilities));
    assert.ok(catalog.capabilities.includes('TECHNICAL_RESOLUTION_MANAGEMENT'));
    assert.ok(catalog.capabilities.includes('VERIFICATION_PLAN_ORCHESTRATION'));
    assert.ok(catalog.capabilities.includes('VERIFICATION_CRITERIA_GOVERNANCE'));
    assert.ok(catalog.capabilities.includes('VERIFICATION_EXECUTION_HISTORY'));
    assert.ok(catalog.capabilities.includes('REGRESSION_EVIDENCE_EVALUATION'));
    assert.ok(catalog.capabilities.includes('CORRECTIVE_ACTION_VERIFICATION'));
    assert.ok(catalog.capabilities.includes('RESOLUTION_APPROVAL_AND_REJECTION'));
    assert.ok(catalog.capabilities.includes('SEPARATION_OF_DUTIES_ENFORCEMENT'));
    assert.ok(catalog.capabilities.includes('RESOLUTION_REOPENING_WORKFLOW'));
    assert.ok(catalog.capabilities.includes('RESOLUTION_AUDIT_LOGGING'));

    assert.ok(catalog.invariants.AUDITOR_ZERO_MUTATION_GUARD);
    assert.ok(catalog.invariants.MANDATORY_CRITERIA_VERIFICATION_GUARD);
    assert.ok(catalog.invariants.SEPARATION_OF_DUTIES_GUARD);
    assert.ok(catalog.invariants.EXECUTION_HISTORY_PRESERVATION);
    assert.ok(catalog.invariants.SECRET_REDACTION);
});

test('AC-02: Database Migration V276_1 Schema & Integrity', () => {
    assert.ok(fs.existsSync(MIGRATION_PATH), 'V276_1 migration file must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');

    assert.ok(sql.includes('support_technical_resolutions'));
    assert.ok(sql.includes('support_resolution_verification_plans'));
    assert.ok(sql.includes('support_verification_criteria'));
    assert.ok(sql.includes('support_verification_executions'));
    assert.ok(sql.includes('support_regression_evidence_records'));
    assert.ok(sql.includes('support_resolution_reviews'));
    assert.ok(sql.includes('support_resolution_reopens'));
    assert.ok(sql.includes('support_resolution_events'));

    assert.ok(sql.includes('idx_str_ref'));
    assert.ok(sql.includes('idx_srvp_plan_ref'));
    assert.ok(sql.includes('idx_svc_crit_ref'));
    assert.ok(sql.includes('idx_sve_exec_ref'));
    assert.ok(sql.includes('idx_srer_ref'));

    assert.ok(sql.includes('RES-2026-0001'), 'Seed technical resolution must exist');
    assert.ok(sql.includes('VPLAN-2026-0001'), 'Seed verification plan must exist');
    assert.ok(sql.includes('CRIT-2026-0001-01'), 'Seed criterion must exist');
    assert.ok(sql.includes('REVID-2026-0001'), 'Seed evidence must exist');
});

test('AC-03: Domain Entity Model Completeness (8 Entities)', () => {
    const expectedEntities = [
        'SupportTechnicalResolutionEntity.java',
        'SupportVerificationPlanEntity.java',
        'SupportVerificationCriterionEntity.java',
        'SupportVerificationExecutionEntity.java',
        'SupportRegressionEvidenceEntity.java',
        'SupportResolutionReviewEntity.java',
        'SupportResolutionReopenEntity.java',
        'SupportResolutionEventEntity.java'
    ];

    expectedEntities.forEach(file => {
        const filePath = path.join(ENTITY_DIR, file);
        assert.ok(fs.existsSync(filePath), `Entity file ${file} must exist`);
        const content = fs.readFileSync(filePath, 'utf8');
        assert.ok(content.includes('@Entity'), `${file} must be an @Entity`);
        assert.ok(content.includes('@Table'), `${file} must have @Table`);
    });
});

test('AC-04: JPA Repository Interfaces & Query Methods (8 Repositories)', () => {
    const expectedRepos = [
        'SupportTechnicalResolutionRepository.java',
        'SupportVerificationPlanRepository.java',
        'SupportVerificationCriterionRepository.java',
        'SupportVerificationExecutionRepository.java',
        'SupportRegressionEvidenceRepository.java',
        'SupportResolutionReviewRepository.java',
        'SupportResolutionReopenRepository.java',
        'SupportResolutionEventRepository.java'
    ];

    expectedRepos.forEach(file => {
        const filePath = path.join(REPO_DIR, file);
        assert.ok(fs.existsSync(filePath), `Repository file ${file} must exist`);
        const content = fs.readFileSync(filePath, 'utf8');
        assert.ok(content.includes('@Repository'), `${file} must be annotated with @Repository`);
        assert.ok(content.includes('JpaRepository'), `${file} must extend JpaRepository`);
    });

    const critRepoContent = fs.readFileSync(path.join(REPO_DIR, 'SupportVerificationCriterionRepository.java'), 'utf8');
    assert.ok(critRepoContent.includes('countByPlanIdAndIsMandatoryTrue'));
    assert.ok(critRepoContent.includes('countByPlanIdAndIsMandatoryTrueAndStatus'));
});

test('AC-05: DTO Architecture Completeness (21 DTOs)', () => {
    const expectedDtos = [
        'CreateTechnicalResolutionRequest.java',
        'UpdateTechnicalResolutionRequest.java',
        'TransitionResolutionStatusRequest.java',
        'TechnicalResolutionResponse.java',
        'ResolutionStatsResponse.java',
        'CreateVerificationPlanRequest.java',
        'VerificationPlanResponse.java',
        'CreateVerificationCriterionRequest.java',
        'UpdateVerificationCriterionRequest.java',
        'VerificationCriterionResponse.java',
        'RecordVerificationExecutionRequest.java',
        'VerificationExecutionResponse.java',
        'AddRegressionEvidenceRequest.java',
        'ReviewRegressionEvidenceRequest.java',
        'RegressionEvidenceResponse.java',
        'ApproveResolutionRequest.java',
        'RejectResolutionRequest.java',
        'ResolutionReviewResponse.java',
        'ReopenResolutionRequest.java',
        'ResolutionReopenResponse.java',
        'ResolutionEventResponse.java'
    ];

    expectedDtos.forEach(file => {
        const filePath = path.join(DTO_DIR, file);
        assert.ok(fs.existsSync(filePath), `DTO file ${file} must exist`);
    });
});

test('AC-06: Technical Resolution Service Business Logic', () => {
    const serviceImplPath = path.join(SERVICE_DIR, 'TechnicalResolutionServiceImpl.java');
    assert.ok(fs.existsSync(serviceImplPath), 'TechnicalResolutionServiceImpl must exist');
    const content = fs.readFileSync(serviceImplPath, 'utf8');

    assert.ok(content.includes('class TechnicalResolutionServiceImpl implements TechnicalResolutionService'));
    assert.ok(content.includes('createResolution'));
    assert.ok(content.includes('updateResolution'));
    assert.ok(content.includes('transitionStatus'));
    assert.ok(content.includes('getStats'));
    assert.ok(content.includes('validateStatusTransition'));
    assert.ok(content.includes('logEvent'));
    assert.ok(content.includes('secretSanitizer.sanitize'));
});

test('AC-07: Verification Plan Service Business Logic', () => {
    const planServiceImplPath = path.join(SERVICE_DIR, 'VerificationPlanServiceImpl.java');
    assert.ok(fs.existsSync(planServiceImplPath), 'VerificationPlanServiceImpl must exist');
    const content = fs.readFileSync(planServiceImplPath, 'utf8');

    assert.ok(content.includes('createPlan'));
    assert.ok(content.includes('addCriterion'));
    assert.ok(content.includes('updateCriterion'));
    assert.ok(content.includes('recalculatePlanAndResolutionMetrics'));
    assert.ok(content.includes('getActivePlanForResolution'));
});

test('AC-08: Verification Execution Service Business Logic', () => {
    const execServiceImplPath = path.join(SERVICE_DIR, 'VerificationExecutionServiceImpl.java');
    assert.ok(fs.existsSync(execServiceImplPath), 'VerificationExecutionServiceImpl must exist');
    const content = fs.readFileSync(execServiceImplPath, 'utf8');

    assert.ok(content.includes('recordExecution'));
    assert.ok(content.includes('getExecutionsForCriterion'));
    assert.ok(content.includes('getExecutionsForPlan'));
    assert.ok(content.includes('attemptNumber'));
    assert.ok(content.includes('executionRepository.countByCriterionId'));
});

test('AC-09: Regression Evidence Service Business Logic', () => {
    const evidenceServiceImplPath = path.join(SERVICE_DIR, 'RegressionEvidenceServiceImpl.java');
    assert.ok(fs.existsSync(evidenceServiceImplPath), 'RegressionEvidenceServiceImpl must exist');
    const content = fs.readFileSync(evidenceServiceImplPath, 'utf8');

    assert.ok(content.includes('addEvidence'));
    assert.ok(content.includes('reviewEvidence'));
    assert.ok(content.includes('getEvidenceForResolution'));
    assert.ok(content.includes('reviewStatus'));
});

test('AC-10: Resolution Approval & Separation of Duties Governance', () => {
    const approvalServiceImplPath = path.join(SERVICE_DIR, 'ResolutionApprovalServiceImpl.java');
    assert.ok(fs.existsSync(approvalServiceImplPath), 'ResolutionApprovalServiceImpl must exist');
    const content = fs.readFileSync(approvalServiceImplPath, 'utf8');

    assert.ok(content.includes('approveResolution'));
    assert.ok(content.includes('rejectResolution'));
    assert.ok(content.includes('reopenResolution'));
    assert.ok(content.includes('Separation of duties violation: Author cannot approve their own resolution'));
    assert.ok(content.includes('countByPlanIdAndIsMandatoryTrueAndStatus'));
});

test('AC-11: Reopening Lifecycle & Regression Handling', () => {
    const approvalServiceImplPath = path.join(SERVICE_DIR, 'ResolutionApprovalServiceImpl.java');
    const content = fs.readFileSync(approvalServiceImplPath, 'utf8');

    assert.ok(content.includes('reopenResolution'));
    assert.ok(content.includes('SupportResolutionReopenEntity.builder()'));
    assert.ok(content.includes('reopenCount'));
    assert.ok(content.includes('triggerType'));
});

test('AC-12: Downstream Problem & Corrective Action Synchronization', () => {
    const approvalServiceImplPath = path.join(SERVICE_DIR, 'ResolutionApprovalServiceImpl.java');
    const content = fs.readFileSync(approvalServiceImplPath, 'utf8');

    assert.ok(content.includes('syncDownstreamEntities'));
    assert.ok(content.includes('correctiveActionRepository'));
    assert.ok(content.includes('problemRepository'));
    assert.ok(content.includes('getSyncProblemAndCase'));
});

test('AC-13: Auditor Zero-Mutation Guard & Security Evaluator', () => {
    assert.ok(fs.existsSync(SEC_EVALUATOR_PATH), 'SupportSecurityEvaluator must exist');
    const content = fs.readFileSync(SEC_EVALUATOR_PATH, 'utf8');

    assert.ok(content.includes('canViewResolutions()'));
    assert.ok(content.includes('canManageResolutions()'));
    assert.ok(content.includes('canCreateVerificationPlans()'));
    assert.ok(content.includes('canExecuteVerificationCriteria()'));
    assert.ok(content.includes('canSubmitRegressionEvidence()'));
    assert.ok(content.includes('canReviewRegressionEvidence()'));
    assert.ok(content.includes('canApproveResolution()'));
    assert.ok(content.includes('canReopenResolution()'));

    assert.ok(content.includes('Auditor attempted verification plan mutation'));
    assert.ok(content.includes('Auditor attempted verification execution'));
    assert.ok(content.includes('Auditor attempted regression evidence submission'));
});

test('AC-14: REST Controller Architecture & Mapping', () => {
    const controllers = [
        'TechnicalResolutionController.java',
        'VerificationPlanController.java',
        'RegressionEvidenceController.java'
    ];

    controllers.forEach(ctrl => {
        const filePath = path.join(CONTROLLER_DIR, ctrl);
        assert.ok(fs.existsSync(filePath), `Controller ${ctrl} must exist`);
        const content = fs.readFileSync(filePath, 'utf8');
        assert.ok(content.includes('@RestController'));
        assert.ok(content.includes('@PreAuthorize'));
    });

    const resCtrl = fs.readFileSync(path.join(CONTROLLER_DIR, 'TechnicalResolutionController.java'), 'utf8');
    assert.ok(resCtrl.includes('/api/v1/support/technical/resolutions'));
    assert.ok(resCtrl.includes('@PostMapping("/{id}/approve"'));
    assert.ok(resCtrl.includes('@PostMapping("/{id}/reject"'));
    assert.ok(resCtrl.includes('@PostMapping("/{id}/reopen"'));

    const planCtrl = fs.readFileSync(path.join(CONTROLLER_DIR, 'VerificationPlanController.java'), 'utf8');
    assert.ok(planCtrl.includes('/api/v1/support/technical/verification-plans'));

    const evCtrl = fs.readFileSync(path.join(CONTROLLER_DIR, 'RegressionEvidenceController.java'), 'utf8');
    assert.ok(evCtrl.includes('/api/v1/support/technical/regression-evidence'));
});

test('Module 65 React Support Surface, Routing & Auditor Zero-Mutation Guard', () => {
    assertSupportModuleReactSurface({ roles: ["technical-support-specialist"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});
