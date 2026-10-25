package com.hyrrapp.modules.persistence;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.inbox.AggregateOrderingGuard;
import com.hyrrapp.common.inbox.AggregateOrderingResult;
import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.persistence.migration.*;
import com.hyrrapp.modules.persistence.migration.entity.MigrationLedgerEntity;
import com.hyrrapp.modules.persistence.migration.repository.MigrationLedgerRepository;
import com.hyrrapp.modules.persistence.ownership.DatabaseDomain;
import com.hyrrapp.modules.persistence.ownership.DatabaseOwnershipRegistry;
import com.hyrrapp.modules.persistence.ownership.TableOwnershipDescriptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Module 48 Comprehensive Architectural & Integration Verification Suite:
 * Service Data Isolation, Event Consistency & Migration Recovery.
 */
@DisplayName("Module 48: Service Data Isolation, Event Consistency & Migration Recovery Test")
public class Module48ServiceDataIsolationAndMigrationRecoveryTest {

    @Nested
    @DisplayName("1. Single-Writer Data Ownership & Boundary Enforcement")
    class DataOwnershipBoundaryTests {

        private final DatabaseOwnershipRegistry registry = new DatabaseOwnershipRegistry();

        @Test
        @DisplayName("All 10 canonical domains have non-blank schemas and defined metadata")
        void testCanonicalDomainsIntegrity() {
            assertThat(DatabaseDomain.values()).hasSize(10);
            for (DatabaseDomain domain : DatabaseDomain.values()) {
                assertThat(domain.getTargetSchema()).isNotBlank();
                assertThat(domain.getDisplayName()).isNotBlank();
                assertThat(domain.getDescription()).isNotBlank();
            }
        }

        @Test
        @DisplayName("Core and extended tables (Modules 42-47) are registered with single authoritative write owners")
        void testAuthoritativeWriteOwners() {
            // IAM
            assertThat(registry.getOwnerDomain("users")).isEqualTo(DatabaseDomain.IAM);
            assertThat(registry.getOwnerDomain("refresh_tokens")).isEqualTo(DatabaseDomain.IAM);

            // Company & Tenant
            assertThat(registry.getOwnerDomain("companies")).isEqualTo(DatabaseDomain.COMPANY_TENANT);
            assertThat(registry.getOwnerDomain("company_members")).isEqualTo(DatabaseDomain.COMPANY_TENANT);
            assertThat(registry.getOwnerDomain("company_documents")).isEqualTo(DatabaseDomain.COMPANY_TENANT);
            assertThat(registry.getOwnerDomain("verification_documents")).isEqualTo(DatabaseDomain.COMPANY_TENANT);

            // Job Management
            assertThat(registry.getOwnerDomain("job_postings")).isEqualTo(DatabaseDomain.JOB_MANAGEMENT);
            assertThat(registry.getOwnerDomain("job_form_definitions")).isEqualTo(DatabaseDomain.JOB_MANAGEMENT);
            assertThat(registry.getOwnerDomain("job_form_versions")).isEqualTo(DatabaseDomain.JOB_MANAGEMENT);

            // Candidate Profile
            assertThat(registry.getOwnerDomain("user_profiles")).isEqualTo(DatabaseDomain.CANDIDATE_PROFILE);
            assertThat(registry.getOwnerDomain("user_documents")).isEqualTo(DatabaseDomain.CANDIDATE_PROFILE);

            // Application Pipeline
            assertThat(registry.getOwnerDomain("job_applications")).isEqualTo(DatabaseDomain.APPLICATION_PIPELINE);
            assertThat(registry.getOwnerDomain("application_status_history")).isEqualTo(DatabaseDomain.APPLICATION_PIPELINE);

            // Interview Calendar
            assertThat(registry.getOwnerDomain("interviews")).isEqualTo(DatabaseDomain.INTERVIEW_CALENDAR);

            // Billing & Entitlement
            assertThat(registry.getOwnerDomain("billing_subscription_plans")).isEqualTo(DatabaseDomain.BILLING_ENTITLEMENT);
            assertThat(registry.getOwnerDomain("billing_invoices")).isEqualTo(DatabaseDomain.BILLING_ENTITLEMENT);
            assertThat(registry.getOwnerDomain("workspace_entitlements")).isEqualTo(DatabaseDomain.BILLING_ENTITLEMENT);
            assertThat(registry.getOwnerDomain("billing_reconciliation_runs")).isEqualTo(DatabaseDomain.BILLING_ENTITLEMENT);

            // Governance & Audit
            assertThat(registry.getOwnerDomain("super_admin_audit_logs")).isEqualTo(DatabaseDomain.GOVERNANCE_AUDIT);
            assertThat(registry.getOwnerDomain("integration_sync_runs")).isEqualTo(DatabaseDomain.GOVERNANCE_AUDIT);
            assertThat(registry.getOwnerDomain("integration_sync_checkpoints")).isEqualTo(DatabaseDomain.GOVERNANCE_AUDIT);
            assertThat(registry.getOwnerDomain("outbox_events")).isEqualTo(DatabaseDomain.GOVERNANCE_AUDIT);
            assertThat(registry.getOwnerDomain("consumer_inbox")).isEqualTo(DatabaseDomain.GOVERNANCE_AUDIT);
            assertThat(registry.getOwnerDomain("migration_ledger_records")).isEqualTo(DatabaseDomain.GOVERNANCE_AUDIT);
        }

        @Test
        @DisplayName("Cross-domain direct write attempts are strictly rejected with UnauthorizedException")
        void testCrossDomainWriteViolationRejected() {
            // Unpermitted cross-domain write
            assertFalse(registry.isWritePermitted("workspace_entitlements", DatabaseDomain.JOB_MANAGEMENT));
            assertThatThrownBy(() -> registry.validateWriteOwnership("workspace_entitlements", DatabaseDomain.JOB_MANAGEMENT))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Cross-domain write violation");

            assertFalse(registry.isWritePermitted("user_documents", DatabaseDomain.COMPANY_TENANT));
            assertThatThrownBy(() -> registry.validateWriteOwnership("user_documents", DatabaseDomain.COMPANY_TENANT))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Cross-domain write violation");

            // Permitted authoritative domain write
            assertTrue(registry.isWritePermitted("workspace_entitlements", DatabaseDomain.BILLING_ENTITLEMENT));
            assertDoesNotThrow(() -> registry.validateWriteOwnership("workspace_entitlements", DatabaseDomain.BILLING_ENTITLEMENT));

            assertTrue(registry.isWritePermitted("user_documents", DatabaseDomain.CANDIDATE_PROFILE));
            assertDoesNotThrow(() -> registry.validateWriteOwnership("user_documents", DatabaseDomain.CANDIDATE_PROFILE));
        }
    }

    @Nested
    @DisplayName("2. Database Migration Expand-and-Contract Governance & Phase Lifecycle")
    class MigrationExpandContractTests {

        private final MigrationLedgerRepository ledgerRepository = mock(MigrationLedgerRepository.class);
        private final DatabaseOwnershipRegistry ownershipRegistry = new DatabaseOwnershipRegistry();
        private final DataReconciliationService reconciliationService = new DataReconciliationService();
        private MigrationRecoveryEngine recoveryEngine;

        @BeforeEach
        void setUp() {
            recoveryEngine = new MigrationRecoveryEngine(ledgerRepository, ownershipRegistry, reconciliationService);
        }

        @Test
        @DisplayName("Valid phase transitions follow strict EXPAND -> MIGRATE -> SWITCH -> CONTRACT sequence")
        void testValidPhaseTransitions() {
            assertDoesNotThrow(() -> recoveryEngine.validatePhaseTransition(MigrationPhase.EXPAND, MigrationPhase.MIGRATE));
            assertDoesNotThrow(() -> recoveryEngine.validatePhaseTransition(MigrationPhase.MIGRATE, MigrationPhase.SWITCH));
            assertDoesNotThrow(() -> recoveryEngine.validatePhaseTransition(MigrationPhase.SWITCH, MigrationPhase.CONTRACT));
        }

        @Test
        @DisplayName("Illegal phase transitions (skipping phases or premature contract) throw IllegalStateException")
        void testIllegalPhaseTransitionsBlocked() {
            assertThatThrownBy(() -> recoveryEngine.validatePhaseTransition(MigrationPhase.EXPAND, MigrationPhase.SWITCH))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Illegal migration phase transition");

            assertThatThrownBy(() -> recoveryEngine.validatePhaseTransition(MigrationPhase.EXPAND, MigrationPhase.CONTRACT))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Illegal migration phase transition");

            assertThatThrownBy(() -> recoveryEngine.validatePhaseTransition(MigrationPhase.CONTRACT, MigrationPhase.EXPAND))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test
        @DisplayName("Data reconciliation discrepancy prevents completion and requires manual operator review")
        void testReconciliationDiscrepancyBlocksCompletion() {
            String migrationId = "mig_app_docs_001";
            MigrationLedgerEntity existing = MigrationLedgerEntity.builder()
                    .migrationId(migrationId)
                    .tableName("user_documents")
                    .sourceDomain(DatabaseDomain.CANDIDATE_PROFILE)
                    .targetDomain(DatabaseDomain.CANDIDATE_PROFILE)
                    .status(MigrationStatus.RUNNING)
                    .phase(MigrationPhase.SWITCH)
                    .recordsProcessed(100L)
                    .build();

            when(ledgerRepository.findByMigrationId(migrationId)).thenReturn(Optional.of(existing));
            when(ledgerRepository.save(any(MigrationLedgerEntity.class))).thenAnswer(i -> i.getArgument(0));

            // Reconciliation reports 5 missing records
            ReconciliationSummary discrepancySummary = reconciliationService.reconcileTable("user_documents", 100, 95, 0);
            MigrationLedgerEntity completed = recoveryEngine.completeMigration(migrationId, discrepancySummary);

            assertThat(completed.getStatus()).isEqualTo(MigrationStatus.MANUAL_REVIEW_REQUIRED);
            assertThat(completed.getFailureCategory()).isEqualTo(MigrationFailureCategory.DATA_CORRUPTION_MANUAL);
            assertThat(completed.getErrorMessage()).contains("differ by 5 records");
        }

        @Test
        @DisplayName("Clean reconciliation marks migration COMPLETED and records timestamps")
        void testCleanReconciliationCompletesMigration() {
            String migrationId = "mig_workspace_entitlements_002";
            MigrationLedgerEntity existing = MigrationLedgerEntity.builder()
                    .migrationId(migrationId)
                    .tableName("workspace_entitlements")
                    .sourceDomain(DatabaseDomain.BILLING_ENTITLEMENT)
                    .targetDomain(DatabaseDomain.BILLING_ENTITLEMENT)
                    .status(MigrationStatus.RUNNING)
                    .phase(MigrationPhase.SWITCH)
                    .recordsProcessed(50L)
                    .build();

            when(ledgerRepository.findByMigrationId(migrationId)).thenReturn(Optional.of(existing));
            when(ledgerRepository.save(any(MigrationLedgerEntity.class))).thenAnswer(i -> i.getArgument(0));

            ReconciliationSummary cleanSummary = reconciliationService.reconcileTable("workspace_entitlements", 50, 50, 0);
            MigrationLedgerEntity completed = recoveryEngine.completeMigration(migrationId, cleanSummary);

            assertThat(completed.getStatus()).isEqualTo(MigrationStatus.COMPLETED);
            assertThat(completed.getCompletedAt()).isNotNull();
            assertThat(completed.getErrorMessage()).isNull();
        }
    }

    @Nested
    @DisplayName("3. Interrupted Migration Checkpoint & Safe Recovery Tests")
    class InterruptedMigrationRecoveryTests {

        private final MigrationLedgerRepository ledgerRepository = mock(MigrationLedgerRepository.class);
        private final DatabaseOwnershipRegistry ownershipRegistry = new DatabaseOwnershipRegistry();
        private final DataReconciliationService reconciliationService = new DataReconciliationService();
        private MigrationRecoveryEngine recoveryEngine;

        @BeforeEach
        void setUp() {
            recoveryEngine = new MigrationRecoveryEngine(ledgerRepository, ownershipRegistry, reconciliationService);
        }

        @Test
        @DisplayName("Advance checkpoint records durable lastProcessedId and updates processed record count")
        void testAdvanceCheckpoint() {
            String migrationId = "mig_job_forms_003";
            MigrationLedgerEntity entity = MigrationLedgerEntity.builder()
                    .migrationId(migrationId)
                    .tableName("job_form_definitions")
                    .sourceDomain(DatabaseDomain.JOB_MANAGEMENT)
                    .targetDomain(DatabaseDomain.JOB_MANAGEMENT)
                    .status(MigrationStatus.RUNNING)
                    .lastProcessedId(0L)
                    .recordsProcessed(0L)
                    .recordsRejected(0L)
                    .build();

            when(ledgerRepository.findByMigrationId(migrationId)).thenReturn(Optional.of(entity));
            when(ledgerRepository.save(any(MigrationLedgerEntity.class))).thenAnswer(i -> i.getArgument(0));

            MigrationLedgerEntity updated = recoveryEngine.advanceCheckpoint(migrationId, 250L, "cursor_batch_5", 50L, 0L);

            assertThat(updated.getLastProcessedId()).isEqualTo(250L);
            assertThat(updated.getCheckpointCursor()).isEqualTo("cursor_batch_5");
            assertThat(updated.getRecordsProcessed()).isEqualTo(50L);
            assertThat(updated.getStatus()).isEqualTo(MigrationStatus.RUNNING);
        }

        @Test
        @DisplayName("Transient network failure is classified as TRANSIENT_RETRYABLE and permits auto-resume")
        void testTransientFailureAutoResume() {
            String migrationId = "mig_transient_004";
            MigrationLedgerEntity entity = MigrationLedgerEntity.builder()
                    .migrationId(migrationId)
                    .tableName("company_documents")
                    .sourceDomain(DatabaseDomain.COMPANY_TENANT)
                    .targetDomain(DatabaseDomain.COMPANY_TENANT)
                    .status(MigrationStatus.RUNNING)
                    .retryCount(1)
                    .maxRetries(3)
                    .build();

            when(ledgerRepository.findByMigrationId(migrationId)).thenReturn(Optional.of(entity));
            when(ledgerRepository.save(any(MigrationLedgerEntity.class))).thenAnswer(i -> i.getArgument(0));

            IOException networkError = new IOException("Connection reset by peer; connection timeout");
            MigrationLedgerEntity failed = recoveryEngine.recordFailure(migrationId, networkError, null, "Retry batch");

            assertThat(failed.getStatus()).isEqualTo(MigrationStatus.FAILED);
            assertThat(failed.getFailureCategory()).isEqualTo(MigrationFailureCategory.TRANSIENT_RETRYABLE);
            assertTrue(recoveryEngine.canAutoResume(migrationId));
        }

        @Test
        @DisplayName("Resumption of interrupted migration restarts strictly from lastProcessedId without reprocessing")
        void testResumeFromCheckpoint() {
            String migrationId = "mig_resume_005";
            MigrationLedgerEntity entity = MigrationLedgerEntity.builder()
                    .migrationId(migrationId)
                    .tableName("job_postings")
                    .sourceDomain(DatabaseDomain.JOB_MANAGEMENT)
                    .targetDomain(DatabaseDomain.JOB_MANAGEMENT)
                    .status(MigrationStatus.FAILED)
                    .lastProcessedId(542L)
                    .checkpointCursor("cursor_batch_10")
                    .recordsProcessed(500L)
                    .retryCount(1)
                    .maxRetries(3)
                    .failureCategory(MigrationFailureCategory.TRANSIENT_RETRYABLE)
                    .build();

            when(ledgerRepository.findByMigrationId(migrationId)).thenReturn(Optional.of(entity));
            when(ledgerRepository.save(any(MigrationLedgerEntity.class))).thenAnswer(i -> i.getArgument(0));

            MigrationRecoveryEngine.ResumptionContext ctx = recoveryEngine.resumeInterruptedMigration(migrationId);

            assertThat(ctx.migrationId()).isEqualTo(migrationId);
            assertThat(ctx.lastProcessedId()).isEqualTo(542L);
            assertThat(ctx.recordsProcessedSoFar()).isEqualTo(500L);
            assertThat(ctx.retryAttempt()).isEqualTo(2);
            assertThat(entity.getStatus()).isEqualTo(MigrationStatus.RESUMING);
        }

        @Test
        @DisplayName("Max retries exceeded transitions migration to MANUAL_REVIEW_REQUIRED")
        void testMaxRetriesExceededRequiresManualReview() {
            String migrationId = "mig_exhausted_006";
            MigrationLedgerEntity entity = MigrationLedgerEntity.builder()
                    .migrationId(migrationId)
                    .tableName("users")
                    .status(MigrationStatus.FAILED)
                    .retryCount(3)
                    .maxRetries(3)
                    .build();

            when(ledgerRepository.findByMigrationId(migrationId)).thenReturn(Optional.of(entity));
            when(ledgerRepository.save(any(MigrationLedgerEntity.class))).thenAnswer(i -> i.getArgument(0));

            assertThatThrownBy(() -> recoveryEngine.resumeInterruptedMigration(migrationId))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Max retries exceeded");

            assertThat(entity.getStatus()).isEqualTo(MigrationStatus.MANUAL_REVIEW_REQUIRED);
        }
    }

    @Nested
    @DisplayName("4. Transactional Outbox & Event Delivery Guarantees")
    class TransactionalOutboxAndEventConsistencyTests {

        private final OutboxEventRepository outboxEventRepository = mock(OutboxEventRepository.class);
        private final com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
        private TransactionalOutboxService outboxService;
        private ReliableOutboxEventPublisher outboxPublisher;

        @BeforeEach
        void setUp() {
            outboxService = new TransactionalOutboxService(outboxEventRepository, objectMapper);
            outboxPublisher = new ReliableOutboxEventPublisher(outboxEventRepository, mock(org.springframework.context.ApplicationEventPublisher.class), objectMapper);
        }

        @Test
        @DisplayName("Domain event recorded into transactional outbox with stable identity and audit correlation")
        void testTransactionalOutboxRecording() {
            String eventId = UUID.randomUUID().toString();
            String correlationId = "corr_" + UUID.randomUUID();
            String causationId = "cause_" + UUID.randomUUID();

            DomainEvent event = DomainEvent.builder()
                    .eventId(eventId)
                    .eventType(EventType.JOB_POSTING_PUBLISHED)
                    .aggregateType("JOB_POSTING")
                    .aggregateId(101L)
                    .tenantId("tenant_abc")
                    .correlationId(correlationId)
                    .causationId(causationId)
                    .eventVersion(1)
                    .payload(Map.of("title", "Senior Cloud Architect", "department", "Platform Engineering"))
                    .build();

            when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(i -> i.getArgument(0));

            OutboxEvent recorded = outboxService.recordEvent(event);

            assertThat(recorded.getEventId()).isEqualTo(eventId);
            assertThat(recorded.getEventType()).isEqualTo(EventType.JOB_POSTING_PUBLISHED);
            assertThat(recorded.getAggregateId()).isEqualTo(101L);
            assertThat(recorded.getTenantId()).isEqualTo("tenant_abc");
            assertThat(recorded.getCorrelationId()).isEqualTo(correlationId);
            assertThat(recorded.getCausationId()).isEqualTo(causationId);
            assertThat(recorded.getStatus()).isEqualTo(OutboxStatus.PENDING);
        }

        @Test
        @DisplayName("Outbox failure classifier correctly distinguishes transient vs non-transient failures")
        void testOutboxFailureClassification() {
            assertTrue(outboxPublisher.isTransientFailure(new IOException("Broker unreachable: connection refused")));
            assertTrue(outboxPublisher.isTransientFailure(new RuntimeException("Socket timeout awaiting broker ACK")));

            assertFalse(outboxPublisher.isTransientFailure(new IllegalArgumentException("Invalid payload schema")));
            assertFalse(outboxPublisher.isTransientFailure(new jakarta.validation.ValidationException("Field cannot be null")));
        }

        @Test
        @DisplayName("Dead-letter event can be safely replayed by operator preserving original event identity")
        void testPoisonedEventReplay() {
            String eventId = "evt_poison_789";
            OutboxEvent poisoned = OutboxEvent.builder()
                    .eventId(eventId)
                    .eventType(EventType.PAYMENT_FAILED)
                    .status(OutboxStatus.DEAD_LETTER)
                    .attemptCount(5)
                    .failureReason("Payment provider schema violation")
                    .build();

            when(outboxEventRepository.findByEventId(eventId)).thenReturn(Optional.of(poisoned));
            when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(i -> i.getArgument(0));

            boolean replayed = outboxPublisher.replayPoisonedEvent(eventId, "Operator validated payload schema fix", "sec-admin-1");

            assertTrue(replayed);
            assertThat(poisoned.getStatus()).isEqualTo(OutboxStatus.PENDING);
            assertThat(poisoned.getAttemptCount()).isEqualTo(0);
            assertThat(poisoned.getFailureReason()).isNull();
        }
    }

    @Nested
    @DisplayName("5. Consumer Inbox Deduplication & Monotonic Aggregate Ordering")
    class ConsumerInboxAndOrderingTests {

        private final com.hyrrapp.modules.automation.repository.ConsumerInboxRepository inboxRepository =
                mock(com.hyrrapp.modules.automation.repository.ConsumerInboxRepository.class);
        private AggregateOrderingGuard orderingGuard;

        @BeforeEach
        void setUp() {
            orderingGuard = new AggregateOrderingGuard(inboxRepository);
        }

        @Test
        @DisplayName("Monotonic aggregate sequence ordering evaluates valid, stale, and gap versions")
        void testMonotonicAggregateOrdering() {
            String consumer = "JobSearchIndexingConsumer";
            String aggregateId = "job_post_999";

            // When no previous version has been processed
            when(inboxRepository.findTopByConsumerNameAndAggregateIdOrderByAggregateVersionDesc(consumer, aggregateId))
                    .thenReturn(Optional.empty());

            // First event v1: valid contiguous
            AggregateOrderingResult v1 = orderingGuard.evaluateOrdering(consumer, aggregateId, 1L);
            assertThat(v1.status()).isEqualTo(AggregateOrderingResult.Status.CONTIGUOUS_VALID);

            // Sequence gap: event v3 arrives before v1/v2: sequence gap detected
            AggregateOrderingResult gapV3 = orderingGuard.evaluateOrdering(consumer, aggregateId, 3L);
            assertThat(gapV3.status()).isEqualTo(AggregateOrderingResult.Status.SEQUENCE_GAP_DETECTED);

            // When v2 has been processed
            com.hyrrapp.modules.automation.entity.ConsumerInboxEntity processedV2 =
                    com.hyrrapp.modules.automation.entity.ConsumerInboxEntity.builder()
                            .aggregateId(aggregateId)
                            .aggregateVersion(2L)
                            .build();

            when(inboxRepository.findTopByConsumerNameAndAggregateIdOrderByAggregateVersionDesc(consumer, aggregateId))
                    .thenReturn(Optional.of(processedV2));

            // Stale event v1 arrives after v2: duplicate stale suppressed
            AggregateOrderingResult staleV1 = orderingGuard.evaluateOrdering(consumer, aggregateId, 1L);
            assertThat(staleV1.status()).isEqualTo(AggregateOrderingResult.Status.DUPLICATE_STALE);

            // Next valid sequence v3 arrives: valid contiguous
            AggregateOrderingResult v3 = orderingGuard.evaluateOrdering(consumer, aggregateId, 3L);
            assertThat(v3.status()).isEqualTo(AggregateOrderingResult.Status.CONTIGUOUS_VALID);
        }
    }

    @Nested
    @DisplayName("6. Database Safety Gate & Host Port 5432 Protection")
    class DatabaseSafetyGateTests {

        @Test
        @DisplayName("Host port 5432 and hyrrapp database names are blocked on all hosts")
        void testPort5432SafetyGate() {
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/hyrrapp"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://127.0.0.1:5432/careertrack"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://remote-host:5432/hyrrapp"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://remote-host:5433/hyrrapp"));

            assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5433/hyrrapp_isolated_test"));
            assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:h2:mem:hyrrapp_test"));
        }
    }
}
