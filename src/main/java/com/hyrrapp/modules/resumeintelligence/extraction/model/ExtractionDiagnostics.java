package com.hyrrapp.modules.resumeintelligence.extraction.model;

import lombok.Builder;
import lombok.Value;

import java.util.List;

/**
 * Diagnostics and metric counters recorded during document text extraction.
 */
@Value
@Builder
public class ExtractionDiagnostics {
    String extractionEngine;
    long processingDurationMs;
    String detectedEncoding;
    List<String> warnings;
    boolean requiresOcr;
    int pageCount;
    int lineCount;
    int wordCount;
    int rawCharacterCount;
    int normalizedCharacterCount;
}

