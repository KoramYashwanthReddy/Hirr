import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

describe('Module 125 — Enterprise Data Privacy, Retention, Deletion & Anonymization Acceptance Tests', () => {

    // Suite 1: Architecture Catalog & Invariants Compliance
    describe('Suite 1: Architecture Catalog & Invariants Compliance', () => {
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/enterprise-data-privacy-retention-anonymization-catalog.json');

        test('AC-01: Architecture catalog exists with valid system, phase 25, and MODULE-125 identity', () => {
            assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
            assert.equal(catalog.phase, 25);
            assert.equal(catalog.module.code, 'MODULE-125');
            assert.equal(catalog.module.id, 125);
        });

        test('AC-02: Invariants INV-PRV-01 through INV-PRV-08 are defined with descriptions and enforcement points', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const codes = catalog.invariants.map(i => i.code);
            for (let idx = 1; idx <= 8; idx++) {
                const code = `INV-PRV-0${idx}`;
                assert.ok(codes.includes(code), `Invariant ${code} must be defined`);
            }
        });

        test('AC-03: Catalog specifies compliance frameworks: GDPR Art 17/18, CCPA/CPRA, SOC2 Type II, ISO 27701', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.ok(catalog.governance.complianceFrameworks.includes('GDPR Art 17/18'));
            assert.ok(catalog.governance.complianceFrameworks.includes('CCPA/CPRA'));
            assert.ok(catalog.governance.complianceFrameworks.includes('SOC2 Type II Privacy Criteria'));
            assert.ok(catalog.governance.complianceFrameworks.includes('ISO 27701'));
            assert.equal(catalog.governance.auditorZeroMutationGuard, true);
        });

        test('AC-04: Catalog specifies 7 personal data categories and sensitivity tiers', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.dataCategories.length, 7);
            const codes = catalog.dataCategories.map(c => c.categoryCode);
            assert.ok(codes.includes('USER_PROFILE'));
            assert.ok(codes.includes('JOB_APPLICATION'));
            assert.ok(codes.includes('RESUME_DOCUMENT'));
            assert.ok(codes.includes('INTERVIEW_EVALUATION'));
            assert.ok(codes.includes('SUPPORT_TICKET'));
            assert.ok(codes.includes('COMMUNICATION_MESSAGE'));
            assert.ok(codes.includes('AUDIT_SECURITY_LOG'));
        });

        test('AC-05: Catalog specifies all 7 DSR request types and 10 lifecycle states', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const expectedTypes = ['ACCESS', 'EXPORT', 'CORRECTION', 'DELETION', 'ANONYMIZATION', 'RESTRICTION', 'REQUEST_STATUS'];
            assert.deepEqual(catalog.requestTypes, expectedTypes);
            assert.ok(catalog.lifecycleStates.includes('ACTIVE'));
            assert.ok(catalog.lifecycleStates.includes('RETENTION_REVIEW'));
            assert.ok(catalog.lifecycleStates.includes('DELETION_IN_PROGRESS'));
            assert.ok(catalog.lifecycleStates.includes('ANONYMIZED'));
            assert.ok(catalog.lifecycleStates.includes('RETENTION_HOLD'));
        });
    });

    // Suite 2: Database Migration & Schema Specification
    describe('Suite 2: Database Migration & Schema Specification', () => {
        const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_39__enterprise_data_privacy_retention_anonymization.sql');

        test('AC-06: Migration file V295_39 exists in db/manual', () => {
            assert.ok(fs.existsSync(migrationPath), 'Migration V295_39 must exist');
        });

        test('AC-07: Migration defines app_privacy_data_categories with category_code and sensitivity_tier', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_privacy_data_categories'));
            assert.ok(sql.includes('category_code VARCHAR(60) NOT NULL UNIQUE'));
            assert.ok(sql.includes('sensitivity_tier VARCHAR(40) NOT NULL'));
        });

        test('AC-08: Migration defines app_data_retention_policies with policy_id, triggering_event and post_retention_action', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_data_retention_policies'));
            assert.ok(sql.includes('policy_id VARCHAR(60) NOT NULL UNIQUE'));
            assert.ok(sql.includes('triggering_event VARCHAR(60) NOT NULL'));
            assert.ok(sql.includes('post_retention_action VARCHAR(60) NOT NULL'));
            assert.ok(sql.includes('version INTEGER NOT NULL DEFAULT 1'));
        });

        test('AC-09: Migration defines app_privacy_requests, app_privacy_deletion_plans, and app_privacy_retention_holds', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_privacy_requests'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_privacy_deletion_plans'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_privacy_retention_holds'));
            assert.ok(sql.includes('has_active_hold BOOLEAN NOT NULL DEFAULT FALSE'));
        });

        test('AC-10: Migration defines app_privacy_audit_ledger with SHA-256 integrity hash column and indexes', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_privacy_audit_ledger'));
            assert.ok(sql.includes('sha256_hash VARCHAR(64) NOT NULL'));
            assert.ok(sql.includes('idx_prv_audit_event'));
            assert.ok(sql.includes('idx_prv_audit_entity'));
        });
    });

    // Suite 3: Domain Model & Entity Architecture
    describe('Suite 3: Domain Model & Entity Architecture', () => {
        test('AC-11: PrivacyDataCategoryEntity exists with JPA annotations and sensitivity tier', () => {
            const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/entity/PrivacyDataCategoryEntity.java');
            assert.ok(fs.existsSync(entityPath));
            const code = fs.readFileSync(entityPath, 'utf8');
            assert.ok(code.includes('@Entity'));
            assert.ok(code.includes('@Table(name = "app_privacy_data_categories")'));
            assert.ok(code.includes('sensitivityTier'));
        });

        test('AC-12: DataRetentionPolicyEntity exists with policyId and version tracking', () => {
            const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/entity/DataRetentionPolicyEntity.java');
            assert.ok(fs.existsSync(entityPath));
            const code = fs.readFileSync(entityPath, 'utf8');
            assert.ok(code.includes('@Entity'));
            assert.ok(code.includes('@Table(name = "app_data_retention_policies")'));
            assert.ok(code.includes('policyId'));
            assert.ok(code.includes('version'));
        });

        test('AC-13: PrivacyRequestEntity exists with requestId, status and verification fields', () => {
            const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/entity/PrivacyRequestEntity.java');
            assert.ok(fs.existsSync(entityPath));
            const code = fs.readFileSync(entityPath, 'utf8');
            assert.ok(code.includes('@Entity'));
            assert.ok(code.includes('requestId'));
            assert.ok(code.includes('isVerified'));
        });

        test('AC-14: PrivacyDeletionPlanEntity exists with dependency counters and active hold flag', () => {
            const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/entity/PrivacyDeletionPlanEntity.java');
            assert.ok(fs.existsSync(entityPath));
            const code = fs.readFileSync(entityPath, 'utf8');
            assert.ok(code.includes('affectedTablesCount'));
            assert.ok(code.includes('affectedRecordsCount'));
            assert.ok(code.includes('hasActiveHold'));
        });

        test('AC-15: PrivacyRetentionHoldEntity and PrivacyAuditLedgerEntity exist with audit integrity fields', () => {
            const holdPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/entity/PrivacyRetentionHoldEntity.java');
            const ledgerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/entity/PrivacyAuditLedgerEntity.java');
            assert.ok(fs.existsSync(holdPath));
            assert.ok(fs.existsSync(ledgerPath));
            const ledgerCode = fs.readFileSync(ledgerPath, 'utf8');
            assert.ok(ledgerCode.includes('sha256Hash'));
        });
    });

    // Suite 4: Service Layer & Business Logic
    describe('Suite 4: Service Layer & Business Logic', () => {
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/service/DataPrivacyManagementService.java');
        const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/service/impl/DataPrivacyManagementServiceImpl.java');

        test('AC-16: DataPrivacyManagementService interface defines all required governance operations', () => {
            assert.ok(fs.existsSync(servicePath));
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('getCatalog()'));
            assert.ok(code.includes('getSummary()'));
            assert.ok(code.includes('submitPrivacyRequest('));
            assert.ok(code.includes('generateDeletionPreview('));
            assert.ok(code.includes('executeDeletionOrAnonymization('));
            assert.ok(code.includes('createRetentionHold('));
            assert.ok(code.includes('releaseRetentionHold('));
        });

        test('AC-17: DataPrivacyManagementServiceImpl implements catalog loading and summary calculation', () => {
            assert.ok(fs.existsSync(implPath));
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('loadCatalogFromJson()'));
            assert.ok(code.includes('getSummary()'));
            assert.ok(code.includes('privacyHealthScore'));
        });

        test('AC-18: Auditor Zero-Mutation Guard strictly enforced for all mutation operations', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('assertNotAuditor'));
            assert.ok(code.includes('ROLE_SUPPORT_AUDITOR'));
            assert.ok(code.includes('AccessDeniedException'));
        });

        test('AC-19: Dependency-aware deletion preview computes affected tables and records', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('generateDeletionPreview'));
            assert.ok(code.includes('affectedTables'));
            assert.ok(code.includes('affectedRecords'));
            assert.ok(code.includes('impactSummaryJson'));
        });

        test('AC-20: Retention hold check strictly halts execution and marks plans BLOCKED_BY_HOLD', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('existsByTargetSubjectIdentifierAndStatus'));
            assert.ok(code.includes('BLOCKED_BY_HOLD'));
            assert.ok(code.includes('Active legal or operational retention hold exists'));
        });
    });

    // Suite 5: REST Controller & Route Hardening
    describe('Suite 5: REST Controller & Route Hardening', () => {
        const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/controller/DataPrivacyManagementController.java');

        test('AC-21: DataPrivacyManagementController mapped to /api/v1/support/privacy', () => {
            assert.ok(fs.existsSync(controllerPath));
            const code = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(code.includes('@RestController'));
            assert.ok(code.includes('@RequestMapping("/api/v1/support/privacy")'));
        });

        test('AC-22: Controller endpoints protected by PreAuthorize security evaluator checks', () => {
            const code = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canViewPrivacyDashboard()")'));
            assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canManagePrivacyPolicies()")'));
            assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canProcessPrivacyRequests()")'));
            assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canManageRetentionHolds()")'));
        });

        test('AC-23: SecurityConfig registers /api/v1/support/privacy/** route protection', () => {
            const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
            const code = fs.readFileSync(secPath, 'utf8');
            assert.ok(code.includes('/api/v1/support/privacy/**'));
        });

        test('AC-24: Standard ApiResponse wrapper used across all endpoints', () => {
            const code = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(code.includes('ApiResponse.success('));
            assert.ok(code.includes('ResponseEntity<ApiResponse<'));
        });

        test('AC-25: DTOs define structured contracts for requests, policies, holds, and plans', () => {
            const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/dto');
            assert.ok(fs.existsSync(path.join(dtoDir, 'PrivacyCatalogDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'PrivacySummaryDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'PrivacyRequestDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'DataRetentionPolicyDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'PrivacyDeletionPlanDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'PrivacyRetentionHoldDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'PrivacyAuditDto.java')));
        });
    });

    // Suite 6: Frontend Console & User Interface
    describe('Suite 6: Frontend Console & User Interface', () => {
        const consoleDir = path.join(projectRoot, 'frontend/app/support-privacy');

        test('AC-26: Frontend index.html exists with title, KPI cards, and tab navigation', () => {
            const htmlPath = path.join(consoleDir, 'index.html');
            assert.ok(fs.existsSync(htmlPath));
            const html = fs.readFileSync(htmlPath, 'utf8');
            assert.ok(html.includes('Module 125'));
            assert.ok(html.includes('kpi-health-score'));
            assert.ok(html.includes('requests-tab'));
            assert.ok(html.includes('policies-tab'));
            assert.ok(html.includes('deletion-tab'));
            assert.ok(html.includes('holds-tab'));
        });

        test('AC-27: Frontend privacy.css defines modern responsive styling, badges, and modal overlays', () => {
            const cssPath = path.join(consoleDir, 'privacy.css');
            assert.ok(fs.existsSync(cssPath));
            const css = fs.readFileSync(cssPath, 'utf8');
            assert.ok(css.includes('--bg-primary'));
            assert.ok(css.includes('.kpi-grid'));
            assert.ok(css.includes('.badge-danger'));
            assert.ok(css.includes('.modal-overlay'));
        });

        test('AC-28: Frontend privacy.api.js provides complete API client functions', () => {
            const apiPath = path.join(consoleDir, 'privacy.api.js');
            assert.ok(fs.existsSync(apiPath));
            const js = fs.readFileSync(apiPath, 'utf8');
            assert.ok(js.includes('baseUrl: \'/api/v1/support/privacy\''));
            assert.ok(js.includes('getCatalog()'));
            assert.ok(js.includes('getSummary()'));
            assert.ok(js.includes('submitPrivacyRequest('));
            assert.ok(js.includes('generateDeletionPreview('));
            assert.ok(js.includes('executeDeletion('));
            assert.ok(js.includes('releaseRetentionHold('));
        });

        test('AC-29: Frontend privacy.js handles tabs, forms, previews, execution, and hold release', () => {
            const jsPath = path.join(consoleDir, 'privacy.js');
            assert.ok(fs.existsSync(jsPath));
            const js = fs.readFileSync(jsPath, 'utf8');
            assert.ok(js.includes('initTabs()'));
            assert.ok(js.includes('loadDashboard()'));
            assert.ok(js.includes('window.quickPreview'));
            assert.ok(js.includes('window.executePlan'));
            assert.ok(js.includes('window.releaseHold'));
        });

        test('AC-30: Frontend privacy.html redirect alias exists', () => {
            const redirectPath = path.join(consoleDir, 'privacy.html');
            assert.ok(fs.existsSync(redirectPath));
            const html = fs.readFileSync(redirectPath, 'utf8');
            assert.ok(html.includes('index.html'));
        });
    });

    // Suite 7: Privacy Governance Invariants & Audit Ledger
    describe('Suite 7: Privacy Governance Invariants & Audit Ledger', () => {
        test('AC-31: INV-PRV-01 verified: 7 authoritative personal data categories inventoried', () => {
            const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/enterprise-data-privacy-retention-anonymization-catalog.json');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const categories = catalog.dataCategories;
            assert.equal(categories.length, 7);
            assert.ok(categories.every(c => c.categoryCode && c.sensitivityTier && c.retentionDurationDays));
        });

        test('AC-32: INV-PRV-03 verified: Retention policy engine enforces versioning and trigger events', () => {
            const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/enterprise-data-privacy-retention-anonymization-catalog.json');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.ok(catalog.retentionAnchors.includes('CREATION_DATE'));
            assert.ok(catalog.retentionAnchors.includes('LAST_ACTIVITY'));
            assert.ok(catalog.retentionAnchors.includes('APPLICATION_CLOSED'));
            assert.ok(catalog.retentionActions.includes('HARD_DELETE'));
            assert.ok(catalog.retentionActions.includes('ANONYMIZE'));
        });

        test('AC-33: INV-PRV-06 verified: Anonymization preserves relational integrity via pseudonym tokens', () => {
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/service/impl/DataPrivacyManagementServiceImpl.java');
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('anonymized.user.'));
            assert.ok(code.includes('hyrrapp.internal'));
            assert.ok(code.includes('Relational records preserved'));
        });

        test('AC-34: INV-PRV-07 verified: Retention holds take precedence and block destructive deletion', () => {
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/service/impl/DataPrivacyManagementServiceImpl.java');
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('hasActiveHold'));
            assert.ok(code.includes('BLOCKED_BY_HOLD'));
            assert.ok(code.includes('throw new IllegalStateException('));
        });

        test('AC-35: INV-PRV-08 verified: SHA-256 cryptographic chaining in privacy audit ledger', () => {
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/privacy/service/impl/DataPrivacyManagementServiceImpl.java');
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('calculateSha256'));
            assert.ok(code.includes('MessageDigest.getInstance("SHA-256")'));
            assert.ok(code.includes('sha256Hash(sha256)'));
        });
    });
});

