package com.hyrrapp.modules.resumeintelligence.extraction.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.resume.intelligence.extraction")
public class ResumeExtractionProperties {

    /** Maximum allowed characters in extracted text to avoid memory exhaustion (500KB text). */
    private int maxTextLength = 500_000;

    /** Maximum allowed pages processed for PDF documents. */
    private int maxPages = 50;

    /** Minimum extractable characters below which a PDF is classified as scanned / image-only. */
    private int minExtractableCharacters = 50;

    /** Extraction timeout circuit-breaker in seconds. */
    private int timeoutSeconds = 15;

    /** Maximum paragraphs extracted from DOCX to protect against malformed files. */
    private int maxParagraphs = 5_000;

    /** Whether to preserve visual reading order via position sorting in PDFBox. */
    private boolean sortByPosition = true;
}

