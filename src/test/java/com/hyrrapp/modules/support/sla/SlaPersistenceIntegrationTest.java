package com.hyrrapp.modules.support.sla;

import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import com.hyrrapp.modules.support.businesshours.service.impl.BusinessScheduleServiceImpl;
import com.hyrrapp.modules.support.businesshours.service.impl.BusinessTimeCalculationServiceImpl;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineStatus;
import com.hyrrapp.modules.support.sla.deadline.entity.SupportSlaBreachRecordEntity;
import com.hyrrapp.modules.support.sla.deadline.entity.SupportSlaDeadlineHistoryEntity;
import com.hyrrapp.modules.support.sla.deadline.entity.SupportTicketSlaDeadlineEntity;
import com.hyrrapp.modules.support.sla.deadline.service.impl.SlaBreachDetectionServiceImpl;
import com.hyrrapp.modules.support.sla.deadline.service.impl.SlaDeadlineCalculationServiceImpl;
import com.hyrrapp.modules.support.sla.deadline.repository.SupportSlaBreachRecordRepository;
import com.hyrrapp.modules.support.sla.deadline.repository.SupportSlaDeadlineHistoryRepository;
import com.hyrrapp.modules.support.sla.deadline.repository.SupportTicketSlaDeadlineRepository;
import com.hyrrapp.modules.support.sla.repository.SupportSlaClockTransitionRepository;
import com.hyrrapp.modules.support.sla.repository.SupportTicketSlaClockRepository;
import com.hyrrapp.modules.support.sla.entity.SupportSlaClockTransitionEntity;
import com.hyrrapp.modules.support.sla.entity.SupportTicketSlaClockEntity;
import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketEntity;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketRepository;
import com.hyrrapp.modules.support.sla.service.impl.SlaPolicyServiceImpl;
import com.hyrrapp.modules.support.sla.service.SlaPolicyService;
import com.hyrrapp.modules.support.sla.service.impl.TicketSlaClockServiceImpl;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DataJpaTest(properties = "spring.data.jpa.repositories.bootstrap-mode=lazy")
@ContextConfiguration(classes = SlaPersistenceIntegrationTest.JpaTestApplication.class)
class SlaPersistenceIntegrationTest {

    @SpringBootConfiguration
    @TestComponent
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = {SupportTicketSlaClockEntity.class, SupportSlaClockTransitionEntity.class,
            SupportTicketSlaDeadlineEntity.class, SupportSlaDeadlineHistoryEntity.class, SupportSlaBreachRecordEntity.class,
            SupportTicketEntity.class})
    @EnableJpaRepositories(basePackageClasses = {SupportTicketSlaClockRepository.class,
            SupportSlaClockTransitionRepository.class, SupportTicketSlaDeadlineRepository.class,
            SupportSlaDeadlineHistoryRepository.class, SupportSlaBreachRecordRepository.class,
            SupportTicketRepository.class})
    static class JpaTestApplication { }

    @Autowired private SupportTicketSlaClockRepository clockRepository;
    @Autowired private SupportSlaClockTransitionRepository transitionRepository;
    @Autowired private SupportTicketSlaDeadlineRepository deadlineRepository;
    @Autowired private SupportSlaDeadlineHistoryRepository historyRepository;
    @Autowired private SupportSlaBreachRecordRepository breachRepository;
    @Autowired private SupportTicketRepository ticketRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private PlatformTransactionManager transactionManager;

    private SlaDeadlineCalculationServiceImpl deadlines;
    private SlaBreachDetectionServiceImpl breaches;
    private TicketSlaClockServiceImpl clocks;
    private BusinessScheduleService schedules;
    private BusinessTimeCalculationService businessTime;
    private SlaPolicyServiceImpl policies;

    @BeforeEach
    void setUp() {
        schedules = new BusinessScheduleServiceImpl();
        ((BusinessScheduleServiceImpl) schedules).init();
        businessTime = new BusinessTimeCalculationServiceImpl(schedules);
        policies = new SlaPolicyServiceImpl();
        policies.init();

        clocks = new TicketSlaClockServiceImpl(businessTime, schedules, policies,
                clockRepository, transitionRepository, ticketRepository);
        deadlines = new SlaDeadlineCalculationServiceImpl(businessTime, schedules, clocks,
                deadlineRepository, historyRepository);
        breaches = new SlaBreachDetectionServiceImpl(deadlines, clocks, businessTime, breachRepository);
    }

    @Test
    void deadlinesClocksTransitionsAndBreachesSurvivePersistenceContextReload() {
        String ticketReference = "TCK-SLA-DB-001";
        Instant createdAt = Instant.parse("2026-06-08T04:00:00Z");
        var initial = deadlines.calculateDeadlinesForTicket(ticketReference, createdAt, "SYSTEM");
        assertEquals(2, clockRepository.findAllByTicketReferenceIgnoreCaseOrderByCommitmentType(ticketReference).size());
        assertEquals(2, transitionRepository.findAll().size());

        entityManager.flush();
        entityManager.clear();
        var reloaded = deadlines.getTicketDeadlines(ticketReference);
        assertEquals(initial.size(), reloaded.size());
        assertTrue(reloaded.stream().allMatch(deadline -> deadline.getStatus() == DeadlineStatus.RUNNING));

        var recalculated = deadlines.recalculateDeadlinesForTicket(ticketReference, "test recalculation", "TEST", "SYSTEM");
        Instant completedLate = recalculated.stream()
                .filter(deadline -> deadline.getCommitmentType().name().equals("RESOLUTION"))
                .findFirst().orElseThrow().getCalculatedDeadline().plus(5, ChronoUnit.MINUTES);
        breaches.onTicketResolved(ticketReference, completedLate, "SYSTEM");

        entityManager.flush();
        entityManager.clear();
        assertEquals(1, deadlines.getDeadlineHistory(reloaded.get(0).getId()).size());
        assertEquals(1, breachRepository.findAll().size());
        assertEquals(BreachStatus.RESOLVED_LATE, breachRepository.findAll().getFirst().getStatus());
        assertEquals(1, breaches.listBreaches(null, null, ticketReference, null, null, 0, 10).size());
        assertEquals(2, deadlines.listDeadlines(null, null, null, 0, 10).size());
        assertEquals(DeadlineStatus.BREACHED,
                deadlines.getTicketDeadlines(ticketReference).stream()
                        .filter(deadline -> deadline.getCommitmentType().name().equals("RESOLUTION"))
                        .findFirst().orElseThrow().getStatus());
    }

    @Test
    void deadlineAndBreachQueriesAreScopedThroughOwningTicketCompany() {
        persistTicket("TCK-TENANT-A", "COMP-1");
        persistTicket("TCK-TENANT-B", "COMP-2");
        persistDeadline("DL-TENANT-A", "TCK-TENANT-A");
        persistDeadline("DL-TENANT-B", "TCK-TENANT-B");
        persistBreach("BR-TENANT-A", "TCK-TENANT-A");
        persistBreach("BR-TENANT-B", "TCK-TENANT-B");
        entityManager.flush();

        assertEquals(1, deadlineRepository.findFilteredForTenant(null, null, "COMP-1", org.springframework.data.domain.PageRequest.of(0, 20)).getTotalElements());
        assertEquals(1, breachRepository.findFilteredForTenant(null, null, null, null, null, "COMP-1", org.springframework.data.domain.PageRequest.of(0, 20)).getTotalElements());
        assertEquals(2, deadlineRepository.findFilteredForTenant(null, null, null, org.springframework.data.domain.PageRequest.of(0, 20)).getTotalElements());
    }

    @Test
    void lifecycleEventTimesPersistAndStaleEventsCannotRewindSlaClock() {
        String ticketReference = "TCK-SLA-EVENT-ORDER";
        persistTicket(ticketReference, "COMP-SLA-EVENT");
        Instant createdAt = Instant.parse("2026-11-20T04:00:00Z");
        clocks.handleTicketLifecycleEvent(ticketReference, "TICKET_CREATED", createdAt, "CUSTOMER", "Created");

        Instant waitingAt = createdAt.plus(15, ChronoUnit.MINUTES);
        clocks.handleTicketLifecycleEvent(ticketReference, "STATUS_WAITING_ON_CUSTOMER", waitingAt,
                "AGENT", "Waiting for customer");
        Instant resumedAt = createdAt.plus(30, ChronoUnit.MINUTES);
        clocks.handleTicketLifecycleEvent(ticketReference, "STATUS_IN_PROGRESS", resumedAt,
                "AGENT", "Work resumed");
        clocks.handleTicketLifecycleEvent(ticketReference, "STATUS_WAITING_ON_CUSTOMER",
                createdAt.plus(20, ChronoUnit.MINUTES), "AGENT", "Delayed stale event");

        entityManager.flush();
        entityManager.clear();
        SupportTicketSlaClockEntity resolutionClock = clockRepository
                .findAllByTicketReferenceIgnoreCaseOrderByCommitmentType(ticketReference).stream()
                .filter(clock -> clock.getCommitmentType().name().equals("RESOLUTION"))
                .findFirst().orElseThrow();
        assertEquals("RUNNING", resolutionClock.getClockState().name());
        assertEquals(resumedAt, resolutionClock.getLastTransitionAt());
        var transitions = transitionRepository.findAllByClockIdOrderByTransitionedAtAsc(resolutionClock.getId());
        assertEquals(3, transitions.size());
        assertEquals(waitingAt, transitions.get(1).getTransitionedAt());
        assertEquals(resumedAt, transitions.get(2).getTransitionedAt());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void clockInitializationIsIdempotentAcrossServiceInstances() throws Exception {
        String ticketReference = "TCK-SLA-MULTI-INSTANCE";
        SupportTicketEntity ticket = new SupportTicketEntity();
        ticket.setPublicReference(ticketReference);
        ticket.setRequesterUserId(1L);
        ticket.setRequesterEmail("sla-concurrency@example.invalid");
        ticket.setSubject("SLA initialization concurrency fixture");
        ticket.setDescription("Synthetic ticket used to verify serialized SLA clock initialization.");
        ticket.setStatus("OPEN");
        ticket.setPriority("MEDIUM");
        ticket.setChannel("WEB_PORTAL");
        ticket.setCompanyId("COMP-SLA-MULTI");
        ticket.setCreatedAt(Instant.now());
        ticket.setUpdatedAt(Instant.now());
        ticketRepository.saveAndFlush(ticket);

        Instant createdAt = Instant.parse("2026-11-20T04:00:00Z");
        CountDownLatch firstReachedPolicy = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch secondStarted = new CountDownLatch(1);
        CountDownLatch secondCompleted = new CountDownLatch(1);
        AtomicInteger policyCalls = new AtomicInteger();
        SlaPolicyService coordinatedPolicy = mock(SlaPolicyService.class);
        when(coordinatedPolicy.getTicketSlaAssignment(anyString())).thenAnswer(invocation -> {
            if (policyCalls.incrementAndGet() == 1) {
                firstReachedPolicy.countDown();
                if (!releaseFirst.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Timed out waiting to release first SLA clock initializer");
                }
            }
            return Optional.empty();
        });

        TicketSlaClockServiceImpl firstInstance = new TicketSlaClockServiceImpl(businessTime, schedules,
                coordinatedPolicy, clockRepository, transitionRepository, ticketRepository);
        TicketSlaClockServiceImpl secondInstance = new TicketSlaClockServiceImpl(businessTime, schedules,
                coordinatedPolicy, clockRepository, transitionRepository, ticketRepository);
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<List<com.hyrrapp.modules.support.sla.dto.TicketSlaClockDto>> firstFuture = executor.submit(() ->
                    transactions.execute(status -> firstInstance.initializeClocksForTicket(ticketReference, createdAt, "SYSTEM")));
            assertTrue(firstReachedPolicy.await(5, TimeUnit.SECONDS));
            Future<List<com.hyrrapp.modules.support.sla.dto.TicketSlaClockDto>> secondFuture = executor.submit(() -> {
                secondStarted.countDown();
                try {
                    return transactions.execute(status -> secondInstance.initializeClocksForTicket(
                            ticketReference, createdAt.plus(1, ChronoUnit.MINUTES), "RETRY"));
                } finally {
                    secondCompleted.countDown();
                }
            });
            assertTrue(secondStarted.await(5, TimeUnit.SECONDS));
            assertFalse(secondCompleted.await(200, TimeUnit.MILLISECONDS),
                    "The second instance must wait on the persistent ticket-row lock");
            releaseFirst.countDown();

            var first = firstFuture.get(10, TimeUnit.SECONDS);
            var second = secondFuture.get(10, TimeUnit.SECONDS);
            assertTrue(secondCompleted.await(5, TimeUnit.SECONDS));
            assertEquals(1, policyCalls.get(), "The retry should observe committed clocks without re-resolving policy");
            assertEquals(2, first.size());
            assertEquals(first.stream().map(clock -> clock.getId()).toList(),
                    second.stream().map(clock -> clock.getId()).toList());
            assertEquals(2, clockRepository.findAllByTicketReferenceIgnoreCaseOrderByCommitmentType(ticketReference).size());
            assertEquals(2, first.stream().mapToLong(clock -> transitionRepository
                    .findAllByClockIdOrderByTransitionedAtAsc(clock.getId()).size()).sum());
        } finally {
            releaseFirst.countDown();
            executor.shutdownNow();
            try {
                executor.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
            new TransactionTemplate(transactionManager).execute(status -> {
                var existingClocks = clockRepository.findAllByTicketReferenceIgnoreCaseOrderByCommitmentType(ticketReference);
                var clockIds = existingClocks.stream().map(SupportTicketSlaClockEntity::getId).toList();
                var transitions = clockIds.stream().flatMap(clockId -> transitionRepository
                        .findAllByClockIdOrderByTransitionedAtAsc(clockId).stream()).toList();
                transitionRepository.deleteAll(transitions);
                clockRepository.deleteAll(existingClocks);
                ticketRepository.findByPublicReferenceIgnoreCase(ticketReference).ifPresent(ticketRepository::delete);
                return null;
            });
        }
    }

    private void persistTicket(String reference, String companyId) {
        SupportTicketEntity ticket = new SupportTicketEntity();
        ticket.setPublicReference(reference);
        ticket.setRequesterUserId(1L);
        ticket.setRequesterEmail("sla-test@example.invalid");
        ticket.setSubject("SLA tenant isolation fixture");
        ticket.setDescription("Synthetic test ticket for tenant scoped SLA query validation.");
        ticket.setStatus("OPEN");
        ticket.setPriority("MEDIUM");
        ticket.setChannel("WEB_PORTAL");
        ticket.setCompanyId(companyId);
        ticket.setCreatedAt(Instant.now());
        ticket.setUpdatedAt(Instant.now());
        entityManager.persist(ticket);
    }

    private void persistDeadline(String id, String reference) {
        SupportTicketSlaDeadlineEntity deadline = new SupportTicketSlaDeadlineEntity();
        deadline.setId(id);
        deadline.setTicketReference(reference);
        deadline.setCommitmentType(com.hyrrapp.modules.support.sla.dto.SlaCommitmentType.FIRST_RESPONSE);
        deadline.setPolicyId("POLICY-1");
        deadline.setPolicyVersion(1);
        deadline.setScheduleTimezone("UTC");
        deadline.setTargetMinutes(30);
        deadline.setBusinessHoursOnly(false);
        deadline.setCalculatedDeadline(Instant.now());
        deadline.setStatus(DeadlineStatus.RUNNING);
        deadline.setEvaluatedAt(Instant.now());
        deadline.setCreatedAt(Instant.now());
        deadline.setUpdatedAt(Instant.now());
        entityManager.persist(deadline);
    }

    private void persistBreach(String id, String reference) {
        SupportSlaBreachRecordEntity breach = new SupportSlaBreachRecordEntity();
        breach.setId(id);
        breach.setTicketReference(reference);
        breach.setCommitmentType(com.hyrrapp.modules.support.sla.dto.SlaCommitmentType.FIRST_RESPONSE);
        breach.setDeadline(Instant.now());
        breach.setBreachConfirmedAt(Instant.now());
        breach.setPolicyId("POLICY-1");
        breach.setPolicyVersion(1);
        breach.setTargetMinutes(30);
        breach.setBusinessMinutesAccumulatedAtBreach(31);
        breach.setOverdueMinutes(1);
        breach.setBreachReason(com.hyrrapp.modules.support.sla.deadline.dto.BreachReason.FIRST_RESPONSE_TARGET_EXCEEDED);
        breach.setStatus(BreachStatus.CONFIRMED);
        breach.setEvaluatedBy("TEST");
        breach.setCreatedAt(Instant.now());
        breach.setUpdatedAt(Instant.now());
        entityManager.persist(breach);
    }
}
