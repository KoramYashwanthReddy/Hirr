package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface BillingResolutionVerificationService {

    CaseResolutionResponse submitResolution(Long caseId, SubmitCaseResolutionRequest request, UserPrincipal principal);

    CaseResolutionResponse verifyResolution(Long caseId, Long verificationId, UserPrincipal principal);

    CaseResolutionResponse requestReverification(Long caseId, Long verificationId, RequestReverificationRequest request, UserPrincipal principal);

    BillingCaseResponse reopenCaseAfterFailedVerification(Long caseId, ReopenBillingCaseRequest request, UserPrincipal principal);

    CaseResolutionResponse getVerificationByCaseId(Long caseId);

    CaseResolutionResponse getVerificationById(Long verificationId);

    Page<CaseResolutionResponse> searchVerifications(String caseCategory, String verificationStatus, String query, Pageable pageable);
}
