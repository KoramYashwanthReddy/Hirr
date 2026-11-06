package com.hyrrapp.modules.resumeintelligence.layout.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;

/**
 * Service contract for deterministic resume format compatibility analysis and layout adaptation.
 */
public interface ResumeFormatCompatibilityService {

    /**
     * Executes layout adaptation and linearization for an active candidate resume document.
     * Enforces candidate ownership, verified document status, and fail-closed quarantine policies.
     * Persists or updates the adaptation record in resume_layout_adaptations.
     *
     * @param principal authenticated user principal
     * @param documentId candidate resume document ID
     * @return layout adaptation result DTO
     */
    LayoutAdaptationResultDto adaptLayout(UserPrincipal principal, Long documentId);

    /**
     * Retrieves the latest layout adaptation result for a candidate resume document.
     * If not yet adapted, automatically executes adaptation and persists the result.
     *
     * @param principal authenticated user principal
     * @param documentId candidate resume document ID
     * @return layout adaptation result DTO
     */
    LayoutAdaptationResultDto getLayoutForDocument(UserPrincipal principal, Long documentId);

    /**
     * Retrieves the layout adaptation result for a specific resume version number.
     *
     * @param principal authenticated user principal
     * @param documentId candidate resume document ID
     * @param versionNumber version sequence number
     * @return layout adaptation result DTO
     */
    LayoutAdaptationResultDto getLayoutForVersion(UserPrincipal principal, Long documentId, Integer versionNumber);
}

