package com.hyrrapp.modules.resumeintelligence.extraction.model;

import lombok.Builder;
import lombok.Value;

/**
 * Page-level boundary and text metadata preserved during multi-page document extraction.
 */
@Value
@Builder
public class PageExtractionData {
    int pageNumber;
    String rawText;
    String normalizedText;
    int characterCount;
    int lineCount;
}

