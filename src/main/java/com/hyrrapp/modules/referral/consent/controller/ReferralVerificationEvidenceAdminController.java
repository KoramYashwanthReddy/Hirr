package com.hyrrapp.modules.referral.consent.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.consent.dto.EvidenceAccessAuditDto;
import com.hyrrapp.modules.referral.consent.dto.VerificationEvidenceDto;
import com.hyrrapp.modules.referral.consent.service.EmploymentVerificationEvidenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Admin and Recruiter operations controller for employment verification evidence management and audit logging.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/referral/evidence")
@RequiredArgsConstructor
public class ReferralVerificationEvidenceAdminController {

    private final EmploymentVerificationEvidenceService evidenceService;

    @GetMapping("/pending-review")
    @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<VerificationEvidenceDto>>> listPendingReview(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<VerificationEvidenceDto> result = evidenceService.listPendingReview(pageable, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{evidenceId}/audit-trail")
    @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<EvidenceAccessAuditDto>>> getAuditTrail(
            @PathVariable Long evidenceId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<EvidenceAccessAuditDto> result = evidenceService.getAuditTrailForEvidence(evidenceId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}

