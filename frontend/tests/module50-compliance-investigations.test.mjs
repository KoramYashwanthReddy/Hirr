import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const projectRoot = process.cwd();

test('AC-01: Module 50 Roadmap Identity & Architecture Catalog', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/sla-compliance-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'SLA compliance catalog must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.moduleId, 'MODULE_50');
    assert.equal(catalog.name, 'SLA Compliance Analytics, Breach Investigation & Corrective Actions');
    assert.equal(catalog.phase, 'PHASE_10_SLA_AND_ESCALATION_SERVICES');
    assert.ok(catalog.metrics.firstResponseCompliance, 'First-response compliance metric definition required');
    assert.ok(catalog.metrics.resolutionCompliance, 'Resolution compliance metric definition required');
    assert.ok(catalog.metrics.overallBreachRate, 'Overall breach rate definition required');
    assert.ok(catalog.causeClassifications.length >= 6, 'Multiple canonical cause classifications required');
    assert.ok(catalog.investigationStatuses.includes('COMPLETED'), 'COMPLETED investigation status required');
    assert.ok(catalog.correctiveActionStatuses.includes('VERIFIED'), 'VERIFIED corrective action status required');
});

test('AC-02: Database Migration Verification (V261_1)', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V261_1__sla_compliance_investigation_and_corrective_actions.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V261_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_breach_investigations'), 'Must create support_breach_investigations');
    assert.ok(sql.includes('support_breach_investigation_history'), 'Must create support_breach_investigation_history');
    assert.ok(sql.includes('support_corrective_actions'), 'Must create support_corrective_actions');
    assert.ok(sql.includes('support_corrective_action_history'), 'Must create support_corrective_action_history');
    assert.ok(sql.includes('cause_classification'), 'Must persist cause classification');
    assert.ok(sql.includes('verifier_user_id'), 'Must persist independent verifier');
});

test('AC-03: Java Domain Models & DTOs for Compliance & Investigations', () => {
    const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/sla/compliance/dto');
    const invDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/sla/compliance/investigation/dto');
    const actDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/sla/compliance/action/dto');

    assert.ok(fs.existsSync(path.join(dtoDir, 'SlaComplianceOverviewDto.java')), 'SlaComplianceOverviewDto exists');
    assert.ok(fs.existsSync(path.join(dtoDir, 'BreachReportItemDto.java')), 'BreachReportItemDto exists');
    assert.ok(fs.existsSync(path.join(invDir, 'BreachInvestigationDto.java')), 'BreachInvestigationDto exists');
    assert.ok(fs.existsSync(path.join(invDir, 'BreachCauseClassification.java')), 'BreachCauseClassification exists');
    assert.ok(fs.existsSync(path.join(actDir, 'CorrectiveActionDto.java')), 'CorrectiveActionDto exists');
    assert.ok(fs.existsSync(path.join(actDir, 'CorrectiveActionStatus.java')), 'CorrectiveActionStatus exists');
    assert.ok(fs.existsSync(path.join(actDir, 'VerificationDecision.java')), 'VerificationDecision exists');
});

test('AC-04: SlaComplianceAnalyticsService Implementation & Invariants', () => {
    const svcPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/sla/compliance/service/impl/SlaComplianceAnalyticsServiceImpl.java');
    assert.ok(fs.existsSync(svcPath), 'SlaComplianceAnalyticsServiceImpl exists');

    const code = fs.readFileSync(svcPath, 'utf8');
    assert.ok(code.includes('calculateCommitmentBreakdown'), 'Must calculate explicit breakdowns');
    assert.ok(code.includes('calculatePriorityBreakdown'), 'Must calculate priority breakdown');
    assert.ok(code.includes('calculateQueueBreakdown'), 'Must calculate queue breakdown');
    assert.ok(code.includes('exportComplianceReport'), 'Must generate compliance exports');
    assert.ok(code.includes('isCompanyScopeAllowed'), 'Must enforce tenant scope checks');
});

test('AC-05: BreachInvestigationService Implementation & Lifecycle Engine', () => {
    const svcPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/sla/compliance/service/impl/BreachInvestigationServiceImpl.java');
    assert.ok(fs.existsSync(svcPath), 'BreachInvestigationServiceImpl exists');

    const code = fs.readFileSync(svcPath, 'utf8');
    assert.ok(code.includes('Active investigation already exists'), 'Must reject duplicate active investigations');
    assert.ok(code.includes('reviewInvestigation'), 'Must support review and decision workflow');
    assert.ok(code.includes('recordHistory'), 'Must persist audit history trail');
    assert.ok(code.includes('enforceNotAuditor'), 'Must enforce auditor zero-mutation guard');
});

test('AC-06: CorrectiveActionService Implementation & Independent Verification', () => {
    const svcPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/sla/compliance/service/impl/CorrectiveActionServiceImpl.java');
    assert.ok(fs.existsSync(svcPath), 'CorrectiveActionServiceImpl exists');

    const code = fs.readFileSync(svcPath, 'utf8');
    assert.ok(code.includes('completeAction'), 'Must support completing action with evidence');
    assert.ok(code.includes('verifyAction'), 'Must support independent verification');
    assert.ok(code.includes('reopenAction'), 'Must support reopening action');
    assert.ok(code.includes('enrichOverdue'), 'Must calculate overdue flags dynamically');
    assert.ok(code.includes('enforceNotAuditor'), 'Must enforce auditor zero-mutation guard');
});

test('AC-07: REST Controllers for Compliance, Investigations & Corrective Actions', () => {
    const c1 = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/sla/compliance/controller/SlaComplianceAnalyticsController.java');
    const c2 = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/sla/compliance/controller/BreachInvestigationController.java');
    const c3 = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/sla/compliance/controller/CorrectiveActionController.java');

    assert.ok(fs.existsSync(c1), 'SlaComplianceAnalyticsController exists');
    assert.ok(fs.existsSync(c2), 'BreachInvestigationController exists');
    assert.ok(fs.existsSync(c3), 'CorrectiveActionController exists');

    assert.ok(fs.readFileSync(c1, 'utf8').includes('/api/v1/support/sla/compliance'), 'Maps compliance endpoint');
    assert.ok(fs.readFileSync(c2, 'utf8').includes('/api/v1/support/sla/investigations'), 'Maps investigations endpoint');
    assert.ok(fs.readFileSync(c3, 'utf8').includes('/api/v1/support/sla/corrective-actions'), 'Maps corrective actions endpoint');
});

test('AC-08: SupportSecurityEvaluator Rules & Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(secPath, 'utf8');

    assert.ok(code.includes('canViewSlaCompliance()'), 'canViewSlaCompliance defined');
    assert.ok(code.includes('canExportSlaCompliance()'), 'canExportSlaCompliance defined');
    assert.ok(code.includes('canViewBreachInvestigations()'), 'canViewBreachInvestigations defined');
    assert.ok(code.includes('canManageBreachInvestigations()'), 'canManageBreachInvestigations defined');
    assert.ok(code.includes('canReviewBreachInvestigations()'), 'canReviewBreachInvestigations defined');
    assert.ok(code.includes('canViewCorrectiveActions()'), 'canViewCorrectiveActions defined');
    assert.ok(code.includes('canManageCorrectiveActions()'), 'canManageCorrectiveActions defined');
    assert.ok(code.includes('canVerifyCorrectiveActions()'), 'canVerifyCorrectiveActions defined');
});

test('Module 50 React Support Surface, Routing & Auditor Zero-Mutation Guard', () => {
    assertSupportModuleReactSurface({ roles: ["support-agent","support-team-lead","escalation-manager"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});
