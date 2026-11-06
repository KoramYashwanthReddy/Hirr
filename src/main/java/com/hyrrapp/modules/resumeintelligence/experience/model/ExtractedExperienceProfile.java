package com.hyrrapp.modules.resumeintelligence.experience.model;

import com.hyrrapp.modules.resumeintelligence.experience.enums.ExperienceExtractionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Aggregate employment extraction result for a specific resume version.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedExperienceProfile {

    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;

    private ExperienceExtractionStatus status;
    private int recordsCount;
    private int completeRecordsCount;
    private int missingFieldsCount;
    private int ambiguousDatesCount;

    @Builder.Default
    private List<ExtractedExperienceRecord> records = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    private long durationMs;
    private Instant extractedAt;
}

