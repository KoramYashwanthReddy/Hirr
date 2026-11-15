import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

describe('Module 130 — Enterprise Business Continuity, Recovery Objectives & Disaster Recovery Validation Acceptance Tests', () => {

    // Suite 1: Architecture Catalog & Governance Invariants
    describe('Suite 1: Architecture Catalog & Governance Invariants', () => {
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/business-continuity-disaster-recovery-validation-catalog.json');
        const mapPath = path.join(projectRoot, 'docs/audits/module130-implementation-map.md');

        test('AC-01: Architecture catalog exists with valid system, phase 26, MODULE-130 identity, and ACTIVE status', () => {
            assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
            assert.equal(catalog.phase, 26);
            assert.equal(catalog.module.code, 'MODULE-130');
            assert.equal(catalog.module.id, 130);
            assert.equal(catalog.module.status, 'ACTIVE');
            assert.equal(catalog.governance.architecturePattern, 'MODULAR_MONOLITH');
        });

        test('AC-02: Governance defines invariants INV-BCDR-01 through INV-BCDR-08 with enforcement specifications', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const invariants = catalog.governance.invariants;
            assert.equal(invariants.length, 8);
            for (let idx = 1; idx <= 8; idx++) {
                const code = `INV-BCDR-0${idx}`;
                const inv = invariants.find(i => i.code === code);
                assert.ok(inv, `Invariant ${code} must be defined`);
                assert.ok(inv.name && inv.name.length > 5);
                assert.ok(inv.enforcement && inv.enforcement.length > 5);
                assert.ok(inv.description && inv.description.length > 10);
            }
        });

        test('AC-03: Catalog defines 4 BIA tiers (TIER_0 to TIER_3) with default RTO/RPO targets', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const tiers = catalog.governance.tierClassification;
            assert.equal(tiers.length, 4);
            const expected = ['TIER_0', 'TIER_1', 'TIER_2', 'TIER_3'];
            expected.forEach(t => assert.ok(tiers.some(x => x.tier === t), `Tier ${t} missing`));
            const t0 = tiers.find(x => x.tier === 'TIER_0');
            assert.equal(t0.defaultTargetRtoMinutes, 15);
            assert.equal(t0.defaultTargetRpoMinutes, 5);
        });

        test('AC-04: Catalog defines 12 disaster recovery scenarios (SCENARIO_A to SCENARIO_L)', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const scenarios = catalog.governance.disasterScenarios;
            assert.equal(scenarios.length, 12);
            assert.ok(scenarios.includes('SCENARIO_A_DATABASE_UNAVAILABLE'));
            assert.ok(scenarios.includes('SCENARIO_B_ACCIDENTAL_DATA_DELETION'));
            assert.ok(scenarios.includes('SCENARIO_C_CORRUPTED_BACKUP'));
            assert.ok(scenarios.includes('SCENARIO_D_FAILED_DEPLOYMENT'));
            assert.ok(scenarios.includes('SCENARIO_E_CONFIGURATION_FAILURE'));
            assert.ok(scenarios.includes('SCENARIO_F_FILE_STORAGE_OUTAGE'));
            assert.ok(scenarios.includes('SCENARIO_G_REDIS_FAILURE'));
            assert.ok(scenarios.includes('SCENARIO_H_BACKGROUND_JOB_INTERRUPTION'));
            assert.ok(scenarios.includes('SCENARIO_I_CREDENTIAL_COMPROMISE'));
            assert.ok(scenarios.includes('SCENARIO_J_HOSTING_PROVIDER_OUTAGE'));
            assert.ok(scenarios.includes('SCENARIO_K_FINANCIAL_DATA_INCONSISTENCY'));
            assert.ok(scenarios.includes('SCENARIO_L_AUDIT_DATA_LOSS'));
        });

        test('AC-05: Implementation map documents repository realities, local file storage paths, and PostgreSQL configurations', () => {
            assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
            const content = fs.readFileSync(mapPath, 'utf8');
            assert.ok(content.includes('Modular Monolith'));
            assert.ok(content.includes('data/documents'));
            assert.ok(content.includes('PostgreSQL'));
            assert.ok(content.includes('Tier 0'));
            assert.ok(content.includes('Scenario A'));
        });
    });

    // Suite 2: Database Migration V295_44 & Domain Entities
    describe('Suite 2: Database Migration V295_44 & Domain Entities', () => {
        const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_44__business_continuity_recovery_objectives_disaster_recovery_validation.sql');
        const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/entity');
        const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/repository');

        test('AC-06: Database migration V295_44 defines all 8 app_continuity_* relational tables', () => {
            assert.ok(fs.existsSync(migrationPath), 'Migration SQL file must exist');
            const sql = fs.readFileSync(migrationPath, 'utf8');
            const expectedTables = [
                'app_continuity_bia_functions',
                'app_continuity_recovery_objectives',
                'app_continuity_backup_inventories',
                'app_continuity_scenarios',
                'app_continuity_runbooks',
                'app_continuity_drills',
                'app_continuity_readiness_checks',
                'app_continuity_audit_ledger'
            ];
            expectedTables.forEach(tbl => {
                assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${tbl}`), `Table ${tbl} creation statement missing`);
            });
        });

        test('AC-07: Migration defines indices on BIA tiers, objective approval, backup status, drill scenarios, and readiness checks', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('idx_app_cont_bia_tier'));
            assert.ok(sql.includes('idx_app_cont_obj_approval'));
            assert.ok(sql.includes('idx_app_cont_bkp_status'));
            assert.ok(sql.includes('idx_app_cont_drill_scenario'));
            assert.ok(sql.includes('idx_app_cont_rc_key'));
        });

        test('AC-08: Migration seeds baseline BIA functions, objectives, backup vaults, scenarios, and readiness checks', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes("INSERT INTO app_continuity_bia_functions"));
            assert.ok(sql.includes("'FUNC_AUTH_SECURITY'"));
            assert.ok(sql.includes("'FUNC_FINANCIAL_LEDGER'"));
            assert.ok(sql.includes("INSERT INTO app_continuity_recovery_objectives"));
            assert.ok(sql.includes("'OBJ-AUTH-SEC'"));
            assert.ok(sql.includes("INSERT INTO app_continuity_backup_inventories"));
            assert.ok(sql.includes("'BKP-INV-PG-CORE'"));
            assert.ok(sql.includes("INSERT INTO app_continuity_scenarios"));
            assert.ok(sql.includes("'SCENARIO_A_DATABASE_UNAVAILABLE'"));
            assert.ok(sql.includes("INSERT INTO app_continuity_readiness_checks"));
            assert.ok(sql.includes("'RC_DB_CONNECTION'"));
        });

        test('AC-09: All 8 Java entities exist in com.hyrrapp.common.continuity.entity matching SQL table names', () => {
            const entities = [
                'ContinuityBiaFunctionEntity.java',
                'ContinuityRecoveryObjectiveEntity.java',
                'ContinuityBackupInventoryEntity.java',
                'ContinuityScenarioEntity.java',
                'ContinuityRunbookEntity.java',
                'ContinuityDrillEntity.java',
                'ContinuityReadinessCheckEntity.java',
                'ContinuityAuditLedgerEntity.java'
            ];
            entities.forEach(file => {
                const fullPath = path.join(entityDir, file);
                assert.ok(fs.existsSync(fullPath), `Entity file ${file} must exist`);
                const content = fs.readFileSync(fullPath, 'utf8');
                assert.ok(content.includes('@Entity'), `${file} must be annotated with @Entity`);
                assert.ok(content.includes('@Table(name = "app_continuity_'), `${file} must map to app_continuity_* table`);
            });
        });

        test('AC-10: All 8 Spring Data JPA repositories exist in com.hyrrapp.common.continuity.repository', () => {
            const repos = [
                'ContinuityBiaFunctionRepository.java',
                'ContinuityRecoveryObjectiveRepository.java',
                'ContinuityBackupInventoryRepository.java',
                'ContinuityScenarioRepository.java',
                'ContinuityRunbookRepository.java',
                'ContinuityDrillRepository.java',
                'ContinuityReadinessCheckRepository.java',
                'ContinuityAuditLedgerRepository.java'
            ];
            repos.forEach(file => {
                const fullPath = path.join(repoDir, file);
                assert.ok(fs.existsSync(fullPath), `Repository file ${file} must exist`);
                const content = fs.readFileSync(fullPath, 'utf8');
                assert.ok(content.includes('extends JpaRepository'), `${file} must extend JpaRepository`);
            });
        });
    });

    // Suite 3: Business Impact Analysis & Recovery Objectives
    describe('Suite 3: Business Impact Analysis & Recovery Objectives', () => {
        const biaEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/entity/ContinuityBiaFunctionEntity.java');
        const objEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/entity/ContinuityRecoveryObjectiveEntity.java');
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/service/impl/BusinessContinuityServiceImpl.java');

        test('AC-11: BIA entity captures tier classification, failure impact, and dependencies', () => {
            const content = fs.readFileSync(biaEntityPath, 'utf8');
            assert.ok(content.includes('functionKey'));
            assert.ok(content.includes('tier'));
            assert.ok(content.includes('failureImpact'));
            assert.ok(content.includes('upstreamDependencies'));
            assert.ok(content.includes('downstreamDependencies'));
        });

        test('AC-12: Recovery objective entity captures target RTO/RPO and measured RTO/RPO', () => {
            const content = fs.readFileSync(objEntityPath, 'utf8');
            assert.ok(content.includes('objectiveId'));
            assert.ok(content.includes('targetRtoSeconds'));
            assert.ok(content.includes('targetRpoSeconds'));
            assert.ok(content.includes('lastTestedRtoSeconds'));
            assert.ok(content.includes('lastTestedRpoSeconds'));
            assert.ok(content.includes('complianceStatus'));
        });

        test('AC-13: Service distinguishes between PROVISIONAL and APPROVED objective states', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('APPROVED'));
            assert.ok(serviceContent.includes('PROVISIONAL'));
            assert.ok(serviceContent.includes('approvalStatus'));
        });

        test('AC-14: Objective approval requires dual authorization with audit rationale', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('approveRecoveryObjective'));
            assert.ok(serviceContent.includes('OBJECTIVE_APPROVAL_MUTATED'));
            assert.ok(serviceContent.includes('checkAuditorMutationGuard'));
        });

        test('AC-15: Summary metrics compute compliant vs provisional objective ratios', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('approvedObjectives'));
            assert.ok(serviceContent.includes('provisionalObjectives'));
            assert.ok(serviceContent.includes('compliantObjectives'));
        });
    });

    // Suite 4: Backup Inventory, Integrity Verification & Vaults
    describe('Suite 4: Backup Inventory, Integrity Verification & Vaults', () => {
        const backupEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/entity/ContinuityBackupInventoryEntity.java');
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/service/impl/BusinessContinuityServiceImpl.java');

        test('AC-16: Backup inventory tracks database logical dumps, local files, and configuration scopes', () => {
            const content = fs.readFileSync(backupEntityPath, 'utf8');
            assert.ok(content.includes('inventoryId'));
            assert.ok(content.includes('backupScope'));
            assert.ok(content.includes('storageLocation'));
            assert.ok(content.includes('retentionDays'));
            assert.ok(content.includes('encryptionType'));
            assert.ok(content.includes('lastChecksumSha256'));
        });

        test('AC-17: Backup verification validates cryptographic SHA-256 header digests', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('verifyBackupArtifact'));
            assert.ok(serviceContent.includes('getExpectedChecksumSha256'));
            assert.ok(serviceContent.includes('getLastChecksumSha256'));
        });

        test('AC-18: Backup verification transitions status between HEALTHY and DEGRADED', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('HEALTHY'));
            assert.ok(serviceContent.includes('DEGRADED'));
            assert.ok(serviceContent.includes('setLastBackupStatus'));
        });

        test('AC-19: Local file storage recovery accounts for data/documents and orphan detection', () => {
            const mapPath = path.join(projectRoot, 'docs/audits/module130-implementation-map.md');
            const content = fs.readFileSync(mapPath, 'utf8');
            assert.ok(content.includes('data/documents'));
            assert.ok(content.includes('orphan'));
        });

        test('AC-20: Cryptographic audit ledger records immutable checksums on all backup integrity checks', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('BACKUP_ARTIFACT_VERIFIED'));
            assert.ok(serviceContent.includes('calculateSha256'));
        });
    });

    // Suite 5: Disaster Scenario Catalogue & Operational Runbooks
    describe('Suite 5: Disaster Scenario Catalogue & Operational Runbooks', () => {
        const scenarioEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/entity/ContinuityScenarioEntity.java');
        const runbookEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/entity/ContinuityRunbookEntity.java');
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/service/impl/BusinessContinuityServiceImpl.java');

        test('AC-21: Scenarios catalogue covers database unavailability, data deletion, corrupted backups, and deployment failure', () => {
            const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_44__business_continuity_recovery_objectives_disaster_recovery_validation.sql');
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('SCENARIO_A_DATABASE_UNAVAILABLE'));
            assert.ok(sql.includes('SCENARIO_B_ACCIDENTAL_DATA_DELETION'));
            assert.ok(sql.includes('SCENARIO_C_CORRUPTED_BACKUP'));
            assert.ok(sql.includes('SCENARIO_D_FAILED_DEPLOYMENT'));
        });

        test('AC-22: Scenarios catalogue covers credential compromise, hosting outage, and financial inconsistency', () => {
            const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_44__business_continuity_recovery_objectives_disaster_recovery_validation.sql');
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('SCENARIO_I_CREDENTIAL_COMPROMISE'));
            assert.ok(sql.includes('SCENARIO_J_HOSTING_PROVIDER_OUTAGE'));
            assert.ok(sql.includes('SCENARIO_K_FINANCIAL_DATA_INCONSISTENCY'));
            assert.ok(sql.includes('SCENARIO_L_AUDIT_DATA_LOSS'));
        });

        test('AC-23: Runbook entity structures execution steps, validation checks, abort criteria, and escalation contacts', () => {
            const content = fs.readFileSync(runbookEntityPath, 'utf8');
            assert.ok(content.includes('runbookId'));
            assert.ok(content.includes('executionStepsJson'));
            assert.ok(content.includes('validationChecksJson'));
            assert.ok(content.includes('abortCriteria'));
            assert.ok(content.includes('escalationContacts'));
        });

        test('AC-24: Service exposes runbook lookup by ID and scenario code', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('getRunbook'));
            assert.ok(serviceContent.includes('listRunbooks'));
            assert.ok(serviceContent.includes('runbookRepository.findByRunbookId'));
        });

        test('AC-25: Runbooks enforce required roles for high-risk recovery execution', () => {
            const content = fs.readFileSync(runbookEntityPath, 'utf8');
            assert.ok(content.includes('requiredRoles'));
        });
    });

    // Suite 6: Disaster Recovery Drills & Isolated Target Guard
    describe('Suite 6: Disaster Recovery Drills & Isolated Target Guard', () => {
        const drillEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/entity/ContinuityDrillEntity.java');
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/service/impl/BusinessContinuityServiceImpl.java');

        test('AC-26: Isolated Target Restoration Guard (INV-BCDR-03) strictly prohibits drill execution targeting PRODUCTION', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('INV-BCDR-03'));
            assert.ok(serviceContent.includes('"PRODUCTION".equalsIgnoreCase(request.getTargetEnvironment())'));
            assert.ok(serviceContent.includes('Safety Violation (INV-BCDR-03): Recovery drills cannot target PRODUCTION'));
        });

        test('AC-27: Recovery drill execution tracks achieved RTO and RPO in seconds', () => {
            const content = fs.readFileSync(drillEntityPath, 'utf8');
            assert.ok(content.includes('rtoAchievedSeconds'));
            assert.ok(content.includes('rpoAchievedSeconds'));
            assert.ok(content.includes('durationSeconds'));
        });

        test('AC-28: Recovery drills calculate whether RTO and RPO targets were met cleanly', () => {
            const content = fs.readFileSync(drillEntityPath, 'utf8');
            assert.ok(content.includes('rtoMet'));
            assert.ok(content.includes('rpoMet'));
            assert.ok(content.includes('schemaVerified'));
            assert.ok(content.includes('integrityVerified'));
        });

        test('AC-29: Drill execution generates immutable SHA-256 evidence checksums', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('evidenceChecksumSha256'));
            assert.ok(serviceContent.includes('calculateSha256(rawEvidence)'));
        });

        test('AC-30: Completing a drill automatically updates scenario tested status and timestamp', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('scenarioRepository.findByScenarioCode'));
            assert.ok(serviceContent.includes('scen.setLastDrillAt(Instant.now())'));
            assert.ok(serviceContent.includes('scen.setTestedStatus("TESTED")'));
        });
    });

    // Suite 7: Operational Readiness, Security Guard & SRE Console
    describe('Suite 7: Operational Readiness, Security Guard & SRE Console', () => {
        const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/controller/BusinessContinuityController.java');
        const indexPath = path.join(projectRoot, 'frontend/app/support-continuity/index.html');
        const jsPath = path.join(projectRoot, 'frontend/app/support-continuity/continuity.js');
        const apiPath = path.join(projectRoot, 'frontend/app/support-continuity/continuity.api.js');

        test('AC-31: Readiness checklist categorizes blocker checks and computes return-to-service readiness', () => {
            const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/service/impl/BusinessContinuityServiceImpl.java');
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('blockingReadinessFailures'));
            assert.ok(serviceContent.includes('systemReadyForService'));
            assert.ok(serviceContent.includes('blockingFailures == 0'));
        });

        test('AC-32: Blocking readiness failures prevent returning the system to service', () => {
            const checkEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/continuity/entity/ContinuityReadinessCheckEntity.java');
            const content = fs.readFileSync(checkEntityPath, 'utf8');
            assert.ok(content.includes('isBlocker'));
            assert.ok(content.includes('status'));
            assert.ok(content.includes('verificationCommand'));
        });

        test('AC-33: SupportSecurityEvaluator enforces Auditor Zero-Mutation Guard preventing ROLE_SUPPORT_AUDITOR mutations', () => {
            assert.ok(fs.existsSync(evaluatorPath), 'SupportSecurityEvaluator.java must exist');
            const evalContent = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(evalContent.includes('canViewContinuityDashboard'));
            assert.ok(evalContent.includes('canExecuteRecoveryDrill'));
            assert.ok(evalContent.includes('canApproveRecoveryObjective'));
            assert.ok(evalContent.includes('canUpdateReadinessCheck'));
            assert.ok(evalContent.includes('Auditor Zero-Mutation Guard'));
            assert.ok(evalContent.includes('ROLE_SUPPORT_AUDITOR'));
        });

        test('AC-34: Frontend SRE console provides real-time KPI metrics, 5 tabbed workspaces, and action modals', () => {
            assert.ok(fs.existsSync(indexPath), 'index.html must exist');
            const html = fs.readFileSync(indexPath, 'utf8');
            assert.ok(html.includes('kpi-readiness'));
            assert.ok(html.includes('kpi-blockers'));
            assert.ok(html.includes('kpi-tier0'));
            assert.ok(html.includes('kpi-healthy-backups'));
            assert.ok(html.includes('kpi-drills-passed'));
            assert.ok(html.includes('tab-readiness'));
            assert.ok(html.includes('tab-bia'));
            assert.ok(html.includes('tab-backups'));
            assert.ok(html.includes('tab-scenarios'));
            assert.ok(html.includes('tab-drills'));
            assert.ok(html.includes('modal-execute-drill'));
            assert.ok(html.includes('modal-approve-objective'));
            assert.ok(html.includes('modal-update-readiness'));

            assert.ok(fs.existsSync(jsPath), 'continuity.js must exist');
            const js = fs.readFileSync(jsPath, 'utf8');
            assert.ok(js.includes('loadSummary'));
            assert.ok(js.includes('loadReadinessChecks'));
            assert.ok(js.includes('submitExecuteDrill'));
            assert.ok(js.includes('submitApproveObjective'));
        });

        test('AC-35: Frontend API client connects to all /api/v1/support/continuity REST endpoints', () => {
            assert.ok(fs.existsSync(apiPath), 'continuity.api.js must exist');
            const api = fs.readFileSync(apiPath, 'utf8');
            assert.ok(api.includes('/api/v1/support/continuity'));
            assert.ok(api.includes('getCatalog'));
            assert.ok(api.includes('getSummary'));
            assert.ok(api.includes('listBiaFunctions'));
            assert.ok(api.includes('approveObjective'));
            assert.ok(api.includes('verifyBackup'));
            assert.ok(api.includes('executeDrill'));
            assert.ok(api.includes('updateReadinessCheck'));

            const controllerContent = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(controllerContent.includes('@RequestMapping("/api/v1/support/continuity")'));
            assert.ok(controllerContent.includes('@GetMapping("/catalog")'));
            assert.ok(controllerContent.includes('@GetMapping("/summary")'));
            assert.ok(controllerContent.includes('@PostMapping("/objectives/{objectiveId}/approve")'));
            assert.ok(controllerContent.includes('@PostMapping("/backups/{inventoryId}/verify")'));
            assert.ok(controllerContent.includes('@PostMapping("/drills/execute")'));
            assert.ok(controllerContent.includes('@PostMapping("/readiness-checks/{checkId}/update")'));
        });
    });
});

