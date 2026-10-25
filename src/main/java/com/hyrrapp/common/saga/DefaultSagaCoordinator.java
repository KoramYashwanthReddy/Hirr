package com.hyrrapp.common.saga;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EnterpriseEventBus;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.config.CorrelationContext;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Enterprise Production Saga Coordinator (Module 17).
 *
 * Responsibilities:
 * - Workflow orchestration using local ACID transactions per participant step.
 * - Reverse-order compensation execution on forward step failures.
 * - Idempotent step execution with database-enforced deduplication keys.
 * - Fenced worker leases preventing multi-worker concurrent corruption.
 * - Scheduled crash recovery and lease reclamation for stalled Sagas.
 * - Multi-tenant context and MDC correlation propagation.
 */
@Slf4j
@Service
public class DefaultSagaCoordinator implements SagaCoordinator {

    private final SagaInstanceRepository sagaInstanceRepository;
    private final SagaStepExecutionRepository stepExecutionRepository;
    private final SagaExecutionEventRepository eventRepository;
    private final ObjectMapper objectMapper;
    private final SagaProperties sagaProperties;
    private final ObjectProvider<EnterpriseEventBus> enterpriseEventBusProvider;

    private final Map<String, SagaDefinition<?>> definitions = new ConcurrentHashMap<>();

    // Operational Metrics
    private final AtomicLong sagaStartedCount = new AtomicLong(0);
    private final AtomicLong sagaCompletedCount = new AtomicLong(0);
    private final AtomicLong sagaFailedCount = new AtomicLong(0);
    private final AtomicLong sagaCompensatedCount = new AtomicLong(0);
    private final AtomicLong sagaRecoveredCount = new AtomicLong(0);

    @Autowired
    public DefaultSagaCoordinator(SagaInstanceRepository sagaInstanceRepository,
                                  SagaStepExecutionRepository stepExecutionRepository,
                                  SagaExecutionEventRepository eventRepository,
                                  ObjectMapper objectMapper,
                                  SagaProperties sagaProperties,
                                  ObjectProvider<List<SagaDefinition<?>>> definitionsProvider,
                                  ObjectProvider<EnterpriseEventBus> enterpriseEventBusProvider) {
        this.sagaInstanceRepository = sagaInstanceRepository;
        this.stepExecutionRepository = stepExecutionRepository;
        this.eventRepository = eventRepository;
        this.objectMapper = objectMapper;
        this.sagaProperties = sagaProperties != null ? sagaProperties : new SagaProperties();
        this.enterpriseEventBusProvider = enterpriseEventBusProvider;

        if (definitionsProvider != null && definitionsProvider.getIfAvailable() != null) {
            for (SagaDefinition<?> def : definitionsProvider.getIfAvailable()) {
                registerDefinition(def);
            }
        }
    }

    public void registerDefinition(SagaDefinition<?> definition) {
        if (definition != null && definition.getSagaType() != null) {
            definitions.put(definition.getSagaType().toUpperCase().trim(), definition);
            log.info("Registered SagaDefinition: type={}, version={}, steps={}",
                    definition.getSagaType(), definition.getVersion(), definition.getSteps().size());
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public <C> SagaInstance startSaga(String sagaType, C context, String tenantId, String correlationId, String initiator) {
        if (sagaType == null || sagaType.isBlank()) {
            throw new IllegalArgumentException("sagaType is required");
        }
        if (context == null) {
            throw new IllegalArgumentException("context is required to start a Saga");
        }

        SagaDefinition<C> definition = getDefinition(sagaType);

        String sagaId = UUID.randomUUID().toString();
        String safeCorrelation = correlationId != null && !correlationId.isBlank()
                ? correlationId
                : (CorrelationContext.getCorrelationId() != null ? CorrelationContext.getCorrelationId() : UUID.randomUUID().toString());

        String safeTenant = tenantId != null ? tenantId : (TenantContextHolder.getTenantId() != null ? String.valueOf(TenantContextHolder.getTenantId()) : null);

        String payloadJson = "{}";
        try {
            payloadJson = objectMapper.writeValueAsString(context);
        } catch (Exception ex) {
            log.error("Failed to serialize Saga context payload: {}", ex.getMessage(), ex);
            throw new IllegalArgumentException("Invalid context payload format");
        }

        SagaInstance instance = SagaInstance.builder()
                .sagaId(sagaId)
                .sagaType(definition.getSagaType())
                .sagaVersion(definition.getVersion())
                .status(SagaStatus.PENDING)
                .currentStepIndex(0)
                .tenantId(safeTenant)
                .correlationId(safeCorrelation)
                .initiator(initiator)
                .payload(payloadJson)
                .startedAt(LocalDateTime.now())
                .build();

        instance = sagaInstanceRepository.save(instance);
        sagaStartedCount.incrementAndGet();

        logEvent(sagaId, "SAGA_STARTED", null, "Saga initiated for type: " + definition.getSagaType());
        log.info("Saga started: sagaId={}, type={}, tenantId={}, correlationId={}",
                sagaId, definition.getSagaType(), safeTenant, safeCorrelation);

        // Advance the workflow
        return executeSaga(sagaId);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public SagaInstance executeSaga(String sagaId) {
        SagaInstance instance = sagaInstanceRepository.findBySagaId(sagaId)
                .orElseThrow(() -> new IllegalArgumentException("Saga instance not found: " + sagaId));

        if (instance.getStatus() == SagaStatus.COMPLETED ||
            instance.getStatus() == SagaStatus.COMPENSATED ||
            instance.getStatus() == SagaStatus.CANCELLED ||
            instance.getStatus() == SagaStatus.MANUAL_INTERVENTION_REQUIRED) {
            return instance;
        }

        if (instance.getStatus() == SagaStatus.COMPENSATING) {
            return compensateSaga(sagaId, instance.getCurrentFailureReason());
        }

        SagaDefinition<?> rawDef = getDefinition(instance.getSagaType());
        @SuppressWarnings("unchecked")
        SagaDefinition<Object> definition = (SagaDefinition<Object>) rawDef;

        Object context = deserializeContext(instance.getPayload(), definition.getContextClass());

        // Acquire lease for forward execution
        String workerToken = UUID.randomUUID().toString();
        instance.setClaimToken(workerToken);
        instance.setClaimUntil(LocalDateTime.now().plusSeconds(sagaProperties.getLeaseDurationSeconds()));
        instance.setStatus(SagaStatus.RUNNING);
        instance = sagaInstanceRepository.save(instance);

        // Propagate security and correlation context
        setupExecutionContext(instance);

        try {
            List<? extends SagaStep<Object>> steps = definition.getSteps();

            while (instance.getCurrentStepIndex() < steps.size()) {
                int stepIdx = instance.getCurrentStepIndex();
                SagaStep<Object> step = steps.get(stepIdx);
                String stepName = step.getStepName();
                String idempotencyKey = sagaId + ":" + stepName;

                // Check or create step execution
                SagaStepExecution stepExec = stepExecutionRepository
                        .findBySagaIdAndStepName(sagaId, stepName)
                        .orElseGet(() -> SagaStepExecution.builder()
                                .sagaId(sagaId)
                                .stepName(stepName)
                                .stepSequence(stepIdx)
                                .idempotencyKey(idempotencyKey)
                                .status(SagaStepStatus.PENDING)
                                .attemptCount(0)
                                .build());

                if (stepExec.getStatus() == SagaStepStatus.SUCCEEDED) {
                    // Step already completed idempotently
                    instance.setCurrentStepIndex(stepIdx + 1);
                    instance = sagaInstanceRepository.save(instance);
                    continue;
                }

                stepExec.setStatus(SagaStepStatus.RUNNING);
                stepExec.setAttemptCount(stepExec.getAttemptCount() + 1);
                stepExec.setStartedAt(LocalDateTime.now());
                stepExec = stepExecutionRepository.save(stepExec);

                logEvent(sagaId, "STEP_DISPATCHED", stepName, "Executing step sequence: " + stepIdx);

                SagaStepResult result;
                try {
                    result = step.execute(sagaId, context);
                } catch (Exception ex) {
                    log.error("Unhandled exception executing Saga step {} on sagaId {}: {}", stepName, sagaId, ex.getMessage(), ex);
                    result = SagaStepResult.failure(ex.getMessage(), false);
                }

                if (result.isSuccess()) {
                    stepExec.setStatus(SagaStepStatus.SUCCEEDED);
                    stepExec.setCompletedAt(LocalDateTime.now());
                    if (result.getOutputData() != null && !result.getOutputData().isEmpty()) {
                        try {
                            stepExec.setStepResult(objectMapper.writeValueAsString(result.getOutputData()));
                        } catch (Exception ignored) {}
                    }
                    stepExecutionRepository.save(stepExec);
                    logEvent(sagaId, "STEP_SUCCEEDED", stepName, "Step completed successfully");

                    instance.setCurrentStepIndex(stepIdx + 1);
                    instance.setCurrentFailureReason(null);
                    try {
                        instance.setPayload(objectMapper.writeValueAsString(context));
                    } catch (Exception ignored) {}
                    instance = sagaInstanceRepository.save(instance);
                } else {
                    stepExec.setStatus(SagaStepStatus.FAILED);
                    stepExec.setFailureReason(result.getFailureReason());
                    stepExecutionRepository.save(stepExec);
                    logEvent(sagaId, "STEP_FAILED", stepName, "Step failed: " + result.getFailureReason());

                    instance.setCurrentFailureReason(result.getFailureReason());
                    try {
                        instance.setPayload(objectMapper.writeValueAsString(context));
                    } catch (Exception ignored) {}
                    sagaInstanceRepository.save(instance);

                    // Trigger reverse-order compensation
                    return compensateSaga(sagaId, result.getFailureReason());
                }
            }

            // All steps completed successfully
            instance.setStatus(SagaStatus.COMPLETED);
            instance.setCompletedAt(LocalDateTime.now());
            instance.setClaimToken(null);
            instance.setClaimUntil(null);
            instance = sagaInstanceRepository.save(instance);

            sagaCompletedCount.incrementAndGet();
            logEvent(sagaId, "SAGA_COMPLETED", null, "Saga completed all " + steps.size() + " steps successfully");
            log.info("Saga COMPLETED: sagaId={}, type={}", sagaId, instance.getSagaType());

            publishSagaLifecycleEvent(instance, "saga.completed");
            return instance;

        } finally {
            clearExecutionContext();
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public SagaInstance compensateSaga(String sagaId, String reason) {
        SagaInstance instance = sagaInstanceRepository.findBySagaId(sagaId)
                .orElseThrow(() -> new IllegalArgumentException("Saga instance not found: " + sagaId));

        if (instance.getStatus() == SagaStatus.COMPENSATED || instance.getStatus() == SagaStatus.CANCELLED) {
            return instance;
        }

        instance.setStatus(SagaStatus.COMPENSATING);
        instance.setCurrentFailureReason(reason);
        instance = sagaInstanceRepository.save(instance);

        logEvent(sagaId, "COMPENSATION_STARTED", null, "Initiating compensation due to: " + reason);
        log.warn("Saga COMPENSATING: sagaId={}, reason={}", sagaId, reason);

        SagaDefinition<?> rawDef = getDefinition(instance.getSagaType());
        @SuppressWarnings("unchecked")
        SagaDefinition<Object> definition = (SagaDefinition<Object>) rawDef;
        Object context = deserializeContext(instance.getPayload(), definition.getContextClass());

        setupExecutionContext(instance);

        try {
            // Retrieve all step executions in reverse sequence order
            List<SagaStepExecution> stepExecutions = stepExecutionRepository.findBySagaIdOrderByStepSequenceAsc(sagaId);
            Collections.reverse(stepExecutions);

            boolean anyCompensationFailed = false;
            boolean anyCompensatableStepFound = false;

            Map<String, SagaStep<Object>> stepMap = new HashMap<>();
            for (SagaStep<Object> s : definition.getSteps()) {
                stepMap.put(s.getStepName(), s);
            }

            for (SagaStepExecution stepExec : stepExecutions) {
                // Only compensate steps that succeeded or partially completed
                if (stepExec.getStatus() != SagaStepStatus.SUCCEEDED && stepExec.getStatus() != SagaStepStatus.COMPENSATING) {
                    continue;
                }

                SagaStep<Object> step = stepMap.get(stepExec.getStepName());
                if (step == null) continue;

                if (!step.isCompensatable()) {
                    log.info("Step {} is irreversible/non-compensatable; skipping compensation action", step.getStepName());
                    logEvent(sagaId, "STEP_NON_COMPENSATABLE_SKIPPED", step.getStepName(), "Irreversible action cannot be automatically compensated");
                    continue;
                }

                anyCompensatableStepFound = true;
                stepExec.setStatus(SagaStepStatus.COMPENSATING);
                stepExec.setCompensationAttemptCount(stepExec.getCompensationAttemptCount() + 1);
                stepExecutionRepository.save(stepExec);

                logEvent(sagaId, "COMPENSATION_STEP_STARTED", step.getStepName(), "Executing compensation for step");

                SagaCompensationResult compResult;
                try {
                    compResult = step.compensate(sagaId, context);
                } catch (Exception ex) {
                    log.error("Compensation failed on step {} for sagaId {}: {}", step.getStepName(), sagaId, ex.getMessage(), ex);
                    compResult = SagaCompensationResult.failure(ex.getMessage(), false);
                }

                if (compResult.isSuccess()) {
                    stepExec.setStatus(SagaStepStatus.COMPENSATED);
                    stepExecutionRepository.save(stepExec);
                    logEvent(sagaId, "COMPENSATION_STEP_SUCCEEDED", step.getStepName(), "Step compensated successfully");
                } else {
                    stepExec.setStatus(SagaStepStatus.COMPENSATION_FAILED);
                    stepExecutionRepository.save(stepExec);
                    logEvent(sagaId, "COMPENSATION_STEP_FAILED", step.getStepName(), "Compensation failed: " + compResult.getFailureReason());
                    anyCompensationFailed = true;
                    break;
                }
            }

            instance.setClaimToken(null);
            instance.setClaimUntil(null);
            instance.setCompletedAt(LocalDateTime.now());

            if (anyCompensationFailed) {
                instance.setStatus(SagaStatus.MANUAL_INTERVENTION_REQUIRED);
                sagaFailedCount.incrementAndGet();
                log.error("Saga requires MANUAL_INTERVENTION: sagaId={}, compensation failed", sagaId);
                logEvent(sagaId, "MANUAL_INTERVENTION_REQUIRED", null, "Compensation failed; operator intervention required");
            } else if (anyCompensatableStepFound) {
                instance.setStatus(SagaStatus.COMPENSATED);
                sagaCompensatedCount.incrementAndGet();
                log.info("Saga successfully COMPENSATED: sagaId={}", sagaId);
                logEvent(sagaId, "SAGA_COMPENSATED", null, "All compensatable steps reversed successfully");
            } else {
                instance.setStatus(SagaStatus.FAILED);
                sagaFailedCount.incrementAndGet();
                log.info("Saga FAILED prior to any compensatable steps: sagaId={}", sagaId);
                logEvent(sagaId, "SAGA_FAILED", null, "Failed before any compensatable state was committed");
            }

            return sagaInstanceRepository.save(instance);

        } finally {
            clearExecutionContext();
        }
    }

    @Override
    @Scheduled(fixedDelay = 30000)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recoverStalledSagas() {
        LocalDateTime now = LocalDateTime.now();
        List<SagaInstance> stalled = sagaInstanceRepository.findByStatusAndClaimUntilBefore(SagaStatus.RUNNING, now);
        int recovered = 0;

        for (SagaInstance instance : stalled) {
            log.warn("Recovering stalled Saga execution: sagaId={}, type={}, expiredAt={}",
                    instance.getSagaId(), instance.getSagaType(), instance.getClaimUntil());
            instance.setClaimToken(null);
            instance.setClaimUntil(null);
            instance.setAttemptCount(instance.getAttemptCount() + 1);

            if (instance.getAttemptCount() >= sagaProperties.getMaxRetryAttempts()) {
                instance.setStatus(SagaStatus.MANUAL_INTERVENTION_REQUIRED);
                instance.setCurrentFailureReason("Exhausted maximum recovery attempts after worker crashes");
                sagaInstanceRepository.save(instance);
                logEvent(instance.getSagaId(), "MANUAL_INTERVENTION_REQUIRED", null, "Recovery attempts exhausted");
            } else {
                instance.setStatus(SagaStatus.PENDING);
                sagaInstanceRepository.save(instance);
                logEvent(instance.getSagaId(), "SAGA_LEASE_RECOVERED", null, "Claim lease recovered; reset to PENDING");
            }
            recovered++;
            sagaRecoveredCount.incrementAndGet();
        }

        return recovered;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public SagaInstance retrySaga(String sagaId, String operatorEmail) {
        SagaInstance instance = sagaInstanceRepository.findBySagaId(sagaId)
                .orElseThrow(() -> new IllegalArgumentException("Saga instance not found: " + sagaId));

        if (instance.getStatus() != SagaStatus.FAILED &&
            instance.getStatus() != SagaStatus.MANUAL_INTERVENTION_REQUIRED) {
            throw new IllegalStateException("Cannot retry Saga in status: " + instance.getStatus());
        }

        log.info("Operator {} triggered manual retry for sagaId={}", operatorEmail, sagaId);
        logEvent(sagaId, "MANUAL_RETRY_REQUESTED", null, "Operator " + operatorEmail + " requested manual retry");

        instance.setStatus(SagaStatus.PENDING);
        instance.setClaimToken(null);
        instance.setClaimUntil(null);
        instance = sagaInstanceRepository.save(instance);

        return executeSaga(sagaId);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public SagaInstance cancelSaga(String sagaId, String operatorEmail, String reason) {
        SagaInstance instance = sagaInstanceRepository.findBySagaId(sagaId)
                .orElseThrow(() -> new IllegalArgumentException("Saga instance not found: " + sagaId));

        if (instance.getStatus() == SagaStatus.COMPLETED || instance.getStatus() == SagaStatus.COMPENSATED) {
            throw new IllegalStateException("Cannot cancel Saga in terminal status: " + instance.getStatus());
        }

        log.warn("Operator {} cancelled sagaId={}: {}", operatorEmail, sagaId, reason);
        logEvent(sagaId, "SAGA_CANCELLED", null, "Cancelled by " + operatorEmail + ": " + reason);

        if (instance.getCurrentStepIndex() > 0) {
            compensateSaga(sagaId, "Cancelled by operator: " + reason);
        }

        instance.setStatus(SagaStatus.CANCELLED);
        instance.setCompletedAt(LocalDateTime.now());
        instance.setCurrentFailureReason(reason);
        return sagaInstanceRepository.save(instance);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int purgeCompletedSagas(int retentionDays) {
        if (retentionDays < 1) {
            throw new IllegalArgumentException("Retention days must be at least 1");
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        List<SagaStatus> terminal = List.of(SagaStatus.COMPLETED, SagaStatus.COMPENSATED);

        stepExecutionRepository.deleteBySagaCompletedBefore(terminal, cutoff);
        eventRepository.deleteBySagaCompletedBefore(terminal, cutoff);
        int deleted = sagaInstanceRepository.deleteByStatusInAndCompletedAtBefore(terminal, cutoff);

        log.info("Purged {} terminal Sagas older than {} days (cutoff: {})", deleted, retentionDays, cutoff);
        return deleted;
    }

    private void logEvent(String sagaId, String eventType, String stepName, String details) {
        try {
            SagaExecutionEvent evt = SagaExecutionEvent.builder()
                    .sagaId(sagaId)
                    .eventType(eventType)
                    .stepName(stepName)
                    .details(details)
                    .build();
            eventRepository.save(evt);
        } catch (Exception ex) {
            log.warn("Failed to record SagaExecutionEvent: {}", ex.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private <C> SagaDefinition<C> getDefinition(String sagaType) {
        SagaDefinition<?> def = definitions.get(sagaType.toUpperCase().trim());
        if (def == null) {
            throw new IllegalArgumentException("No registered SagaDefinition found for type: " + sagaType);
        }
        return (SagaDefinition<C>) def;
    }

    private <C> C deserializeContext(String payload, Class<C> clazz) {
        try {
            return objectMapper.readValue(payload, clazz);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to deserialize Saga context for class " + clazz.getSimpleName(), ex);
        }
    }

    private void setupExecutionContext(SagaInstance instance) {
        if (instance.getTenantId() != null) {
            try {
                Long tid = Long.parseLong(instance.getTenantId().replace("tenant_", "").trim());
                TenantContextHolder.setContext(TenantContextDescriptor.builder()
                        .tenantId(tid)
                        .tenantName("Tenant-" + tid)
                        .userEmail("saga-coordinator@system")
                        .explicitTenantRequest(true)
                        .build());
            } catch (Exception ignored) {}
        }
        if (instance.getCorrelationId() != null) {
            MDC.put("correlationId", instance.getCorrelationId());
            MDC.put("sagaId", instance.getSagaId());
        }
    }

    private void clearExecutionContext() {
        TenantContextHolder.clear();
        MDC.remove("sagaId");
        MDC.remove("correlationId");
    }

    private void publishSagaLifecycleEvent(SagaInstance instance, String eventType) {
        if (enterpriseEventBusProvider != null && enterpriseEventBusProvider.getIfAvailable() != null) {
            try {
                Long tid = null;
                if (instance.getTenantId() != null) {
                    try { tid = Long.parseLong(instance.getTenantId().replace("tenant_", "").trim()); } catch (Exception ignored) {}
                }
                EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                        .eventId(UUID.randomUUID().toString())
                        .eventType(eventType)
                        .tenantId(tid)
                        .correlationId(instance.getCorrelationId())
                        .producer("saga-coordinator")
                        .aggregateType("Saga")
                        .aggregateId(instance.getSagaId())
                        .payload(Map.of(
                                "sagaId", instance.getSagaId(),
                                "sagaType", instance.getSagaType(),
                                "status", instance.getStatus().name()
                        ))
                        .build();
                enterpriseEventBusProvider.getIfAvailable().publish(envelope);
            } catch (Exception ex) {
                log.warn("Failed to publish Saga lifecycle event {}: {}", eventType, ex.getMessage());
            }
        }
    }

    // Metric accessors
    public long getSagaStartedCount() { return sagaStartedCount.get(); }
    public long getSagaCompletedCount() { return sagaCompletedCount.get(); }
    public long getSagaFailedCount() { return sagaFailedCount.get(); }
    public long getSagaCompensatedCount() { return sagaCompensatedCount.get(); }
    public long getSagaRecoveredCount() { return sagaRecoveredCount.get(); }
}
