package com.hyrrapp.modules.resumeintelligence.enrichment.dto;

import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentConflictCategory;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentConflictStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileEnrichmentConflictDto {
    private Long id;
    private Long enrichmentId;
    private Long candidateId;
    private String sectionName;
    private String fieldIdentifier;
    private String existingValue;
    private String proposedValue;
    private EnrichmentConflictCategory conflictCategory;
    private EnrichmentConflictStatus status;
    private String resolutionStrategy;
    private String resolutionNotes;
    private Long resolvedById;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

