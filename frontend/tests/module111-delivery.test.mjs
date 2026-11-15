import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify automated CI/CD domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/automated-cicd-independent-deployment-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_111_AUTOMATED_CICD_INDEPENDENT_DEPLOYMENT');
    assert.equal(catalog.phase, 'PHASE_23_DELIVERY_INTEGRATION_MIGRATION');

    // 7 domains
    const domainIds = catalog.domains.map(d => d.domainKey);
    assert.ok(domainIds.includes('PIPELINE_STAGE_ORCHESTRATION'), 'Must include PIPELINE_STAGE_ORCHESTRATION');
    assert.ok(domainIds.includes('QUALITY_AND_SECURITY_GATES'), 'Must include QUALITY_AND_SECURITY_GATES');
    assert.ok(domainIds.includes('IMMUTABLE_ARTIFACT_PACKAGING'), 'Must include IMMUTABLE_ARTIFACT_PACKAGING');
    assert.ok(domainIds.includes('DEPLOYMENT_WORKFLOW_AUTOMATION'), 'Must include DEPLOYMENT_WORKFLOW_AUTOMATION');
    assert.ok(domainIds.includes('POST_DEPLOYMENT_HEALTH_VERIFICATION'), 'Must include POST_DEPLOYMENT_HEALTH_VERIFICATION');
    assert.ok(domainIds.includes('AUTOMATED_ROLLBACK_ENGINE'), 'Must include AUTOMATED_ROLLBACK_ENGINE');
    assert.ok(domainIds.includes('SRE_DELIVERY_OPERATIONS_CONSOLE'), 'Must include SRE_DELIVERY_OPERATIONS_CONSOLE');

    // 8 Invariants INV-CICD-01 to INV-CICD-08
    const invariantIds = catalog.invariants.map(i => i.id);
    for (let i = 1; i <= 8; i++) {
        assert.ok(invariantIds.includes(`INV-CICD-0${i}`), `Must include INV-CICD-0${i}`);
    }

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module111-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('Modular Monolith'), 'Implementation map must document monolith reality');
    assert.ok(mapContent.includes('INV-CICD-01'), 'Implementation map must document INV-CICD-01');
    assert.ok(mapContent.includes('INV-CICD-03'), 'Implementation map must document INV-CICD-03');
    assert.ok(mapContent.includes('INV-CICD-07'), 'Implementation map must document INV-CICD-07');
});

test('AC-06 to AC-10: Database Migration V295_25 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_25__automated_cicd_independent_deployment.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_25 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_delivery_pipelines'), 'Must create support_delivery_pipelines table');
    assert.ok(sql.includes('support_build_artifacts'), 'Must create support_build_artifacts table');
    assert.ok(sql.includes('support_deployment_executions'), 'Must create support_deployment_executions table');
    assert.ok(sql.includes('support_deployment_verifications'), 'Must create support_deployment_verifications table');
    assert.ok(sql.includes('idx_deliv_pipe_env'), 'Must create idx_deliv_pipe_env index');
    assert.ok(sql.includes('idx_deliv_art_sha'), 'Must create idx_deliv_art_sha index');

    // Entities
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/entity/SupportDeliveryPipelineEntity.java')), 'SupportDeliveryPipelineEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/entity/SupportBuildArtifactEntity.java')), 'SupportBuildArtifactEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/entity/SupportDeploymentExecutionEntity.java')), 'SupportDeploymentExecutionEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/entity/SupportDeploymentVerificationEntity.java')), 'SupportDeploymentVerificationEntity must exist');

    // Repositories
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/repository/SupportDeliveryPipelineRepository.java')), 'SupportDeliveryPipelineRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/repository/SupportBuildArtifactRepository.java')), 'SupportBuildArtifactRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/repository/SupportDeploymentExecutionRepository.java')), 'SupportDeploymentExecutionRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/repository/SupportDeploymentVerificationRepository.java')), 'SupportDeploymentVerificationRepository must exist');
});

test('AC-11 to AC-15: DTO contracts & Service Layer Architecture', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/service/SupportDeliveryPipelineService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/service/impl/SupportDeliveryPipelineServiceImpl.java');
    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const dtoList = [
        'DeliveryCatalogDto.java',
        'DeliveryPipelineDto.java',
        'CreatePipelineRequest.java',
        'UpdatePipelineRequest.java',
        'BuildArtifactDto.java',
        'RegisterArtifactRequest.java',
        'DeploymentExecutionDto.java',
        'TriggerDeploymentRequest.java',
        'ApproveDeploymentRequest.java',
        'TriggerRollbackRequest.java',
        'DeploymentVerificationDto.java',
        'DeliveryDashboardSummaryDto.java'
    ];

    for (const dto of dtoList) {
        assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/dto', dto)), `${dto} must exist`);
    }
});

test('AC-16 to AC-20: Quality Gate Enforcement, Cryptographic SHA-256 Provenance & Concurrency Locks (INV-CICD-01, INV-CICD-02, INV-CICD-06)', () => {
    const serviceImplContent = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/service/impl/SupportDeliveryPipelineServiceImpl.java'), 'utf8');
    assert.ok(serviceImplContent.includes('Quality Gate Failure (INV-CICD-01)'), 'Service must enforce quality gate verification (INV-CICD-01)');
    assert.ok(serviceImplContent.includes('validateSha256'), 'Service must validate SHA-256 digest format (INV-CICD-02)');
    assert.ok(serviceImplContent.includes('Invalid Git commit SHA'), 'Service must validate Git commit SHA format (INV-CICD-02)');
    assert.ok(serviceImplContent.includes('Concurrency Conflict (INV-CICD-06)'), 'Service must enforce environment concurrency lock (INV-CICD-06)');
    assert.ok(serviceImplContent.includes('existsByVersionTag'), 'Service must reject duplicate artifacts by version');
});

test('AC-21 to AC-25: Multi-Person Production Approval, Post-Deployment Verification & Controlled Atomic Rollback (INV-CICD-03, INV-CICD-04, INV-CICD-05)', () => {
    const serviceImplContent = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/service/impl/SupportDeliveryPipelineServiceImpl.java'), 'utf8');
    assert.ok(serviceImplContent.includes('Separation of Duties Violation (INV-CICD-03)'), 'Service must enforce 2-person production approval (INV-CICD-03)');
    assert.ok(serviceImplContent.includes('Awaiting two-person approval'), 'Service must require approval for production (INV-CICD-03)');
    assert.ok(serviceImplContent.includes('recordVerification'), 'Service must record post-deployment verifications (INV-CICD-04)');
    assert.ok(serviceImplContent.includes('Health check 200 OK'), 'Service must verify actuator liveness probe (INV-CICD-04)');
    assert.ok(serviceImplContent.includes('No previous validated release found for environment'), 'Service must validate rollback target (INV-CICD-05)');
});

test('AC-26 to AC-30: RBAC, Auditor Zero-Mutation Guard & REST Controller (INV-CICD-07)', () => {
    const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evaluatorContent = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(evaluatorContent.includes('canViewDeliveryDashboard'), 'Evaluator must implement canViewDeliveryDashboard');
    assert.ok(evaluatorContent.includes('canManagePipelines'), 'Evaluator must implement canManagePipelines');
    assert.ok(evaluatorContent.includes('canTriggerDeployment'), 'Evaluator must implement canTriggerDeployment');
    assert.ok(evaluatorContent.includes('canApproveProductionDeployment'), 'Evaluator must implement canApproveProductionDeployment');
    assert.ok(evaluatorContent.includes('canTriggerRollback'), 'Evaluator must implement canTriggerRollback');
    assert.ok(evaluatorContent.includes('Auditor Zero-Mutation Guard: Auditor [{}] denied pipeline management'), 'Evaluator must enforce Auditor Zero-Mutation Guard (INV-CICD-07)');

    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/delivery/controller/SupportDeliveryPipelineController.java');
    assert.ok(fs.existsSync(controllerPath), 'SupportDeliveryPipelineController must exist');
    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('/api/v1/support/delivery'), 'Controller must map /api/v1/support/delivery');
    assert.ok(controllerContent.includes('@PreAuthorize("@supportSecurityEvaluator.canTriggerDeployment()")'), 'Controller must protect deployment trigger');
    assert.ok(controllerContent.includes('@PreAuthorize("@supportSecurityEvaluator.canApproveProductionDeployment()")'), 'Controller must protect deployment approval');
    assert.ok(controllerContent.includes('@PreAuthorize("@supportSecurityEvaluator.canTriggerRollback()")'), 'Controller must protect rollback trigger');

    const secConfig = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java'), 'utf8');
    assert.ok(secConfig.includes('/api/v1/support/delivery/**'), 'SecurityConfig must authenticate delivery endpoints');
});

test('AC-31 to AC-35: Frontend Administrative SRE Delivery Console', () => {
    const uiDir = path.join(projectRoot, 'frontend/app/support-delivery');
    assert.ok(fs.existsSync(path.join(uiDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'delivery.html')), 'delivery.html must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'delivery.css')), 'delivery.css must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'delivery.api.js')), 'delivery.api.js must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'delivery.js')), 'delivery.js must exist');

    const indexHtml = fs.readFileSync(path.join(uiDir, 'index.html'), 'utf8');
    assert.ok(indexHtml.includes('kpiSuccessRate'), 'Must include success rate KPI card');
    assert.ok(indexHtml.includes('kpiAvgDuration'), 'Must include average duration KPI card');
    assert.ok(indexHtml.includes('kpiProdHealth'), 'Must include production health KPI card');
    assert.ok(indexHtml.includes('tab-pipelines'), 'Must include pipelines tab');
    assert.ok(indexHtml.includes('tab-artifacts'), 'Must include artifacts tab');
    assert.ok(indexHtml.includes('tab-deployments'), 'Must include deployments tab');
    assert.ok(indexHtml.includes('tab-verifications'), 'Must include verifications tab');
    assert.ok(indexHtml.includes('modalTriggerDeployment'), 'Must include trigger deployment modal');
    assert.ok(indexHtml.includes('modalApproveDeployment'), 'Must include approve deployment modal');
    assert.ok(indexHtml.includes('modalTriggerRollback'), 'Must include trigger rollback modal');
});
