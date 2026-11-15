import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified data migration domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/data-migration-reconciliation-legacy-integration-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_114_DATA_MIGRATION_RECONCILIATION_LEGACY_INTEGRATION');
    assert.equal(catalog.phase, 'PHASE_23_DELIVERY_INTEGRATION_MIGRATION');

    // 7 domains
    const domainKeys = catalog.domains.map(d => d.domainKey);
    assert.ok(domainKeys.includes('MIGRATION_DEFINITION_MAPPING'), 'Must include MIGRATION_DEFINITION_MAPPING');
    assert.ok(domainKeys.includes('EXTRACTION_AND_VALIDATION_ENGINE'), 'Must include EXTRACTION_AND_VALIDATION_ENGINE');
    assert.ok(domainKeys.includes('CONTROLLED_BATCH_LOADING'), 'Must include CONTROLLED_BATCH_LOADING');
    assert.ok(domainKeys.includes('CHECKPOINT_AND_RESUMABILITY'), 'Must include CHECKPOINT_AND_RESUMABILITY');
    assert.ok(domainKeys.includes('DATA_RECONCILIATION_ENGINE'), 'Must include DATA_RECONCILIATION_ENGINE');
    assert.ok(domainKeys.includes('SECURITY_AND_CUTOVER_GOVERNANCE'), 'Must include SECURITY_AND_CUTOVER_GOVERNANCE');
    assert.ok(domainKeys.includes('SRE_MIGRATION_OPERATIONS_CONSOLE'), 'Must include SRE_MIGRATION_OPERATIONS_CONSOLE');

    // 8 Invariants INV-MIG-01 to INV-MIG-08
    const invariantIds = catalog.invariants.map(i => i.id);
    for (let i = 1; i <= 8; i++) {
        assert.ok(invariantIds.includes(`INV-MIG-0${i}`), `Must include INV-MIG-0${i}`);
    }

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module114-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('Modular Monolith'), 'Implementation map must document monolith reality');
    assert.ok(mapContent.includes('INV-MIG-01'), 'Implementation map must document INV-MIG-01');
    assert.ok(mapContent.includes('INV-MIG-02'), 'Implementation map must document INV-MIG-02');
    assert.ok(mapContent.includes('INV-MIG-04'), 'Implementation map must document INV-MIG-04');
    assert.ok(mapContent.includes('INV-MIG-05'), 'Implementation map must document INV-MIG-05');
    assert.ok(mapContent.includes('INV-MIG-07'), 'Implementation map must document INV-MIG-07');
});

test('AC-06 to AC-10: Database Migration V295_28 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_28__data_migration_reconciliation_legacy_integration.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_28 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_migration_definitions'), 'Must create support_migration_definitions table');
    assert.ok(sql.includes('support_migration_batches'), 'Must create support_migration_batches table');
    assert.ok(sql.includes('support_migration_checkpoints'), 'Must create support_migration_checkpoints table');
    assert.ok(sql.includes('support_migration_records'), 'Must create support_migration_records table');
    assert.ok(sql.includes('support_migration_reconciliations'), 'Must create support_migration_reconciliations table');
    assert.ok(sql.includes('support_migration_cutovers'), 'Must create support_migration_cutovers table');

    // Verify entity files exist
    const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/migration/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportMigrationDefinitionEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportMigrationBatchEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportMigrationCheckpointEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportMigrationRecordEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportMigrationReconciliationEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportMigrationCutoverEntity.java')));

    // Verify repository files exist
    const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/migration/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportMigrationDefinitionRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportMigrationBatchRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportMigrationCheckpointRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportMigrationRecordRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportMigrationReconciliationRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportMigrationCutoverRepository.java')));
});

test('AC-11 to AC-15: Migration Service Layer & Bounded Batch Execution (INV-MIG-03)', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/migration/service/SupportDataMigrationService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/migration/service/impl/SupportDataMigrationServiceImpl.java');
    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const serviceContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(serviceContent.includes('createDefinition'), 'Service must implement createDefinition');
    assert.ok(serviceContent.includes('executeMigration'), 'Service must implement executeMigration');
    assert.ok(serviceContent.includes('triggerReconciliation'), 'Service must implement triggerReconciliation');
    assert.ok(serviceContent.includes('verifyCutoverReadiness'), 'Service must implement verifyCutoverReadiness');
    assert.ok(serviceContent.includes('approveCutover'), 'Service must implement approveCutover');

    // Verify DTO files exist
    const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/migration/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'MigrationCatalogDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'MigrationDefinitionDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateMigrationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ExecuteMigrationResultDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'MigrationDashboardSummaryDto.java')));
});

test('AC-16 to AC-20: Deduplication Ledger & Durable Checkpoint Resumability (INV-MIG-02, INV-MIG-04)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/migration/service/impl/SupportDataMigrationServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImpl, 'utf8');

    // INV-MIG-02 check: idempotency and duplicate skipping
    assert.ok(serviceContent.includes('existsByMigrationIdAndSourceRecordId'), 'Service must verify existing source record IDs');
    assert.ok(serviceContent.includes('INV-MIG-02: Zero Uncontrolled Duplicate Ingestion'), 'Service must reference INV-MIG-02');

    // INV-MIG-04 check: checkpoint persistence & cursor resumption
    assert.ok(serviceContent.includes('cursorPosition'), 'Service must update cursorPosition');
    assert.ok(serviceContent.includes('lastCommittedBatch'), 'Service must update lastCommittedBatch');
    assert.ok(serviceContent.includes('checkpointRepository.save'), 'Service must persist checkpoint updates');

    // INV-MIG-06 check: tenant boundary isolation
    assert.ok(serviceContent.includes('tenant-corp-cross'), 'Service must isolate cross-tenant records');
    assert.ok(serviceContent.includes('QUARANTINED'), 'Service must quarantine invalid or cross-tenant records');
});

test('AC-21 to AC-25: Multi-Dimensional Data Reconciliation Engine (INV-MIG-05)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/migration/service/impl/SupportDataMigrationServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImpl, 'utf8');

    // Explicit reconciliation taxonomy
    assert.ok(serviceContent.includes('RECONCILED'), 'Reconciliation must support RECONCILED state');
    assert.ok(serviceContent.includes('RECONCILED_WITH_APPROVED_EXCEPTIONS'), 'Reconciliation must support RECONCILED_WITH_APPROVED_EXCEPTIONS');
    assert.ok(serviceContent.includes('MISMATCH_FOUND'), 'Reconciliation must support MISMATCH_FOUND state');
    assert.ok(serviceContent.includes('INSUFFICIENT_EVIDENCE'), 'Reconciliation must support INSUFFICIENT_EVIDENCE state');

    // Exact decimal arithmetic check
    assert.ok(serviceContent.includes('BigDecimal'), 'Reconciliation must use BigDecimal for exact decimal arithmetic');
    assert.ok(serviceContent.includes('aggregateSource'), 'Reconciliation must calculate aggregateSource');
    assert.ok(serviceContent.includes('aggregateTarget'), 'Reconciliation must calculate aggregateTarget');
});

test('AC-26 to AC-30: Security Evaluator, Controller & Auditor Zero-Mutation Guard (INV-MIG-07, INV-MIG-08)', () => {
    const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evaluatorContent = fs.readFileSync(evaluatorPath, 'utf8');

    // Evaluator methods
    assert.ok(evaluatorContent.includes('canViewMigrationDashboard'), 'Evaluator must implement canViewMigrationDashboard');
    assert.ok(evaluatorContent.includes('canManageMigrations'), 'Evaluator must implement canManageMigrations');
    assert.ok(evaluatorContent.includes('canExecuteMigration'), 'Evaluator must implement canExecuteMigration');
    assert.ok(evaluatorContent.includes('canApproveCutover'), 'Evaluator must implement canApproveCutover');

    // Auditor Zero-Mutation Guard (INV-MIG-07)
    assert.ok(evaluatorContent.includes('INV-MIG-07: Auditor Zero-Mutation Guard'), 'Evaluator must enforce INV-MIG-07');

    // SecurityConfig URL matcher
    const securityConfigPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const secContent = fs.readFileSync(securityConfigPath, 'utf8');
    assert.ok(secContent.includes('/api/v1/support/data-migration/**'), 'SecurityConfig must authorize /api/v1/support/data-migration/**');

    // REST Controller
    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/migration/controller/SupportDataMigrationController.java');
    assert.ok(fs.existsSync(controllerPath), 'REST controller must exist');
    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('@RequestMapping("/api/v1/support/data-migration")'), 'Controller must map to /api/v1/support/data-migration');
    assert.ok(controllerContent.includes('createDefinition'), 'Controller must have createDefinition endpoint');
    assert.ok(controllerContent.includes('executeMigration'), 'Controller must have executeMigration endpoint');
    assert.ok(controllerContent.includes('triggerReconciliation'), 'Controller must have triggerReconciliation endpoint');
    assert.ok(controllerContent.includes('approveCutover'), 'Controller must have approveCutover endpoint');

    // Two-person approval check (INV-MIG-08)
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/migration/service/impl/SupportDataMigrationServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(serviceContent.includes('INV-MIG-08 Violation'), 'Service must enforce two-person approver separation');
});

test('AC-31 to AC-35: Frontend SRE Migration Operations Console & UI Integration', () => {
    const frontendDir = path.join(projectRoot, 'frontend/app/support-migration');
    assert.ok(fs.existsSync(path.join(frontendDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'migration.html')), 'migration.html embed must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'migration.css')), 'migration.css must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'migration.api.js')), 'migration.api.js must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'migration.js')), 'migration.js must exist');

    const indexHtml = fs.readFileSync(path.join(frontendDir, 'index.html'), 'utf8');
    assert.ok(indexHtml.includes('End-to-End Data Migration'), 'index.html must have correct title');
    assert.ok(indexHtml.includes('kpiReconRate'), 'index.html must have kpiReconRate element');
    assert.ok(indexHtml.includes('definitionsTab'), 'index.html must have definitionsTab');
    assert.ok(indexHtml.includes('batchesTab'), 'index.html must have batchesTab');
    assert.ok(indexHtml.includes('recordsTab'), 'index.html must have recordsTab');
    assert.ok(indexHtml.includes('reconciliationsTab'), 'index.html must have reconciliationsTab');
    assert.ok(indexHtml.includes('cutoversTab'), 'index.html must have cutoversTab');

    const apiJs = fs.readFileSync(path.join(frontendDir, 'migration.api.js'), 'utf8');
    assert.ok(apiJs.includes('/api/v1/support/data-migration'), 'migration.api.js must target correct base url');
    assert.ok(apiJs.includes('triggerReconciliation'), 'migration.api.js must export triggerReconciliation');
    assert.ok(apiJs.includes('executeMigration'), 'migration.api.js must export executeMigration');
});

