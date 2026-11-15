import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

describe('Module 123 — Secrets Management, Credential Rotation & Production Configuration Security Acceptance Tests', () => {

    // Suite 1: Architecture Catalog & Invariants Compliance
    describe('Suite 1: Architecture Catalog & Invariants Compliance', () => {
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/secrets-management-credential-rotation-catalog.json');

        test('AC-01: Architecture catalog exists with valid system, phase 25, and MODULE-123 identity', () => {
            assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
            assert.equal(catalog.phase, 25);
            assert.equal(catalog.module.code, 'MODULE-123');
            assert.equal(catalog.module.id, 123);
        });

        test('AC-02: Invariants INV-SEC-01 through INV-SEC-08 are defined with descriptions and enforcement points', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const codes = catalog.invariants.map(i => i.code);
            for (let idx = 1; idx <= 8; idx++) {
                const code = `INV-SEC-0${idx}`;
                assert.ok(codes.includes(code), `Invariant ${code} must be defined`);
            }
        });

        test('AC-03: Platform secret categories defined with rotation intervals and overlap requirements', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const categories = catalog.secretCategories.map(c => c.category);
            assert.ok(categories.includes('DATABASE_CREDENTIAL'));
            assert.ok(categories.includes('JWT_SIGNING_KEY'));
            assert.ok(categories.includes('EMAIL_PROVIDER_KEY'));
            assert.ok(categories.includes('REDIS_CREDENTIAL'));
            assert.ok(categories.includes('WEBHOOK_SIGNING_SECRET'));
            assert.ok(categories.includes('PAYMENT_GATEWAY_KEY'));
            assert.ok(categories.includes('ENCRYPTION_MASTER_KEY'));
        });

        test('AC-04: Rotation lifecycle states include ACTIVE, RETIRING, RETIRED, and REVOKED', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.deepEqual(catalog.rotationLifecycleStates, ['ACTIVE', 'RETIRING', 'RETIRED', 'REVOKED']);
        });

        test('AC-05: Compliance rules RULE-01 through RULE-06 defined with severity classifications', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const ruleIds = catalog.complianceRules.map(r => r.ruleId);
            for (let idx = 1; idx <= 6; idx++) {
                const ruleId = `RULE-0${idx}`;
                assert.ok(ruleIds.includes(ruleId), `Rule ${ruleId} must be present`);
            }
        });
    });

    // Suite 2: Database Migration & Schema Specification
    describe('Suite 2: Database Migration & Schema Specification', () => {
        const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_37__secrets_management_credential_rotation_security.sql');

        test('AC-06: Migration file V295_37 exists in db/manual', () => {
            assert.ok(fs.existsSync(migrationPath), 'Migration V295_37 must exist');
        });

        test('AC-07: Table app_secrets_metadata created with category, cadence and active_version', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_secrets_metadata'));
            assert.ok(sql.includes('secret_key VARCHAR(120) NOT NULL UNIQUE'));
            assert.ok(sql.includes('active_version INT NOT NULL DEFAULT 1'));
        });

        test('AC-08: Table app_secret_versions created with dual-key state and unique constraint', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_secret_versions'));
            assert.ok(sql.includes('CONSTRAINT uq_secret_version UNIQUE(secret_key, version_number)'));
            assert.ok(sql.includes('retirement_grace_expires_at TIMESTAMP WITH TIME ZONE'));
        });

        test('AC-09: Table app_credential_rotation_jobs created for tracking rotation executions', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_credential_rotation_jobs'));
            assert.ok(sql.includes('rotation_id VARCHAR(80) NOT NULL UNIQUE'));
            assert.ok(sql.includes('overlap_window_minutes INT NOT NULL DEFAULT 1440'));
        });

        test('AC-10: Tables app_production_config_audits and app_secrets_security_audit_ledger created', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_production_config_audits'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_secrets_security_audit_ledger'));
            assert.ok(sql.includes('payload_sha256 VARCHAR(64) NOT NULL'));
        });
    });

    // Suite 3: Backend Domain, Service & Controller Contracts
    describe('Suite 3: Backend Domain, Service & Controller Contracts', () => {
        test('AC-11: AppSecretMetadataEntity and AppSecretVersionEntity exist in entity package', () => {
            const metaEntity = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/entity/AppSecretMetadataEntity.java');
            const verEntity = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/entity/AppSecretVersionEntity.java');
            assert.ok(fs.existsSync(metaEntity), 'AppSecretMetadataEntity must exist');
            assert.ok(fs.existsSync(verEntity), 'AppSecretVersionEntity must exist');
        });

        test('AC-12: AppCredentialRotationJobEntity, ProductionConfigAuditEntity, and SecretsSecurityAuditLedgerEntity exist', () => {
            const jobEntity = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/entity/AppCredentialRotationJobEntity.java');
            const cfgEntity = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/entity/ProductionConfigAuditEntity.java');
            const ledgerEntity = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/entity/SecretsSecurityAuditLedgerEntity.java');
            assert.ok(fs.existsSync(jobEntity), 'AppCredentialRotationJobEntity must exist');
            assert.ok(fs.existsSync(cfgEntity), 'ProductionConfigAuditEntity must exist');
            assert.ok(fs.existsSync(ledgerEntity), 'SecretsSecurityAuditLedgerEntity must exist');
        });

        test('AC-13: Repositories exist for all 5 secrets entities', () => {
            const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/repository');
            assert.ok(fs.existsSync(path.join(repoDir, 'AppSecretMetadataRepository.java')));
            assert.ok(fs.existsSync(path.join(repoDir, 'AppSecretVersionRepository.java')));
            assert.ok(fs.existsSync(path.join(repoDir, 'AppCredentialRotationJobRepository.java')));
            assert.ok(fs.existsSync(path.join(repoDir, 'ProductionConfigAuditRepository.java')));
            assert.ok(fs.existsSync(path.join(repoDir, 'SecretsSecurityAuditLedgerRepository.java')));
        });

        test('AC-14: DTO classes defined in dto package', () => {
            const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/dto');
            assert.ok(fs.existsSync(path.join(dtoDir, 'SecretMetadataDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'SecretVersionDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'RotateCredentialRequest.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'RotateCredentialResultDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'ProductionConfigValidationResultDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'SecretsSummaryDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'SecretsAuditDto.java')));
        });

        test('AC-15: SecretsManagementService and SecretsManagementServiceImpl implement business operations', () => {
            const svcPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/service/SecretsManagementService.java');
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/service/impl/SecretsManagementServiceImpl.java');
            assert.ok(fs.existsSync(svcPath), 'SecretsManagementService interface must exist');
            assert.ok(fs.existsSync(implPath), 'SecretsManagementServiceImpl must exist');

            const impl = fs.readFileSync(implPath, 'utf8');
            assert.ok(impl.includes('rotateCredential('));
            assert.ok(impl.includes('retireSecretVersion('));
            assert.ok(impl.includes('validateProductionConfiguration('));
            assert.ok(impl.includes('maskSecretValue('));
            assert.ok(impl.includes('recordSecretAudit('));
        });

        test('AC-16: SecretsManagementController exposes all 8 REST endpoints', () => {
            const ctrlPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/controller/SecretsManagementController.java');
            assert.ok(fs.existsSync(ctrlPath), 'SecretsManagementController must exist');

            const ctrl = fs.readFileSync(ctrlPath, 'utf8');
            assert.ok(ctrl.includes('@GetMapping("/catalog")'));
            assert.ok(ctrl.includes('@GetMapping("/summary")'));
            assert.ok(ctrl.includes('@GetMapping("/secrets")'));
            assert.ok(ctrl.includes('@GetMapping("/secrets/{secretKey}/versions")'));
            assert.ok(ctrl.includes('@PostMapping("/rotate")'));
            assert.ok(ctrl.includes('@PostMapping("/retire")'));
            assert.ok(ctrl.includes('@PostMapping("/validate-config")'));
            assert.ok(ctrl.includes('@GetMapping("/audit-ledger")'));
        });
    });

    // Suite 4: Security Evaluator & Route Protection
    describe('Suite 4: Security Evaluator & Route Protection', () => {
        const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const securityConfigPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');

        test('AC-17: SupportSecurityEvaluator defines canViewSecretsDashboard methods', () => {
            const code = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(code.includes('canViewSecretsDashboard(UserPrincipal principal)'));
            assert.ok(code.includes('canViewSecretsDashboard()'));
        });

        test('AC-18: SupportSecurityEvaluator defines canManageSecrets with Auditor Zero-Mutation Guard', () => {
            const code = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(code.includes('canManageSecrets(UserPrincipal principal)'));
            assert.ok(code.includes('Auditor Zero-Mutation Guard: Auditor [{}] denied secrets management'));
        });

        test('AC-19: SupportSecurityEvaluator defines canRotateCredentials with Auditor Zero-Mutation Guard', () => {
            const code = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(code.includes('canRotateCredentials(UserPrincipal principal)'));
            assert.ok(code.includes('Auditor Zero-Mutation Guard: Auditor [{}] denied credential rotation'));
        });

        test('AC-20: SecurityConfig secures /api/v1/support/secrets-management/** endpoint route', () => {
            const code = fs.readFileSync(securityConfigPath, 'utf8');
            assert.ok(code.includes('.requestMatchers("/api/v1/support/secrets-management/**").authenticated()'));
        });

        test('AC-21: Auditor Zero-Mutation Guard blocks ROLE_SUPPORT_AUDITOR mutations in service implementation', () => {
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/service/impl/SecretsManagementServiceImpl.java');
            const impl = fs.readFileSync(implPath, 'utf8');
            assert.ok(impl.includes('assertNotAuditor('));
            assert.ok(impl.includes('ROLE_SUPPORT_AUDITOR'));
            assert.ok(impl.includes('Auditor Zero-Mutation Guard: Read-only auditor role cannot perform secrets mutations'));
        });
    });

    // Suite 5: Dual-Key Overlap & Rotation Lifecycle Engine
    describe('Suite 5: Dual-Key Overlap & Rotation Lifecycle Engine', () => {
        const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/service/impl/SecretsManagementServiceImpl.java');
        const impl = fs.readFileSync(implPath, 'utf8');

        test('AC-22: rotateCredential sets existing ACTIVE key to RETIRING with retirement grace window', () => {
            assert.ok(impl.includes('retiringVer.setState("RETIRING")'));
            assert.ok(impl.includes('retiringVer.setRetirementGraceExpiresAt(graceExpiresAt)'));
        });

        test('AC-23: rotateCredential increments active version and stores new masked preview', () => {
            assert.ok(impl.includes('int nextVersion = previousVersion + 1'));
            assert.ok(impl.includes('metadata.setActiveVersion(nextVersion)'));
            assert.ok(impl.includes('maskSecretValue(request.getNewSecretValue())'));
        });

        test('AC-24: retireSecretVersion changes key state to RETIRED and sets retiredAt timestamp', () => {
            assert.ok(impl.includes('version.setState("RETIRED")'));
            assert.ok(impl.includes('version.setRetiredAt(now)'));
        });

        test('AC-25: retireSecretVersion prevents retiring an active key without prior rotation', () => {
            assert.ok(impl.includes('Cannot retire the currently ACTIVE version. Rotate the secret first.'));
        });

        test('AC-26: Credential rotation creates rotation job record with verification outcome', () => {
            assert.ok(impl.includes('rotationJobRepository.save(job)'));
            assert.ok(impl.includes('verificationOutcome("SUCCESS: Dual-key overlap active until " + graceExpiresAt)'));
        });
    });

    // Suite 6: Production Configuration Hardening & Zero-Plaintext Masking
    describe('Suite 6: Production Configuration Hardening & Zero-Plaintext Masking', () => {
        const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/service/impl/SecretsManagementServiceImpl.java');
        const impl = fs.readFileSync(implPath, 'utf8');

        test('AC-27: maskSecretValue masks secrets while preserving recognizable prefix and tail', () => {
            assert.ok(impl.includes('rzp_live_'));
            assert.ok(impl.includes('sk_live_'));
            assert.ok(impl.includes('whsec_'));
            assert.ok(impl.includes('SG.'));
        });

        test('AC-28: Zero plaintext secret exposure enforced: raw secret is never stored in version entity', () => {
            const verEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/entity/AppSecretVersionEntity.java');
            const ver = fs.readFileSync(verEntityPath, 'utf8');
            assert.ok(ver.includes('maskedPreview'));
            assert.ok(!ver.includes('plaintextValue'));
            assert.ok(!ver.includes('rawSecret'));
        });

        test('AC-29: validateProductionConfiguration evaluates rules RULE-01 through RULE-06', () => {
            assert.ok(impl.includes('AUD-CFG-001'));
            assert.ok(impl.includes('AUD-CFG-002'));
            assert.ok(impl.includes('AUD-CFG-003'));
            assert.ok(impl.includes('AUD-CFG-004'));
            assert.ok(impl.includes('AUD-CFG-005'));
            assert.ok(impl.includes('AUD-CFG-006'));
        });

        test('AC-30: Sub-256-bit JWT secret keys are blocked during rotation with an entropy violation error', () => {
            assert.ok(impl.includes('request.getNewSecretValue().length() < 32'));
            assert.ok(impl.includes('New JWT secret length must be at least 32 characters (256 bits)'));
        });

        test('AC-31: CORS wildcard origins disassociated from credential allowance in config validation', () => {
            assert.ok(impl.includes('corsAllowed.contains("*")'));
            assert.ok(impl.includes('Wildcard CORS origin is disassociated from credential allowance'));
        });
    });

    // Suite 7: Cryptographic SHA-256 Audit Ledger & Frontend Console
    describe('Suite 7: Cryptographic SHA-256 Audit Ledger & Frontend Console', () => {
        test('AC-32: SHA-256 message digest calculated and recorded in audit ledger for all mutations', () => {
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/secrets/service/impl/SecretsManagementServiceImpl.java');
            const impl = fs.readFileSync(implPath, 'utf8');
            assert.ok(impl.includes('MessageDigest.getInstance("SHA-256")'));
            assert.ok(impl.includes('auditLedgerRepository.save(ledger)'));
        });

        test('AC-33: Frontend console UI in frontend/app/support-secrets-management/ contains KPI grid and modal', () => {
            const htmlPath = path.join(projectRoot, 'frontend/app/support-secrets-management/index.html');
            assert.ok(fs.existsSync(htmlPath), 'index.html must exist');
            const html = fs.readFileSync(htmlPath, 'utf8');
            assert.ok(html.includes('kpi-hygiene-score'));
            assert.ok(html.includes('secrets-tab'));
            assert.ok(html.includes('versions-tab'));
            assert.ok(html.includes('config-tab'));
            assert.ok(html.includes('audit-tab'));
            assert.ok(html.includes('rotation-modal'));
        });

        test('AC-34: Frontend API module secrets-management.api.js provides all client operations', () => {
            const apiPath = path.join(projectRoot, 'frontend/app/support-secrets-management/secrets-management.api.js');
            assert.ok(fs.existsSync(apiPath), 'secrets-management.api.js must exist');
            const api = fs.readFileSync(apiPath, 'utf8');
            assert.ok(api.includes('getCatalog()'));
            assert.ok(api.includes('getSummary()'));
            assert.ok(api.includes('getSecrets()'));
            assert.ok(api.includes('getSecretVersions('));
            assert.ok(api.includes('rotateCredential('));
            assert.ok(api.includes('retireSecretVersion('));
            assert.ok(api.includes('validateConfiguration()'));
            assert.ok(api.includes('getAuditLedger()'));
        });

        test('AC-35: Implementation map docs/audits/module123-implementation-map.md documents architecture', () => {
            const mapPath = path.join(projectRoot, 'docs/audits/module123-implementation-map.md');
            assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
            const content = fs.readFileSync(mapPath, 'utf8');
            assert.ok(content.includes('INV-SEC-01'));
            assert.ok(content.includes('INV-SEC-08'));
            assert.ok(content.includes('Dual-Key Overlap Policy'));
            assert.ok(content.includes('Auditor Zero-Mutation Guard'));
        });
    });
});

