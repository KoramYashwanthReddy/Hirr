package com.hyrrapp.search.index.multitenant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

/**
 * Enumeration of managed HUSP domain search index families.
 * Encapsulates physical index names, logical aliases, versioning, and tenancy scoping.
 */
@Getter
@RequiredArgsConstructor
public enum IndexFamily {

    CANDIDATE(
            "candidate",
            "hirrapp_candidates_v1",
            "hirrapp_candidates_read",
            "hirrapp_candidates_write",
            1,
            false,
            TenantIsolationStrategy.SHARED_TENANT_AWARE,
            "People and Candidate Profiles"
    ),

    JOB(
            "job",
            "hirrapp_jobs_v1",
            "hirrapp_jobs_read",
            "hirrapp_jobs_write",
            1,
            true,
            TenantIsolationStrategy.SHARED_TENANT_AWARE,
            "Job Requisitions and Opportunities"
    ),

    COMPANY(
            "company",
            "hirrapp_companies_v1",
            "hirrapp_companies_read",
            "hirrapp_companies_write",
            1,
            false,
            TenantIsolationStrategy.SHARED_TENANT_AWARE,
            "Companies and Organizations"
    ),

    DOCUMENT(
            "document",
            "hirrapp_documents_v1",
            "hirrapp_documents_read",
            "hirrapp_documents_write",
            1,
            true,
            TenantIsolationStrategy.SHARED_TENANT_AWARE,
            "Recruitment Documents and Evidence Metadata"
    );

    private final String code;
    private final String physicalIndexName;
    private final String readAlias;
    private final String writeAlias;
    private final int schemaVersion;
    private final boolean tenantScoped;
    private final TenantIsolationStrategy isolationStrategy;
    private final String description;

    public static IndexFamily fromCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Index family code must not be null or blank");
        }
        return Arrays.stream(values())
                .filter(f -> f.code.equalsIgnoreCase(code.trim()) || f.name().equalsIgnoreCase(code.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown index family code: " + code));
    }

    public static IndexFamily fromPhysicalIndex(String physicalName) {
        if (physicalName == null || physicalName.isBlank()) {
            throw new IllegalArgumentException("Physical index name must not be null or blank");
        }
        return Arrays.stream(values())
                .filter(f -> f.physicalIndexName.equalsIgnoreCase(physicalName.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown physical index name: " + physicalName));
    }

    public static IndexFamily fromAlias(String alias) {
        if (alias == null || alias.isBlank()) {
            throw new IllegalArgumentException("Index alias must not be null or blank");
        }
        return Arrays.stream(values())
                .filter(f -> f.readAlias.equalsIgnoreCase(alias.trim()) || f.writeAlias.equalsIgnoreCase(alias.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown index alias: " + alias));
    }

    public boolean matchesTarget(String target) {
        if (target == null || target.isBlank()) return false;
        String trimmed = target.trim();
        return physicalIndexName.equalsIgnoreCase(trimmed) ||
                readAlias.equalsIgnoreCase(trimmed) ||
                writeAlias.equalsIgnoreCase(trimmed);
    }
}

