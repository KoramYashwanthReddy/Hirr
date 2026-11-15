import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();

test('AC-01 — Architecture Catalog: subscription-reconciliation-catalog.json declares Module 69 specification', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/subscription-reconciliation-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.strictEqual(catalog.module, '69');
    assert.strictEqual(catalog.name, 'Subscription Entitlements, Plan Changes & Billing Reconciliation');
    assert.strictEqual(catalog.phase, 'Phase 14 — Billing & Subscription Support');
    assert.strictEqual(catalog.status, 'IMPLEMENTED');
    assert.ok(Array.isArray(catalog.specification.coreCapabilities) && catalog.specification.coreCapabilities.length >= 8);
    assert.ok(Array.isArray(catalog.specification.discrepancyCategories) && catalog.specification.discrepancyCategories.length >= 10);
    assert.ok(catalog.specification.discrepancyCategories.includes('PAYMENT_STATUS_MISMATCH') || catalog.specification.discrepancyCategories.includes('STATUS_PAYMENT_MISMATCH'));
    assert.ok(catalog.specification.discrepancyCategories.includes('BILLING_PERIOD_MISMATCH') || catalog.specification.discrepancyCategories.includes('EXPIRED_ACTIVE_PERIOD'));
    assert.ok(catalog.specification.discrepancyCategories.includes('ENTITLEMENT_MISMATCH') || catalog.specification.discrepancyCategories.includes('OVER_QUOTA_USAGE'));
    assert.ok(catalog.specification.discrepancyCategories.includes('MISSING_ACTIVATION') || catalog.specification.discrepancyCategories.includes('MISSING_PROVISIONING'));
    assert.ok(Array.isArray(catalog.specification.reconciliationModes) && catalog.specification.reconciliationModes.length >= 3);
    assert.ok(catalog.specification.reconciliationModes.includes('INSPECTION'));
    assert.ok(catalog.specification.reconciliationModes.includes('ENTITLEMENT_REFRESH'));
    assert.ok(catalog.specification.reconciliationModes.includes('CONTROLLED_CORRECTION'));
    assert.strictEqual(catalog.specification.security.separationOfDuties, true);
    assert.strictEqual(catalog.specification.security.auditorZeroMutationGuard, true);
});

test('AC-02 — Implementation Map: module69-implementation-map.md documents architectural deliverables', () => {
    const mapPath = path.join(ROOT, 'docs/audits/module69-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');

    const content = fs.readFileSync(mapPath, 'utf8');
    assert.ok(content.includes('Module 69'));
    assert.ok(content.includes('Phase 14'));
    assert.ok(content.includes('SupportPlanChangeRequestEntity'));
    assert.ok(content.includes('SupportSubscriptionReconciliationEntity'));
    assert.ok(content.includes('SupportSubscriptionDiscrepancyEntity'));
    assert.ok(content.toLowerCase().includes('separation of duties'));
});

test('AC-03 — Database Migration: V280_1 provisions all 4 tables, indexes, and seed data', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V280_1__support_subscription_entitlements_plan_changes_and_billing_reconciliation.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V280_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_plan_change_requests'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_subscription_reconciliations'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_subscription_discrepancies'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_subscription_audit_events'));
    assert.ok(sql.includes('SPCR-2026-0001'));
    assert.ok(sql.includes('SREC-2026-0001'));
    assert.ok(sql.includes('SDISC-2026-0001'));
});

test('AC-04 — Entity Model: SupportPlanChangeRequestEntity maps plan changes with proration and separation of duties', () => {
    const entityPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportPlanChangeRequestEntity.java');
    assert.ok(fs.existsSync(entityPath), 'Entity must exist');

    const code = fs.readFileSync(entityPath, 'utf8');
    assert.ok(code.includes('class SupportPlanChangeRequestEntity'));
    assert.ok(code.includes('requestReference'));
    assert.ok(code.includes('subscriptionId'));
    assert.ok(code.includes('changeType'));
    assert.ok(code.includes('changeTiming'));
    assert.ok(code.includes('prorationAmount'));
    assert.ok(code.includes('requestedById'));
    assert.ok(code.includes('approvedById'));
});

test('AC-05 — Entity Model: SupportSubscriptionReconciliationEntity maps scoped reconciliation runs', () => {
    const entityPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportSubscriptionReconciliationEntity.java');
    assert.ok(fs.existsSync(entityPath), 'Entity must exist');

    const code = fs.readFileSync(entityPath, 'utf8');
    assert.ok(code.includes('class SupportSubscriptionReconciliationEntity'));
    assert.ok(code.includes('reconciliationReference'));
    assert.ok(code.includes('reconciliationMode'));
    assert.ok(code.includes('recordsInspected'));
    assert.ok(code.includes('discrepanciesDetected'));
    assert.ok(code.includes('discrepanciesResolved'));
});

test('AC-06 — Entity Model: SupportSubscriptionDiscrepancyEntity maps detected variances', () => {
    const entityPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportSubscriptionDiscrepancyEntity.java');
    assert.ok(fs.existsSync(entityPath), 'Entity must exist');

    const code = fs.readFileSync(entityPath, 'utf8');
    assert.ok(code.includes('class SupportSubscriptionDiscrepancyEntity'));
    assert.ok(code.includes('discrepancyReference'));
    assert.ok(code.includes('category'));
    assert.ok(code.includes('severity'));
    assert.ok(code.includes('expectedState'));
    assert.ok(code.includes('observedState'));
    assert.ok(code.includes('remediationAction'));
});

test('AC-07 — Entity Model: SupportSubscriptionAuditEventEntity tracks full mutation history', () => {
    const entityPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportSubscriptionAuditEventEntity.java');
    assert.ok(fs.existsSync(entityPath), 'Entity must exist');

    const code = fs.readFileSync(entityPath, 'utf8');
    assert.ok(code.includes('class SupportSubscriptionAuditEventEntity'));
    assert.ok(code.includes('eventType'));
    assert.ok(code.includes('actorId'));
    assert.ok(code.includes('actionSummary'));
});

test('AC-08 — Spring Repositories: JPA repositories provide search and count queries', () => {
    const repoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportPlanChangeRequestRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportSubscriptionReconciliationRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportSubscriptionDiscrepancyRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportSubscriptionAuditEventRepository.java')));

    const pcrRepo = fs.readFileSync(path.join(repoDir, 'SupportPlanChangeRequestRepository.java'), 'utf8');
    assert.ok(pcrRepo.includes('searchPlanChangeRequests'));
    assert.ok(pcrRepo.includes('findByRequestReference'));
});

test('AC-09 — DTO Contract: DTOs define inspection, plan change, and reconciliation structures', () => {
    const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SubscriptionInspectionResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'FeatureEntitlementDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateSupportPlanChangeRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'PlanChangePreviewResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'PlanChangeRequestResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TriggerReconciliationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SubscriptionReconciliationResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SubscriptionDiscrepancyResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RemediateDiscrepancyRequest.java')));
});

test('AC-10 — Security Evaluator: SupportSecurityEvaluator defines Module 69 permissions', () => {
    const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    assert.ok(fs.existsSync(secPath), 'Security evaluator must exist');

    const code = fs.readFileSync(secPath, 'utf8');
    assert.ok(code.includes('canViewSubscriptions()'));
    assert.ok(code.includes('canInspectEntitlements()'));
    assert.ok(code.includes('canRequestPlanChange()'));
    assert.ok(code.includes('canApprovePlanChange()'));
    assert.ok(code.includes('canExecutePlanChange()'));
    assert.ok(code.includes('canExecuteReconciliation()'));
    assert.ok(code.includes('canRemediateSubscription()'));
});

test('AC-11 — Security Governance: Auditor Zero-Mutation Guard blocks auditor roles', () => {
    const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(secPath, 'utf8');

    assert.ok(code.includes('Auditor attempted plan change request'));
    assert.ok(code.includes('Auditor attempted plan change approval'));
    assert.ok(code.includes('Auditor attempted subscription reconciliation execution'));
    assert.ok(code.includes('Auditor attempted subscription discrepancy remediation'));
});

test('AC-12 — Core Billing Integration: Support services interface with authoritative engine', () => {
    const pcrServiceImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportPlanChangeRequestServiceImpl.java');
    const code = fs.readFileSync(pcrServiceImpl, 'utf8');

    assert.ok(code.includes('SubscriptionPlanChangeService subscriptionPlanChangeService'));
    assert.ok(code.includes('EntitlementProvisioningService entitlementProvisioningService'));
    assert.ok(code.includes('subscriptionPlanChangeService.adminChangePlan'));
    assert.ok(code.includes('entitlementProvisioningService.reconcileSubscription'));
});

test('AC-13 — Service Logic: SupportSubscriptionInspectionServiceImpl evaluates health and features', () => {
    const inspImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportSubscriptionInspectionServiceImpl.java');
    const code = fs.readFileSync(inspImpl, 'utf8');

    assert.ok(code.includes('inspectSubscription'));
    assert.ok(code.includes('inspectSubscriptionByCompany'));
    assert.ok(code.includes('ACTIVE_HEALTHY'));
    assert.ok(code.includes('EXPIRED_PERIOD'));
    assert.ok(code.includes('PAYMENT_OVERDUE'));
});

test('AC-14 — Service Logic: SupportPlanChangeRequestServiceImpl enforces separation of duties and proration', () => {
    const pcrImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportPlanChangeRequestServiceImpl.java');
    const code = fs.readFileSync(pcrImpl, 'utf8');

    assert.ok(code.includes('Separation of duties violation: Request creator cannot approve their own plan change request.'));
    assert.ok(code.includes('previewPlanChange'));
    assert.ok(code.includes('applyPlanChange'));
});

test('AC-15 — Service Logic: SupportSubscriptionReconciliationServiceImpl detects discrepancies and remediates', () => {
    const recImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportSubscriptionReconciliationServiceImpl.java');
    const code = fs.readFileSync(recImpl, 'utf8');

    assert.ok(code.includes('detectDiscrepanciesForSubscription'));
    assert.ok(code.includes('STATUS_PAYMENT_MISMATCH'));
    assert.ok(code.includes('EXPIRED_ACTIVE_PERIOD'));
    assert.ok(code.includes('TRIAL_CONVERSION_FAILURE'));
    assert.ok(code.includes('remediateDiscrepancy'));
    assert.ok(code.includes('FORCE_ENTITLEMENT_REFRESH'));
    assert.ok(code.includes('SYNC_STATUS_WITH_PAYMENT'));
});

test('AC-16 — REST API: SupportSubscriptionInspectionController exposes subscription endpoints', () => {
    const ctrl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/SupportSubscriptionInspectionController.java');
    const code = fs.readFileSync(ctrl, 'utf8');

    assert.ok(code.includes('@RequestMapping("/api/v1/support/billing/subscriptions")'));
    assert.ok(code.includes('@GetMapping("/{id}/inspection")'));
    assert.ok(code.includes('@GetMapping("/company/{companyId}/inspection")'));
    assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canInspectEntitlements()")'));
});

test('AC-17 — REST API: SupportPlanChangeRequestController exposes plan change endpoints', () => {
    const ctrl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/SupportPlanChangeRequestController.java');
    const code = fs.readFileSync(ctrl, 'utf8');

    assert.ok(code.includes('@RequestMapping("/api/v1/support/billing/plan-changes")'));
    assert.ok(code.includes('@GetMapping("/preview")'));
    assert.ok(code.includes('@PostMapping("/{id}/approve")'));
    assert.ok(code.includes('@PostMapping("/{id}/apply")'));
    assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canRequestPlanChange()")'));
    assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canApprovePlanChange()")'));
    assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canExecutePlanChange()")'));
});

test('AC-18 — REST API: SupportSubscriptionReconciliationController exposes reconciliation endpoints', () => {
    const ctrl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/SupportSubscriptionReconciliationController.java');
    const code = fs.readFileSync(ctrl, 'utf8');

    assert.ok(code.includes('@RequestMapping("/api/v1/support/billing/reconciliations")'));
    assert.ok(code.includes('@PostMapping("/run")'));
    assert.ok(code.includes('@GetMapping("/discrepancies")'));
    assert.ok(code.includes('@PostMapping("/discrepancies/{id}/remediate")'));
    assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canExecuteReconciliation()")'));
    assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canRemediateSubscription()")'));
});

test('AC-19 — Frontend UI: dashboard.html provides full Subscriptions & Reconciliation workspace', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/billing-support-specialist/dashboard.html');
    const html = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(html.includes('id="billing-subtab-btn-subscriptions"'));
    assert.ok(html.includes('id="billing-subview-subscriptions"'));
    assert.ok(html.includes('id="table-subscriptions"'));
    assert.ok(html.includes('id="table-plan-change-requests"'));
    assert.ok(html.includes('id="table-subscription-discrepancies"'));
    assert.ok(html.includes('id="table-reconciliation-runs"'));
    assert.ok(html.includes('id="modal-run-reconciliation"'));
    assert.ok(html.includes('id="modal-create-plan-change"'));
    assert.ok(html.includes('id="modal-remediate-discrepancy"'));
    assert.ok(html.includes('id="drawer-subscription-detail"'));
    assert.ok(html.includes('id="drawer-plan-change-detail"'));
    assert.ok(html.includes('btn-calc-pcr-preview'));
});

test('AC-20 — Frontend API & Controller: dashboard.api.js and dashboard.js wire all endpoints', () => {
    const apiPath = path.join(ROOT, 'frontend/app/billing-support-specialist/dashboard.api.js');
    const jsPath = path.join(ROOT, 'frontend/app/billing-support-specialist/dashboard.js');
    const api = fs.readFileSync(apiPath, 'utf8');
    const js = fs.readFileSync(jsPath, 'utf8');

    assert.ok(api.includes('inspectSubscription'));
    assert.ok(api.includes('previewPlanChange'));
    assert.ok(api.includes('createPlanChangeRequest'));
    assert.ok(api.includes('approvePlanChange'));
    assert.ok(api.includes('applyPlanChange'));
    assert.ok(api.includes('triggerReconciliation'));
    assert.ok(api.includes('remediateDiscrepancy'));

    assert.ok(js.includes('loadSubscriptionsWorkspace'));
    assert.ok(js.includes('renderSubscriptionsTable'));
    assert.ok(js.includes('renderPlanChangeRequestsTable'));
    assert.ok(js.includes('renderSubscriptionDiscrepanciesTable'));
    assert.ok(js.includes('openSubscriptionDetail'));
    assert.ok(js.includes('openPlanChangeDetail'));
});
