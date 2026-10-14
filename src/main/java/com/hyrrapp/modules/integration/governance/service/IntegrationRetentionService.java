package com.hyrrapp.modules.integration.governance.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.governance.dto.ExecuteRetentionRequest;
import com.hyrrapp.modules.integration.governance.dto.RecordAuditEventRequest;
import com.hyrrapp.modules.integration.governance.dto.RetentionExecutionDto;
import com.hyrrapp.modules.integration.governance.dto.RetentionPreviewResponse;
import com.hyrrapp.modules.integration.governance.entity.IntegrationGovernanceAuditLog;
import com.hyrrapp.modules.integration.governance.entity.IntegrationRetentionExecution;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.model.RetentionJobStatus;
import com.hyrrapp.modules.integration.governance.repository.IntegrationGovernanceAuditLogRepository;
import com.hyrrapp.modules.integration.governance.repository.IntegrationRetentionExecutionRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntegrationRetentionService {

    private final IntegrationGovernanceAuditLogRepository auditLogRepository;
    private final IntegrationRetentionExecutionRepository retentionExecutionRepository;
    private final IntegrationGovernanceAuditService auditService;
    private final IntegrationAuthorizationService authorizationService;

    private static final int BATCH_SIZE = 1000;

    @Transactional(readOnly = true)
    public RetentionPreviewResponse previewRetention(UserPrincipal principal, Long companyId, int retentionDays) {
        int validatedDays = Math.max(30, Math.min(retentionDays, 2555));
        LocalDateTime cutoff = LocalDateTime.now().minusDays(validatedDays);

        boolean isSuperAdmin = isSuperAdmin(principal);
        Long targetCompanyId = resolveCompanyId(principal, companyId);

        long eligibleCount = auditLogRepository.countEligibleForRetention(isSuperAdmin, targetCompanyId, cutoff);
        long legalHoldCount = auditLogRepository.countLegalHold(isSuperAdmin, targetCompanyId);

        List<IntegrationGovernanceAuditLog> sample = auditLogRepository.findEligibleForRetention(
                isSuperAdmin, targetCompanyId, cutoff, PageRequest.of(0, 1));
        LocalDateTime earliest = sample.isEmpty() ? null : sample.get(0).getCreatedAt();

        return RetentionPreviewResponse.builder()
                .policyCategory("AUDIT_RETENTION")
                .retentionDays(validatedDays)
                .cutoffDate(cutoff)
                .eligibleRecordCount(eligibleCount)
                .legalHoldPreservedCount(legalHoldCount)
                .earliestEligibleTimestamp(earliest)
                .latestEligibleTimestamp(cutoff)
                .build();
    }

    @Transactional
    public RetentionExecutionDto executeRetention(UserPrincipal principal, Long companyId, ExecuteRetentionRequest req) {
        long startTime = System.currentTimeMillis();
        int retentionDays = req.getRetentionDays() != null ? req.getRetentionDays() : 365;
        retentionDays = Math.max(30, Math.min(retentionDays, 2555));
        boolean isDryRun = Boolean.TRUE.equals(req.getDryRun());

        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        boolean isSuperAdmin = isSuperAdmin(principal);
        Long targetCompanyId = resolveCompanyId(principal, companyId);
        String actor = principal != null ? principal.getUsername() : "SYSTEM";

        long eligibleCount = auditLogRepository.countEligibleForRetention(isSuperAdmin, targetCompanyId, cutoff);
        long processedCount = 0L;
        RetentionJobStatus status;

        if (isDryRun) {
            status = RetentionJobStatus.DRY_RUN_COMPLETED;
            processedCount = 0L;
        } else {
            // Process in bounded batch
            List<IntegrationGovernanceAuditLog> batch = auditLogRepository.findEligibleForRetention(
                    isSuperAdmin, targetCompanyId, cutoff, PageRequest.of(0, BATCH_SIZE));
            processedCount = batch.size();
            status = RetentionJobStatus.COMPLETED;
        }

        long duration = System.currentTimeMillis() - startTime;

        IntegrationRetentionExecution execution = IntegrationRetentionExecution.builder()
                .companyId(targetCompanyId)
                .policyCategory("AUDIT_RETENTION")
                .cutoffDate(cutoff)
                .retentionDays(retentionDays)
                .eligibleRecordCount(eligibleCount)
                .processedRecordCount(processedCount)
                .status(status)
                .isDryRun(isDryRun)
                .executedBy(actor)
                .executionDurationMs(duration)
                .details(String.format("Retention execution: dryRun=%s, eligible=%d, processed=%d", isDryRun, eligibleCount, processedCount))
                .createdAt(LocalDateTime.now())
                .build();

        IntegrationRetentionExecution saved = retentionExecutionRepository.save(execution);

        // Record audit log for retention execution
        auditService.recordEvent(RecordAuditEventRequest.builder()
                .eventType(GovernanceEventType.RETENTION_JOB_EXECUTED)
                .severity(GovernanceEventSeverity.INFO)
                .actorUserId(principal != null ? principal.getId() : null)
                .actorEmail(actor)
                .companyId(targetCompanyId)
                .resourceType("RETENTION_JOB")
                .resourceId(String.valueOf(saved.getId()))
                .actionSummary(String.format("Executed retention job (dryRun=%s): %d records evaluated", isDryRun, eligibleCount))
                .build());

        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public Page<RetentionExecutionDto> getExecutionHistory(UserPrincipal principal, Long companyId, Pageable pageable) {
        boolean isSuperAdmin = isSuperAdmin(principal);
        Long targetCompanyId = resolveCompanyId(principal, companyId);
        return retentionExecutionRepository.findAccessibleExecutions(isSuperAdmin, targetCompanyId, pageable)
                .map(this::toDto);
    }

    public RetentionExecutionDto toDto(IntegrationRetentionExecution e) {
        return RetentionExecutionDto.builder()
                .id(e.getId())
                .companyId(e.getCompanyId())
                .policyCategory(e.getPolicyCategory())
                .cutoffDate(e.getCutoffDate())
                .retentionDays(e.getRetentionDays())
                .eligibleRecordCount(e.getEligibleRecordCount())
                .processedRecordCount(e.getProcessedRecordCount())
                .status(e.getStatus())
                .isDryRun(e.getIsDryRun())
                .executedBy(e.getExecutedBy())
                .executionDurationMs(e.getExecutionDurationMs())
                .details(e.getDetails())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private boolean isSuperAdmin(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null &&
                principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
    }

    private Long resolveCompanyId(UserPrincipal principal, Long requestedCompanyId) {
        if (isSuperAdmin(principal)) {
            return requestedCompanyId;
        }
        return principal != null && authorizationService != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
    }
}
