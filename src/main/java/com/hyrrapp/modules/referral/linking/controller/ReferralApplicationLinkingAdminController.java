package com.hyrrapp.modules.referral.linking.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.linking.dto.LinkageConflictDto;
import com.hyrrapp.modules.referral.linking.dto.LinkageHistoryDto;
import com.hyrrapp.modules.referral.linking.dto.ReferralApplicationLinkageDto;
import com.hyrrapp.modules.referral.linking.dto.ResolveLinkageConflictRequest;
import com.hyrrapp.modules.referral.linking.service.ReferralApplicationLinkingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/referral-application-linking")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
public class ReferralApplicationLinkingAdminController {

    private final ReferralApplicationLinkingService linkingService;

    /**
     * Retrieves all pending attribution conflicts for a company review queue.
     */
    @GetMapping("/conflicts/company/{companyId}")
    public ResponseEntity<ApiResponse<List<LinkageConflictDto>>> getPendingConflicts(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching pending attribution conflicts for company ID {}",
                principal != null ? principal.getId() : null, companyId);
        List<LinkageConflictDto> conflicts = linkingService.getPendingConflictsForCompany(companyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Pending attribution conflicts retrieved successfully", conflicts));
    }

    /**
     * Resolves an attribution conflict authoritatively with full audit logging.
     */
    @PostMapping("/conflicts/{conflictId}/resolve")
    public ResponseEntity<ApiResponse<ReferralApplicationLinkageDto>> resolveConflict(
            @PathVariable Long conflictId,
            @Valid @RequestBody ResolveLinkageConflictRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} resolving attribution conflict ID {} with decision {}",
                principal != null ? principal.getId() : null, conflictId, request.getResolutionDecision());
        ReferralApplicationLinkageDto result = linkingService.resolveLinkageConflict(conflictId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Attribution conflict resolved successfully", result));
    }

    /**
     * Retrieves chronological audit history and corrections for a linkage record.
     */
    @GetMapping("/history/{linkageId}")
    public ResponseEntity<ApiResponse<List<LinkageHistoryDto>>> getLinkageHistory(
            @PathVariable Long linkageId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching linkage history for linkage ID {}",
                principal != null ? principal.getId() : null, linkageId);
        List<LinkageHistoryDto> history = linkingService.getLinkageHistory(linkageId, principal);
        return ResponseEntity.ok(ApiResponse.success("Linkage history retrieved successfully", history));
    }
}

