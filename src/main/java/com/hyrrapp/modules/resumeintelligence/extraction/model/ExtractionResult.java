package com.hyrrapp.modules.resumeintelligence.extraction.model;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.List;

/**
 * Immutable extraction result payload containing both raw and normalized text representations,
 * page-level boundaries, diagnostics, and status classification.
 */
@Value
@Builder
public class ExtractionResult {
    Long documentId;
    Long candidateId;
    String filename;
    String detectedFormat;
    ExtractionStatus status;
    String rawText;
    String normalizedText;
    List<PageExtractionData> pages;
    ExtractionDiagnostics diagnostics;
    Instant extractedAt;
    String failureReason;
    boolean retryEligible;

    public boolean isSuccessful() {
        return status == ExtractionStatus.COMPLETED || status == ExtractionStatus.COMPLETED_WITH_WARNINGS;
    }
}

