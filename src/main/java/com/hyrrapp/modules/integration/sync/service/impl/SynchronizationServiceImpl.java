package com.hyrrapp.modules.integration.sync.service.impl;

import com.hyrrapp.common.exception.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.service.IntegrationInstanceService;
import com.hyrrapp.modules.integration.sync.dto.*;
import com.hyrrapp.modules.integration.sync.entity.SynchronizationRun;
import com.hyrrapp.modules.integration.sync.model.*;
import com.hyrrapp.modules.integration.sync.repository.SynchronizationRunRepository;
import com.hyrrapp.modules.integration.sync.worker.SynchronizationWorker;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.LocalDateTime;
import java.util.*;

@Service @RequiredArgsConstructor
public class SynchronizationServiceImpl implements com.hyrrapp.modules.integration.sync.service.SynchronizationService {
    private static final Set<String> RECRUITMENT_SYNC_OPERATIONS = Set.of("READ_JOBS", "READ_CANDIDATES", "READ_APPLICATIONS");
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationInstanceService instanceService;
    private final IntegrationAuthorizationService authorizationService;
    private final IntegrationAdapterRegistry adapterRegistry;
    private final SynchronizationRunRepository runRepository;
    private final SynchronizationWorker worker;

    @Override @Transactional
    public SynchronizationRunDto create(UserPrincipal principal, Long instanceId, CreateSynchronizationRunRequest request) {
        IntegrationInstance instance = authorizedInstance(principal, instanceId, IntegrationCapability.TEST_CONNECTION);
        String operation = request.getOperation().trim().toUpperCase(Locale.ROOT);
        var adapter = adapterRegistry.getRequiredAdapter(instance.getProviderId());
        if (!RECRUITMENT_SYNC_OPERATIONS.contains(operation) || !adapter.supportsOperation(operation)) {
            throw new BadRequestException("Synchronization operation is not supported: " + operation);
        }
        String activeKey = instanceId + ":" + operation;
        Optional<SynchronizationRun> existing = runRepository.findByActiveKey(activeKey);
        if (existing.isPresent() && isActive(existing.get().getStatus())) {
            return toDto(existing.get());
        }
        SynchronizationRun run = SynchronizationRun.builder().instanceId(instance.getId()).providerId(instance.getProviderId())
                .scope(instance.getScope()).companyId(instance.getCompanyId()).userId(instance.getUserId()).operation(operation)
                .triggerType(SynchronizationTriggerType.MANUAL).status(SynchronizationRunStatus.QUEUED)
                .initiatedBy(principal.getUsername()).correlationId(UUID.randomUUID().toString()).activeKey(activeKey).build();
        try { run = runRepository.saveAndFlush(run); }
        catch (DataIntegrityViolationException e) { return runRepository.findByActiveKey(activeKey).map(this::toDto).orElseThrow(() -> e); }
        dispatchAfterCommit(run.getId());
        return toDto(run);
    }

    @Override public Page<SynchronizationRunDto> list(UserPrincipal principal, Long instanceId, Pageable pageable) {
        authorizedInstance(principal, instanceId, IntegrationCapability.VIEW_DETAILS);
        Pageable safe = PageRequest.of(Math.min(Math.max(pageable.getPageNumber(), 0), 100), Math.min(Math.max(pageable.getPageSize(), 1), 50), Sort.by(Sort.Direction.DESC, "createdAt"));
        return runRepository.findByInstanceIdOrderByCreatedAtDesc(instanceId, safe).map(this::toDto);
    }

    @Override public SynchronizationRunDto get(UserPrincipal principal, Long instanceId, Long runId) {
        authorizedInstance(principal, instanceId, IntegrationCapability.VIEW_DETAILS);
        return runRepository.findByIdAndInstanceId(runId, instanceId).map(this::toDto).orElseThrow(() -> new ResourceNotFoundException("Synchronization run not found"));
    }

    @Override @Transactional public SynchronizationRunDto retry(UserPrincipal principal, Long instanceId, Long runId) {
        IntegrationInstance instance = authorizedInstance(principal, instanceId, IntegrationCapability.TEST_CONNECTION);
        SynchronizationRun old = runRepository.findByIdAndInstanceId(runId, instanceId).orElseThrow(() -> new ResourceNotFoundException("Synchronization run not found"));
        if (old.getStatus() != SynchronizationRunStatus.FAILED && old.getStatus() != SynchronizationRunStatus.PARTIALLY_SUCCEEDED && old.getStatus() != SynchronizationRunStatus.RECOVERABLE) throw new BadRequestException("Only failed or recoverable runs can be retried");
        if (old.getStatus() == SynchronizationRunStatus.RECOVERABLE) {
            old.setStatus(SynchronizationRunStatus.QUEUED);
            old.setNextRetryAt(null);
            old.setErrorSummary(null);
            SynchronizationRunDto queued = toDto(runRepository.save(old));
            dispatchAfterCommit(old.getId());
            return queued;
        }
        CreateSynchronizationRunRequest req = new CreateSynchronizationRunRequest(); req.setOperation(old.getOperation());
        SynchronizationRunDto created = create(principal, instance.getId(), req);
        return created;
    }

    @Override @Transactional public SynchronizationRunDto cancel(UserPrincipal principal, Long instanceId, Long runId) {
        authorizedInstance(principal, instanceId, IntegrationCapability.TEST_CONNECTION);
        SynchronizationRun run = runRepository.findByIdAndInstanceId(runId, instanceId).orElseThrow(() -> new ResourceNotFoundException("Synchronization run not found"));
        if (!isActive(run.getStatus())) throw new BadRequestException("Only queued or running runs can be cancelled");
        run.setStatus(SynchronizationRunStatus.CANCELLED); run.setCompletedAt(LocalDateTime.now()); run.setActiveKey(null);
        return toDto(runRepository.save(run));
    }

    private IntegrationInstance authorizedInstance(UserPrincipal principal, Long id, IntegrationCapability capability) {
        if (principal == null) throw new AccessDeniedException("Authentication required");
        instanceService.getInstanceById(principal, id);
        IntegrationInstance instance = instanceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Integration instance not found"));
        if (!authorizationService.hasCapability(principal, capability, instance.getScope(), instance.getCompanyId())) throw new AccessDeniedException("Not authorized for synchronization");
        return instance;
    }
    private boolean isActive(SynchronizationRunStatus status) { return status == SynchronizationRunStatus.QUEUED || status == SynchronizationRunStatus.RUNNING; }
    private void dispatchAfterCommit(Long runId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            worker.executeAsync(runId);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { worker.executeAsync(runId); }
        });
    }
    private SynchronizationRunDto toDto(SynchronizationRun r) { return SynchronizationRunDto.builder().id(r.getId()).instanceId(r.getInstanceId()).providerId(r.getProviderId()).scope(r.getScope()).operation(r.getOperation()).triggerType(r.getTriggerType()).status(r.getStatus()).startedAt(r.getStartedAt()).lastProgressAt(r.getLastProgressAt()).completedAt(r.getCompletedAt()).nextRetryAt(r.getNextRetryAt()).pagesProcessed(r.getPagesProcessed()).retryCount(r.getRetryCount()).recordsDiscovered(r.getRecordsDiscovered()).recordsProcessed(r.getRecordsProcessed()).recordsImported(r.getRecordsImported()).recordsUpdated(r.getRecordsUpdated()).recordsSkipped(r.getRecordsSkipped()).recordsDuplicates(r.getRecordsDuplicates()).recordsConflicts(r.getRecordsConflicts()).recordsFailed(r.getRecordsFailed()).errorCode(r.getErrorCode()).errorSummary(r.getErrorSummary()).correlationId(r.getCorrelationId()).recoveryAvailable(r.getStatus() == SynchronizationRunStatus.RECOVERABLE).build(); }
}
