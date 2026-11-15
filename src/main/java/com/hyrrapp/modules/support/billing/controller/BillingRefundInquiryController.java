package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.CreateRefundInquiryRequest;
import com.hyrrapp.modules.support.billing.dto.RefundInquiryResponse;
import com.hyrrapp.modules.support.billing.dto.ReviewRefundInquiryRequest;
import com.hyrrapp.modules.support.billing.service.BillingRefundInquiryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/billing")
@RequiredArgsConstructor
public class BillingRefundInquiryController {

    private final BillingRefundInquiryService refundInquiryService;

    @PostMapping("/cases/{caseId}/refund-inquiries")
    @PreAuthorize("@supportSecurity.canManageRefundInquiries()")
    public ResponseEntity<RefundInquiryResponse> createRefundInquiry(
            @PathVariable Long caseId,
            @Valid @RequestBody CreateRefundInquiryRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        RefundInquiryResponse response = refundInquiryService.createRefundInquiry(caseId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/cases/{caseId}/refund-inquiries")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<List<RefundInquiryResponse>> getRefundInquiriesByCase(
            @PathVariable Long caseId) {
        return ResponseEntity.ok(refundInquiryService.getRefundInquiriesByCase(caseId));
    }

    @GetMapping("/refund-inquiries/{id}")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<RefundInquiryResponse> getRefundInquiryById(
            @PathVariable Long id) {
        return ResponseEntity.ok(refundInquiryService.getRefundInquiryById(id));
    }

    @PostMapping("/refund-inquiries/{id}/review")
    @PreAuthorize("@supportSecurity.canManageRefundInquiries()")
    public ResponseEntity<RefundInquiryResponse> reviewRefundInquiry(
            @PathVariable Long id,
            @Valid @RequestBody ReviewRefundInquiryRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(refundInquiryService.reviewRefundInquiry(id, request, principal));
    }
}
