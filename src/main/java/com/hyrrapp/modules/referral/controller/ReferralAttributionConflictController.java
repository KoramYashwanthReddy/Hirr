package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ConflictClassification;
import com.hyrrapp.modules.referral.model.ConflictStatus;
import com.hyrrapp.modules.referral.service.ReferralAttributionConflictService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
public class ReferralAttributionConflictController {

    private final ReferralAttributionConflictService conflictService;

    /**
     * Lists attribution conflicts for an authorized company tenant.
     */
    @GetMapping({"/api/v1/referrals/attribution-conflicts", "/api/referrals/attribution-conflicts"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<AttributionConflictDto>>> getCompanyConflicts(
            @RequestParam Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) ConflictStatus status,
            @RequestParam(required = false) ConflictClassification classification,
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication) {

        log.info("REST: Fetching attribution conflicts for company #{}", companyId);
        Page<AttributionConflictDto> page = conflictService.getCompanyConflicts(
                authentication, companyId, campaignId, jobId, status, classification, pageable);

        return ResponseEntity.ok(ApiResponse.success("Attribution conflicts retrieved successfully", page));
    }

    /**
     * Retrieves details for a specific attribution conflict.
     */
    @GetMapping({"/api/v1/referrals/attribution-conflicts/{conflictId}", "/api/referrals/attribution-conflicts/{conflictId}"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AttributionConflictDto>> getConflictById(
            @PathVariable Long conflictId,
            @RequestParam Long companyId,
            Authentication authentication) {

        log.info("REST: Fetching attribution conflict #{} for company #{}", conflictId, companyId);
        AttributionConflictDto conflict = conflictService.getConflictById(authentication, companyId, conflictId);

        return ResponseEntity.ok(ApiResponse.success("Attribution conflict retrieved successfully", conflict));
    }

    /**
     * Resolves an attribution conflict according to explicit business rules or manual arbitration.
     */
    @PostMapping({"/api/v1/referrals/attribution-conflicts/{conflictId}/resolve", "/api/referrals/attribution-conflicts/{conflictId}/resolve"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AttributionConflictResolutionResultDto>> resolveConflict(
            @PathVariable Long conflictId,
            @RequestParam Long companyId,
            @Valid @RequestBody ResolveAttributionConflictRequest request,
            Authentication authentication) {

        log.info("REST: Resolving attribution conflict #{} for company #{} with decision {}",
                conflictId, companyId, request.getDecision());

        AttributionConflictResolutionResultDto result = conflictService.resolveConflict(
                authentication, companyId, conflictId, request);

        return ResponseEntity.ok(ApiResponse.success(result.getMessage(), result));
    }

    /**
     * Authorized administrative correction of an established attribution.
     */
    @PostMapping({"/api/v1/referrals/attributions/{id}/correct", "/api/referrals/attributions/{id}/correct"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralAttributionDto>> correctAttribution(
            @PathVariable Long id,
            @RequestParam Long companyId,
            @Valid @RequestBody AttributionCorrectionRequest request,
            Authentication authentication) {

        log.info("REST: Correcting attribution #{} for company #{} to new referrer #{}",
                id, companyId, request.getNewReferrerUserId());

        ReferralAttributionDto attribution = conflictService.correctAttribution(
                authentication, companyId, id, request);

        return ResponseEntity.ok(ApiResponse.success("Attribution corrected successfully", attribution));
    }

    /**
     * Retrieves multi-click and referral interaction telemetry history.
     */
    @GetMapping({"/api/v1/referrals/attribution-interactions", "/api/referrals/attribution-interactions"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<ReferralInteractionDto>>> getCompanyInteractions(
            @RequestParam Long companyId,
            @RequestParam(required = false) Long attributionId,
            @RequestParam(required = false) Long candidateUserId,
            @RequestParam(required = false) Long tokenId,
            @PageableDefault(size = 50) Pageable pageable,
            Authentication authentication) {

        log.info("REST: Fetching referral interactions for company #{}", companyId);
        Page<ReferralInteractionDto> page = conflictService.getCompanyInteractions(
                authentication, companyId, attributionId, candidateUserId, tokenId, pageable);

        return ResponseEntity.ok(ApiResponse.success("Referral interactions retrieved successfully", page));
    }
}

