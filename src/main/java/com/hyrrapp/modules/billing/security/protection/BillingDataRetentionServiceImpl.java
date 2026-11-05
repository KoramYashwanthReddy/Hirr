package com.hyrrapp.modules.billing.security.protection;

import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.idempotency.BillingIdempotencyEntity;
import com.hyrrapp.modules.billing.idempotency.BillingIdempotencyRepository;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Production implementation of BillingDataRetentionService.
 * Strictly respects financial audit immutability while implementing data minimization.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BillingDataRetentionServiceImpl implements BillingDataRetentionService {

    private static final String PURGED_PAYLOAD_MARKER = "{\"status\":\"PURGED_AFTER_RETENTION_PERIOD\"}";

    private final BillingIdempotencyRepository idempotencyRepository;
    private final BillingWebhookEventRepository webhookEventRepository;
    private final BillingAuditTrailService auditTrailService;

    @Override
    @Transactional
    public int purgeExpiredIdempotencyRecords(LocalDateTime cutoff) {
        if (cutoff == null) {
            cutoff = LocalDateTime.now();
        }

        List<BillingIdempotencyEntity> expired = idempotencyRepository.findExpiredRecordsForCleanup(cutoff);
        if (expired.isEmpty()) {
            return 0;
        }

        int count = expired.size();
        idempotencyRepository.deleteAllInBatch(expired);

        log.info("BillingDataRetention: Successfully purged {} expired idempotency records prior to {}", count, cutoff);
        if (auditTrailService != null) {
            try {
                auditTrailService.recordSecurityEvent(
                        "DATA_RETENTION_PURGE",
                        "IDEMPOTENCY_RECORDS",
                        "BATCH_COUNT_" + count,
                        com.hyrrapp.modules.billing.audit.AuditActionOutcome.SUCCESS,
                        "LOW",
                        "Purged " + count + " expired idempotency records prior to cutoff: " + cutoff,
                        "Automated data minimization schedule",
                        "SYSTEM",
                        java.util.UUID.randomUUID().toString()
                );
            } catch (Exception ex) {
                log.warn("Failed to audit idempotency purge: {}", ex.getMessage());
            }
        }
        return count;
    }

    @Override
    @Transactional
    public int redactStaleWebhookPayloads(LocalDateTime cutoff, int batchSize) {
        if (cutoff == null) {
            cutoff = LocalDateTime.now().minusDays(90);
        }
        int effectiveBatch = batchSize > 0 ? Math.min(batchSize, 1000) : 100;

        List<BillingWebhookEventEntity> staleEvents = webhookEventRepository.findEligibleForPayloadPurge(
                WebhookProcessingStatus.PROCESSED,
                cutoff,
                PageRequest.of(0, effectiveBatch)
        );

        if (staleEvents.isEmpty()) {
            return 0;
        }

        LocalDateTime now = LocalDateTime.now();
        for (BillingWebhookEventEntity event : staleEvents) {
            event.setRawPayload(PURGED_PAYLOAD_MARKER);
            event.setPayloadPurgedAt(now);
        }

        webhookEventRepository.saveAllAndFlush(staleEvents);
        int count = staleEvents.size();
        log.info("BillingDataRetention: Redacted {} stale webhook payloads created before {}", count, cutoff);

        if (auditTrailService != null) {
            try {
                auditTrailService.recordSecurityEvent(
                        "WEBHOOK_PAYLOAD_MINIMIZATION",
                        "WEBHOOK_EVENTS",
                        "BATCH_COUNT_" + count,
                        com.hyrrapp.modules.billing.audit.AuditActionOutcome.SUCCESS,
                        "LOW",
                        "Redacted " + count + " stale webhook payloads prior to " + cutoff,
                        "Automated data minimization schedule",
                        "SYSTEM",
                        java.util.UUID.randomUUID().toString()
                );
            } catch (Exception ex) {
                log.warn("Failed to audit webhook payload minimization: {}", ex.getMessage());
            }
        }
        return count;
    }

    @Override
    public int cleanupOrphanedTempFiles(Path directory, Duration maxAge) {
        if (directory == null || !Files.exists(directory) || !Files.isDirectory(directory)) {
            return 0;
        }

        Duration effectiveMaxAge = maxAge != null ? maxAge : Duration.ofHours(24);
        Instant cutoffInstant = Instant.now().minus(effectiveMaxAge);
        int deletedCount = 0;

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, "*.tmp")) {
            for (Path tempFile : stream) {
                try {
                    BasicFileAttributes attrs = Files.readAttributes(tempFile, BasicFileAttributes.class);
                    if (attrs.lastModifiedTime().toInstant().isBefore(cutoffInstant)) {
                        Files.deleteIfExists(tempFile);
                        deletedCount++;
                        log.debug("Deleted expired temporary invoice file: {}", tempFile);
                    }
                } catch (IOException ioEx) {
                    log.warn("Could not delete temporary file {}: {}", tempFile, ioEx.getMessage());
                }
            }
        } catch (IOException e) {
            log.error("Failed to inspect directory for temporary file cleanup: {}", directory, e);
        }

        if (deletedCount > 0) {
            log.info("BillingDataRetention: Deleted {} orphaned temporary files from {}", deletedCount, directory);
        }
        return deletedCount;
    }
}

