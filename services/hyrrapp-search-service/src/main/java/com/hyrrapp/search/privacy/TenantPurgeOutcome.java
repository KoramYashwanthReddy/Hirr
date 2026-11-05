package com.hyrrapp.search.privacy;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Result report for a tenant data privacy and lifecycle purge.
 */
@Value
@Builder
public class TenantPurgeOutcome {
    Long tenantId;
    int deletedJobsCount;
    int deletedDocumentsCount;
    boolean companyDeleted;
    boolean popularQueriesDeleted;
    boolean cacheEvicted;
    String auditReference;
    LocalDateTime purgedAt;
}

