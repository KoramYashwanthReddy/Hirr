package com.hyrrapp.search.comparison;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Representation of a saved candidate comparison metadata and references (Module 70).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SavedCandidateComparisonDto {

    private Long id;
    private String comparisonId;
    private String name;
    private String description;
    private Long jobId;
    private String jobTitle;

    @Builder.Default
    private List<Long> candidateIds = new ArrayList<>();

    private Integer candidateCount;
    private Long ownerUserId;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime lastViewedAt;
}

