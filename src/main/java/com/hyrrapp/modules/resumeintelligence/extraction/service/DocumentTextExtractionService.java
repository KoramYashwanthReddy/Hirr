package com.hyrrapp.modules.resumeintelligence.extraction.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;

/**
 * Service contract for deterministic resume text extraction and normalization.
 */
public interface DocumentTextExtractionService {

    /**
     * Extracts and normalizes text from an active, verified candidate resume.
     * Enforces candidate ownership and fail-closed quarantine verification.
     */
    ExtractionResult extractResumeText(UserPrincipal principal, Long resumeId);

    /**
     * Extracts and normalizes text directly from raw bytes.
     */
    ExtractionResult extractFromBytes(Long documentId, Long candidateId, String filename, String mimeType, byte[] bytes);

    /**
     * Retrieves the cached/persisted extraction result for an authorized resume.
     */
    ExtractionResult getExtractionResult(UserPrincipal principal, Long resumeId);

    /**
     * Retrieves the normalized plain text representation for downstream consumers.
     */
    String getNormalizedText(UserPrincipal principal, Long resumeId);
}

