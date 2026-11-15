package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.CreateRefundInquiryRequest;
import com.hyrrapp.modules.support.billing.dto.RefundInquiryResponse;
import com.hyrrapp.modules.support.billing.dto.ReviewRefundInquiryRequest;

import java.util.List;

public interface BillingRefundInquiryService {

    RefundInquiryResponse createRefundInquiry(Long caseId, CreateRefundInquiryRequest request, UserPrincipal principal);

    RefundInquiryResponse reviewRefundInquiry(Long inquiryId, ReviewRefundInquiryRequest request, UserPrincipal principal);

    List<RefundInquiryResponse> getRefundInquiriesByCase(Long caseId);

    RefundInquiryResponse getRefundInquiryById(Long id);
}

