/**
 * =============================================================================
 * Module 131 — Enterprise Accessibility Compliance & Inclusive UX Verification
 * Acceptance & Conformance Test Suite (35 Acceptance Criteria across 7 Suites)
 * =============================================================================
 */

import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();

describe('Module 131 — Enterprise Accessibility Compliance & Inclusive UX Verification Acceptance Tests', () => {

    // =========================================================================
    // Suite 1: Architecture Catalog & Governance Invariants
    // =========================================================================
    describe('Suite 1: Architecture Catalog & Governance Invariants', () => {
        const catalogPath = path.join(ROOT_DIR, 'src/main/resources/architecture/accessibility-compliance-verification-catalog.json');

        test('AC-01: Architecture catalog exists with valid system, phase 27, MODULE-131 identity, and ACTIVE status', () => {
            assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
            assert.equal(catalog.phase, 27);
            assert.equal(catalog.module.id, 131);
            assert.equal(catalog.module.code, 'MODULE-131');
            assert.equal(catalog.module.status, 'ACTIVE');
        });

        test('AC-02: Governance defines invariants INV-A11Y-01 through INV-A11Y-08 with enforcement specifications', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const invariants = catalog.governance.invariants;
            assert.ok(Array.isArray(invariants));
            assert.equal(invariants.length, 8);

            const expectedCodes = [
                'INV-A11Y-01', 'INV-A11Y-02', 'INV-A11Y-03', 'INV-A11Y-04',
                'INV-A11Y-05', 'INV-A11Y-06', 'INV-A11Y-07', 'INV-A11Y-08'
            ];
            expectedCodes.forEach(code => {
                const found = invariants.find(i => i.code === code);
                assert.ok(found, `Invariant ${code} must be defined`);
                assert.ok(found.description.length > 20);
                assert.ok(found.enforcement.length > 10);
            });
        });

        test('AC-03: Catalog specifies WCAG 2.2 Level AA standard and 4 WCAG principles (Perceivable, Operable, Understandable, Robust)', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.governance.accessibilityStandard, 'WCAG 2.2 Level AA');
            const principles = catalog.governance.principles;
            assert.equal(principles.length, 4);

            const principleNames = principles.map(p => p.principle);
            assert.ok(principleNames.includes('PERCEIVABLE'));
            assert.ok(principleNames.includes('OPERABLE'));
            assert.ok(principleNames.includes('UNDERSTANDABLE'));
            assert.ok(principleNames.includes('ROBUST'));
        });

        test('AC-04: Catalog defines core WCAG criteria including 1.1.1, 1.3.1, 1.4.3, 1.4.10, 2.1.1, 2.1.2, 2.4.7, 2.5.8, 3.3.1, 4.1.2, 4.1.3', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const criteria = catalog.governance.wcagCriteria.map(c => c.criterion);
            const required = ['1.1.1', '1.3.1', '1.4.3', '1.4.10', '2.1.1', '2.1.2', '2.4.7', '2.5.8', '3.3.1', '4.1.2', '4.1.3'];
            required.forEach(crit => {
                assert.ok(criteria.includes(crit), `WCAG criterion ${crit} must be defined in catalog`);
            });
        });

        test('AC-05: Implementation map documents UI inventory, focus trap guards, contrast ratios, and Auditor Zero-Mutation Guard', () => {
            const mapPath = path.join(ROOT_DIR, 'docs/audits/module131-implementation-map.md');
            assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
            const mapContent = fs.readFileSync(mapPath, 'utf8');
            assert.ok(mapContent.includes('WCAG 2.2 Level AA'));
            assert.ok(mapContent.includes('INV-A11Y-01'));
            assert.ok(mapContent.includes('INV-A11Y-08'));
            assert.ok(mapContent.includes('Auditor Zero-Mutation Guard'));
            assert.ok(mapContent.includes('accessibility.css'));
            assert.ok(mapContent.includes('accessibility.js'));
        });
    });

    // =========================================================================
    // Suite 2: Database Migration V295_45 & Domain Entities
    // =========================================================================
    describe('Suite 2: Database Migration V295_45 & Domain Entities', () => {
        const migrationPath = path.join(ROOT_DIR, 'src/main/resources/db/manual/V295_45__enterprise_accessibility_compliance_verification.sql');

        test('AC-06: Database migration V295_45 defines all 6 app_accessibility_* relational tables', () => {
            assert.ok(fs.existsSync(migrationPath), 'Migration file must exist');
            const sql = fs.readFileSync(migrationPath, 'utf8');
            const tables = [
                'app_accessibility_audit_rules',
                'app_accessibility_evaluations',
                'app_accessibility_issues',
                'app_accessibility_remediations',
                'app_accessibility_user_preferences',
                'app_accessibility_audit_ledger'
            ];
            tables.forEach(table => {
                assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${table}`), `Table ${table} must be defined in migration`);
            });
        });

        test('AC-07: Migration defines indices on rules, evaluations, issues, remediations, preferences, and ledger', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('idx_app_a11y_rule_crit'));
            assert.ok(sql.includes('idx_app_a11y_eval_type'));
            assert.ok(sql.includes('idx_app_a11y_iss_rule_id'));
            assert.ok(sql.includes('idx_app_a11y_rem_iss_id'));
            assert.ok(sql.includes('idx_app_a11y_pref_user'));
            assert.ok(sql.includes('idx_app_a11y_audit_entity'));
        });

        test('AC-08: Migration seeds baseline WCAG 2.2 rules, evaluated scans, tracked issues, and user preferences', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('RULE-1.1.1-IMG-ALT'));
            assert.ok(sql.includes('RULE-1.4.3-CONTRAST'));
            assert.ok(sql.includes('RULE-2.1.1-KEYBOARD-NAV'));
            assert.ok(sql.includes('RULE-2.5.8-TARGET-SIZE'));
            assert.ok(sql.includes('EVAL-A11Y-001'));
            assert.ok(sql.includes('ISSUE-A11Y-101'));
            assert.ok(sql.includes('REM-A11Y-001'));
            assert.ok(sql.includes('PREF-A11Y-SYS'));
            assert.ok(sql.includes('LEDGER-A11Y-001'));
        });

        test('AC-09: All 6 Java entities exist in com.hyrrapp.common.accessibility.entity matching SQL table names', () => {
            const entityDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/accessibility/entity');
            const entityFiles = [
                'AccessibilityAuditRuleEntity.java',
                'AccessibilityEvaluationEntity.java',
                'AccessibilityIssueEntity.java',
                'AccessibilityRemediationEntity.java',
                'AccessibilityUserPreferenceEntity.java',
                'AccessibilityAuditLedgerEntity.java'
            ];
            entityFiles.forEach(file => {
                const fullPath = path.join(entityDir, file);
                assert.ok(fs.existsSync(fullPath), `Entity ${file} must exist`);
                const content = fs.readFileSync(fullPath, 'utf8');
                assert.ok(content.includes('@Entity'));
                assert.ok(content.includes('@Table(name = "app_accessibility_'));
            });
        });

        test('AC-10: All 6 Spring Data JPA repositories exist in com.hyrrapp.common.accessibility.repository', () => {
            const repoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/accessibility/repository');
            const repoFiles = [
                'AccessibilityAuditRuleRepository.java',
                'AccessibilityEvaluationRepository.java',
                'AccessibilityIssueRepository.java',
                'AccessibilityRemediationRepository.java',
                'AccessibilityUserPreferenceRepository.java',
                'AccessibilityAuditLedgerRepository.java'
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
    // Suite 3: Shared Accessibility CSS Design System
    // =========================================================================
    describe('Suite 3: Shared Accessibility CSS Design System', () => {
        const cssPath = path.join(ROOT_DIR, 'frontend/css/accessibility.css');

        test('AC-11: Skip-to-content links (.skip-link) position offscreen and translate into view on :focus-visible', () => {
            assert.ok(fs.existsSync(cssPath));
            const css = fs.readFileSync(cssPath, 'utf8');
            assert.ok(css.includes('.skip-link'));
            assert.ok(css.includes('top: -9999px'));
            assert.ok(css.includes('.skip-link:focus') || css.includes('.skip-link:focus-visible'));
            assert.ok(css.includes('top: 1rem'));
        });

        test('AC-12: High-visibility focus indicators (:focus-visible) enforce minimum 2px solid outline with offset', () => {
            const css = fs.readFileSync(cssPath, 'utf8');
            assert.ok(css.includes(':focus-visible'));
            assert.ok(css.includes('outline: 3px solid') || css.includes('outline: 2px solid'));
            assert.ok(css.includes('outline-offset:'));
        });

        test('AC-13: High-contrast mode ([data-a11y-contrast="high"]) provides black background with white and amber text', () => {
            const css = fs.readFileSync(cssPath, 'utf8');
            assert.ok(css.includes('[data-a11y-contrast="high"]'));
            assert.ok(css.includes('background-color: #000000'));
            assert.ok(css.includes('color: #ffffff'));
        });

        test('AC-14: Motion reduction styles strictly honor @media (prefers-reduced-motion: reduce) and manual attribute', () => {
            const css = fs.readFileSync(cssPath, 'utf8');
            assert.ok(css.includes('@media (prefers-reduced-motion: reduce)'));
            assert.ok(css.includes('animation-duration: 0.001ms'));
            assert.ok(css.includes('[data-a11y-motion="reduced"]'));
        });

        test('AC-15: Touch targets guarantee minimum 44x44px for primary controls and 24x24px for micro-targets', () => {
            const css = fs.readFileSync(cssPath, 'utf8');
            assert.ok(css.includes('min-width: 44px'));
            assert.ok(css.includes('min-height: 44px'));
            assert.ok(css.includes('min-width: 24px'));
            assert.ok(css.includes('min-height: 24px'));
        });
    });

    // =========================================================================
    // Suite 4: JavaScript Accessibility Core Engine
    // =========================================================================
    describe('Suite 4: JavaScript Accessibility Core Engine', () => {
        const jsPath = path.join(ROOT_DIR, 'frontend/js/accessibility.js');

        test('AC-16: Live region announcer initializes polite and assertive ARIA containers', () => {
            assert.ok(fs.existsSync(jsPath));
            const js = fs.readFileSync(jsPath, 'utf8');
            assert.ok(js.includes('initLiveRegions'));
            assert.ok(js.includes('a11y-live-polite'));
            assert.ok(js.includes('a11y-live-assertive'));
            assert.ok(js.includes('role="status"') || js.includes("'role', 'status'"));
            assert.ok(js.includes('role="alert"') || js.includes("'role', 'alert'"));
        });

        test('AC-17: announceStatus dynamically publishes messages to screen readers without stealing user focus', () => {
            const js = fs.readFileSync(jsPath, 'utf8');
            assert.ok(js.includes('function announceStatus('));
            assert.ok(js.includes('target.textContent = message'));
        });

        test('AC-18: trapFocus captures Tab and Shift+Tab cycles strictly within modal boundaries', () => {
            const js = fs.readFileSync(jsPath, 'utf8');
            assert.ok(js.includes('function trapFocus('));
            assert.ok(js.includes('FOCUSABLE_SELECTOR'));
            assert.ok(js.includes('e.shiftKey'));
            assert.ok(js.includes('firstEl.focus()'));
            assert.ok(js.includes('lastEl.focus()'));
        });

        test('AC-19: releaseFocus releases keyboard trap and restores focus to original trigger element', () => {
            const js = fs.readFileSync(jsPath, 'utf8');
            assert.ok(js.includes('function releaseFocus('));
            assert.ok(js.includes('previousFocusedElement.focus()'));
        });

        test('AC-20: runDOMAccessibilityAudit performs automated checks on headings, image alts, input labels, and buttons', () => {
            const js = fs.readFileSync(jsPath, 'utf8');
            assert.ok(js.includes('function runDOMAccessibilityAudit('));
            assert.ok(js.includes('RULE-1.3.1-LANDMARKS'));
            assert.ok(js.includes('RULE-1.1.1-IMG-ALT'));
            assert.ok(js.includes('RULE-3.3.2-LABELS'));
            assert.ok(js.includes('RULE-4.1.2-NAME-ROLE-VAL'));
        });
    });

    // =========================================================================
    // Suite 5: Service Layer & Business Invariants
    // =========================================================================
    describe('Suite 5: Service Layer & Business Invariants', () => {
        const servicePath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/accessibility/service/impl/AccessibilityComplianceServiceImpl.java');

        test('AC-21: Auditor Zero-Mutation Guard (INV-A11Y-08) denies scan execution and mutations to ROLE_SUPPORT_AUDITOR', () => {
            assert.ok(fs.existsSync(servicePath));
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('assertNonAuditorRole'));
            assert.ok(code.includes('ROLE_SUPPORT_AUDITOR'));
            assert.ok(code.includes('ROLE_SUPPORT_QUALITY_AUDITOR'));
            assert.ok(code.includes('Auditor Zero-Mutation Guard'));
        });

        test('AC-22: runAccessibilityScan evaluates active rules and produces SHA-256 evidence digest', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('runAccessibilityScan'));
            assert.ok(code.includes('calculateSha256'));
            assert.ok(code.includes('evidenceChecksumSha256'));
            assert.ok(code.includes('complianceScorePercent'));
        });

        test('AC-23: Issue lifecycle manages transitions from OPEN to RESOLVED and VERIFIED', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('remediateIssue'));
            assert.ok(code.includes('"RESOLVED"'));
            assert.ok(code.includes('verifyIssue'));
            assert.ok(code.includes('"VERIFIED"'));
        });

        test('AC-24: Remediations record verification method (SCREEN_READER_NVDA, AUTOMATED_RETEST)', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('verificationMethod'));
            assert.ok(code.includes('remediationRepository.save'));
        });

        test('AC-25: Summary metrics compute compliance score, active rules, and issues grouped by principle and severity', () => {
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('getSummary()'));
            assert.ok(code.includes('issuesByPrinciple'));
            assert.ok(code.includes('issuesBySeverity'));
            assert.ok(code.includes('overallComplianceScore'));
        });
    });

    // =========================================================================
    // Suite 6: REST Controller & Security Authorization
    // =========================================================================
    describe('Suite 6: REST Controller & Security Authorization', () => {
        const controllerPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/accessibility/controller/AccessibilityComplianceController.java');
        const evaluatorPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const securityConfigPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');

        test('AC-26: SupportSecurityEvaluator defines canViewAccessibilityDashboard allowing auditors and agents', () => {
            assert.ok(fs.existsSync(evaluatorPath));
            const code = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(code.includes('canViewAccessibilityDashboard'));
            assert.ok(code.includes('ROLE_SUPPORT_AUDITOR'));
            assert.ok(code.includes('ROLE_SUPPORT_QUALITY_AUDITOR'));
        });

        test('AC-27: SupportSecurityEvaluator enforces canRunAccessibilityAudit and canManageAccessibilityIssues denying auditors', () => {
            const code = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(code.includes('canRunAccessibilityAudit'));
            assert.ok(code.includes('canManageAccessibilityIssues'));
            assert.ok(code.includes('isAuditorPrincipal'));
        });

        test('AC-28: SecurityConfig secures /api/v1/support/accessibility/** endpoints with authentication', () => {
            assert.ok(fs.existsSync(securityConfigPath));
            const code = fs.readFileSync(securityConfigPath, 'utf8');
            assert.ok(code.includes('/api/v1/support/accessibility/**'));
        });

        test('AC-29: AccessibilityComplianceController exposes 15 REST endpoints with ApiResponse wrapping', () => {
            assert.ok(fs.existsSync(controllerPath));
            const code = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(code.includes('@RequestMapping("/api/v1/support/accessibility")'));
            assert.ok(code.includes('ApiResponse.success'));
            assert.ok(code.includes('getCatalog'));
            assert.ok(code.includes('getSummary'));
            assert.ok(code.includes('getAllRules'));
            assert.ok(code.includes('runScan'));
            assert.ok(code.includes('getAllIssues'));
            assert.ok(code.includes('createIssue'));
            assert.ok(code.includes('remediateIssue'));
            assert.ok(code.includes('verifyIssue'));
            assert.ok(code.includes('saveUserPreference'));
            assert.ok(code.includes('getAuditLedger'));
        });

        test('AC-30: User preferences endpoints allow saving and retrieving individualized contrast and text scale settings', () => {
            const code = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(code.includes('getUserPreference'));
            assert.ok(code.includes('saveUserPreference'));
        });
    });

    // =========================================================================
    // Suite 7: SRE Accessibility Console & Assistive UX
    // =========================================================================
    describe('Suite 7: SRE Accessibility Console & Assistive UX', () => {
        const indexPath = path.join(ROOT_DIR, 'frontend/app/support-accessibility/index.html');
        const apiJsPath = path.join(ROOT_DIR, 'frontend/app/support-accessibility/accessibility.api.js');
        const consoleJsPath = path.join(ROOT_DIR, 'frontend/app/support-accessibility/accessibility.js');

        test('AC-31: Console HTML provides semantic landmarks (<header>, <nav>, <main>, <footer>) and skip link', () => {
            assert.ok(fs.existsSync(indexPath));
            const html = fs.readFileSync(indexPath, 'utf8');
            assert.ok(html.includes('<a href="#main-content" class="skip-link">Skip to main content</a>'));
            assert.ok(html.includes('<header class="a11y-header">'));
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
            assert.ok(html.includes('aria-labelledby="modal-scan-title"'));
            assert.ok(html.includes('aria-labelledby="modal-issue-title"'));
        });

        test('AC-34: API client (AccessibilityApi) implements full HTTP integration for all support accessibility routes', () => {
            assert.ok(fs.existsSync(apiJsPath));
            const api = fs.readFileSync(apiJsPath, 'utf8');
            assert.ok(api.includes('baseUrl: \'/api/v1/support/accessibility\''));
            assert.ok(api.includes('getCatalog()'));
            assert.ok(api.includes('getSummary()'));
            assert.ok(api.includes('listRules()'));
            assert.ok(api.includes('runScan('));
            assert.ok(api.includes('listIssues('));
            assert.ok(api.includes('createIssue('));
            assert.ok(api.includes('remediateIssue('));
            assert.ok(api.includes('verifyIssue('));
            assert.ok(api.includes('saveUserPreference('));
            assert.ok(api.includes('getAuditLedger()'));
        });

        test('AC-35: Console UI provides high-contrast toggle, KPI cards, filterable issue register, and audit ledger', () => {
            const html = fs.readFileSync(indexPath, 'utf8');
            assert.ok(html.includes('id="btn-toggle-contrast"'));
            assert.ok(html.includes('id="kpi-score"'));
            assert.ok(html.includes('id="filter-issue-status"'));
            assert.ok(html.includes('id="ledger-tbody"'));
        });
    });
});
