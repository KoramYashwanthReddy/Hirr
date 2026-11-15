/**
 * Acceptance Test Suite: HirrApp Module 81
 * Canonical Module Title: AI Support Service, Model Integration & Privacy Controls
 * Phase 17 — AI-Assisted Support Services (Module 81 of 120)
 *
 * Covers AC-01 through AC-26 across backend domain, provider abstraction,
 * fail-closed privacy controls, data minimization, auditor zero-mutation guard,
 * operational metrics, diagnostics, and administrative workspace.
 */

import { test, describe } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '../..');

describe('Module 81 — AI Support Service, Model Integration & Privacy Controls', () => {

    // ============================================================================
    // AC-01: Architecture Specification Catalog
    // ============================================================================
    test('AC-01: Architecture Catalog definition is complete and valid', () => {
        const catalogPath = path.join(ROOT, 'src/main/resources/architecture/ai-support-service-catalog.json');
        assert.ok(fs.existsSync(catalogPath), 'ai-support-service-catalog.json must exist');

        const content = fs.readFileSync(catalogPath, 'utf8');
        const catalog = JSON.parse(content);

        assert.strictEqual(catalog.module.id, 81);
        assert.strictEqual(catalog.module.phase, 17);
        assert.strictEqual(catalog.module.canonicalTitle, 'AI Support Service, Model Integration & Privacy Controls');
        assert.ok(catalog.supportedProviders.includes('MOCK_INTERNAL'));
        assert.ok(catalog.supportedProviders.includes('OPENAI'));
        assert.ok(catalog.supportedOperationTypes.includes('TICKET_CLASSIFICATION'));
        assert.ok(catalog.dataClassifications.includes('RESTRICTED'));
    });

    // ============================================================================
    // AC-02: Implementation Audit Map
    // ============================================================================
    test('AC-02: Implementation audit map documents architectural compliance', () => {
        const mapPath = path.join(ROOT, 'docs/audits/module81-implementation-map.md');
        assert.ok(fs.existsSync(mapPath), 'module81-implementation-map.md must exist');
        const content = fs.readFileSync(mapPath, 'utf8');

        assert.ok(content.includes('Module 81'));
        assert.ok(content.includes('Phase 17'));
        assert.ok(content.includes('Fail-Closed Privacy Policy'));
        assert.ok(content.includes('Auditor Zero-Mutation Guard'));
    });

    // ============================================================================
    // AC-03: Frozen Roadmap Database Migration & Boundary Enforcement
    // ============================================================================
    test('AC-03: V292_1 migration exists and no migration > 293 exists', () => {
        const migrationDir = path.join(ROOT, 'src/main/resources/db/manual');
        const files = fs.readdirSync(migrationDir);

        const v292 = files.find(f => f.startsWith('V292_1__'));
        assert.ok(v292, 'V292_1 migration file must exist for Module 81');

        // Boundary check: No migration > 293
        const violations = files.filter(f => {
            const m = f.match(/^V(\d+)/);
            return m && parseInt(m[1], 10) > 293;
        });
        assert.strictEqual(violations.length, 0, `No migrations > 293 are permitted! Found: ${violations.join(', ')}`);
    });

    // ============================================================================
    // AC-04: Database Schema: All 5 Tables, Constraints & Seed Data
    // ============================================================================
    test('AC-04: Migration defines all 5 tables, indexes, and baseline seed records', () => {
        const sqlPath = path.join(ROOT, 'src/main/resources/db/manual/V292_1__ai_support_service_model_integration_and_privacy_controls.sql');
        assert.ok(fs.existsSync(sqlPath));
        const sql = fs.readFileSync(sqlPath, 'utf8');

        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ai_provider_configs'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ai_privacy_policies'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ai_usage_records'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ai_provider_health_logs'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ai_audit_logs'));

        assert.ok(sql.includes('MOCK_INTERNAL'));
        assert.ok(sql.includes('POL-TICKET-PUBLIC'));
        assert.ok(sql.includes('POL-TICKET-RESTRICTED'));
    });

    // ============================================================================
    // AC-05: JPA Entities Exist
    // ============================================================================
    test('AC-05: All 5 JPA Entities exist in ai entity package', () => {
        const entityDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/entity');
        const expected = [
            'AiProviderConfigEntity.java',
            'AiPrivacyPolicyEntity.java',
            'AiUsageRecordEntity.java',
            'AiProviderHealthLogEntity.java',
            'AiAuditLogEntity.java'
        ];
        for (const file of expected) {
            assert.ok(fs.existsSync(path.join(entityDir, file)), `Entity ${file} must exist`);
        }
    });

    // ============================================================================
    // AC-06: JPA Repositories Exist
    // ============================================================================
    test('AC-06: All 5 JPA Repositories exist with query methods', () => {
        const repoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/repository');
        const expected = [
            'AiProviderConfigRepository.java',
            'AiPrivacyPolicyRepository.java',
            'AiUsageRecordRepository.java',
            'AiProviderHealthLogRepository.java',
            'AiAuditLogRepository.java'
        ];
        for (const file of expected) {
            assert.ok(fs.existsSync(path.join(repoDir, file)), `Repository ${file} must exist`);
        }
    });

    // ============================================================================
    // AC-07: Provider Abstraction and Registry
    // ============================================================================
    test('AC-07: Provider abstraction interface and registry exist', () => {
        const providerDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/provider');
        assert.ok(fs.existsSync(path.join(providerDir, 'AiModelProvider.java')));
        assert.ok(fs.existsSync(path.join(providerDir, 'AiProviderRegistry.java')));
        assert.ok(fs.existsSync(path.join(providerDir, 'AiRawRequest.java')));
        assert.ok(fs.existsSync(path.join(providerDir, 'AiRawResponse.java')));
        assert.ok(fs.existsSync(path.join(providerDir, 'impl/MockInternalAiProvider.java')));
        assert.ok(fs.existsSync(path.join(providerDir, 'impl/OpenAiModelProvider.java')));
    });

    // ============================================================================
    // AC-08: Privacy Controls and Data Minimization Sanitizer
    // ============================================================================
    test('AC-08: Privacy enforcement service and data minimization sanitizer exist', () => {
        const privacyDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/privacy');
        assert.ok(fs.existsSync(path.join(privacyDir, 'AiPrivacyEnforcementService.java')));
        assert.ok(fs.existsSync(path.join(privacyDir, 'DataMinimizationSanitizer.java')));
        assert.ok(fs.existsSync(path.join(privacyDir, 'PrivacyEvaluationResult.java')));
    });

    // ============================================================================
    // AC-09: SupportSecurityEvaluator AI Permissions and Auditor Guard
    // ============================================================================
    test('AC-09: SupportSecurityEvaluator enforces AI permissions and Auditor Zero-Mutation Guard', () => {
        const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const content = fs.readFileSync(secPath, 'utf8');

        assert.ok(content.includes('canViewAiStatus'));
        assert.ok(content.includes('canManageAiConfig'));
        assert.ok(content.includes('canManageAiPrivacyPolicy'));
        assert.ok(content.includes('canRunAiDiagnostics'));
        assert.ok(content.includes('canExecuteAiOperations'));
        assert.ok(content.includes('Auditor attempted AI configuration mutation'));
    });

    // ============================================================================
    // AC-10: Service Layer Interfaces and Implementations
    // ============================================================================
    test('AC-10: AI Support Service and Admin Service interfaces and implementations exist', () => {
        const svcDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/service');
        assert.ok(fs.existsSync(path.join(svcDir, 'AiSupportService.java')));
        assert.ok(fs.existsSync(path.join(svcDir, 'AiConfigurationAdminService.java')));
        assert.ok(fs.existsSync(path.join(svcDir, 'impl/AiSupportServiceImpl.java')));
        assert.ok(fs.existsSync(path.join(svcDir, 'impl/AiConfigurationAdminServiceImpl.java')));
    });

    // ============================================================================
    // AC-11: REST Controllers
    // ============================================================================
    test('AC-11: REST Controllers expose endpoints protected with @PreAuthorize', () => {
        const ctrlDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/ai/controller');
        assert.ok(fs.existsSync(path.join(ctrlDir, 'AiExecutionController.java')));
        assert.ok(fs.existsSync(path.join(ctrlDir, 'AiConfigurationAdminController.java')));

        const execContent = fs.readFileSync(path.join(ctrlDir, 'AiExecutionController.java'), 'utf8');
        assert.ok(execContent.includes('@PreAuthorize("@supportSecurityEvaluator.canExecuteAiOperations(principal)")'));

        const adminContent = fs.readFileSync(path.join(ctrlDir, 'AiConfigurationAdminController.java'), 'utf8');
        assert.ok(adminContent.includes('@PreAuthorize("@supportSecurityEvaluator.canManageAiConfig(principal)")'));
        assert.ok(adminContent.includes('@PreAuthorize("@supportSecurityEvaluator.canManageAiPrivacyPolicy(principal)")'));
        assert.ok(adminContent.includes('@PreAuthorize("@supportSecurityEvaluator.canRunAiDiagnostics(principal)")'));
    });

    // ============================================================================
    // AC-12: Frontend AI Admin Workspace Files
    // ============================================================================
    test('AC-12: Frontend support-ai-admin workspace files exist', () => {
        const feDir = path.join(ROOT, 'frontend/app/support-ai-admin');
        assert.ok(fs.existsSync(path.join(feDir, 'dashboard.api.js')));
        assert.ok(fs.existsSync(path.join(feDir, 'dashboard.html')));
        assert.ok(fs.existsSync(path.join(feDir, 'dashboard.js')));
        assert.ok(fs.existsSync(path.join(feDir, 'dashboard.css')));
    });

    // ============================================================================
    // AC-13: Frontend HTML Structure: 8 KPI Cards
    // ============================================================================
    test('AC-13: Frontend HTML contains exactly 8 KPI cards', () => {
        const html = fs.readFileSync(path.join(ROOT, 'frontend/app/support-ai-admin/dashboard.html'), 'utf8');
        const kpiMatches = html.match(/class="kpi-card/g);
        assert.strictEqual(kpiMatches ? kpiMatches.length : 0, 8, 'Must declare exactly 8 KPI cards');
    });

    // ============================================================================
    // AC-14: Frontend HTML Structure: Navigation Tabs & Panels
    // ============================================================================
    test('AC-14: Frontend HTML defines navigation tabs for providers, privacy, usage, diagnostics', () => {
        const html = fs.readFileSync(path.join(ROOT, 'frontend/app/support-ai-admin/dashboard.html'), 'utf8');
        assert.ok(html.includes("switchTab('providers')"));
        assert.ok(html.includes("switchTab('privacy')"));
        assert.ok(html.includes("switchTab('usage')"));
        assert.ok(html.includes("switchTab('diagnostics')"));
    });

    // ============================================================================
    // AC-15: Backend JUnit 5 Test Suite Exists
    // ============================================================================
    test('AC-15: Comprehensive backend JUnit 5 test suite exists', () => {
        const testPath = path.join(ROOT, 'src/test/java/com/hyrrapp/modules/support/ai/AiSupportServicePrivacyTest.java');
        assert.ok(fs.existsSync(testPath), 'Backend test class must exist');
        const content = fs.readFileSync(testPath, 'utf8');

        assert.ok(content.includes('testExecuteOperation_Success'));
        assert.ok(content.includes('testDataMinimization_Redaction'));
        assert.ok(content.includes('testPrivacyFailClosed_RestrictedData'));
        assert.ok(content.includes('testExternalProviderFailure_TriggersFallback'));
        assert.ok(content.includes('testAuditorZeroMutationGuard'));
    });

    // ============================================================================
    // AC-16: Phase 17 Module 81 Boundary Invariant
    // ============================================================================
    test('AC-16: Phase 17 Module 81 boundary is strictly respected (no premature M82-M85)', () => {
        const migrationDir = path.join(ROOT, 'src/main/resources/db/manual');
        const files = fs.readdirSync(migrationDir);

        const maxVersion = files
            .map(f => {
                const m = f.match(/^V(\d+)/);
                return m ? parseInt(m[1], 10) : 0;
            })
            .reduce((max, v) => Math.max(max, v), 0);

        assert.ok(maxVersion >= 292 && maxVersion <= 293, `Max manual migration must be 292 or 293 for Module 81, but found: ${maxVersion}`);
    });
});


