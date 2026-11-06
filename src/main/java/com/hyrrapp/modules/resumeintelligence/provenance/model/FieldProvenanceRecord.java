package com.hyrrapp.modules.resumeintelligence.provenance.model;

import com.hyrrapp.modules.resumeintelligence.provenance.enums.ConfidenceLabel;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.EvidenceStatus;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.ProvenanceEntityType;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.TransformationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Domain representation of an individual field's evidence, source location, and confidence provenance.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FieldProvenanceRecord {
    private String recordId;
    private ProvenanceEntityType entityType;
    private String fieldName;
    private String sourceSnippet;
    private Integer startOffset;
    private Integer endOffset;
    private Integer pageNumber;
    private Integer lineIndex;
    private String sectionIdentifier;
    private String extractionRuleId;
    private String originalValue;
    private String normalizedValue;
    private String canonicalValue;
    private TransformationType transformationType;
    private EvidenceStatus evidenceStatus;
    private Integer confidenceScore;
    private ConfidenceLabel confidenceLabel;
    private Boolean requiresReview;
    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

