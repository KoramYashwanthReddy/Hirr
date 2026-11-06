package com.hyrrapp.modules.resumeintelligence.enrichment.engine;

import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentChangeType;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentResolutionMethod;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProposedFieldChange {
    private String sectionName;
    private String fieldIdentifier;
    private String previousValue;
    private String proposedValue;
    private String appliedValue;
    private EnrichmentChangeType changeType;
    private EnrichmentResolutionMethod resolutionMethod;
    private boolean shouldApply;
    private Object entityPayload;
}

