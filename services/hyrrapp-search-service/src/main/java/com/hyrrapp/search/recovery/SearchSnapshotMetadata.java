package com.hyrrapp.search.recovery;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Metadata record for OpenSearch snapshot tracking and audit governance (Module 52 Scope C).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchSnapshotMetadata {

    private String snapshotName;
    private String repositoryName;
    private List<IndexFamily> includedFamilies;
    private List<String> physicalIndices;
    private long totalDocumentCount;
    private int shardCount;
    private String status; // SUCCESS, IN_PROGRESS, FAILED, VERIFIED
    private boolean consistencyVerified;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String failureReason;
}

