package com.hyrrapp.search.governance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Administrative summary DTO for managed HUSP search indices (Module 41).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchIndexSummaryDto {

    private String family;
    private String physicalIndexName;
    private String readAlias;
    private String writeAlias;
    private int schemaVersion;
    private String lifecycleState;
    private int shards;
    private int replicas;
    private boolean tenantScoped;
    private String isolationStrategy;
    private boolean strictDynamicMapping;
    private LocalDateTime updatedAt;
    private String lastProvisioningMessage;
}
