package com.hyrrapp.modules.support.trustsafety.evidence.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.*;

import java.util.List;

public interface InvestigationEvidenceService {

    EvidenceItemResponse registerEvidence(Long investigationId, RegisterEvidenceRequest request, UserPrincipal principal);

    List<EvidenceItemResponse> getEvidenceByInvestigationId(Long investigationId, UserPrincipal principal);

    EvidenceItemResponse getEvidenceById(Long evidenceId, UserPrincipal principal);

    EvidenceItemResponse updateEvidenceMetadata(Long evidenceId, UpdateEvidenceMetadataRequest request, UserPrincipal principal);

    EvidenceItemResponse changeSensitivity(Long evidenceId, ChangeSensitivityRequest request, UserPrincipal principal);

    List<EvidenceHandlingHistoryResponse> getEvidenceHistory(Long evidenceId, UserPrincipal principal);

    byte[] retrieveEvidenceContent(Long evidenceId, UserPrincipal principal);

    EvidenceDashboardStatsDto getDashboardStats(UserPrincipal principal);
}

