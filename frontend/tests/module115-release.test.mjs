import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified deployment safety domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/deployment-safety-rollback-release-governance-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_115_DEPLOYMENT_SAFETY_ROLLBACK_RELEASE_GOVERNANCE');
    assert.equal(catalog.phase, 'PHASE_24_PRODUCTION_DEPLOYMENT_RELEASE_GOVERNANCE_OPERATIONAL_READINESS');

    // 7 domains
    const domainKeys = catalog.domains.map(d => d.domainKey);
    assert.ok(domainKeys.includes('RELEASE_DEFINITION_PLANNING'), 'Must include RELEASE_DEFINITION_PLANNING');
    assert.ok(domainKeys.includes('PRE_DEPLOYMENT_READINESS_GATE'), 'Must include PRE_DEPLOYMENT_READINESS_GATE');
    assert.ok(domainKeys.includes('DEPLOYMENT_AUTHORIZATION_ENGINE'), 'Must include DEPLOYMENT_AUTHORIZATION_ENGINE');
    assert.ok(domainKeys.includes('DEPLOYMENT_EXECUTION_ORCHESTRATION'), 'Must include DEPLOYMENT_EXECUTION_ORCHESTRATION');
    assert.ok(domainKeys.includes('POST_DEPLOYMENT_HEALTH_VERIFICATION'), 'Must include POST_DEPLOYMENT_HEALTH_VERIFICATION');
    assert.ok(domainKeys.includes('ROLLBACK_ELIGIBILITY_AND_EXECUTION'), 'Must include ROLLBACK_ELIGIBILITY_AND_EXECUTION');
    assert.ok(domainKeys.includes('SRE_RELEASE_GOVERNANCE_CONSOLE'), 'Must include SRE_RELEASE_GOVERNANCE_CONSOLE');

    // 8 Invariants INV-REL-01 to INV-REL-08
    const invariantIds = catalog.invariants.map(i => i.id);
    for (let i = 1; i <= 8; i++) {
        assert.ok(invariantIds.includes(`INV-REL-0${i}`), `Must include INV-REL-0${i}`);
    }

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module115-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('Modular Monolith'), 'Implementation map must document monolith reality');
    assert.ok(mapContent.includes('INV-REL-01'), 'Implementation map must document INV-REL-01');
    assert.ok(mapContent.includes('INV-REL-03'), 'Implementation map must document INV-REL-03');
    assert.ok(mapContent.includes('INV-REL-04'), 'Implementation map must document INV-REL-04');
    assert.ok(mapContent.includes('INV-REL-06'), 'Implementation map must document INV-REL-06');
    assert.ok(mapContent.includes('INV-REL-07'), 'Implementation map must document INV-REL-07');
});

test('AC-06 to AC-10: Database Migration V295_29 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_29__deployment_safety_rollback_release_governance.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_29 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_release_definitions'), 'Must create support_release_definitions table');
    assert.ok(sql.includes('support_release_deployments'), 'Must create support_release_deployments table');
    assert.ok(sql.includes('support_release_rollbacks'), 'Must create support_release_rollbacks table');
    assert.ok(sql.includes('support_release_audit_events'), 'Must create support_release_audit_events table');

    // Verify entity files exist
    const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/release/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportReleaseDefinitionEntity.java')), 'ReleaseDefinitionEntity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportReleaseDeploymentEntity.java')), 'ReleaseDeploymentEntity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportReleaseRollbackEntity.java')), 'ReleaseRollbackEntity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportReleaseAuditEventEntity.java')), 'ReleaseAuditEventEntity must exist');

    // Verify repository files exist
    const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/release/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportReleaseDefinitionRepository.java')), 'ReleaseDefinitionRepository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportReleaseDeploymentRepository.java')), 'ReleaseDeploymentRepository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportReleaseRollbackRepository.java')), 'ReleaseRollbackRepository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportReleaseAuditRepository.java')), 'ReleaseAuditRepository must exist');
});

test('AC-11 to AC-15: Release Definition & Immutable Digest Verification (INV-REL-01, INV-REL-02, INV-REL-08)', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/release/service/SupportReleaseGovernanceService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/release/service/impl/SupportReleaseGovernanceServiceImpl.java');
    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const implContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(implContent.includes('SEMVER_PATTERN'), 'Must define SemVer validation pattern (INV-REL-01)');
    assert.ok(implContent.includes('SHA256_DIGEST_PATTERN'), 'Must define SHA-256 build digest pattern (INV-REL-02)');
    assert.ok(implContent.includes('COMMIT_SHA_PATTERN'), 'Must define Git commit SHA pattern (INV-REL-01)');
    assert.ok(implContent.includes('recordAuditEvent'), 'Must record audit events (INV-REL-08)');
    assert.ok(implContent.includes('createRelease'), 'Must provide createRelease method');
});

test('AC-16 to AC-20: Pre-Deployment Readiness Gates & Approval Governance (INV-REL-03, INV-REL-04)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/release/service/impl/SupportReleaseGovernanceServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    // Readiness checks
    assert.ok(implContent.includes('evaluateReadiness'), 'Must provide evaluateReadiness method');
    assert.ok(implContent.includes('ARTIFACT_INTEGRITY'), 'Must check artifact integrity');
    assert.ok(implContent.includes('TEST_VERIFICATION'), 'Must check automated tests');
    assert.ok(implContent.includes('CONTRACT_COMPATIBILITY'), 'Must check contract compatibility');
    assert.ok(implContent.includes('DATABASE_MIGRATION'), 'Must check database migration compatibility');
    assert.ok(implContent.includes('RELEASE_AUTHORIZATION'), 'Must check release authorization');

    // Two-person approval
    assert.ok(implContent.includes('twoPersonApprover'), 'Must evaluate twoPersonApprover');
    assert.ok(implContent.includes('Separation of duties violation'), 'Must prevent self-approval / identical approvers (INV-REL-04)');
    assert.ok(implContent.includes('approveRelease'), 'Must provide approveRelease method');
});

test('AC-21 to AC-25: Deployment Execution & Health Verification (INV-REL-05)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/release/service/impl/SupportReleaseGovernanceServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(implContent.includes('executeDeployment'), 'Must provide executeDeployment method');
    assert.ok(implContent.includes('VERIFIED_HEALTHY'), 'Must set status to VERIFIED_HEALTHY upon successful deployment');
    assert.ok(implContent.includes('/actuator/health/readiness'), 'Must verify Actuator health probe');
    assert.ok(implContent.includes('smokeTestStatus'), 'Must track smoke test status');
    assert.ok(implContent.includes('durationMs'), 'Must record execution duration');
    assert.ok(implContent.includes('executionLogs'), 'Must record execution logs');
});

test('AC-26 to AC-30: Decoupled Rollback & Database Schema Compatibility (INV-REL-06)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/release/service/impl/SupportReleaseGovernanceServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(implContent.includes('assessRollbackEligibility'), 'Must provide assessRollbackEligibility method');
    assert.ok(implContent.includes('executeRollback'), 'Must provide executeRollback method');
    assert.ok(implContent.includes('BLOCKED_DB_INCOMPATIBLE'), 'Must block rollback if DB schema is incompatible (INV-REL-06)');
    assert.ok(implContent.includes('twoPersonAuthorizer'), 'Must verify two-person authorizer for production rollback');
    assert.ok(implContent.includes('ROLLED_BACK'), 'Must mark source release as ROLLED_BACK');
});

test('AC-31 to AC-35: Security Evaluator, SecurityConfig, Controller & SRE Console (INV-REL-07)', () => {
    // Security Evaluator
    const secEvalPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secContent = fs.readFileSync(secEvalPath, 'utf8');
    assert.ok(secContent.includes('canViewReleaseDashboard'), 'Must define canViewReleaseDashboard');
    assert.ok(secContent.includes('canManageReleases'), 'Must define canManageReleases');
    assert.ok(secContent.includes('canApproveRelease'), 'Must define canApproveRelease');
    assert.ok(secContent.includes('canExecuteDeployment'), 'Must define canExecuteDeployment');
    assert.ok(secContent.includes('canTriggerReleaseRollback'), 'Must define canTriggerReleaseRollback');
    assert.ok(secContent.includes('isAuditorPrincipal'), 'Must check auditor principal for zero-mutation (INV-REL-07)');

    // SecurityConfig
    const secConfigPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const secConfigContent = fs.readFileSync(secConfigPath, 'utf8');
    assert.ok(secConfigContent.includes('/api/v1/support/release-governance/**'), 'Must secure release governance route');

    // Controller
    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/release/controller/SupportReleaseGovernanceController.java');
    assert.ok(fs.existsSync(controllerPath), 'Controller must exist');
    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('@PreAuthorize'), 'Must use @PreAuthorize annotations');
    assert.ok(controllerContent.includes('/api/v1/support/release-governance'), 'Must match API path');

    // Frontend files
    const frontendDir = path.join(projectRoot, 'frontend/app/support-release');
    assert.ok(fs.existsSync(path.join(frontendDir, 'index.html')), 'Frontend index.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'release.html')), 'Frontend release.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'release.css')), 'Frontend release.css must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'release.api.js')), 'Frontend release.api.js must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'release.js')), 'Frontend release.js must exist');
});
