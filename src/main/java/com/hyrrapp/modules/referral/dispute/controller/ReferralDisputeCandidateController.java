package com.hyrrapp.modules.referral.dispute.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dispute.dto.*;
import com.hyrrapp.modules.referral.dispute.service.ReferralDisputeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * Candidate / Referrer Referral Dispute Controller (Module 87).
 * Allows authenticated referrers and candidates to submit disputes, view their active disputes,
 * respond to inquiries, and withdraw disputes.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/referrals/disputes", "/api/referrals/disputes"})
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ReferralDisputeCandidateController {

    private final ReferralDisputeService disputeService;

    @PostMapping
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> submitDispute(
            @Valid @RequestBody CreateReferralDisputeRequest request,
            Authentication authentication
    ) {
        log.info("Candidate/Referrer dispute submission requested for submission #{}", request.getReferralSubmissionId());
        ReferralDisputeDetailDto detail = disputeService.submitDispute(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Referral dispute submitted successfully", detail));
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<Page<ReferralDisputeSummaryDto>>> getMyDisputes(
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        log.debug("Get my referral disputes requested");
        Page<ReferralDisputeSummaryDto> page = disputeService.getMyDisputes(pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("My referral disputes retrieved successfully", page));
    }

    @GetMapping("/{disputeReference}")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> getDisputeDetail(
            @PathVariable String disputeReference,
            Authentication authentication
    ) {
        log.debug("Get dispute detail ref={} requested by user", disputeReference);
        ReferralDisputeDetailDto detail = disputeService.getDisputeDetail(disputeReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute details retrieved successfully", detail));
    }

    @PostMapping("/{disputeReference}/messages")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> provideInformation(
            @PathVariable String disputeReference,
            @Valid @RequestBody ProvideDisputeInformationRequest request,
            Authentication authentication
    ) {
        log.info("User provide information for dispute ref={}", disputeReference);
        ReferralDisputeDetailDto updated = disputeService.provideInformation(disputeReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Information submitted successfully", updated));
    }

    @PostMapping("/{disputeReference}/withdraw")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> withdrawDispute(
            @PathVariable String disputeReference,
            @Valid @RequestBody(required = false) WithdrawDisputeRequest request,
            Authentication authentication
    ) {
        log.info("User withdraw dispute ref={}", disputeReference);
        ReferralDisputeDetailDto updated = disputeService.withdrawDispute(disputeReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute withdrawn successfully", updated));
    }
}

