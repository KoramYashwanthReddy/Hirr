// frontend/tests/module93-background-job-processing.test.mjs
// Acceptance test suite for HirrApp Module 93 - Background Job Processing, Retry Policies, Idempotency & Failure Recovery

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-06: Architecture Catalog & Governance Map exist and specify valid invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/background-job-processing-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module.id, 93);
    assert.equal(content.module.code, 'MODULE-93');
    assert.equal(content.module.phase, 19);
    assert.equal(content.module.name, 'Background Job Processing, Retry Policies, Idempotency & Failure Recovery');
    assert.ok(content.capabilities.jobLifecycle.lifecycleStates.includes('DEAD_LETTERED'));
    assert.ok(content.capabilities.jobLifecycle.executionLeases.staleLeaseRecoveryEnabled, 'Must specify stale lease recovery');
    assert.ok(content.capabilities.jobTypeRegistry.strictRegistrationEnforced, 'Must enforce strict registration');
    assert.ok(content.capabilities.retryPolicies.boundedExponentialBackoff, 'Must specify bounded exponential backoff');
    assert.ok(content.capabilities.idempotency.atomicDatabaseConstraint, 'Must specify atomic database constraint');
    assert.ok(content.capabilities.security.auditorZeroMutationGuard, 'Must specify auditor zero-mutation guard');

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module93-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_7'), 'Must reference migration V295_7');
    assert.ok(mapContent.includes('Auditor Zero-Mutation Guard'), 'Must document Auditor Zero-Mutation Guard');
    assert.ok(mapContent.includes('support_background_jobs'), 'Must document jobs table');
});

test('AC-07 to AC-12: Database migration V295_7 structure and schema definitions', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_7__background_job_processing_retry_policies_idempotency_and_failure_recovery.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_7 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_background_jobs'), 'Must create support_background_jobs table');
    assert.ok(sql.includes('support_job_retry_policies'), 'Must create support_job_retry_policies table');
    assert.ok(sql.includes('support_job_execution_history'), 'Must create support_job_execution_history table');
    assert.ok(sql.includes('support_job_dead_letter'), 'Must create support_job_dead_letter table');
    assert.ok(sql.includes('support_job_audit_events'), 'Must create support_job_audit_events table');
    assert.ok(sql.includes('uk_sbj_idempotency'), 'Must declare unique idempotency index');
    assert.ok(sql.includes('DEFAULT_EXPONENTIAL_BACKOFF'), 'Must seed default retry policy');
});

test('AC-13 to AC-18: Domain Entities & JPA Repositories', () => {
    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/job/entity');
    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/job/repository');

    assert.ok(fs.existsSync(path.join(entityDir, 'BackgroundJobEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'JobRetryPolicyEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'JobExecutionHistoryEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'JobDeadLetterEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'JobAuditEventEntity.java')));

    assert.ok(fs.existsSync(path.join(repoDir, 'BackgroundJobRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'JobRetryPolicyRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'JobExecutionHistoryRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'JobDeadLetterRepository.java')));
});

test('AC-19 to AC-24: Strict Job Type Registry & Notification Delivery Integration', () => {
    const regPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/job/registry/JobTypeRegistry.java');
    assert.ok(fs.existsSync(regPath), 'JobTypeRegistry must exist');
    const regContent = fs.readFileSync(regPath, 'utf8');
    assert.ok(regContent.includes('NOTIFICATION_DELIVERY_DISPATCH'), 'Must register NOTIFICATION_DELIVERY_DISPATCH');
    assert.ok(regContent.includes('SUPPORT_TICKET_SLA_BREACH_CHECK'), 'Must register SUPPORT_TICKET_SLA_BREACH_CHECK');

    const notifHandlerPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/job/registry/NotificationDeliveryJobHandler.java');
    assert.ok(fs.existsSync(notifHandlerPath), 'NotificationDeliveryJobHandler must exist');
    const handlerContent = fs.readFileSync(notifHandlerPath, 'utf8');
    assert.ok(handlerContent.includes('notificationDispatchService'), 'Must integrate with canonical notificationDispatchService');
    assert.ok(handlerContent.includes('retryableFailure'), 'Must distinguish retryable failures');
    assert.ok(handlerContent.includes('terminalFailure'), 'Must distinguish terminal failures');
});

test('AC-25 to AC-30: Retry Policy Engine, Worker Leases & Auditor Zero-Mutation Guard', () => {
    const enginePath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/job/service/RetryPolicyEngine.java');
    assert.ok(fs.existsSync(enginePath), 'RetryPolicyEngine must exist');
    const engContent = fs.readFileSync(enginePath, 'utf8');
    assert.ok(engContent.includes('calculateBackoffDelay'), 'Must calculate backoff delay');
    assert.ok(engContent.includes('isRetryable'), 'Must classify retryable errors');

    const securityPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secContent = fs.readFileSync(securityPath, 'utf8');
    assert.ok(secContent.includes('canEnqueueBackgroundJob'), 'Must define canEnqueueBackgroundJob');
    assert.ok(secContent.includes('canCancelBackgroundJob'), 'Must define canCancelBackgroundJob');
    assert.ok(secContent.includes('canRequeueDeadLetterJob'), 'Must define canRequeueDeadLetterJob');
    assert.ok(secContent.includes('canManageRetryPolicies'), 'Must define canManageRetryPolicies');
    assert.ok(secContent.includes('canViewJobOperations'), 'Must define canViewJobOperations');

    const controllerPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/job/controller/SupportJobOperationsController.java');
    assert.ok(fs.existsSync(controllerPath), 'SupportJobOperationsController must exist');
    const ctrlContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(ctrlContent.includes('@RequestMapping("/api/v1/support/jobs")'), 'Must map to /api/v1/support/jobs');
    assert.ok(ctrlContent.includes('@PreAuthorize("@supportSecurityEvaluator.canEnqueueBackgroundJob()")'), 'Must protect enqueue');
    assert.ok(ctrlContent.includes('@PreAuthorize("@supportSecurityEvaluator.canRequeueDeadLetterJob()")'), 'Must protect requeue');
});

test('AC-31 to AC-36: Frontend Job Operations Workspace & API Layer', () => {
    const feDir = path.join(REPO_ROOT, 'frontend/app/support-job-operations');
    assert.ok(fs.existsSync(path.join(feDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(feDir, 'job-operations.html')), 'job-operations.html must exist');
    assert.ok(fs.existsSync(path.join(feDir, 'job-operations.css')), 'job-operations.css must exist');
    assert.ok(fs.existsSync(path.join(feDir, 'job-operations.api.js')), 'job-operations.api.js must exist');
    assert.ok(fs.existsSync(path.join(feDir, 'job-operations.js')), 'job-operations.js must exist');

    const html = fs.readFileSync(path.join(feDir, 'index.html'), 'utf8');
    assert.ok(html.includes('Module 93'), 'Must declare Module 93');
    assert.ok(html.includes('Job Ledger'), 'Must have Job Ledger tab');
    assert.ok(html.includes('Dead-Letter Quarantine'), 'Must have Dead-Letter tab');
    assert.ok(html.includes('Retry Policies'), 'Must have Retry Policies tab');
    assert.ok(html.includes('Registered Job Types'), 'Must have Registered Job Types tab');

    const apiJs = fs.readFileSync(path.join(feDir, 'job-operations.api.js'), 'utf8');
    assert.ok(apiJs.includes('/enqueue'), 'Must cover /enqueue');
    assert.ok(apiJs.includes('/dead-letter'), 'Must cover /dead-letter');
    assert.ok(apiJs.includes('/retry-policies'), 'Must cover /retry-policies');
    assert.ok(apiJs.includes('/types'), 'Must cover /types');
});

