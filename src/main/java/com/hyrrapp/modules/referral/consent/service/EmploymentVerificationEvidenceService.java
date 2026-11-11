package com.hyrrapp.modules.referral.consent.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.consent.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface EmploymentVerificationEvidenceService {

    VerificationEvidenceDto submitEvidence(SubmitEvidenceRequest request, UserPrincipal principal);

    VerificationEvidenceDto reviewEvidence(Long evidenceId, ReviewEvidenceRequest request, UserPrincipal principal);

    VerificationEvidenceDto getEvidenceById(Long evidenceId, String accessReason, String clientIp, String userAgent, UserPrincipal principal);

    List<VerificationEvidenceDto> getEvidenceForApplication(Long applicationId, UserPrincipal principal);

    Page<VerificationEvidenceDto> listPendingReview(Pageable pageable, UserPrincipal principal);

    List<EvidenceAccessAuditDto> getAuditTrailForEvidence(Long evidenceId, UserPrincipal principal);

    ConsentVerificationComplianceSummaryDto getComplianceSummary(Long applicationId, UserPrincipal principal);
}

