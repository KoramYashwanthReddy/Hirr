package com.hyrrapp.modules.resumeintelligence.comparison.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.comparison.dto.ResumeVersionComparisonResultDto;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto;

import java.util.List;

public interface ResumeVersionComparisonService {

    /**
     * Retrieves all versions eligible for comparison for a given resume document.
     */
    List<ResumeVersionDto> listEligibleVersions(UserPrincipal principal, Long documentId);

    /**
     * Compares two specific resume versions deterministically, identifying field-level additions,
     * removals, modifications, canonical skill shifts, and quality delta.
     */
    ResumeVersionComparisonResultDto compareVersions(UserPrincipal principal, Long documentId,
                                                    Integer baselineVersionNumber, Integer comparisonVersionNumber);
}

