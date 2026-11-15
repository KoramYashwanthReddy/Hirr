package com.hyrrapp.modules.support.security.operations.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.operations.dto.*;

import java.util.List;

public interface SupportComplianceEvidenceService {

    ComplianceEvidenceDto registerEvidence(RegisterEvidenceRequest request, UserPrincipal principal);

    List<ComplianceEvidenceDto> listEvidence(Long companyId, String controlId, String category);

    VerifyEvidenceResultDto verifyEvidenceIntegrity(String evidenceId, UserPrincipal principal);

    ComplianceEvidenceDto reviewEvidence(String evidenceId, ReviewEvidenceRequest request, UserPrincipal principal);

    byte[] exportEvidenceCsv(Long companyId, UserPrincipal principal);
}

