import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified recovery domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/backup-disaster-recovery-verification-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_110_BACKUP_DISASTER_RECOVERY_SERVICE_RESILIENCE_RECOVERY_VERIFICATION');
    assert.equal(catalog.phase, 'PHASE_22_RELIABILITY_OBSERVABILITY_PERFORMANCE');

    // 7 domains
    const domainIds = catalog.domains.map(d => d.domainKey);
    assert.ok(domainIds.includes('BACKUP_POLICY_GOVERNANCE'), 'Must include BACKUP_POLICY_GOVERNANCE');
    assert.ok(domainIds.includes('BACKUP_EXECUTION_ENGINE'), 'Must include BACKUP_EXECUTION_ENGINE');
    assert.ok(domainIds.includes('BACKUP_INTEGRITY_VERIFICATION'), 'Must include BACKUP_INTEGRITY_VERIFICATION');
    assert.ok(domainIds.includes('RECOVERY_OBJECTIVES_RPO_RTO'), 'Must include RECOVERY_OBJECTIVES_RPO_RTO');
    assert.ok(domainIds.includes('CONTROLLED_RESTORATION_WORKFLOWS'), 'Must include CONTROLLED_RESTORATION_WORKFLOWS');
    assert.ok(domainIds.includes('ISOLATED_RECOVERY_DRILLS'), 'Must include ISOLATED_RECOVERY_DRILLS');
    assert.ok(domainIds.includes('DISASTER_RECOVERY_READINESS_CONSOLE'), 'Must include DISASTER_RECOVERY_READINESS_CONSOLE');

    // 8 Invariants INV-BDR-01 to INV-BDR-08
    const invariantIds = catalog.invariants.map(i => i.id);
    for (let i = 1; i <= 8; i++) {
        assert.ok(invariantIds.includes(`INV-BDR-0${i}`), `Must include INV-BDR-0${i}`);
    }

    // Implementation Map & Readiness Assessment
    const mapPath = path.join(projectRoot, 'docs/audits/module110-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('Recovery-Readiness Assessment'), 'Implementation map must contain readiness assessment');
    assert.ok(mapContent.includes('INV-BDR-01'), 'Implementation map must document INV-BDR-01');
    assert.ok(mapContent.includes('INV-BDR-04'), 'Implementation map must document INV-BDR-04');
    assert.ok(mapContent.includes('INV-BDR-07'), 'Implementation map must document INV-BDR-07');
});

test('AC-06 to AC-10: Database Migration V295_24 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_24__backup_disaster_recovery_verification.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_24 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_backup_policies'), 'Must create support_backup_policies table');
    assert.ok(sql.includes('support_backup_executions'), 'Must create support_backup_executions table');
    assert.ok(sql.includes('support_recovery_objectives'), 'Must create support_recovery_objectives table');
    assert.ok(sql.includes('support_recovery_plans'), 'Must create support_recovery_plans table');
    assert.ok(sql.includes('support_recovery_drills'), 'Must create support_recovery_drills table');
    assert.ok(sql.includes('idx_bdr_policy_id'), 'Must create policy_id index');

    // Entities
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/entity/SupportBackupPolicyEntity.java')), 'SupportBackupPolicyEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/entity/SupportBackupExecutionEntity.java')), 'SupportBackupExecutionEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/entity/SupportRecoveryObjectiveEntity.java')), 'SupportRecoveryObjectiveEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/entity/SupportRecoveryPlanEntity.java')), 'SupportRecoveryPlanEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/entity/SupportRecoveryDrillEntity.java')), 'SupportRecoveryDrillEntity must exist');

    // Repositories
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/repository/SupportBackupPolicyRepository.java')), 'SupportBackupPolicyRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/repository/SupportBackupExecutionRepository.java')), 'SupportBackupExecutionRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/repository/SupportRecoveryObjectiveRepository.java')), 'SupportRecoveryObjectiveRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/repository/SupportRecoveryPlanRepository.java')), 'SupportRecoveryPlanRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/repository/SupportRecoveryDrillRepository.java')), 'SupportRecoveryDrillRepository must exist');
});

test('AC-11 to AC-15: DTO contracts & Service Layer Architecture', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/service/SupportBackupRecoveryService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/service/impl/SupportBackupRecoveryServiceImpl.java');
    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const dtoList = [
        'BackupRecoveryCatalogDto.java',
        'BackupPolicyDto.java',
        'CreateBackupPolicyRequest.java',
        'UpdateBackupPolicyRequest.java',
        'BackupExecutionDto.java',
        'TriggerBackupRequest.java',
        'RecoveryObjectiveDto.java',
        'UpdateRecoveryObjectiveRequest.java',
        'RecoveryPlanDto.java',
        'CreateRecoveryPlanRequest.java',
        'ApproveRecoveryPlanRequest.java',
        'RecoveryDrillDto.java',
        'ExecuteRecoveryDrillRequest.java',
        'RecoveryReadinessSummaryDto.java'
    ];

    for (const dto of dtoList) {
        assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/dto', dto)), `${dto} must exist`);
    }
});

test('AC-16 to AC-20: Cryptographic Integrity & Verified Recovery Points (INV-BDR-01, INV-BDR-02)', () => {
    const serviceImplContent = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/service/impl/SupportBackupRecoveryServiceImpl.java'), 'utf8');
    assert.ok(serviceImplContent.includes('calculateSha256'), 'Service must compute SHA-256 checksums');
    assert.ok(serviceImplContent.includes('MessageDigest.getInstance("SHA-256")'), 'Service must use cryptographic SHA-256 MessageDigest');
    assert.ok(serviceImplContent.includes('Duplicate execution prevented'), 'Service must prevent concurrent backup runs');
    assert.ok(serviceImplContent.includes('VERIFIED'), 'Service must set verification status to VERIFIED');
});

test('AC-21 to AC-25: Multi-Person Approval, Isolated Drills & Retention Guard (INV-BDR-04, INV-BDR-05, INV-BDR-06)', () => {
    const serviceImplContent = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/service/impl/SupportBackupRecoveryServiceImpl.java'), 'utf8');
    assert.ok(serviceImplContent.includes('Separation of duties violation'), 'Service must enforce 2-person approval preventing self-approval');
    assert.ok(serviceImplContent.includes('Routine recovery drill cannot target PRODUCTION'), 'Service must prevent drills against PRODUCTION');
    assert.ok(serviceImplContent.includes('Cannot delete the sole surviving verified recovery point'), 'Service must enforce retention guard protecting sole recovery point');
    assert.ok(serviceImplContent.includes('validateCronExpression'), 'Service must validate cron schedule formatting');
});

test('AC-26 to AC-30: RBAC, Auditor Zero-Mutation Guard & REST Controller (INV-BDR-07)', () => {
    const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evaluatorContent = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(evaluatorContent.includes('canViewRecoveryDashboard'), 'Evaluator must implement canViewRecoveryDashboard');
    assert.ok(evaluatorContent.includes('canManageBackupPolicies'), 'Evaluator must implement canManageBackupPolicies');
    assert.ok(evaluatorContent.includes('canExecuteBackup'), 'Evaluator must implement canExecuteBackup');
    assert.ok(evaluatorContent.includes('canApproveRecoveryPlan'), 'Evaluator must implement canApproveRecoveryPlan');
    assert.ok(evaluatorContent.includes('canExecuteRecoveryDrill'), 'Evaluator must implement canExecuteRecoveryDrill');

    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/recovery/controller/SupportBackupRecoveryController.java');
    assert.ok(fs.existsSync(controllerPath), 'SupportBackupRecoveryController must exist');
    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('/api/v1/support/recovery'), 'Controller must map /api/v1/support/recovery');
    assert.ok(controllerContent.includes('@PreAuthorize("@supportSecurityEvaluator.canExecuteBackup()")'), 'Controller must protect backup triggering');
    assert.ok(controllerContent.includes('@PreAuthorize("@supportSecurityEvaluator.canApproveRecoveryPlan()")'), 'Controller must protect plan approvals');

    const secConfig = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java'), 'utf8');
    assert.ok(secConfig.includes('/api/v1/support/recovery/**'), 'SecurityConfig must authenticate recovery endpoints');
});

test('AC-31 to AC-35: Frontend Administrative SRE Recovery Console', () => {
    const uiDir = path.join(projectRoot, 'frontend/app/support-recovery');
    assert.ok(fs.existsSync(path.join(uiDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'recovery.html')), 'recovery.html must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'recovery.css')), 'recovery.css must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'recovery.api.js')), 'recovery.api.js must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'recovery.js')), 'recovery.js must exist');

    const indexHtml = fs.readFileSync(path.join(uiDir, 'index.html'), 'utf8');
    assert.ok(indexHtml.includes('kpiReadinessStatus'), 'Must include readiness status card');
    assert.ok(indexHtml.includes('kpiRpoRate'), 'Must include RPO rate card');
    assert.ok(indexHtml.includes('kpiRtoRate'), 'Must include RTO rate card');
    assert.ok(indexHtml.includes('tab-policies'), 'Must include policies tab');
    assert.ok(indexHtml.includes('tab-executions'), 'Must include executions tab');
    assert.ok(indexHtml.includes('tab-plans'), 'Must include plans tab');
    assert.ok(indexHtml.includes('tab-drills'), 'Must include drills tab');
    assert.ok(indexHtml.includes('modalTriggerBackup'), 'Must include trigger backup modal');
    assert.ok(indexHtml.includes('modalApprovePlan'), 'Must include plan approval modal');
    assert.ok(indexHtml.includes('modalExecuteDrill'), 'Must include execute drill modal');
});

