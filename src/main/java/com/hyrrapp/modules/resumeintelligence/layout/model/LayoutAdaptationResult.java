package com.hyrrapp.modules.resumeintelligence.layout.model;

import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutCompatibilityStatus;
import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutProfile;
import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.List;

/**
 * Result object produced by the ResumeFormatCompatibilityEngine containing
 * linearized text, detected layout profile, stripped header/footer counts, and structural blocks.
 */
@Value
@Builder
public class LayoutAdaptationResult {

    Long resumeVersionId;
    Long documentId;
    Long candidateId;
    LayoutProfile layoutProfile;
    LayoutCompatibilityStatus compatibilityStatus;
    String adaptedText;
    List<LayoutBlock> structuralBlocks;
    int strippedHeadersCount;
    int strippedFootersCount;
    List<String> warnings;
    long durationMs;
    Instant adaptedAt;

    public boolean isCompatible() {
        return compatibilityStatus == LayoutCompatibilityStatus.COMPATIBLE
                || compatibilityStatus == LayoutCompatibilityStatus.COMPATIBLE_WITH_ADAPTATIONS
                || compatibilityStatus == LayoutCompatibilityStatus.MULTI_COLUMN_ADAPTED;
    }
}

