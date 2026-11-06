package com.hyrrapp.modules.resumeintelligence.enrichment.engine;

import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentConflictCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProposedConflict {
    private String sectionName;
    private String fieldIdentifier;
    private String existingValue;
    private String proposedValue;
    private EnrichmentConflictCategory conflictCategory;
    private String notes;
}

