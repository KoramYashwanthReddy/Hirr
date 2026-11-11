package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLifecycleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for Hirr Credits lifecycle management: pending credit tracking,
 * retention maturation, policy expiration, and diagnostic audit summaries (Module 63).
 */
@RestController
@RequestMapping("/api/v1/referral-credits/lifecycle")
@RequiredArgsConstructor
public class HirrCreditLifecycleController {

    private final HirrCreditLifecycleService lifecycleService;

    @PostMapping("/mature-sweep")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditMaturationSweepResultDto>> executeMaturationSweep(
            @Valid @RequestBody(required = false) CreditLifecycleSweepRequest request,
            Authentication authentication
    ) {
        CreditMaturationSweepResultDto result = lifecycleService.executeMaturationSweep(
                request != null ? request : CreditLifecycleSweepRequest.builder().build(),
                authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Credit maturation sweep executed successfully", result));
    }

    @PostMapping("/expire-sweep")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditExpirationSweepResultDto>> executeExpirationSweep(
            @Valid @RequestBody(required = false) CreditLifecycleSweepRequest request,
            Authentication authentication
    ) {
        CreditExpirationSweepResultDto result = lifecycleService.executeExpirationSweep(
                request != null ? request : CreditLifecycleSweepRequest.builder().build(),
                authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Credit expiration sweep executed successfully", result));
    }

    @PostMapping("/awards/{creditAwardReference}/mature")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditAwardLifecycleDetailDto>> matureSingleAward(
            @PathVariable String creditAwardReference,
            @Valid @RequestBody CreditMaturationRequest request,
            Authentication authentication
    ) {
        CreditAwardLifecycleDetailDto result = lifecycleService.matureSingleAward(
                creditAwardReference, request, authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Credit award matured successfully to AVAILABLE", result));
    }

    @PostMapping("/awards/{creditAwardReference}/expire")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditAwardLifecycleDetailDto>> expireSingleAward(
            @PathVariable String creditAwardReference,
            @Valid @RequestBody CreditExpirationRequest request,
            Authentication authentication
    ) {
        CreditAwardLifecycleDetailDto result = lifecycleService.expireSingleAward(
                creditAwardReference, request, authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Credit award expired successfully", result));
    }

    @GetMapping("/pending")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CreditAwardLifecycleDetailDto>>> getPendingAwards(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long referrerUserId,
            @PageableDefault(size = 20, sort = "retentionEndsAt", direction = Sort.Direction.ASC) Pageable pageable,
            Authentication authentication
    ) {
        Page<CreditAwardLifecycleDetailDto> page = lifecycleService.getPendingAwards(
                companyId, referrerUserId, pageable, authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Pending credit awards retrieved", page));
    }

    @GetMapping("/expired")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CreditAwardLifecycleDetailDto>>> getExpiredAwards(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long referrerUserId,
            @PageableDefault(size = 20, sort = "expirationAt", direction = Sort.Direction.ASC) Pageable pageable,
            Authentication authentication
    ) {
        Page<CreditAwardLifecycleDetailDto> page = lifecycleService.getExpiredAwards(
                companyId, referrerUserId, pageable, authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Expired credit awards retrieved", page));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditLifecycleAuditSummaryDto>> getLifecycleAuditSummary(
            @RequestParam(required = false) Long companyId,
            Authentication authentication
    ) {
        CreditLifecycleAuditSummaryDto summary = lifecycleService.getLifecycleAuditSummary(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit lifecycle audit summary retrieved", summary));
    }

    @PostMapping("/awards/{creditAwardReference}/reconcile")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditAwardLifecycleDetailDto>> reconcileLifecycle(
            @PathVariable String creditAwardReference,
            Authentication authentication
    ) {
        CreditAwardLifecycleDetailDto result = lifecycleService.reconcileInconsistentLifecycle(
                creditAwardReference, authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Credit award lifecycle reconciled", result));
    }
}

