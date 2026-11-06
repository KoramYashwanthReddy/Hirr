package com.hyrrapp.modules.resumeintelligence.enrichment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileEnrichmentSummaryDto {
    private Long candidateId;
    private long totalEnrichmentsCount;
    private long totalFieldsExamined;
    private long totalFieldsAdded;
    private long totalFieldsUpdated;
    private long totalDuplicatesSkipped;
    private long unresolvedConflictsCount;
    private long resolvedConflictsCount;
    private LocalDateTime lastEnrichmentDate;
    private String lastEnrichmentStatus;
}

