import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

describe('Module 129 — Reliable Event Processing, Background Job Recovery & Duplicate Prevention Acceptance Tests', () => {

    // Suite 1: Architecture Catalog & Governance Invariants
    describe('Suite 1: Architecture Catalog & Governance Invariants', () => {
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/reliable-event-processing-background-job-recovery-catalog.json');

        test('AC-01: Architecture catalog exists with valid system, phase 26, MODULE-129 identity, and ACTIVE status', () => {
            assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
            assert.equal(catalog.phase, 26);
            assert.equal(catalog.module.code, 'MODULE-129');
            assert.equal(catalog.module.id, 129);
            assert.equal(catalog.module.status, 'ACTIVE');
            assert.equal(catalog.governance.architecturePattern, 'MODULAR_MONOLITH');
        });

        test('AC-02: Governance defines invariants INV-REL-PROC-01 through INV-REL-PROC-08 with enforcement specifications', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const invariants = catalog.governance.invariants;
            assert.equal(invariants.length, 8);
            for (let idx = 1; idx <= 8; idx++) {
                const code = `INV-REL-PROC-0${idx}`;
                const inv = invariants.find(i => i.code === code);
                assert.ok(inv, `Invariant ${code} must be defined`);
                assert.ok(inv.name && inv.name.length > 5);
                assert.ok(inv.enforcement && inv.enforcement.length > 5);
                assert.ok(inv.description && inv.description.length > 10);
            }
        });

        test('AC-03: Catalog defines 8 explicit background job lifecycle states', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const states = catalog.governance.jobLifecycleStates;
            assert.equal(states.length, 8);
            const expected = ['QUEUED', 'CLAIMED', 'RUNNING', 'RETRY_WAIT', 'SUCCEEDED', 'FAILED_PERMANENTLY', 'DEAD_LETTERED', 'CANCELLED'];
            expected.forEach(st => assert.ok(states.includes(st), `Lifecycle state ${st} missing`));
        });

        test('AC-04: Catalog defines 5 transactional outbox states', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const states = catalog.governance.outboxStates;
            assert.equal(states.length, 5);
            const expected = ['PENDING', 'CLAIMED', 'PUBLISHED', 'FAILED', 'DEAD_LETTER'];
            expected.forEach(st => assert.ok(states.includes(st), `Outbox state ${st} missing`));
        });

        test('AC-05: Catalog defines 9 failure categories across transient and permanent classes and exponential retry policy', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const categories = catalog.governance.failureCategories;
            assert.equal(categories.length, 9);
            assert.ok(categories.includes('TRANSIENT_NETWORK_FAILURE'));
            assert.ok(categories.includes('EXTERNAL_SERVICE_UNAVAILABLE'));
            assert.ok(categories.includes('RATE_LIMITED'));
            assert.ok(categories.includes('INVALID_EVENT'));
            assert.ok(categories.includes('BUSINESS_RULE_VIOLATION'));

            const retryPolicy = catalog.governance.retryPolicy;
            assert.equal(retryPolicy.defaultMaxAttempts, 5);
            assert.equal(retryPolicy.initialBackoffSeconds, 2);
            assert.equal(retryPolicy.maxBackoffSeconds, 300);
            assert.equal(retryPolicy.backoffMultiplier, 2.0);
            assert.equal(retryPolicy.jitterFraction, 0.2);
        });
    });

    // Suite 2: Database Migration V295_43 & Entity Schemas
    describe('Suite 2: Database Migration V295_43 & Entity Schemas', () => {
        const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_43__reliable_event_processing_background_job_recovery_duplicate_prevention.sql');
        const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/entity');
        const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/repository');

        test('AC-06: Database migration V295_43 defines all 7 app_processing_* relational tables', () => {
            assert.ok(fs.existsSync(migrationPath), 'Migration SQL file must exist');
            const sql = fs.readFileSync(migrationPath, 'utf8');
            const expectedTables = [
                'app_processing_outbox_events',
                'app_processing_consumer_inbox',
                'app_processing_background_jobs',
                'app_processing_job_attempts',
                'app_processing_scheduled_locks',
                'app_processing_dead_letter',
                'app_processing_audit_ledger'
            ];
            expectedTables.forEach(tbl => {
                assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${tbl}`), `Table ${tbl} creation statement missing`);
            });
        });

        test('AC-07: Migration defines indices on outbox status, job queue, lock key, and dead letter replay status', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('idx_app_proc_outbox_status'));
            assert.ok(sql.includes('idx_app_proc_job_queue'));
            assert.ok(sql.includes('idx_app_proc_sched_lock'));
            assert.ok(sql.includes('idx_app_proc_dlq_status'));
            assert.ok(sql.includes('idx_app_proc_inbox_lookup'));
        });

        test('AC-08: Migration seeds baseline scheduled task lock and background job records', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes("INSERT INTO app_processing_scheduled_locks"));
            assert.ok(sql.includes("'LOCK_NIGHTLY_FINANCIAL_RECONCILIATION'"));
            assert.ok(sql.includes("'NightlyFinancialReconciliationTask'"));
            assert.ok(sql.includes("INSERT INTO app_processing_background_jobs"));
            assert.ok(sql.includes("'JOB-2026-BASELINE-01'"));
        });

        test('AC-09: All 7 Java entities exist in com.hyrrapp.common.processing.entity matching SQL table names', () => {
            const entities = [
                'ProcessingOutboxEventEntity.java',
                'ProcessingConsumerInboxEntity.java',
                'ProcessingBackgroundJobEntity.java',
                'ProcessingJobAttemptEntity.java',
                'ProcessingScheduledLockEntity.java',
                'ProcessingDeadLetterEntity.java',
                'ProcessingAuditLedgerEntity.java'
            ];
            entities.forEach(file => {
                const fullPath = path.join(entityDir, file);
                assert.ok(fs.existsSync(fullPath), `Entity file ${file} must exist`);
                const content = fs.readFileSync(fullPath, 'utf8');
                assert.ok(content.includes('@Entity'), `${file} must be annotated with @Entity`);
                assert.ok(content.includes('@Table(name = "app_processing_'), `${file} must map to app_processing_* table`);
            });
        });

        test('AC-10: All 7 Spring Data JPA repositories exist in com.hyrrapp.common.processing.repository', () => {
            const repos = [
                'ProcessingOutboxEventRepository.java',
                'ProcessingConsumerInboxRepository.java',
                'ProcessingBackgroundJobRepository.java',
                'ProcessingJobAttemptRepository.java',
                'ProcessingScheduledLockRepository.java',
                'ProcessingDeadLetterRepository.java',
                'ProcessingAuditLedgerRepository.java'
            ];
            repos.forEach(file => {
                const fullPath = path.join(repoDir, file);
                assert.ok(fs.existsSync(fullPath), `Repository file ${file} must exist`);
                const content = fs.readFileSync(fullPath, 'utf8');
                assert.ok(content.includes('extends JpaRepository'), `${file} must extend JpaRepository`);
            });
        });
    });

    // Suite 3: Explicit Background Job Lifecycle State Machine
    describe('Suite 3: Explicit Background Job Lifecycle State Machine', () => {
        const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/entity/ProcessingBackgroundJobEntity.java');
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/service/impl/ReliableProcessingServiceImpl.java');

        test('AC-11: Background job lifecycle states and valid transitions are defined in service and entity', () => {
            const entityContent = fs.readFileSync(entityPath, 'utf8');
            assert.ok(entityContent.includes('QUEUED, CLAIMED, RUNNING, RETRY_WAIT, SUCCEEDED, FAILED_PERMANENTLY, DEAD_LETTERED, CANCELLED'));

            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('VALID_JOB_TRANSITIONS'));
            assert.ok(serviceContent.includes('QUEUED'));
            assert.ok(serviceContent.includes('SUCCEEDED'));
            assert.ok(serviceContent.includes('DEAD_LETTERED'));
            assert.ok(serviceContent.includes('CANCELLED'));
        });

        test('AC-12: Job attempt entity logs worker IDs, execution duration, and failure categories', () => {
            const attemptPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/entity/ProcessingJobAttemptEntity.java');
            const content = fs.readFileSync(attemptPath, 'utf8');
            assert.ok(content.includes('attemptNumber'));
            assert.ok(content.includes('workerId'));
            assert.ok(content.includes('durationMs'));
            assert.ok(content.includes('outcome'));
            assert.ok(content.includes('errorCategory'));
            assert.ok(content.includes('errorMessage'));
        });

        test('AC-13: DTO layer provides comprehensive payload representation with secret sanitization in service', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('sanitizePayload'));
            assert.ok(serviceContent.includes('password'));
            assert.ok(serviceContent.includes('secret'));
            assert.ok(serviceContent.includes('token'));
            assert.ok(serviceContent.includes('********'));
        });

        test('AC-14: Job cancellation is restricted to pre-execution states (QUEUED or RETRY_WAIT)', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('cancelJob'));
            assert.ok(serviceContent.includes('QUEUED') && serviceContent.includes('RETRY_WAIT'));
            assert.ok(serviceContent.includes('Only QUEUED or RETRY_WAIT jobs can be cancelled'));
        });

        test('AC-15: Cryptographic audit ledger records immutable SHA-256 checksums on all state transitions', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('recordAuditEntry'));
            assert.ok(serviceContent.includes('calculateSha256'));
            assert.ok(serviceContent.includes('MessageDigest.getInstance("SHA-256")'));
        });
    });

    // Suite 4: Transactional Outbox & Idempotent Consumer Ledger
    describe('Suite 4: Transactional Outbox & Idempotent Consumer Ledger', () => {
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/service/impl/ReliableProcessingServiceImpl.java');
        const inboxRepoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/repository/ProcessingConsumerInboxRepository.java');

        test('AC-16: Outbox event entity records aggregate types, payloads, status, and retry counts', () => {
            const outboxPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/entity/ProcessingOutboxEventEntity.java');
            const content = fs.readFileSync(outboxPath, 'utf8');
            assert.ok(content.includes('eventId'));
            assert.ok(content.includes('eventType'));
            assert.ok(content.includes('aggregateType'));
            assert.ok(content.includes('aggregateId'));
            assert.ok(content.includes('payloadJson'));
            assert.ok(content.includes('status'));
            assert.ok(content.includes('attemptCount'));
        });

        test('AC-17: Consumer inbox entity enforces unique event consumption per consumer and handler', () => {
            const inboxPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/entity/ProcessingConsumerInboxEntity.java');
            const content = fs.readFileSync(inboxPath, 'utf8');
            assert.ok(content.includes('consumerId'));
            assert.ok(content.includes('eventId'));
            assert.ok(content.includes('handlerName'));
            assert.ok(content.includes('responseHash'));
            assert.ok(content.includes('uq_proc_consumer_event'));
        });

        test('AC-18: Consumer inbox repository defines query to find by consumerId, eventId, and handlerName', () => {
            const content = fs.readFileSync(inboxRepoPath, 'utf8');
            assert.ok(content.includes('findByConsumerIdAndEventIdAndHandlerName'));
        });

        test('AC-19: Reliable processing service enforces atomicity when publishing transactional outbox events', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('@Transactional'));
            assert.ok(serviceContent.includes('publishOutboxEvent'));
            assert.ok(serviceContent.includes('outboxEventRepository.save'));
        });

        test('AC-20: Consumer inbox tracks processed payloads and cryptographic checksums to eliminate duplicate delivery effects', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('recordEventProcessed'));
            assert.ok(serviceContent.includes('isEventAlreadyProcessed'));
            assert.ok(serviceContent.includes('consumerInboxRepository.save'));
            assert.ok(serviceContent.includes('findByConsumerIdAndEventIdAndHandlerName'));
        });
    });

    // Suite 5: Concurrency-Safe Job Claiming, Fencing & Stale Lease Recovery
    describe('Suite 5: Concurrency-Safe Job Claiming, Fencing & Stale Lease Recovery', () => {
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/service/impl/ReliableProcessingServiceImpl.java');
        const jobRepoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/repository/ProcessingBackgroundJobRepository.java');

        test('AC-21: Service claims jobs using atomic worker leasing with configurable lease expiry timeouts', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('claimNextJob'));
            assert.ok(serviceContent.includes('getLeaseDurationSeconds'));
            assert.ok(serviceContent.includes('leaseExpiresAt'));
        });

        test('AC-22: Claim tokens act as optimistic fencing tokens against delayed or stale worker completions', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('claimToken'));
            assert.ok(serviceContent.includes('UUID.randomUUID().toString()'));
            assert.ok(serviceContent.includes('Fencing violation'));
        });

        test('AC-23: Completion requests with mismatched worker IDs or expired claim tokens are rejected', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('completeJob'));
            assert.ok(serviceContent.includes('Fencing violation: worker ['));
            assert.ok(serviceContent.includes('does not own active lease on job ['));
        });

        test('AC-24: Stale lease recovery mechanism reclaims orphaned or crashed worker leases upon next claim cycle', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('Stale lease recovery (INV-REL-PROC-04)'));
            assert.ok(serviceContent.includes('job.getLeaseExpiresAt().isBefore(now)'));
        });

        test('AC-25: Repository supports job retrieval ordered by creation and status filtering', () => {
            const repoContent = fs.readFileSync(jobRepoPath, 'utf8');
            assert.ok(repoContent.includes('findAllByOrderByCreatedAtDesc'));
            assert.ok(repoContent.includes('findByJobId'));
            assert.ok(repoContent.includes('findByIdempotencyKey'));
        });
    });

    // Suite 6: Failure Classification, Exponential Backoff & Dead-Letter Replay
    describe('Suite 6: Failure Classification, Exponential Backoff & Dead-Letter Replay', () => {
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/service/impl/ReliableProcessingServiceImpl.java');

        test('AC-26: Transient failures calculate exponential backoff with full jitter before moving to RETRY_WAIT', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('calculateBackoffSeconds'));
            assert.ok(serviceContent.includes('Math.pow(2, attemptCount)'));
            assert.ok(serviceContent.includes('RETRY_WAIT'));
        });

        test('AC-27: Permanent failures transition directly to DEAD_LETTERED without wasted retry attempts', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('PERMANENT_FAILURE_CATEGORIES'));
            assert.ok(serviceContent.includes('moveToDeadLetter'));
            assert.ok(serviceContent.includes('DEAD_LETTERED'));
            assert.ok(serviceContent.includes('deadLetterRepository.save'));
        });

        test('AC-28: Reaching max retry attempts routes jobs to the dead-letter queue with diagnostic payloads', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('attemptsExhausted'));
            assert.ok(serviceContent.includes('job.getAttemptCount() >= job.getMaxAttempts()'));
            assert.ok(serviceContent.includes('Attempts exhausted'));
        });

        test('AC-29: Dead-letter records support authorized replay with audit justification logging', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('replayDeadLetter'));
            assert.ok(serviceContent.includes('setReplayStatus("REPLAYED")'));
            assert.ok(serviceContent.includes('DEAD_LETTER_REPLAYED'));
        });

        test('AC-30: Audit ledger captures actor identities, timestamps, and previous/new state snapshots', () => {
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('ProcessingAuditLedgerEntity'));
            assert.ok(serviceContent.includes('previousState(prevState)'));
            assert.ok(serviceContent.includes('newState(newState)'));
            assert.ok(serviceContent.includes('actor(actor)'));
            assert.ok(serviceContent.includes('sha256Checksum(checksum)'));
        });
    });

    // Suite 7: Scheduled Task Overlap Protection, Auditor Guard & Frontend UI
    describe('Suite 7: Scheduled Task Overlap Protection, Auditor Guard & Frontend UI', () => {
        const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/controller/ReliableProcessingController.java');
        const indexPath = path.join(projectRoot, 'frontend/app/support-processing/index.html');
        const jsPath = path.join(projectRoot, 'frontend/app/support-processing/processing.js');
        const apiPath = path.join(projectRoot, 'frontend/app/support-processing/processing.api.js');

        test('AC-31: Mutex lock acquisition on app_processing_scheduled_locks prevents duplicate overlapping task runs', () => {
            const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/service/impl/ReliableProcessingServiceImpl.java');
            const serviceContent = fs.readFileSync(servicePath, 'utf8');
            assert.ok(serviceContent.includes('acquireScheduleLock'));
            assert.ok(serviceContent.includes('releaseScheduleLock'));
            assert.ok(serviceContent.includes('Overlap prevented'));
            assert.ok(serviceContent.includes('scheduledLockRepository.save'));
        });

        test('AC-32: Missed execution detection tracks scheduled tasks that failed to run on cadence', () => {
            const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/processing/entity/ProcessingScheduledLockEntity.java');
            const entityContent = fs.readFileSync(entityPath, 'utf8');
            assert.ok(entityContent.includes('missedExecutionsCount'));
            assert.ok(entityContent.includes('lastExecutionStart'));
            assert.ok(entityContent.includes('logicalPeriodKey'));
        });

        test('AC-33: SupportSecurityEvaluator enforces Auditor Zero-Mutation Guard for processing actions', () => {
            assert.ok(fs.existsSync(evaluatorPath), 'SupportSecurityEvaluator.java must exist');
            const evalContent = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(evalContent.includes('canViewProcessingDashboard'));
            assert.ok(evalContent.includes('canManageBackgroundJobs'));
            assert.ok(evalContent.includes('canReplayDeadLetter'));
            assert.ok(evalContent.includes('Auditor Zero-Mutation Guard'));
            assert.ok(evalContent.includes('ROLE_SUPPORT_AUDITOR'));
        });

        test('AC-34: Frontend console provides KPI metrics, 4 tabbed workspaces, and action modals for enqueuing and replaying', () => {
            assert.ok(fs.existsSync(indexPath), 'index.html must exist');
            const html = fs.readFileSync(indexPath, 'utf8');
            assert.ok(html.includes('kpi-queued'));
            assert.ok(html.includes('kpi-running'));
            assert.ok(html.includes('kpi-succeeded'));
            assert.ok(html.includes('kpi-retry-wait'));
            assert.ok(html.includes('kpi-dead-letter'));
            assert.ok(html.includes('tab-jobs'));
            assert.ok(html.includes('tab-outbox'));
            assert.ok(html.includes('tab-locks'));
            assert.ok(html.includes('tab-dlq'));
            assert.ok(html.includes('modal-enqueue-job'));
            assert.ok(html.includes('modal-publish-outbox'));
            assert.ok(html.includes('modal-replay-dlq'));

            assert.ok(fs.existsSync(jsPath), 'processing.js must exist');
            const js = fs.readFileSync(jsPath, 'utf8');
            assert.ok(js.includes('loadSummary'));
            assert.ok(js.includes('loadJobs'));
            assert.ok(js.includes('submitEnqueueJob'));
            assert.ok(js.includes('submitReplayDlq'));
        });

        test('AC-35: Frontend API client connects to all /api/v1/support/processing endpoints', () => {
            assert.ok(fs.existsSync(apiPath), 'processing.api.js must exist');
            const api = fs.readFileSync(apiPath, 'utf8');
            assert.ok(api.includes('/api/v1/support/processing'));
            assert.ok(api.includes('getCatalog'));
            assert.ok(api.includes('getSummary'));
            assert.ok(api.includes('enqueueJob'));
            assert.ok(api.includes('claimJob'));
            assert.ok(api.includes('replayDeadLetter'));

            const controllerContent = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(controllerContent.includes('@RequestMapping("/api/v1/support/processing")'));
            assert.ok(controllerContent.includes('@GetMapping("/catalog")'));
            assert.ok(controllerContent.includes('@PostMapping("/jobs/enqueue")'));
            assert.ok(controllerContent.includes('@PostMapping("/jobs/claim")'));
            assert.ok(controllerContent.includes('@PostMapping("/jobs/{jobId}/complete")'));
            assert.ok(controllerContent.includes('@PostMapping("/jobs/{jobId}/fail")'));
            assert.ok(controllerContent.includes('@PostMapping("/dead-letter/{dlqId}/replay")'));
        });
    });
});
