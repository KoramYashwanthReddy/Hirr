package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SupportRefundRequestService {
    RefundRequestResponse createRefundRequest(CreateSupportRefundRequest request, UserPrincipal principal);
    RefundRequestResponse getRefundRequestById(Long id, UserPrincipal principal);
    RefundRequestResponse getRefundRequestByReference(String reference, UserPrincipal principal);
    Page<RefundRequestResponse> searchRefundRequests(String status, String category, Long customerId, Long transactionId, String query, Pageable pageable, UserPrincipal principal);
    RefundEligibilityAssessmentDto assessEligibility(Long transactionId, UserPrincipal principal);
    RefundRequestResponse cancelRefundRequest(Long id, CancelRefundRequestDto cancelDto, UserPrincipal principal);
    RefundDisputeStatsResponse getStats(UserPrincipal principal);
}
