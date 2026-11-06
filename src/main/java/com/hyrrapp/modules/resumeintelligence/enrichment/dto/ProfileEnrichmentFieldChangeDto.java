package com.hyrrapp.modules.resumeintelligence.enrichment.dto;

import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentChangeType;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentResolutionMethod;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileEnrichmentFieldChangeDto {
    private Long id;
    private Long enrichmentId;
    private Long candidateId;
    private String sectionName;
    private String fieldIdentifier;
    private String previousValue;
    private String proposedValue;
    private String appliedValue;
    private EnrichmentChangeType changeType;
    private EnrichmentResolutionMethod resolutionMethod;
    private LocalDateTime createdAt;
}

