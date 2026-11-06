package com.hyrrapp.modules.resumeintelligence.provenance.model;

import com.hyrrapp.modules.resumeintelligence.provenance.enums.ProvenanceProcessingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Domain representation of complete extraction provenance for a resume version.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProvenanceProfile {
    private Long id;
    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;
    private ProvenanceProcessingStatus status;
    private String methodologyVersion;
    private int totalFieldsCount;
    private int fieldsWithEvidenceCount;
    private int highConfidenceCount;
    private int moderateConfidenceCount;
    private int lowConfidenceCount;
    private int unassessedCount;
    private int requiresReviewCount;
    private double coveragePercentage;
    private double averageConfidenceScore;
    @Builder.Default
    private List<FieldProvenanceRecord> fieldRecords = new ArrayList<>();
    @Builder.Default
    private Map<String, Object> summaryStats = new HashMap<>();
    private long durationMs;
    private Instant extractedAt;
}

