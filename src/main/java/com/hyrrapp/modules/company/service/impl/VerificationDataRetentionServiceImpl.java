package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.modules.company.dto.DataRetentionCleanupSummary;
import com.hyrrapp.modules.company.dto.DataRetentionPolicyDto;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.VerificationAuditEvent;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.security.VerificationSecurityProperties;
import com.hyrrapp.modules.company.service.VerificationDataRetentionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationDataRetentionServiceImpl implements VerificationDataRetentionService {

    private final VerificationSecurityProperties properties;
    private final VerificationReportExportRepository exportRepository;
    private final VerificationBackgroundJobRepository jobRepository;
    private final CompanyVerificationSyncEventRepository syncEventRepository;
    private final VerificationDocumentRepository documentRepository;
    private final VerificationAuditEventRepository auditEventRepository;
    private final CompanyVerificationCaseRepository caseRepository;

    @Override
    @Transactional
    public DataRetentionCleanupSummary executeRetentionCleanup(String actorEmail) {
        String executionId = "ret_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        long startTime = System.currentTimeMillis();
        LocalDateTime now = LocalDateTime.now();

        log.info("Starting verification data retention cleanup cycle [{}] initiated by {}", executionId, actorEmail);

        // 1. Purge expired report export files (default 7 days)
        int purgedExports = exportRepository.deleteExpiredExports(now);

        // 2. Purge completed / cancelled background jobs older than threshold (default 30 days)
        LocalDateTime jobCompletedCutoff = now.minusDays(properties.getCompletedJobRetentionDays());
        int purgedCompletedJobs = jobRepository.deleteCompletedJobsBefore(jobCompletedCutoff);

        // 3. Purge dead-lettered background jobs older than threshold (default 90 days)
        LocalDateTime deadLetteredCutoff = now.minusDays(properties.getDeadLetteredJobRetentionDays());
        int purgedDeadLetteredJobs = jobRepository.deleteDeadLetteredJobsBefore(deadLetteredCutoff);

        // 4. Purge processed synchronization events older than threshold (default 60 days)
        LocalDateTime syncEventCutoff = now.minusDays(properties.getSyncEventRetentionDays());
        int purgedSyncEvents = syncEventRepository.deleteProcessedEventsBefore(syncEventCutoff);

        // 5. Scrub quarantined or infected document payloads older than threshold (default 7 days)
        LocalDateTime docQuarantineCutoff = now.minusDays(properties.getQuarantinedDocRetentionDays());
        int scrubbedQuarantinedDocs = documentRepository.scrubQuarantinedDocumentData(docQuarantineCutoff);

        long duration = System.currentTimeMillis() - startTime;

        DataRetentionCleanupSummary summary = DataRetentionCleanupSummary.builder()
                .executionId(executionId)
                .triggeredBy(actorEmail)
                .executedAt(now)
                .durationMs(duration)
                .expiredExportsPurged(purgedExports)
                .completedJobsPurged(purgedCompletedJobs)
                .deadLetteredJobsPurged(purgedDeadLetteredJobs)
                .processedSyncEventsPurged(purgedSyncEvents)
                .quarantinedDocPayloadsScrubbed(scrubbedQuarantinedDocs)
                .status("SUCCESS")
                .message(String.format("Purged %d exports, %d completed jobs, %d dead-lettered jobs, %d sync events, and scrubbed %d quarantined payloads in %d ms",
                        purgedExports, purgedCompletedJobs, purgedDeadLetteredJobs, purgedSyncEvents, scrubbedQuarantinedDocs, duration))
                .build();

        log.info("Retention cleanup completed: {}", summary.getMessage());

        recordRetentionAudit(actorEmail, summary);

        return summary;
    }

    @Override
    public DataRetentionPolicyDto getRetentionPolicy() {
        return DataRetentionPolicyDto.builder()
                .exportRetentionDays(properties.getExportRetentionDays())
                .completedJobRetentionDays(properties.getCompletedJobRetentionDays())
                .deadLetteredJobRetentionDays(properties.getDeadLetteredJobRetentionDays())
                .syncEventRetentionDays(properties.getSyncEventRetentionDays())
                .quarantinedDocRetentionDays(properties.getQuarantinedDocRetentionDays())
                .automatedRetentionEnabled(properties.isAutomatedRetentionEnabled())
                .retentionCron(properties.getRetentionCron())
                .build();
    }

    @Override
    @Transactional
    public DataRetentionPolicyDto updateRetentionPolicy(DataRetentionPolicyDto update, String actorEmail) {
        if (update.getExportRetentionDays() > 0) {
            properties.setExportRetentionDays(update.getExportRetentionDays());
        }
        if (update.getCompletedJobRetentionDays() > 0) {
            properties.setCompletedJobRetentionDays(update.getCompletedJobRetentionDays());
        }
        if (update.getDeadLetteredJobRetentionDays() > 0) {
            properties.setDeadLetteredJobRetentionDays(update.getDeadLetteredJobRetentionDays());
        }
        if (update.getSyncEventRetentionDays() > 0) {
            properties.setSyncEventRetentionDays(update.getSyncEventRetentionDays());
        }
        if (update.getQuarantinedDocRetentionDays() > 0) {
            properties.setQuarantinedDocRetentionDays(update.getQuarantinedDocRetentionDays());
        }
        properties.setAutomatedRetentionEnabled(update.isAutomatedRetentionEnabled());

        log.info("Data retention policy updated by {}: {}", actorEmail, properties);

        recordPolicyUpdateAudit(actorEmail);

        return getRetentionPolicy();
    }

    private void recordRetentionAudit(String actorEmail, DataRetentionCleanupSummary summary) {
        try {
            VerificationAuditEvent auditEvent = VerificationAuditEvent.builder()
                    .action("RETENTION_CLEANUP_EXECUTED")
                    .actorEmail(actorEmail != null ? actorEmail : "system")
                    .actorType("ADMIN")
                    .details(summary.getMessage())
                    .outcome("SUCCESS")
                    .createdAt(LocalDateTime.now())
                    .build();

            try {
                var page = caseRepository.findAll(PageRequest.of(0, 1));
                if (page != null && page.hasContent()) {
                    auditEvent.setVerificationCase(page.getContent().get(0));
                }
            } catch (Exception ignored) {
            }

            if (auditEvent.getVerificationCase() != null) {
                auditEventRepository.save(auditEvent);
            }
        } catch (Exception ex) {
            log.warn("Failed to record retention cleanup audit event: {}", ex.getMessage());
        }
    }

    private void recordPolicyUpdateAudit(String actorEmail) {
        try {
            VerificationAuditEvent auditEvent = VerificationAuditEvent.builder()
                    .action("RETENTION_POLICY_UPDATED")
                    .actorEmail(actorEmail != null ? actorEmail : "system")
                    .actorType("ADMIN")
                    .details("Verification retention policy configuration was updated")
                    .outcome("SUCCESS")
                    .createdAt(LocalDateTime.now())
                    .build();

            try {
                var page = caseRepository.findAll(PageRequest.of(0, 1));
                if (page != null && page.hasContent()) {
                    auditEvent.setVerificationCase(page.getContent().get(0));
                }
            } catch (Exception ignored) {
            }

            if (auditEvent.getVerificationCase() != null) {
                auditEventRepository.save(auditEvent);
            }
        } catch (Exception ex) {
            log.warn("Failed to record retention policy audit event: {}", ex.getMessage());
        }
    }
}
