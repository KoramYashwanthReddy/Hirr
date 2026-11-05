package com.hyrrapp.modules.billing.security.protection;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Service governing billing data retention, data minimization, and automated safe cleanup.
 * Enforces legal record preservation (invoices, ledger entries, accounting records remain immutable)
 * while purging temporary files and minimizing sensitive payload retention.
 */
public interface BillingDataRetentionService {

    /**
     * Purges expired terminal idempotency records older than retention threshold.
     *
     * @param cutoff records with expiresAt prior to this timestamp are deleted
     * @return count of purged records
     */
    int purgeExpiredIdempotencyRecords(LocalDateTime cutoff);

    /**
     * Minimizes historical webhook data: redacts raw payload for processed webhooks older than cutoff,
     * while preserving event identifiers, status, and audit timestamps.
     *
     * @param cutoff events created prior to this timestamp are purged
     * @param batchSize maximum records to process in a single invocation
     * @return count of minimized webhook records
     */
    int redactStaleWebhookPayloads(LocalDateTime cutoff, int batchSize);

    /**
     * Cleans up orphaned temporary invoice generation files (*.tmp) older than maxAge.
     *
     * @param directory directory containing temporary files
     * @param maxAge threshold age beyond which temporary files are purged
     * @return count of deleted temporary files
     */
    int cleanupOrphanedTempFiles(Path directory, Duration maxAge);
}

