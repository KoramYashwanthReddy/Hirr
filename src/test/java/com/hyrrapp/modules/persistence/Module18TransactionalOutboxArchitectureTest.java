package com.hyrrapp.modules.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import jakarta.persistence.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Module 18 Architectural & Atomicity Verification Suite:
 * Validates Transactional Outbox Schema, Entity Mapping, Repository Contracts,
 * Local Database Transaction Atomicity, Dynamic Job Form Data Invariants, and Port 5432 Protection.
 */
@DisplayName("Module 18: Transactional Outbox Schema & Repository Architecture Test")
public class Module18TransactionalOutboxArchitectureTest {

    @Nested
    @DisplayName("1. Outbox Schema & Entity Mapping Tests")
    class OutboxSchemaAndEntityTests {

        @Test
        @DisplayName("OutboxEvent maps to 'outbox_events' table without cross-domain JPA associations")
        void testOutboxEventEntityMapping() {
            Class<OutboxEvent> entityClass = OutboxEvent.class;
            assertTrue(entityClass.isAnnotationPresent(Entity.class), "OutboxEvent must be a JPA @Entity");

            Table table = entityClass.getAnnotation(Table.class);
            assertNotNull(table, "OutboxEvent must specify @Table");
            assertEquals("outbox_events", table.name(), "Target table must be outbox_events");

            // Verify absence of any cross-domain relational entity associations
            for (Field field : entityClass.getDeclaredFields()) {
                assertFalse(field.isAnnotationPresent(ManyToOne.class),
                        "OutboxEvent must NOT contain @ManyToOne association: " + field.getName());
                assertFalse(field.isAnnotationPresent(OneToMany.class),
                        "OutboxEvent must NOT contain @OneToMany association: " + field.getName());
                assertFalse(field.isAnnotationPresent(OneToOne.class),
                        "OutboxEvent must NOT contain @OneToOne association: " + field.getName());
                assertFalse(field.isAnnotationPresent(ManyToMany.class),
                        "OutboxEvent must NOT contain @ManyToMany association: " + field.getName());
            }
        }

        @Test
        @DisplayName("OutboxEvent entity defines all required CloudEvents and lifecycle fields")
        void testRequiredEntityFields() throws NoSuchFieldException {
            Class<OutboxEvent> entityClass = OutboxEvent.class;

            // Stable event ID
            Field eventId = entityClass.getDeclaredField("eventId");
            Column eventIdCol = eventId.getAnnotation(Column.class);
            assertNotNull(eventIdCol);
            assertEquals("event_id", eventIdCol.name());
            assertFalse(eventIdCol.nullable(), "event_id must be NOT NULL");
            assertTrue(eventIdCol.unique(), "event_id must be unique");

            // Scalar aggregate references
            Field aggType = entityClass.getDeclaredField("aggregateType");
            assertEquals("aggregate_type", aggType.getAnnotation(Column.class).name());
            Field aggId = entityClass.getDeclaredField("aggregateId");
            assertEquals("aggregate_id", aggId.getAnnotation(Column.class).name());

            // Multitenancy and tracing
            assertNotNull(entityClass.getDeclaredField("tenantId"));
            assertNotNull(entityClass.getDeclaredField("correlationId"));
            assertNotNull(entityClass.getDeclaredField("causationId"));

            // Payload as TEXT
            Field payload = entityClass.getDeclaredField("payload");
            Column payloadCol = payload.getAnnotation(Column.class);
            assertNotNull(payloadCol);
            assertEquals("payload", payloadCol.name());
            assertFalse(payloadCol.nullable());
            assertEquals("TEXT", payloadCol.columnDefinition());

            // Versioning and leasing
            assertNotNull(entityClass.getDeclaredField("eventVersion"));
            assertNotNull(entityClass.getDeclaredField("aggregateVersion"));
            assertNotNull(entityClass.getDeclaredField("claimToken"));
            assertNotNull(entityClass.getDeclaredField("claimUntil"));

            // Timestamps
            assertNotNull(entityClass.getDeclaredField("availableAt"));
            assertNotNull(entityClass.getDeclaredField("occurredAt"));
            assertNotNull(entityClass.getDeclaredField("createdAt"));
            assertNotNull(entityClass.getDeclaredField("updatedAt"));
        }

        @Test
        @DisplayName("OutboxEvent PrePersist lifecycle callback enforces default values")
        void testPrePersistDefaults() {
            OutboxEvent event = OutboxEvent.builder()
                    .eventId("test-evt-" + UUID.randomUUID())
                    .eventType(EventType.JOB_POSTING_PUBLISHED)
                    .aggregateType("JOB_POSTING")
                    .aggregateId(101L)
                    .payload("{\"test\": true}")
                    .build();

            // Simulate onCreate PrePersist callback
            try {
                Method onCreate = OutboxEvent.class.getDeclaredMethod("onCreate");
                onCreate.setAccessible(true);
                onCreate.invoke(event);
            } catch (Exception e) {
                fail("Failed to invoke onCreate: " + e.getMessage());
            }

            assertEquals(OutboxStatus.PENDING, event.getStatus(), "Default status must be PENDING");
            assertEquals(0, event.getAttemptCount(), "Default attempt count must be 0");
            assertNotNull(event.getCreatedAt(), "createdAt must be initialized");
            assertNotNull(event.getUpdatedAt(), "updatedAt must be initialized");
            assertNotNull(event.getAvailableAt(), "availableAt must be initialized");
            assertNotNull(event.getOccurredAt(), "occurredAt must be initialized");
        }
    }

    @Nested
    @DisplayName("2. Outbox Repository Contract & Safe Concurrency Tests")
    class OutboxRepositoryContractTests {

        @Test
        @DisplayName("OutboxEventRepository provides bounded pageable retrieval methods")
        void testBoundedRetrievalMethods() throws NoSuchMethodException {
            Method boundedQuery = OutboxEventRepository.class.getMethod(
                    "findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc",
                    OutboxStatus.class, LocalDateTime.class, Pageable.class
            );
            assertNotNull(boundedQuery, "Repository must provide bounded pageable query for pending events");
            assertEquals(List.class, boundedQuery.getReturnType());

            Method tenantBoundedQuery = OutboxEventRepository.class.getMethod(
                    "findByTenantIdAndStatusOrderByCreatedAtDesc",
                    String.class, OutboxStatus.class, Pageable.class
            );
            assertNotNull(tenantBoundedQuery, "Repository must provide tenant-bounded pageable query");
        }

        @Test
        @DisplayName("findWithLockByEventId enforces PESSIMISTIC_WRITE lock mode for relay safety")
        void testPessimisticLockMode() throws NoSuchMethodException {
            Method lockMethod = OutboxEventRepository.class.getMethod("findWithLockByEventId", String.class);
            Lock lock = lockMethod.getAnnotation(Lock.class);
            assertNotNull(lock, "findWithLockByEventId must be annotated with @Lock");
            assertEquals(LockModeType.PESSIMISTIC_WRITE, lock.value(),
                    "Relay event claiming must use PESSIMISTIC_WRITE lock");
        }

        @Test
        @DisplayName("Repository defines safe retention purge query strictly filtering by status")
        void testRetentionPurgeQuery() throws NoSuchMethodException {
            Method purgeMethod = OutboxEventRepository.class.getMethod(
                    "deleteByStatusAndProcessedAtBefore", OutboxStatus.class, LocalDateTime.class
            );
            assertNotNull(purgeMethod, "Repository must provide targeted retention purge method");
            org.springframework.data.jpa.repository.Query query =
                    purgeMethod.getAnnotation(org.springframework.data.jpa.repository.Query.class);
            assertNotNull(query);
            assertTrue(query.value().contains("o.status = :status"), "Purge query must enforce status predicate");
            assertTrue(query.value().contains("o.processedAt < :cutoff"), "Purge query must enforce cutoff predicate");
        }
    }

    @Nested
    @DisplayName("3. Transactional Atomicity & Propagation Tests")
    class TransactionalAtomicityTests {

        @Test
        @DisplayName("TransactionalOutboxService methods declare Propagation.REQUIRED to share business transaction")
        void testTransactionalPropagationSettings() throws NoSuchMethodException {
            Method recordEnvelopeMethod = TransactionalOutboxService.class.getMethod(
                    "recordEnvelope", EventEnvelope.class, Long.class, Long.class
            );
            Transactional txEnvelope = recordEnvelopeMethod.getAnnotation(Transactional.class);
            assertNotNull(txEnvelope, "recordEnvelope must be @Transactional");
            assertEquals(Propagation.REQUIRED, txEnvelope.propagation(),
                    "Must use Propagation.REQUIRED to join the caller's active database transaction");

            Method recordEventMethod = TransactionalOutboxService.class.getMethod(
                    "recordEvent", DomainEvent.class
            );
            Transactional txEvent = recordEventMethod.getAnnotation(Transactional.class);
            assertNotNull(txEvent, "recordEvent must be @Transactional");
            assertEquals(Propagation.REQUIRED, txEvent.propagation(),
                    "Must use Propagation.REQUIRED to join the caller's active database transaction");
        }

        @Test
        @DisplayName("Scenario A (Commit): Service records EventEnvelope participating in transaction")
        void testAtomicCommitSimulation() {
            OutboxEventRepository repo = mock(OutboxEventRepository.class);
            ObjectMapper mapper = new ObjectMapper();
            TransactionalOutboxService outboxService = new TransactionalOutboxService(repo, mapper);

            when(repo.save(any(OutboxEvent.class))).thenAnswer(inv -> {
                OutboxEvent evt = inv.getArgument(0);
                evt.setId(999L);
                return evt;
            });

            Map<String, Object> payload = Map.of(
                    "applicationId", 1234L,
                    "jobId", 5678L,
                    "companyId", 99L,
                    "status", "APPLIED"
            );

            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("job_application.submitted")
                    .aggregateType("JOB_APPLICATION")
                    .aggregateId("1234")
                    .tenantId(99L)
                    .correlationId("corr-abc-123")
                    .occurredAt(Instant.now())
                    .payload(payload)
                    .build();

            OutboxEvent saved = outboxService.recordEnvelope(envelope, 42L, 1L);

            assertNotNull(saved);
            assertEquals(999L, saved.getId());
            assertEquals(envelope.getEventId(), saved.getEventId());
            assertEquals("JOB_APPLICATION", saved.getAggregateType());
            assertEquals(1234L, saved.getAggregateId());
            assertEquals(42L, saved.getUserId());
            assertEquals("99", saved.getTenantId());
            assertEquals("corr-abc-123", saved.getCorrelationId());
            assertEquals(OutboxStatus.PENDING, saved.getStatus());
            assertThat(saved.getPayload()).contains("\"applicationId\":1234");

            verify(repo, times(1)).save(any(OutboxEvent.class));
        }

        @Test
        @DisplayName("Scenario B (Outbox Failure Rollback): Outbox exception causes caller transaction rollback")
        void testOutboxFailureTriggersRollback() {
            OutboxEventRepository repo = mock(OutboxEventRepository.class);
            ObjectMapper mapper = new ObjectMapper();
            TransactionalOutboxService outboxService = new TransactionalOutboxService(repo, mapper);

            // Simulate database unique constraint violation or connection error during outbox write
            when(repo.save(any(OutboxEvent.class)))
                    .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint outbox_events_event_id_key"));

            EventEnvelope<String> envelope = EventEnvelope.<String>builder()
                    .eventId("duplicate-event-id")
                    .eventType("job_application.submitted")
                    .aggregateType("JOB_APPLICATION")
                    .aggregateId("1234")
                    .tenantId(99L)
                    .payload("test")
                    .build();

            // When outbox write fails, the exception MUST propagate to the caller to trigger business rollback
            assertThatThrownBy(() -> outboxService.recordEnvelope(envelope))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("duplicate key value");

            verify(repo, times(1)).save(any(OutboxEvent.class));
        }
    }

    @Nested
    @DisplayName("4. Dynamic Job Form Data Invariant Tests")
    class DynamicJobFormSafetyTests {

        @Test
        @DisplayName("Outbox event payload captures candidate form answers and version snapshot without entity leaks")
        void testFormAnswersPayloadSnapshot() {
            OutboxEventRepository repo = mock(OutboxEventRepository.class);
            ObjectMapper mapper = new ObjectMapper();
            TransactionalOutboxService outboxService = new TransactionalOutboxService(repo, mapper);

            ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
            when(repo.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));

            // Simulating candidate form submission snapshot
            Map<String, Object> formAnswers = new LinkedHashMap<>();
            formAnswers.put("years_experience", 7);
            formAnswers.put("primary_stack", List.of("Java", "Spring Boot", "PostgreSQL"));
            formAnswers.put("notice_period_days", 30);

            Map<String, Object> applicationEventPayload = new LinkedHashMap<>();
            applicationEventPayload.put("applicationId", 8812L);
            applicationEventPayload.put("jobId", 501L);
            applicationEventPayload.put("companyId", 12L);
            applicationEventPayload.put("formVersionId", 4L);
            applicationEventPayload.put("formAnswers", formAnswers);
            applicationEventPayload.put("status", "APPLIED");

            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId("evt-form-submit-001")
                    .eventType("job_application.submitted")
                    .aggregateType("JOB_APPLICATION")
                    .aggregateId("8812")
                    .tenantId(12L)
                    .correlationId("corr-form-8812")
                    .occurredAt(Instant.now())
                    .payload(applicationEventPayload)
                    .build();

            outboxService.recordEnvelope(envelope, 1001L, 1L);

            OutboxEvent captured = captor.getValue();
            assertNotNull(captured);
            assertEquals("evt-form-submit-001", captured.getEventId());
            assertThat(captured.getPayload()).contains("\"formVersionId\":4");
            assertThat(captured.getPayload()).contains("\"years_experience\":7");
            assertThat(captured.getPayload()).contains("\"notice_period_days\":30");
            assertThat(captured.getPayload()).doesNotContain("org.hibernate");
            assertThat(captured.getPayload()).doesNotContain("com.hyrrapp.modules.application.entity.JobApplication");
        }
    }

    @Nested
    @DisplayName("5. PostgreSQL Port 5432 Protection Tests")
    class Port5432ProtectionTests {

        @Test
        @DisplayName("Safety harness identifies and rejects default host PostgreSQL port 5432")
        void testHostPort5432Protection() {
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/hyrrapp"),
                    "localhost:5432 must be flagged as unsafe");
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://127.0.0.1:5432/hyrrapp"),
                    "127.0.0.1:5432 must be flagged as unsafe");
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost/hyrrapp"),
                    "Default port 5432 must be flagged as unsafe");

            // Non-5432 or isolated environments must be accepted
            assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5433/hyrrapp_test"),
                    "Port 5433 test database should be permitted");
            assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:h2:mem:testdb;MODE=PostgreSQL"),
                    "H2 PostgreSQL mode must be permitted");
        }
    }
}
