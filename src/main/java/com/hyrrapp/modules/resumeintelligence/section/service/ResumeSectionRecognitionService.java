package com.hyrrapp.modules.resumeintelligence.section.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;

/**
 * Service contract for deterministic resume section recognition and content segmentation.
 */
public interface ResumeSectionRecognitionService {

    /**
     * Executes finite-state-machine section recognition on an active candidate resume document.
     * Enforces candidate ownership, verified document status, and fail-closed quarantine policies.
     * Persists or updates the recognition record in resume_section_recognitions.
     *
     * @param principal authenticated user principal
     * @param documentId candidate resume document ID
     * @return section recognition result DTO
     */
    SectionRecognitionResultDto recognizeSections(UserPrincipal principal, Long documentId);

    /**
     * Retrieves the latest section recognition result for a candidate resume document.
     * If not yet recognized, automatically executes section recognition and persists the result.
     *
     * @param principal authenticated user principal
     * @param documentId candidate resume document ID
     * @return section recognition result DTO
     */
    SectionRecognitionResultDto getSectionsForDocument(UserPrincipal principal, Long documentId);

    /**
     * Retrieves the section recognition result for a specific resume version number.
     *
     * @param principal authenticated user principal
     * @param documentId candidate resume document ID
     * @param versionNumber version sequence number
     * @return section recognition result DTO
     */
    SectionRecognitionResultDto getSectionsForVersion(UserPrincipal principal, Long documentId, Integer versionNumber);
}

