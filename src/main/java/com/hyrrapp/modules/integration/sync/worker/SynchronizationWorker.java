package com.hyrrapp.modules.integration.sync.worker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.sync.entity.*;
import com.hyrrapp.modules.integration.sync.model.SynchronizationRunStatus;
import com.hyrrapp.modules.integration.sync.repository.*;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import com.hyrrapp.modules.integration.imports.service.RecruitmentImportService;
import com.hyrrapp.modules.integration.imports.model.ImportItemStatus;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.model.IntegrationActivityType;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.*;

@Component @RequiredArgsConstructor
public class SynchronizationWorker {
    private static final int MAX_PAGES = 1000;
    private static final int MAX_RETRIES = 3;
    private final SynchronizationRunRepository runRepository;
    private final SynchronizationCheckpointRepository checkpointRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationAdapterRegistry adapterRegistry;
    private final IntegrationCredentialVaultService vaultService;
    private final ObjectMapper objectMapper;
    private final RecruitmentImportService importService;
    private final IntegrationActivityLogRepository activityLogRepository;

    @Async
    public void executeAsync(Long runId) { execute(runId); }

    public void execute(Long runId) {
        LocalDateTime claimedAt = LocalDateTime.now();
        if (runRepository.claimQueued(runId, claimedAt) != 1) return;
        SynchronizationRun run = runRepository.findById(runId).orElse(null);
        if (run == null || run.getStatus() == SynchronizationRunStatus.CANCELLED) return;
        try {
            IntegrationInstance instance = instanceRepository.findById(run.getInstanceId()).orElseThrow();
            IntegrationAdapter adapter = adapterRegistry.getRequiredAdapter(run.getProviderId());
            Map<String, Object> configuration = parse(instance.getConfigMetadata());
            Map<String, String> credentials = vaultService.getInternalDecryptedCredentials(instance.getId());
            String cursor = checkpointRepository.findFirstByRunIdOrderBySequenceNumberDesc(run.getId())
                    .map(SynchronizationCheckpoint::getProviderCursor).orElse(null);
            int page = 0;
            while (page++ < MAX_PAGES) {
                Map<String, Object> parameters = cursor == null ? Map.of() : Map.of("cursor", cursor);
                AdapterExecutionContext context = AdapterExecutionContext.builder().instanceId(instance.getId()).providerId(instance.getProviderId()).instanceName(instance.getName()).scope(instance.getScope()).companyId(instance.getCompanyId()).userId(instance.getUserId()).configuration(configuration).credentials(credentials).correlationId(run.getCorrelationId()).performedBy(run.getInitiatedBy()).build();
                AdapterOperationResult result = adapter.executeOperation(run.getOperation(), context, parameters);
                if (!result.isSuccessful()) throw new AdapterException(result.getErrorCode(), run.getProviderId(), safe(result.getMessage()), null);
                Map<?, ?> data = result.getData() instanceof Map<?, ?> m ? m : Map.of();
                List<?> records = data.get("records") instanceof List<?> list ? list : List.of();
                long count = records.size();
                run.setPagesProcessed(page); run.setRecordsDiscovered(run.getRecordsDiscovered() + count); run.setLastProgressAt(LocalDateTime.now());
                for (Object record : records) {
                    if (!(record instanceof Map<?, ?> map)) {
                        run.setRecordsFailed(run.getRecordsFailed() + 1);
                        continue;
                    }
                    RecruitmentImportService.ImportResult importResult = importService.importRecord(run, instance, map);
                    run.setRecordsProcessed(run.getRecordsProcessed() + 1);
                    switch (importResult.status()) {
                        case IMPORTED -> run.setRecordsImported(run.getRecordsImported() + 1);
                        case UPDATED -> run.setRecordsUpdated(run.getRecordsUpdated() + 1);
                        case SKIPPED, UNSUPPORTED -> run.setRecordsSkipped(run.getRecordsSkipped() + 1);
                        case DUPLICATE -> { run.setRecordsSkipped(run.getRecordsSkipped() + 1); run.setRecordsDuplicates(run.getRecordsDuplicates() + 1); }
                        case CONFLICT -> run.setRecordsConflicts(run.getRecordsConflicts() + 1);
                        case FAILED -> run.setRecordsFailed(run.getRecordsFailed() + 1);
                    }
                }
                run.setLastProgressAt(LocalDateTime.now());
                cursor = data.get("nextCursor") == null ? null : String.valueOf(data.get("nextCursor"));
                checkpointRepository.save(SynchronizationCheckpoint.builder().runId(run.getId()).operation(run.getOperation()).sequenceNumber(page).providerCursor(cursor).recordsProcessedBefore(run.getRecordsProcessed()).build());
                runRepository.saveAndFlush(run);
                if (cursor == null || cursor.isBlank()) break;
            }
            if (page > MAX_PAGES) throw new IllegalStateException("Synchronization page limit exceeded");
            run.setStatus(run.getRecordsFailed() > 0 || run.getRecordsSkipped() > 0
                    ? SynchronizationRunStatus.PARTIALLY_SUCCEEDED : SynchronizationRunStatus.SUCCEEDED);
            run.setCompletedAt(LocalDateTime.now()); run.setActiveKey(null); runRepository.save(run); audit(run, "status=" + run.getStatus() + ", discovered=" + run.getRecordsDiscovered() + ", imported=" + run.getRecordsImported() + ", skipped=" + run.getRecordsSkipped() + ", failed=" + run.getRecordsFailed());
        } catch (Exception e) {
            boolean recoverable = isRecoverable(e) && run.getRetryCount() < MAX_RETRIES;
            run.setStatus(recoverable ? SynchronizationRunStatus.RECOVERABLE : SynchronizationRunStatus.FAILED);
            run.setErrorCode(errorCode(e)); run.setErrorSummary(safe(e.getMessage()));
            if (recoverable) {
                run.setRetryCount(run.getRetryCount() + 1);
                run.setNextRetryAt(LocalDateTime.now().plusSeconds(15L * (1L << Math.min(run.getRetryCount(), 5))));
                run.setCompletedAt(null);
                run.setActiveKey(run.getInstanceId() + ":" + run.getOperation());
            } else {
                run.setCompletedAt(LocalDateTime.now()); run.setActiveKey(null);
            }
            runRepository.save(run);
            audit(run, "status=" + run.getStatus() + ", errorCode=" + run.getErrorCode());
        }
    }
    private void audit(SynchronizationRun run, String details) {
        activityLogRepository.save(IntegrationActivityLog.builder().instanceId(run.getInstanceId()).providerId(run.getProviderId()).eventType(IntegrationActivityType.SYNCHRONIZATION_COMPLETED).performedBy(run.getInitiatedBy()).userRole("SYSTEM").scope(run.getScope()).details("[SYNC] runId=" + run.getId() + ", " + details).build());
    }
    private Map<String,Object> parse(String json) { if (json == null || json.isBlank()) return Map.of(); try { return objectMapper.readValue(json, Map.class); } catch (Exception e) { return Map.of(); } }
    private String safe(String value) { if (value == null || value.isBlank()) return "Provider operation failed"; String clean = value.replaceAll("(?i)(authorization|bearer|token|secret|password|api[-_]?key)\\s*[:=]\\s*[^,; ]+", "$1=***"); return clean.substring(0, Math.min(clean.length(), 500)); }
    private String errorCode(Throwable e) { return e instanceof AdapterException a && a.getErrorCode() != null ? a.getErrorCode().name() : "SYNC_EXECUTION_FAILED"; }
    private boolean isRecoverable(Throwable e) { return e instanceof AdapterTimeoutException || e instanceof AdapterRateLimitException || (e instanceof AdapterException a && (a.getErrorCode() == AdapterErrorCode.PROVIDER_UNAVAILABLE)); }
}
