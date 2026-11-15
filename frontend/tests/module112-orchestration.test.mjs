import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified container orchestration domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/container-orchestration-service-networking-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_112_CONTAINER_ORCHESTRATION_SERVICE_NETWORKING');
    assert.equal(catalog.phase, 'PHASE_23_DELIVERY_INTEGRATION_MIGRATION');

    // 7 domains
    const domainIds = catalog.domains.map(d => d.domainKey);
    assert.ok(domainIds.includes('CONTAINER_IMAGE_ENGINEERING'), 'Must include CONTAINER_IMAGE_ENGINEERING');
    assert.ok(domainIds.includes('RUNTIME_CONFIGURATION_GOVERNANCE'), 'Must include RUNTIME_CONFIGURATION_GOVERNANCE');
    assert.ok(domainIds.includes('SERVICE_NETWORKING_ISOLATION'), 'Must include SERVICE_NETWORKING_ISOLATION');
    assert.ok(domainIds.includes('HEALTH_PROBES_GRACEFUL_LIFECYCLE'), 'Must include HEALTH_PROBES_GRACEFUL_LIFECYCLE');
    assert.ok(domainIds.includes('ENVIRONMENT_PROMOTION_ENGINE'), 'Must include ENVIRONMENT_PROMOTION_ENGINE');
    assert.ok(domainIds.includes('CONTAINER_RESOURCE_RELIABILITY'), 'Must include CONTAINER_RESOURCE_RELIABILITY');
    assert.ok(domainIds.includes('SRE_ORCHESTRATION_OPERATIONS_CONSOLE'), 'Must include SRE_ORCHESTRATION_OPERATIONS_CONSOLE');

    // 8 Invariants INV-ORCH-01 to INV-ORCH-08
    const invariantIds = catalog.invariants.map(i => i.id);
    for (let i = 1; i <= 8; i++) {
        assert.ok(invariantIds.includes(`INV-ORCH-0${i}`), `Must include INV-ORCH-0${i}`);
    }

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module112-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('Modular Monolith'), 'Implementation map must document monolith reality');
    assert.ok(mapContent.includes('INV-ORCH-01'), 'Implementation map must document INV-ORCH-01');
    assert.ok(mapContent.includes('INV-ORCH-03'), 'Implementation map must document INV-ORCH-03');
    assert.ok(mapContent.includes('INV-ORCH-06'), 'Implementation map must document INV-ORCH-06');
    assert.ok(mapContent.includes('INV-ORCH-07'), 'Implementation map must document INV-ORCH-07');
});

test('AC-06 to AC-10: Database Migration V295_26 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_26__container_orchestration_service_networking.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_26 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_orchestration_clusters'), 'Must create support_orchestration_clusters table');
    assert.ok(sql.includes('support_container_services'), 'Must create support_container_services table');
    assert.ok(sql.includes('support_network_policies'), 'Must create support_network_policies table');
    assert.ok(sql.includes('support_environment_promotions'), 'Must create support_environment_promotions table');
    assert.ok(sql.includes('idx_orch_clust_env'), 'Must create idx_orch_clust_env index');
    assert.ok(sql.includes('idx_orch_svc_id'), 'Must create idx_orch_svc_id index');

    // Entities
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/entity/SupportOrchestrationClusterEntity.java')), 'SupportOrchestrationClusterEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/entity/SupportContainerServiceEntity.java')), 'SupportContainerServiceEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/entity/SupportNetworkPolicyEntity.java')), 'SupportNetworkPolicyEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/entity/SupportEnvironmentPromotionEntity.java')), 'SupportEnvironmentPromotionEntity must exist');

    // Repositories
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/repository/SupportOrchestrationClusterRepository.java')), 'SupportOrchestrationClusterRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/repository/SupportContainerServiceRepository.java')), 'SupportContainerServiceRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/repository/SupportNetworkPolicyRepository.java')), 'SupportNetworkPolicyRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/repository/SupportEnvironmentPromotionRepository.java')), 'SupportEnvironmentPromotionRepository must exist');
});

test('AC-11 to AC-15: Domain DTOs & Service Layer Architecture', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/service/SupportContainerOrchestrationService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/service/impl/SupportContainerOrchestrationServiceImpl.java');
    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const dtoList = [
        'OrchestrationCatalogDto.java',
        'OrchestrationClusterDto.java',
        'ContainerServiceDto.java',
        'CreateContainerServiceRequest.java',
        'UpdateContainerServiceRequest.java',
        'NetworkPolicyDto.java',
        'CreateNetworkPolicyRequest.java',
        'UpdateNetworkPolicyRequest.java',
        'EnvironmentPromotionDto.java',
        'TriggerPromotionRequest.java',
        'ApprovePromotionRequest.java',
        'OrchestrationDashboardSummaryDto.java'
    ];

    for (const dto of dtoList) {
        assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/dto', dto)), `${dto} must exist`);
    }
});

test('AC-16 to AC-20: Cryptographic Image Digest Validation & Least-Privilege Non-Root Execution (INV-ORCH-01, INV-ORCH-02)', () => {
    const serviceImplContent = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/service/impl/SupportContainerOrchestrationServiceImpl.java'), 'utf8');
    assert.ok(serviceImplContent.includes('Invalid image digest (INV-ORCH-01)'), 'Service must enforce SHA-256 digest validation');
    assert.ok(serviceImplContent.includes('Privilege Escalation Violation (INV-ORCH-02)'), 'Service must reject root container execution');
    assert.ok(serviceImplContent.includes('10001:10001'), 'Service must configure default non-root user');

    const dockerfileContent = fs.readFileSync(path.join(projectRoot, 'Dockerfile'), 'utf8');
    assert.ok(dockerfileContent.includes('USER 10001:10001'), 'Dockerfile must enforce non-root USER 10001:10001');
    assert.ok(dockerfileContent.includes('addgroup -g 10001 -S hyrrapp'), 'Dockerfile must create dedicated non-root user and group');
});

test('AC-21 to AC-25: Strict Network Isolation, Multi-Person Production Approval & Bounded Rollback (INV-ORCH-03, INV-ORCH-06, INV-ORCH-08)', () => {
    const serviceImplContent = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/service/impl/SupportContainerOrchestrationServiceImpl.java'), 'utf8');
    assert.ok(serviceImplContent.includes('Network Isolation Violation (INV-ORCH-03)'), 'Service must prohibit public exposure of databases/caches');
    assert.ok(serviceImplContent.includes('Separation of Duties Violation (INV-ORCH-06)'), 'Service must enforce 2-person approval for production promotions');
    assert.ok(serviceImplContent.includes('Rollback Error (INV-ORCH-08)'), 'Service must validate rollback target image');

    const composeContent = fs.readFileSync(path.join(projectRoot, 'docker-compose.yml'), 'utf8');
    assert.ok(composeContent.includes('127.0.0.1:5432:5432'), 'Docker compose must bind database to localhost only');
    assert.ok(composeContent.includes('127.0.0.1:6379:6379'), 'Docker compose must bind redis to localhost only');
});

test('AC-26 to AC-30: RBAC, Auditor Zero-Mutation Guard & REST Controller (INV-ORCH-07)', () => {
    const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evaluatorContent = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(evaluatorContent.includes('canViewOrchestrationDashboard'), 'Evaluator must implement canViewOrchestrationDashboard');
    assert.ok(evaluatorContent.includes('canManageContainerServices'), 'Evaluator must implement canManageContainerServices');
    assert.ok(evaluatorContent.includes('canPromoteEnvironment'), 'Evaluator must implement canPromoteEnvironment');
    assert.ok(evaluatorContent.includes('canApproveProductionPromotion'), 'Evaluator must implement canApproveProductionPromotion');
    assert.ok(evaluatorContent.includes('canTriggerOrchestrationRollback'), 'Evaluator must implement canTriggerOrchestrationRollback');
    assert.ok(evaluatorContent.includes('canUpdateNetworkPolicies'), 'Evaluator must implement canUpdateNetworkPolicies');
    assert.ok(evaluatorContent.includes('Auditor Zero-Mutation Guard: Auditor [{}] denied environment promotion'), 'Evaluator must enforce Auditor Zero-Mutation Guard');

    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/orchestration/controller/SupportContainerOrchestrationController.java');
    assert.ok(fs.existsSync(controllerPath), 'SupportContainerOrchestrationController must exist');
    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('/api/v1/support/orchestration'), 'Controller must map /api/v1/support/orchestration');
    assert.ok(controllerContent.includes('@PreAuthorize("@supportSecurityEvaluator.canPromoteEnvironment()")'), 'Controller must protect promotion trigger');
    assert.ok(controllerContent.includes('@PreAuthorize("@supportSecurityEvaluator.canApproveProductionPromotion()")'), 'Controller must protect promotion approval');
    assert.ok(controllerContent.includes('@PreAuthorize("@supportSecurityEvaluator.canTriggerOrchestrationRollback()")'), 'Controller must protect rollback trigger');

    const secConfig = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java'), 'utf8');
    assert.ok(secConfig.includes('/api/v1/support/orchestration/**'), 'SecurityConfig must authenticate orchestration endpoints');
});

test('AC-31 to AC-35: Frontend Administrative SRE Orchestration Console', () => {
    const uiDir = path.join(projectRoot, 'frontend/app/support-orchestration');
    assert.ok(fs.existsSync(path.join(uiDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'orchestration.html')), 'orchestration.html must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'orchestration.css')), 'orchestration.css must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'orchestration.api.js')), 'orchestration.api.js must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'orchestration.js')), 'orchestration.js must exist');

    const indexHtml = fs.readFileSync(path.join(uiDir, 'index.html'), 'utf8');
    assert.ok(indexHtml.includes('kpiPromotionRate'), 'Must include promotion rate KPI card');
    assert.ok(indexHtml.includes('kpiServicesCount'), 'Must include services count KPI card');
    assert.ok(indexHtml.includes('kpiUserPrivilege'), 'Must include user privilege KPI card');
    assert.ok(indexHtml.includes('tab-services'), 'Must include services tab');
    assert.ok(indexHtml.includes('tab-networking'), 'Must include networking tab');
    assert.ok(indexHtml.includes('tab-promotions'), 'Must include promotions tab');
    assert.ok(indexHtml.includes('tab-clusters'), 'Must include clusters tab');
    assert.ok(indexHtml.includes('modalTriggerPromotion'), 'Must include trigger promotion modal');
    assert.ok(indexHtml.includes('modalApprovePromotion'), 'Must include approve promotion modal');
    assert.ok(indexHtml.includes('modalTriggerRollback'), 'Must include trigger rollback modal');
});

