package com.hyrrapp.modules.resumeintelligence.enrichment.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.enrichment.dto.*;

import java.util.List;

public interface CandidateProfileEnrichmentService {

    ProfileEnrichmentOperationDto triggerEnrichment(UserPrincipal principal, TriggerEnrichmentRequest request);

    ProfileEnrichmentOperationDto getLatestEnrichment(UserPrincipal principal);

    ProfileEnrichmentOperationDto getEnrichmentById(UserPrincipal principal, Long enrichmentId);

    List<ProfileEnrichmentOperationDto> listEnrichmentHistory(UserPrincipal principal);

    List<ProfileEnrichmentFieldChangeDto> getFieldChanges(UserPrincipal principal, Long enrichmentId);

    List<ProfileEnrichmentConflictDto> getUnresolvedConflicts(UserPrincipal principal);

    ProfileEnrichmentConflictDto getConflictById(UserPrincipal principal, Long conflictId);

    ProfileEnrichmentConflictDto resolveConflict(UserPrincipal principal, Long conflictId, ResolveConflictRequest request);

    ProfileEnrichmentSummaryDto getEnrichmentSummary(UserPrincipal principal);
}

