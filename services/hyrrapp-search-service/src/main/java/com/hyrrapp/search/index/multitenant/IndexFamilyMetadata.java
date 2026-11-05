package com.hyrrapp.search.index.multitenant;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Metadata record describing an index family's configuration, lifecycle state, and tenancy posture.
 */
@Data
@Builder
public class IndexFamilyMetadata {

    private final IndexFamily family;
    private IndexLifecycleState lifecycleState;
    private final int shards;
    private final int replicas;
    private int schemaVersion;
    private final boolean strictDynamicMapping;
    private final String readAlias;
    private final String writeAlias;
    private final boolean tenantScoped;
    private final TenantIsolationStrategy isolationStrategy;
    private LocalDateTime updatedAt;
    private String lastProvisioningMessage;
    @Builder.Default
    private String activePhysicalIndex = null;

    public String getActivePhysicalIndexName() {
        return (activePhysicalIndex != null && !activePhysicalIndex.isBlank())
                ? activePhysicalIndex
                : family.getPhysicalIndexName();
    }
}

