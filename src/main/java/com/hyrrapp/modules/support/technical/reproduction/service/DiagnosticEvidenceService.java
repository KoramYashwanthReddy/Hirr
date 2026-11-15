package com.hyrrapp.modules.support.technical.reproduction.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.reproduction.dto.EvidenceDetailDto;
import com.hyrrapp.modules.support.technical.reproduction.dto.UpdateEvidenceMetadataRequest;
import com.hyrrapp.modules.support.technical.reproduction.dto.UploadEvidenceRequest;

import java.util.List;

public interface DiagnosticEvidenceService {

    EvidenceDetailDto uploadEvidence(UploadEvidenceRequest request, UserPrincipal principal);

    EvidenceDetailDto getEvidenceById(String evidenceId);

    List<EvidenceDetailDto> getEvidenceForCase(String caseId, UserPrincipal principal);

    List<EvidenceDetailDto> getEvidenceForReport(String reportId, UserPrincipal principal);

    EvidenceDetailDto updateEvidenceMetadata(String evidenceId, UpdateEvidenceMetadataRequest request, UserPrincipal principal);

    EvidenceDetailDto reviewEvidence(String evidenceId, String verificationStatus, UserPrincipal principal);

    EvidenceDetailDto restrictEvidence(String evidenceId, UserPrincipal principal);
}
