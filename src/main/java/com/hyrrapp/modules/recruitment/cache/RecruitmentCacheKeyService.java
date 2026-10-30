package com.hyrrapp.modules.recruitment.cache;

import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * Deterministic, versioned, collision-resistant cache key service for the recruitment platform (Module 36).
 * Enforces strict tenant isolation in all key namespaces.
 */
@Service
public class RecruitmentCacheKeyService {

    public static final String KEY_PREFIX = "hirr:recruitment:v1";

    public String getSummaryKey(Long tenantId, String period) {
        validateTenant(tenantId);
        String safePeriod = (period != null && !period.isBlank()) ? period.toLowerCase().trim() : "30d";
        return String.format("%s:tenant:%d:summary:%s", KEY_PREFIX, tenantId, safePeriod);
    }

    public String getFunnelKey(Long tenantId, Long jobId, LocalDate startDate, LocalDate endDate) {
        validateTenant(tenantId);
        String jobPart = (jobId != null) ? "job:" + jobId : "all_jobs";
        String startPart = (startDate != null) ? startDate.toString() : "default_start";
        String endPart = (endDate != null) ? endDate.toString() : "default_end";
        return String.format("%s:tenant:%d:funnel:%s:%s:%s", KEY_PREFIX, tenantId, jobPart, startPart, endPart);
    }

    public String getOperationsKey(Long tenantId) {
        validateTenant(tenantId);
        return String.format("%s:tenant:%d:operations", KEY_PREFIX, tenantId);
    }

    public String getDurationsKey(Long tenantId, LocalDate startDate, LocalDate endDate) {
        validateTenant(tenantId);
        String startPart = (startDate != null) ? startDate.toString() : "default_start";
        String endPart = (endDate != null) ? endDate.toString() : "default_end";
        return String.format("%s:tenant:%d:durations:%s:%s", KEY_PREFIX, tenantId, startPart, endPart);
    }

    public String getJobOverviewKey(Long tenantId, Long jobId) {
        validateTenant(tenantId);
        if (jobId == null || jobId <= 0) {
            throw new IllegalArgumentException("jobId must be a positive non-null value");
        }
        return String.format("%s:tenant:%d:job:%d:overview", KEY_PREFIX, tenantId, jobId);
    }

    public String getTenantPattern(Long tenantId) {
        validateTenant(tenantId);
        return String.format("%s:tenant:%d:*", KEY_PREFIX, tenantId);
    }

    public String getJobPattern(Long tenantId, Long jobId) {
        validateTenant(tenantId);
        if (jobId == null) {
            return String.format("%s:tenant:%d:*job:*", KEY_PREFIX, tenantId);
        }
        return String.format("%s:tenant:%d:*job:%d*", KEY_PREFIX, tenantId, jobId);
    }

    private void validateTenant(Long tenantId) {
        if (tenantId == null || tenantId <= 0) {
            throw new IllegalArgumentException("Tenant ID must not be null or non-positive for recruitment cache keys");
        }
    }
}

