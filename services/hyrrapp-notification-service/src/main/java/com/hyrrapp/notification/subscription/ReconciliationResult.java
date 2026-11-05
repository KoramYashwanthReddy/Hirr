package com.hyrrapp.notification.subscription;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Module 29: Outcome of a Single Company Subscription State Reconciliation.
 */
@Getter
@Builder
public class ReconciliationResult {

    public enum Status {
        RECONCILED,
        IN_SYNC,
        SKIPPED_LOCAL_NEWER,
        FAILED_AUTHORITATIVE_UNAVAILABLE,
        FAILED_INVALID_RESPONSE
    }

    private final Status status;
    private final Long companyId;
    private final String planCode;
    private final String subscriptionStatus;
    private final Long appliedVersion;
    private final String message;
    private final LocalDateTime reconciledAt;

    public static ReconciliationResult reconciled(Long companyId, String planCode, String subStatus, Long version) {
        return ReconciliationResult.builder()
                .status(Status.RECONCILED)
                .companyId(companyId)
                .planCode(planCode)
                .subscriptionStatus(subStatus)
                .appliedVersion(version)
                .message("Subscription projection successfully reconciled against authoritative billing domain")
                .reconciledAt(LocalDateTime.now())
                .build();
    }

    public static ReconciliationResult inSync(Long companyId, String planCode, String subStatus, Long version) {
        return ReconciliationResult.builder()
                .status(Status.IN_SYNC)
                .companyId(companyId)
                .planCode(planCode)
                .subscriptionStatus(subStatus)
                .appliedVersion(version)
                .message("Subscription projection already in sync with authoritative billing domain")
                .reconciledAt(LocalDateTime.now())
                .build();
    }

    public static ReconciliationResult skippedLocalNewer(Long companyId, Long localVersion, Long authoritativeVersion) {
        return ReconciliationResult.builder()
                .status(Status.SKIPPED_LOCAL_NEWER)
                .companyId(companyId)
                .appliedVersion(localVersion)
                .message("Reconciliation skipped: local applied version (" + localVersion +
                        ") is newer than authoritative billing response version (" + authoritativeVersion + ")")
                .reconciledAt(LocalDateTime.now())
                .build();
    }

    public static ReconciliationResult failure(Long companyId, String message) {
        return ReconciliationResult.builder()
                .status(Status.FAILED_AUTHORITATIVE_UNAVAILABLE)
                .companyId(companyId)
                .message(message)
                .reconciledAt(LocalDateTime.now())
                .build();
    }
}

