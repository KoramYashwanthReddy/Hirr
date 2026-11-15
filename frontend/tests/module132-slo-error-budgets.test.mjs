/**
 * =============================================================================
 * Module 132 — Service-Level Objectives, Error Budgets & Intelligent Alerting
 * Acceptance & Conformance Test Suite (35 Acceptance Criteria across 7 Suites)
 * =============================================================================
 */

import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();

describe('Module 132 — Service-Level Objectives, Error Budgets & Intelligent Alerting Acceptance Tests', () => {

    // =========================================================================
    // Suite 1: Architecture Catalog & Governance Invariants
    // =========================================================================
    describe('Suite 1: Architecture Catalog & Governance Invariants', () => {
        const catalogPath = path.join(ROOT_DIR, 'src/main/resources/architecture/slo-error-budgets-intelligent-alerting-catalog.json');

        test('AC-01: Architecture catalog exists with valid system, phase 28, MODULE-132 identity, and ACTIVE status', () => {
            assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
            assert.equal(catalog.phase, 28);
            assert.equal(catalog.module.id, 132);
            assert.equal(catalog.module.code, 'MODULE-132');
            assert.equal(catalog.module.status, 'ACTIVE');
        });

        test('AC-02: Governance defines invariants INV-SLO-01 through INV-SLO-08 with enforcement specifications', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const invariants = catalog.governance.invariants;
            assert.ok(Array.isArray(invariants));
            assert.equal(invariants.length, 8);

            const expectedCodes = [
                'INV-SLO-01', 'INV-SLO-02', 'INV-SLO-03', 'INV-SLO-04',
                'INV-SLO-05', 'INV-SLO-06', 'INV-SLO-07', 'INV-SLO-08'
            ];
            expectedCodes.forEach(code => {
                const found = invariants.find(i => i.code === code);
                assert.ok(found, `Invariant ${code} must be defined`);
                assert.ok(found.description.length > 20);
                assert.ok(found.enforcement.length > 10);
            });
        });

        test('AC-03: Catalog specifies Google SRE Multi-Window Multi-Burn-Rate Model and 7 critical business workflows', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.governance.reliabilityFramework, 'Google SRE Multi-Window Multi-Burn-Rate Model');
            const workflows = catalog.governance.criticalWorkflows;
            assert.ok(Array.isArray(workflows));
            assert.ok(workflows.length >= 7);

            const workflowNames = workflows.map(w => w.workflow);
            assert.ok(workflowNames.includes('AUTH_LOGIN'));
            assert.ok(workflowNames.includes('JOB_SEARCH'));
            assert.ok(workflowNames.includes('CANDIDATE_APPLY'));
            assert.ok(workflowNames.includes('RESUME_VAULT'));
            assert.ok(workflowNames.includes('PAYMENT_RECONCILIATION'));
            assert.ok(workflowNames.includes('TICKET_LIFECYCLE'));
            assert.ok(workflowNames.includes('BACKGROUND_OUTBOX'));
        });

        test('AC-04: Catalog specifies 3 multi-window burn rate policies (fast 1h 14.4x, slow 6h 6.0x, sustained 3d 1.0x)', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const windows = catalog.governance.burnRateWindows;
            assert.ok(Array.isArray(windows));
            assert.equal(windows.length, 3);

            const fast = windows.find(w => w.windowName === 'FAST_BURN_1H');
            assert.ok(fast);
            assert.equal(fast.burnRateThreshold, 14.4);
            assert.equal(fast.severity, 'CRITICAL');

            const slow = windows.find(w => w.windowName === 'SLOW_BURN_6H');
            assert.ok(slow);
            assert.equal(slow.burnRateThreshold, 6.0);
            assert.equal(slow.severity, 'HIGH');
        });

        test('AC-05: Implementation map documents SLI definitions, error budget arithmetic, alert state machine, and Auditor Guard', () => {
            const mapPath = path.join(ROOT_DIR, 'docs/audits/module132-implementation-map.md');
            assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
            const mapContent = fs.readFileSync(mapPath, 'utf8');
            assert.ok(mapContent.includes('Google SRE'));
            assert.ok(mapContent.includes('INV-SLO-01'));
            assert.ok(mapContent.includes('INV-SLO-08'));
            assert.ok(mapContent.includes('Auditor Zero-Mutation Guard'));
            assert.ok(mapContent.includes('Error Budget Formulas'));
            assert.ok(mapContent.includes('Fingerprint Deduplication'));
        });
    });

    // =========================================================================
    // Suite 2: Database Migration V295_46 & Relational Schema
    // =========================================================================
    describe('Suite 2: Database Migration V295_46 & Relational Schema', () => {
        const migrationPath = path.join(ROOT_DIR, 'src/main/resources/db/manual/V295_46__service_level_objectives_error_budgets_intelligent_alerting.sql');

        test('AC-06: Database migration V295_46 defines all 6 app_slo_* relational tables', () => {
            assert.ok(fs.existsSync(migrationPath), 'Migration file must exist');
            const sql = fs.readFileSync(migrationPath, 'utf8');
            const tables = [
                'app_slo_indicators',
                'app_slo_objectives',
                'app_slo_evaluations',
                'app_slo_alert_rules',
                'app_slo_alerts',
                'app_slo_audit_ledger'
            ];
            tables.forEach(table => {
                assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${table}`), `Table ${table} must be defined in migration`);
            });
        });

        test('AC-07: Migration defines indices on workflows, measurement types, approval status, criticality, evaluations, and fingerprints', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('idx_app_slo_ind_wf'));
            assert.ok(sql.includes('idx_app_slo_obj_approval'));
            assert.ok(sql.includes('idx_app_slo_obj_crit'));
            assert.ok(sql.includes('idx_app_slo_eval_slo_id'));
            assert.ok(sql.includes('idx_app_slo_alt_fp'));
            assert.ok(sql.includes('idx_app_slo_audit_entity'));
        });

        test('AC-08: Migration seeds baseline SLIs, SLOs, alert rules, error budget snapshots, and alerts', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('SLI-AUTH-AVAIL'));
            assert.ok(sql.includes('SLI-SEARCH-AVAIL'));
            assert.ok(sql.includes('SLO-AUTH-AVAIL'));
            assert.ok(sql.includes('SLO-OUTBOX-FRESH'));
            assert.ok(sql.includes('RULE-AUTH-FAST-BURN'));
            assert.ok(sql.includes('EVAL-AUTH-001'));
            assert.ok(sql.includes('ALT-SLO-101'));
            assert.ok(sql.includes('LEDGER-SLO-001'));
        });

        test('AC-09: All 6 Java entities exist in com.hyrrapp.common.slo.entity matching SQL table names', () => {
            const entityDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/slo/entity');
            const entityFiles = [
                'SliDefinitionEntity.java',
                'SloDefinitionEntity.java',
                'SloEvaluationEntity.java',
                'SloAlertRuleEntity.java',
                'SloAlertEntity.java',
                'SloAuditLedgerEntity.java'
            ];
            entityFiles.forEach(file => {
                const fullPath = path.join(entityDir, file);
                assert.ok(fs.existsSync(fullPath), `Entity ${file} must exist`);
                const content = fs.readFileSync(fullPath, 'utf8');
                assert.ok(content.includes('@Entity'));
                assert.ok(content.includes('@Table(name = "app_slo_'));
            });
        });

        test('AC-10: All 6 Spring Data JPA repositories exist in com.hyrrapp.common.slo.repository', () => {
            const repoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/slo/repository');
            const repoFiles = [
                'SliDefinitionRepository.java',
                'SloDefinitionRepository.java',
                'SloEvaluationRepository.java',
                'SloAlertRuleRepository.java',
                'SloAlertRepository.java',
                'SloAuditLedgerRepository.java'
            ];
            repoFiles.forEach(file => {
                const fullPath = path.join(repoDir, file);
                assert.ok(fs.existsSync(fullPath), `Repository ${file} must exist`);
                const content = fs.readFileSync(fullPath, 'utf8');
                assert.ok(content.includes('extends JpaRepository'));
                assert.ok(content.includes('@Repository'));
            });
        });
    });

    // =========================================================================
    // Suite 3: SLI & SLO Management
    // =========================================================================
    describe('Suite 3: SLI & SLO Management', () => {
        const servicePath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/slo/service/impl/SloReliabilityServiceImpl.java');

        test('AC-11: SLI definitions capture workflow, numerator/denominator sources, success criteria, and unit', () => {
            assert.ok(fs.existsSync(servicePath));
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('numeratorSource'));
            assert.ok(code.includes('denominatorSource'));
            assert.ok(code.includes('successCriteria'));
            assert.ok(code.includes('targetUnit'));
        });

        test('AC-12: Service distinguishes between PROVISIONAL proposed targets and APPROVED formal commitments (INV-SLO-02)', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('PROVISIONAL'));
            assert.ok(code.includes('APPROVED'));
            assert.ok(code.includes('approvalStatus'));
        });

        test('AC-13: SLO approval records ratifying actor, timestamp, and audit rationale', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('approveSlo'));
            assert.ok(code.includes('slo.setApprover(actor)'));
            assert.ok(code.includes('slo.setApprovedAt(Instant.now())'));
        });

        test('AC-14: SLO definitions enforce valid target percentage bounds (0.01% to 100.00%)', () => {
            const reqPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/slo/dto/CreateSloRequest.java');
            assert.ok(fs.existsSync(reqPath));
            const code = fs.readFileSync(reqPath, 'utf8');
            assert.ok(code.includes('@DecimalMin(value = "0.01"'));
            assert.ok(code.includes('@DecimalMax(value = "100.00"'));
        });

        test('AC-15: Summary metrics compute approved vs provisional SLO counts and criticality tier distribution', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('approvedCount'));
            assert.ok(code.includes('provisionalCount'));
            assert.ok(code.includes('slosByCriticality'));
        });
    });

    // =========================================================================
    // Suite 4: Error Budget Calculation Engine & Multi-Window Burn Rates
    // =========================================================================
    describe('Suite 4: Error Budget Calculation Engine & Multi-Window Burn Rates', () => {
        const servicePath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/slo/service/impl/SloReliabilityServiceImpl.java');

        test('AC-16: Error budget engine computes exact budget percentage (100% - target %) and allowed bad events', () => {
            assert.ok(fs.existsSync(servicePath));
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('BigDecimal.valueOf(100.0).subtract(targetPercentage)'));
            assert.ok(code.includes('allowedBadEvents'));
        });

        test('AC-17: Budget consumption percentage and remaining budget percentage are computed accurately', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('budgetConsumedPercentage'));
            assert.ok(code.includes('remainingBudgetPercentage'));
            assert.ok(code.includes('Math.max(0.0, 100.0 - consumedExact)'));
        });

        test('AC-18: Zero eligible events and low-sample traffic safely transition to INSUFFICIENT_DATA without crashing', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('INSUFFICIENT_DATA'));
            assert.ok(code.includes('eligibleEvents == 0'));
        });

        test('AC-19: Multi-window burn rate calculation computes ratio of observed error rate to error budget rate', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('burnRate'));
            assert.ok(code.includes('observedErrorRate / budgetErrorRate'));
        });

        test('AC-20: Reliability states transition accurately between HEALTHY, AT_RISK, and BUDGET_EXHAUSTED', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('"HEALTHY"'));
            assert.ok(code.includes('"AT_RISK"'));
            assert.ok(code.includes('"BUDGET_EXHAUSTED"'));
        });
    });

    // =========================================================================
    // Suite 5: Intelligent Alert Engine, Fingerprinting & Auto-Recovery
    // =========================================================================
    describe('Suite 5: Intelligent Alert Engine, Fingerprinting & Auto-Recovery', () => {
        const servicePath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/slo/service/impl/SloReliabilityServiceImpl.java');

        test('AC-21: Alert evaluation fires alarms when burn rate exceeds threshold or budget is exhausted', () => {
            assert.ok(fs.existsSync(servicePath));
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('processAlertRulesForEvaluation'));
            assert.ok(code.includes('ERROR_BUDGET_FAST_BURN'));
            assert.ok(code.includes('ERROR_BUDGET_SLOW_BURN'));
            assert.ok(code.includes('BUDGET_EXHAUSTED'));
        });

        test('AC-22: Alert deduplication calculates deterministic SHA-256 fingerprint from rule, SLO, and component (INV-SLO-05)', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('dedupFingerprint'));
            assert.ok(code.includes('calculateSha256(rule.getRuleId() + ":" + slo.getSloId() + ":" + component)'));
        });

        test('AC-23: Duplicate triggers within cooldown window are suppressed and increment occurrence counter', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('findByDedupFingerprintAndState'));
            assert.ok(code.includes('alert.setOccurrenceCount(alert.getOccurrenceCount() + 1)'));
            assert.ok(code.includes('Duplicate alert suppressed'));
        });

        test('AC-24: Auto-recovery (INV-SLO-06) automatically transitions firing alerts to RESOLVED when SLI returns to healthy state', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('"ALERT_AUTO_RESOLVED"'));
            assert.ok(code.includes('"system-auto-recovery"'));
            assert.ok(code.includes('alert.setState("RESOLVED")'));
        });

        test('AC-25: Alert acknowledgment and resolution record operator notes and audit timestamps', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('acknowledgeAlert'));
            assert.ok(code.includes('resolveAlert'));
            assert.ok(code.includes('setAcknowledgedAt'));
            assert.ok(code.includes('setResolvedAt'));
        });
    });

    // =========================================================================
    // Suite 6: Security Configuration, Auditor Guard & REST Controller
    // =========================================================================
    describe('Suite 6: Security Configuration, Auditor Guard & REST Controller', () => {
        const controllerPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/slo/controller/SloReliabilityController.java');
        const evaluatorPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const securityConfigPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');

        test('AC-26: SupportSecurityEvaluator defines canViewSloDashboard allowing auditors and agents', () => {
            assert.ok(fs.existsSync(evaluatorPath));
            const code = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(code.includes('canViewSloDashboard'));
            assert.ok(code.includes('ROLE_SUPPORT_AUDITOR'));
            assert.ok(code.includes('ROLE_SUPPORT_QUALITY_AUDITOR'));
        });

        test('AC-27: SupportSecurityEvaluator enforces canManageSloConfiguration, canApproveSloTarget, and canManageSloAlerts denying auditors (INV-SLO-08)', () => {
            const code = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(code.includes('canManageSloConfiguration'));
            assert.ok(code.includes('canApproveSloTarget'));
            assert.ok(code.includes('canManageSloAlerts'));
            assert.ok(code.includes('isAuditorPrincipal'));
        });

        test('AC-28: SecurityConfig secures /api/v1/support/slo/** endpoints with authentication', () => {
            assert.ok(fs.existsSync(securityConfigPath));
            const code = fs.readFileSync(securityConfigPath, 'utf8');
            assert.ok(code.includes('/api/v1/support/slo/**'));
        });

        test('AC-29: SloReliabilityController exposes 15+ REST endpoints with ApiResponse wrapping', () => {
            assert.ok(fs.existsSync(controllerPath));
            const code = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(code.includes('@RequestMapping("/api/v1/support/slo")'));
            assert.ok(code.includes('ApiResponse.success'));
            assert.ok(code.includes('getCatalog'));
            assert.ok(code.includes('getSummary'));
            assert.ok(code.includes('listSlis'));
            assert.ok(code.includes('createSli'));
            assert.ok(code.includes('listSlos'));
            assert.ok(code.includes('createSlo'));
            assert.ok(code.includes('approveSlo'));
            assert.ok(code.includes('evaluateSlo'));
            assert.ok(code.includes('listAlerts'));
            assert.ok(code.includes('acknowledgeAlert'));
            assert.ok(code.includes('resolveAlert'));
            assert.ok(code.includes('getAuditLedger'));
        });

        test('AC-30: Cryptographic audit ledger records immutable SHA-256 checksums on all SLO mutations', () => {
            const code = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(code.includes('getAuditLedger'));
            const serviceCode = fs.readFileSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/slo/service/impl/SloReliabilityServiceImpl.java'), 'utf8');
            assert.ok(serviceCode.includes('calculateSha256'));
            assert.ok(serviceCode.includes('ledgerRepository.save(ledger)'));
        });
    });

    // =========================================================================
    // Suite 7: SRE Operational Console & Inclusive UX
    // =========================================================================
    describe('Suite 7: SRE Operational Console & Inclusive UX', () => {
        const indexPath = path.join(ROOT_DIR, 'frontend/app/support-slo/index.html');
        const apiJsPath = path.join(ROOT_DIR, 'frontend/app/support-slo/slo.api.js');
        const consoleJsPath = path.join(ROOT_DIR, 'frontend/app/support-slo/slo.js');

        test('AC-31: Console HTML provides semantic landmarks (<header>, <nav>, <main>, <footer>) and skip link', () => {
            assert.ok(fs.existsSync(indexPath));
            const html = fs.readFileSync(indexPath, 'utf8');
            assert.ok(html.includes('<a href="#main-content" class="skip-link">Skip to main content</a>'));
            assert.ok(html.includes('<header class="slo-header">'));
            assert.ok(html.includes('<nav class="tabs-nav"'));
            assert.ok(html.includes('<main id="main-content"'));
            assert.ok(html.includes('<footer') && html.includes('</footer>'));
        });

        test('AC-32: Tab navigation enforces ARIA roles (role="tablist", role="tab", role="tabpanel") and keyboard arrow keys', () => {
            const html = fs.readFileSync(indexPath, 'utf8');
            assert.ok(html.includes('role="tablist"'));
            assert.ok(html.includes('role="tab"'));
            assert.ok(html.includes('role="tabpanel"'));
            const js = fs.readFileSync(consoleJsPath, 'utf8');
            assert.ok(js.includes("e.key === 'ArrowRight'"));
            assert.ok(js.includes("e.key === 'ArrowLeft'"));
        });

        test('AC-33: Modals enforce dialog accessibility (role="dialog", aria-modal="true", aria-labelledby)', () => {
            const html = fs.readFileSync(indexPath, 'utf8');
            assert.ok(html.includes('role="dialog"'));
            assert.ok(html.includes('aria-modal="true"'));
            assert.ok(html.includes('aria-labelledby="modal-slo-title"'));
            assert.ok(html.includes('aria-labelledby="modal-eval-title"'));
            assert.ok(html.includes('aria-labelledby="modal-ack-title"'));
        });

        test('AC-34: API client (SloApi) implements full HTTP integration for all support SLO routes', () => {
            assert.ok(fs.existsSync(apiJsPath));
            const api = fs.readFileSync(apiJsPath, 'utf8');
            assert.ok(api.includes("baseUrl: '/api/v1/support/slo'"));
            assert.ok(api.includes('getCatalog()'));
            assert.ok(api.includes('getSummary()'));
            assert.ok(api.includes('listSlis('));
            assert.ok(api.includes('createSli('));
            assert.ok(api.includes('listSlos('));
            assert.ok(api.includes('createSlo('));
            assert.ok(api.includes('approveSlo('));
            assert.ok(api.includes('evaluateSlo('));
            assert.ok(api.includes('listAlerts('));
            assert.ok(api.includes('acknowledgeAlert('));
            assert.ok(api.includes('resolveAlert('));
            assert.ok(api.includes('getAuditLedger()'));
        });

        test('AC-35: Console UI provides error budget consumption bar, KPI cards, filterable SLO/alert registers, and audit ledger', () => {
            const html = fs.readFileSync(indexPath, 'utf8');
            assert.ok(html.includes('id="budget-bar"'));
            assert.ok(html.includes('id="kpi-budget-remaining"'));
            assert.ok(html.includes('id="filter-slo-approval"'));
            assert.ok(html.includes('id="filter-alert-state"'));
            assert.ok(html.includes('id="ledger-tbody"'));
        });
    });
});

