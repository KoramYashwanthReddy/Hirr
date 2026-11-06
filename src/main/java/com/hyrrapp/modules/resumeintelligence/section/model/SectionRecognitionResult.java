package com.hyrrapp.modules.resumeintelligence.section.model;

import com.hyrrapp.modules.resumeintelligence.section.enums.RecognitionStatus;
import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.List;

/**
 * Immutable output payload containing all recognized resume sections,
 * unclassified preamble text, diagnostics, and status classification.
 */
@Value
@Builder
public class SectionRecognitionResult {

    Long resumeVersionId;
    Long documentId;
    Long candidateId;
    RecognitionStatus status;
    String engineVersion;
    int sectionsCount;
    List<String> sectionsDetected;
    List<RecognizedSection> sections;
    String unclassifiedContent;
    List<String> warnings;
    long durationMs;
    Instant recognizedAt;

    public boolean isSuccessful() {
        return status == RecognitionStatus.COMPLETED || status == RecognitionStatus.COMPLETED_WITH_WARNINGS;
    }
}

