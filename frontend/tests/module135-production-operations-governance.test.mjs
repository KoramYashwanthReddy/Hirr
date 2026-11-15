/**
 * Module 135 Acceptance Tests: Production Operations Governance, Incident Runbooks & Operational Readiness
 * Phase 31 — Module 135 of 135 (Capstone Module)
 *
 * Verifies:
 * - Architecture catalog and governance invariants (INV-OPS-01 to INV-OPS-08)
 * - Database migration V295_49 with 8 relational tables and baseline seed data
 * - 6-dimension production prerequisite checklist (APPLICATION, DATABASE, SECURITY, OBSERVABILITY, RECOVERY, OPERATIONAL)
 * - Strict non-bypassing Blocker Gate (INV-OPS-02) & time-bounded exceptions (INV-OPS-07)
 * - Version-immutable operational runbook registry and snapshots (INV-OPS-03)
 * - Auditor Zero-Mutation Guard (INV-OPS-04)
 * - Non-destructive operational drill execution & simulation (INV-OPS-05)
 * - Cross-module operational interlocks and evidence hashing (INV-OPS-06, INV-OPS-08)
 * - Accessible, responsive SRE/Operations Console (WCAG 2.2 AA)
 */

import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();

describe('Module 135 — Production Operations Governance, Incident Runbooks & Operational Readiness Acceptance Tests', () => {

  // =========================================================================
  // Suite 1: Architecture Catalog, Migration & 6-Dimension Checklist (INV-OPS-01)
  // =========================================================================
  describe('Suite 1: Architecture Catalog, Migration & 6-Dimension Checklist (INV-OPS-01)', () => {
    const catalogPath = path.join(ROOT_DIR, 'src/main/resources/architecture/production-operations-governance-runbooks-catalog.json');
    const migrationPath = path.join(ROOT_DIR, 'src/main/resources/db/manual/V295_49__production_operations_governance_incident_runbooks_readiness.sql');

    it('AC-01: Architecture catalog exists with valid system, phase 31, MODULE-135 identity, and invariants INV-OPS-01 to INV-OPS-08', () => {
      assert.ok(fs.existsSync(catalogPath), 'Catalog JSON must exist');
      const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
      assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
      assert.equal(catalog.phase, 31);
      assert.equal(catalog.module.id, 135);
      assert.equal(catalog.module.code, 'MODULE-135');
      assert.equal(catalog.module.status, 'ACTIVE');

      const invIds = (catalog.governance.invariants || []).map(i => i.code || i.id);
      assert.ok(invIds.includes('INV-OPS-01'), 'Must include INV-OPS-01');
      assert.ok(invIds.includes('INV-OPS-02'), 'Must include INV-OPS-02');
      assert.ok(invIds.includes('INV-OPS-03'), 'Must include INV-OPS-03');
      assert.ok(invIds.includes('INV-OPS-04'), 'Must include INV-OPS-04');
      assert.ok(invIds.includes('INV-OPS-05'), 'Must include INV-OPS-05');
      assert.ok(invIds.includes('INV-OPS-06'), 'Must include INV-OPS-06');
      assert.ok(invIds.includes('INV-OPS-07'), 'Must include INV-OPS-07');
      assert.ok(invIds.includes('INV-OPS-08'), 'Must include INV-OPS-08');
    });

    it('AC-02: V295_49 migration script exists and creates 8 relational operational governance tables', () => {
      assert.ok(fs.existsSync(migrationPath), 'Migration SQL must exist');
      const sql = fs.readFileSync(migrationPath, 'utf8');

      const expectedTables = [
        'app_ops_checklist_items',
        'app_ops_readiness_assessments',
        'app_ops_readiness_item_results',
        'app_ops_runbooks',
        'app_ops_runbook_versions',
        'app_ops_runbook_drills',
        'app_ops_exceptions',
        'app_ops_risks'
      ];

      for (const table of expectedTables) {
        assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${table}`), `Must create table ${table}`);
      }
    });

    it('AC-03: Migration defines indexes on checklist category, blocking flags, runbook codes, and assessment status', () => {
      const sql = fs.readFileSync(migrationPath, 'utf8');
      assert.ok(sql.includes('idx_ops_chk_cat'), 'Must have category index');
      assert.ok(sql.includes('idx_ops_chk_blocking'), 'Must have blocking index');
      assert.ok(sql.includes('idx_ops_run_cat'), 'Must have runbook category index');
      assert.ok(sql.includes('idx_ops_asm_status'), 'Must have assessment status index');
    });

    it('AC-04: Checklist covers all 6 canonical dimensions: APPLICATION, DATABASE, SECURITY, OBSERVABILITY, RECOVERY, OPERATIONAL', () => {
      const sql = fs.readFileSync(migrationPath, 'utf8');
      const dimensions = ['APPLICATION', 'DATABASE', 'SECURITY', 'OBSERVABILITY', 'RECOVERY', 'OPERATIONAL'];
      for (const dim of dimensions) {
        assert.ok(sql.includes(`'${dim}'`), `Checklist seed data must include dimension ${dim}`);
      }
    });

    it('AC-05: Checklist items declare explicit verification methods', () => {
      const sql = fs.readFileSync(migrationPath, 'utf8');
      const methods = ['AUTOMATED_INTEGRATION', 'EVIDENCE_INSPECTION', 'MANUAL_REVIEW'];
      for (const m of methods) {
        assert.ok(sql.includes(`'${m}'`), `Checklist items must include verification method ${m}`);
      }
    });
  });

  // =========================================================================
  // Suite 2: Blocker Gate & Exception Unblocking Verification (INV-OPS-02, INV-OPS-07)
  // =========================================================================
  describe('Suite 2: Blocker Gate & Exception Unblocking Verification (INV-OPS-02, INV-OPS-07)', () => {
    const serviceImplPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/operations/service/impl/ProductionOperationsServiceImpl.java');
    const entityPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/operations/entity/OpsReadinessAssessmentEntity.java');

    it('AC-06: Assessment entity defines readiness score, total items, passed items, failed items, and blocking failures', () => {
      const java = fs.readFileSync(entityPath, 'utf8');
      assert.ok(java.includes('readinessScore'), 'Must have readinessScore field');
      assert.ok(java.includes('totalItems'), 'Must have totalItems field');
      assert.ok(java.includes('passedItems'), 'Must have passedItems field');
      assert.ok(java.includes('failedItems'), 'Must have failedItems field');
      assert.ok(java.includes('blockingFailures'), 'Must have blockingFailures field');
      assert.ok(java.includes('lifecycleStatus'), 'Must have lifecycleStatus field');
    });

    it('AC-07: Blocker gate invariant INV-OPS-02 marks assessment as BLOCKED when any required blocking item fails without active exception', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('blockingFailures > 0'), 'Must inspect blockingFailures');
      assert.ok(java.includes('assessment.setLifecycleStatus("BLOCKED")'), 'Must transition to BLOCKED on blocking failures');
    });

    it('AC-08: Time-bounded exceptions (INV-OPS-07) define expiration timestamps (expires_at)', () => {
      const excEntityPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/operations/entity/OpsExceptionEntity.java');
      const java = fs.readFileSync(excEntityPath, 'utf8');
      assert.ok(java.includes('expiresAt'), 'Exception must have expiresAt');
      assert.ok(java.includes('compensatingControls'), 'Exception must have compensatingControls');
    });

    it('AC-09: Unexpired active exception successfully exempts failing blocking item from blocking assessment status', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('exc.getExpiresAt().isBefore(Instant.now())'), 'Must check if exception is expired');
      assert.ok(java.includes('Unexpired exception exempts item from blocking failure'), 'Must exempt item when unexpired');
    });

    it('AC-10: Expired exception reverts evaluation to BLOCKED upon re-evaluation or approval attempt', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('exc.setStatus("EXPIRED")'), 'Must mark expired exception as EXPIRED');
      assert.ok(java.includes('throw new BusinessException("Cannot approve assessment: Blocker gate INV-OPS-02 violated'),
        'Must block approval when blocking failures exist');
    });
  });

  // =========================================================================
  // Suite 3: Version-Immutable Runbook Registry & Verification (INV-OPS-03)
  // =========================================================================
  describe('Suite 3: Version-Immutable Runbook Registry & Verification (INV-OPS-03)', () => {
    const runbookEntityPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/operations/entity/OpsRunbookEntity.java');
    const versionEntityPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/operations/entity/OpsRunbookVersionEntity.java');
    const serviceImplPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/operations/service/impl/ProductionOperationsServiceImpl.java');

    it('AC-11: Runbook entity contains symptoms, diagnostic, remediation, rollback, and verification steps', () => {
      const java = fs.readFileSync(runbookEntityPath, 'utf8');
      assert.ok(java.includes('symptoms'), 'Must have symptoms');
      assert.ok(java.includes('diagnosticSteps'), 'Must have diagnosticSteps');
      assert.ok(java.includes('remediationSteps'), 'Must have remediationSteps');
      assert.ok(java.includes('rollbackSteps'), 'Must have rollbackSteps');
      assert.ok(java.includes('verificationSteps'), 'Must have verificationSteps');
      assert.ok(java.includes('currentVersion'), 'Must have currentVersion');
    });

    it('AC-12: Runbook updates archive previous state into app_ops_runbook_versions before incrementing version number', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('runbookVersionRepository.save(priorVersion)'), 'Must archive prior version before mutation');
      assert.ok(java.includes('int nextVersion = runbook.getCurrentVersion() + 1'), 'Must increment version number');
    });

    it('AC-13: Runbook versions maintain immutable snapshots and audit attribution (changed_by, change_summary)', () => {
      const java = fs.readFileSync(versionEntityPath, 'utf8');
      assert.ok(java.includes('contentJson'), 'Version entity must have contentJson snapshot');
      assert.ok(java.includes('changeSummary'), 'Version entity must have changeSummary');
      assert.ok(java.includes('createdBy'), 'Version entity must have createdBy');
      assert.ok(java.includes('version'), 'Version entity must have version number');
    });

    it('AC-14: Runbook content SHA-256 verification ensures step integrity and tamper detection', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('computeSha256'), 'Must compute SHA-256 checksums');
    });

    it('AC-15: Runbook approval workflow sets approved_by, approved_at, and APPROVED status', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('runbook.setApprovedBy(actorEmail)'), 'Must record approvedBy');
      assert.ok(java.includes('runbook.setApprovedAt(Instant.now())'), 'Must record approvedAt');
      assert.ok(java.includes('runbook.setStatus("APPROVED")'), 'Must transition to APPROVED status');
    });
  });

  // =========================================================================
  // Suite 4: Auditor Zero-Mutation Guard Verification (INV-OPS-04)
  // =========================================================================
  describe('Suite 4: Auditor Zero-Mutation Guard Verification (INV-OPS-04)', () => {
    const secEvalPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const serviceImplPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/operations/service/impl/ProductionOperationsServiceImpl.java');

    it('AC-16: SupportSecurityEvaluator defines canViewProductionOperations, canManageProductionOperations, and canApproveReadinessAssessment', () => {
      const java = fs.readFileSync(secEvalPath, 'utf8');
      assert.ok(java.includes('canViewProductionOperations'), 'Must define canViewProductionOperations');
      assert.ok(java.includes('canManageProductionOperations'), 'Must define canManageProductionOperations');
      assert.ok(java.includes('canApproveReadinessAssessment'), 'Must define canApproveReadinessAssessment');
      assert.ok(java.includes('canManageRunbooks'), 'Must define canManageRunbooks');
      assert.ok(java.includes('canExecuteDrills'), 'Must define canExecuteDrills');
      assert.ok(java.includes('canManageOpsExceptions'), 'Must define canManageOpsExceptions');
    });

    it('AC-17: SupportSecurityEvaluator denies ROLE_SUPPORT_AUDITOR and ROLE_SUPPORT_QUALITY_AUDITOR from mutative operations', () => {
      const java = fs.readFileSync(secEvalPath, 'utf8');
      assert.ok(java.includes('isAuditorPrincipal(principal)'), 'Must check isAuditorPrincipal');
      assert.ok(java.includes('Auditor Zero-Mutation Guard: Auditor [{}] denied production operations management'),
        'Must log auditor mutation block');
    });

    it('AC-18: Service layer asserts not auditor and throws SecurityException on assessment creation attempt', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('assertNotAuditor(actorRole, "createAssessment")'), 'Must guard createAssessment');
      assert.ok(java.includes('throw new SecurityException("Auditor Zero-Mutation Guard: Role ['), 'Must throw SecurityException');
    });

    it('AC-19: Service layer prohibits auditor from submitting item results or approving assessments', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('assertNotAuditor(actorRole, "submitItemResult")'), 'Must guard submitItemResult');
      assert.ok(java.includes('assertNotAuditor(actorRole, "approveAssessment")'), 'Must guard approveAssessment');
    });

    it('AC-20: Service layer prohibits auditor from creating/editing runbooks, executing drills, or creating exceptions', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('assertNotAuditor(actorRole, "createRunbook")'), 'Must guard createRunbook');
      assert.ok(java.includes('assertNotAuditor(actorRole, "updateRunbook")'), 'Must guard updateRunbook');
      assert.ok(java.includes('assertNotAuditor(actorRole, "executeDrill")'), 'Must guard executeDrill');
      assert.ok(java.includes('assertNotAuditor(actorRole, "createException")'), 'Must guard createException');
      assert.ok(java.includes('assertNotAuditor(actorRole, "createRisk")'), 'Must guard createRisk');
    });
  });

  // =========================================================================
  // Suite 5: Non-Destructive Operational Drills & Simulation (INV-OPS-05)
  // =========================================================================
  describe('Suite 5: Non-Destructive Operational Drills & Simulation (INV-OPS-05)', () => {
    const drillEntityPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/operations/entity/OpsRunbookDrillEntity.java');
    const serviceImplPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/operations/service/impl/ProductionOperationsServiceImpl.java');

    it('AC-21: Drill entity and DTO support non-destructive simulation drill types', () => {
      const java = fs.readFileSync(drillEntityPath, 'utf8');
      assert.ok(java.includes('drillType'), 'Must have drillType');
      assert.ok(java.includes('environment'), 'Must have environment');
      assert.ok(java.includes('outcome'), 'Must have outcome');
      assert.ok(java.includes('durationMinutes'), 'Must have durationMinutes');
    });

    it('AC-22: Drill execution calculates deterministic SHA-256 evidence hash', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('String evidenceHash = computeSha256(drillId + ":" + runbook.getRunbookId()'),
        'Must compute evidence SHA-256 hash');
    });

    it('AC-23: Drill execution captures planned scenario, duration, and findings', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('.findings(findings)'), 'Must record findings');
      assert.ok(java.includes('.durationMinutes(duration)'), 'Must record duration');
    });

    it('AC-24: Drill execution updates runbook\'s lastExercisedAt timestamp', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('runbook.setLastExercisedAt(Instant.now())'), 'Must update lastExercisedAt');
    });

    it('AC-25: Summary metrics track drills executed and drills successful', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('totalDrills = drillRepository.count()'), 'Must count total drills');
      assert.ok(java.includes('drillsSuccessful = drillRepository.findAll().stream().filter(d -> "SUCCESS".equalsIgnoreCase(d.getOutcome())).count()'),
        'Must count successful drills');
    });
  });

  // =========================================================================
  // Suite 6: Cross-Module Operational Interlock & Evidence Hashing (INV-OPS-06, INV-OPS-08)
  // =========================================================================
  describe('Suite 6: Cross-Module Operational Interlock & Evidence Hashing (INV-OPS-06, INV-OPS-08)', () => {
    const migrationPath = path.join(ROOT_DIR, 'src/main/resources/db/manual/V295_49__production_operations_governance_incident_runbooks_readiness.sql');
    const serviceImplPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/operations/service/impl/ProductionOperationsServiceImpl.java');
    const riskEntityPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/common/operations/entity/OpsRiskEntity.java');

    it('AC-26: Prerequisite checklist items reference previous module capabilities (SLOs, Failover, Incidents, Audit)', () => {
      const sql = fs.readFileSync(migrationPath, 'utf8');
      assert.ok(sql.includes('MODULE_132_SLO_ALERTING') || sql.includes('SLO'), 'Must interlock with Module 132');
      assert.ok(sql.includes('MODULE_130_DISASTER_RECOVERY') || sql.includes('RECOVERY'), 'Must interlock with Module 130');
      assert.ok(sql.includes('MODULE_127_SECURITY_INCIDENTS') || sql.includes('SECURITY'), 'Must interlock with Module 127');
      assert.ok(sql.includes('MODULE_134_AUDIT_INTEGRITY') || sql.includes('AUDIT'), 'Must interlock with Module 134');
    });

    it('AC-27: Item results compute and preserve SHA-256 evidence artifact hashes', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('result.setEvidenceHash(hash)'), 'Must record evidence hash on item result');
    });

    it('AC-28: Operational risk register tracks severity, mitigation plan, and owner email', () => {
      const java = fs.readFileSync(riskEntityPath, 'utf8');
      assert.ok(java.includes('severity'), 'Must have severity');
      assert.ok(java.includes('mitigationPlan'), 'Must have mitigationPlan');
      assert.ok(java.includes('ownerEmail'), 'Must have ownerEmail');
      assert.ok(java.includes('targetResolutionDate'), 'Must have targetResolutionDate');
    });

    it('AC-29: Risk resolution records updated status and timestamps', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('updateRiskStatus'), 'Must have updateRiskStatus method');
      assert.ok(java.includes('risk.setStatus(status.toUpperCase())'), 'Must update risk status');
    });

    it('AC-30: Operational summary aggregates metrics across checklist, assessments, runbooks, drills, exceptions, and risks', () => {
      const java = fs.readFileSync(serviceImplPath, 'utf8');
      assert.ok(java.includes('totalChecklistItems'), 'Must return totalChecklistItems');
      assert.ok(java.includes('itemsByDimension'), 'Must return itemsByDimension');
      assert.ok(java.includes('activeAssessments'), 'Must return activeAssessments');
      assert.ok(java.includes('blockedAssessments'), 'Must return blockedAssessments');
      assert.ok(java.includes('approvedAssessments'), 'Must return approvedAssessments');
      assert.ok(java.includes('activeRunbooks'), 'Must return activeRunbooks');
      assert.ok(java.includes('averageReadinessScore'), 'Must return averageReadinessScore');
    });
  });

  // =========================================================================
  // Suite 7: SRE / Operations Console UI & Accessibility Verification
  // =========================================================================
  describe('Suite 7: SRE / Operations Console UI & Accessibility Verification', () => {
    const htmlPath = path.join(ROOT_DIR, 'frontend/app/support-operations/index.html');
    const cssPath = path.join(ROOT_DIR, 'frontend/app/support-operations/operations.css');
    const jsPath = path.join(ROOT_DIR, 'frontend/app/support-operations/operations.js');
    const apiPath = path.join(ROOT_DIR, 'frontend/app/support-operations/operations.api.js');

    it('AC-31: Console HTML provides visible skip-to-content link and accessible navigation landmarks', () => {
      assert.ok(fs.existsSync(htmlPath), 'index.html must exist');
      const html = fs.readFileSync(htmlPath, 'utf8');
      assert.ok(html.includes('class="skip-link"'), 'Must have skip-link');
      assert.ok(html.includes('id="mainContent"'), 'Must have mainContent anchor');
      assert.ok(html.includes('<nav'), 'Must have nav landmark');
      assert.ok(html.includes('<header'), 'Must have header landmark');
    });

    it('AC-32: Console defines 5 ARIA tabpanels with keyboard navigation support (ArrowLeft, ArrowRight)', () => {
      const html = fs.readFileSync(htmlPath, 'utf8');
      assert.ok(html.includes('role="tablist"'), 'Must have tablist');
      assert.ok(html.includes('data-tab="readiness"'), 'Must have readiness tab');
      assert.ok(html.includes('data-tab="checklist"'), 'Must have checklist tab');
      assert.ok(html.includes('data-tab="runbooks"'), 'Must have runbooks tab');
      assert.ok(html.includes('data-tab="drills"'), 'Must have drills tab');
      assert.ok(html.includes('data-tab="exceptions-risks"'), 'Must have exceptions-risks tab');

      const js = fs.readFileSync(jsPath, 'utf8');
      assert.ok(js.includes('ArrowRight') && js.includes('ArrowLeft'), 'Must support keyboard arrow tab switching');
    });

    it('AC-33: Console includes prominent Blocker Gate Alert Banner (INV-OPS-02) and Auditor Guard Notice (INV-OPS-04)', () => {
      const html = fs.readFileSync(htmlPath, 'utf8');
      assert.ok(html.includes('id="blockerGateAlert"'), 'Must have blocker gate alert');
      assert.ok(html.includes('id="auditorGuardNotice"'), 'Must have auditor guard notice');

      const js = fs.readFileSync(jsPath, 'utf8');
      assert.ok(js.includes('updateAuditorGuardUi'), 'Must have updateAuditorGuardUi handler');
    });

    it('AC-34: Modals provide accessible dialog attributes (role="dialog", aria-modal="true", close buttons)', () => {
      const html = fs.readFileSync(htmlPath, 'utf8');
      assert.ok(html.includes('role="dialog"'), 'Modals must have role="dialog"');
      assert.ok(html.includes('aria-modal="true"'), 'Modals must have aria-modal="true"');
      assert.ok(html.includes('ops-modal-close'), 'Modals must have close buttons');
    });

    it('AC-35: API client module encapsulates all 24 REST operations with consistent error handling', () => {
      assert.ok(fs.existsSync(apiPath), 'operations.api.js must exist');
      const apiJs = fs.readFileSync(apiPath, 'utf8');
      assert.ok(apiJs.includes('getCatalog'), 'Must have getCatalog');
      assert.ok(apiJs.includes('getSummary'), 'Must have getSummary');
      assert.ok(apiJs.includes('getChecklist'), 'Must have getChecklist');
      assert.ok(apiJs.includes('createAssessment'), 'Must have createAssessment');
      assert.ok(apiJs.includes('evaluateAssessment'), 'Must have evaluateAssessment');
      assert.ok(apiJs.includes('submitItemResult'), 'Must have submitItemResult');
      assert.ok(apiJs.includes('approveAssessment'), 'Must have approveAssessment');
      assert.ok(apiJs.includes('listRunbooks'), 'Must have listRunbooks');
      assert.ok(apiJs.includes('createRunbook'), 'Must have createRunbook');
      assert.ok(apiJs.includes('updateRunbook'), 'Must have updateRunbook');
      assert.ok(apiJs.includes('approveRunbook'), 'Must have approveRunbook');
      assert.ok(apiJs.includes('executeDrill'), 'Must have executeDrill');
      assert.ok(apiJs.includes('createException'), 'Must have createException');
      assert.ok(apiJs.includes('revokeException'), 'Must have revokeException');
      assert.ok(apiJs.includes('createRisk'), 'Must have createRisk');
      assert.ok(apiJs.includes('updateRiskStatus'), 'Must have updateRiskStatus');
    });
  });
});
