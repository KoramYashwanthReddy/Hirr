package com.hyrrapp.modules.resumeintelligence.extraction.extractor;

import com.hyrrapp.modules.resumeintelligence.extraction.config.ResumeExtractionProperties;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;

/**
 * Format-specific document text extractor strategy.
 */
public interface DocumentFormatExtractor {

    /**
     * Determines whether this extractor supports the given file extension or MIME type.
     */
    boolean supports(String extension, String mimeType);

    /**
     * Extracts structured text, page boundaries, and diagnostics from document bytes.
     */
    ExtractionResult extract(Long documentId, Long candidateId, String filename, byte[] bytes, ResumeExtractionProperties properties);
}

