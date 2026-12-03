package com.hyrrapp.modules.referral.privacy.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.referral.privacy.dto.*;
import com.hyrrapp.modules.referral.privacy.service.ReferralPrivacyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * SuperAdmin Data Retention, Legal Holds & Compliance Governance Controller (Module 95).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/superadmin/referrals/privacy")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_SYSTEM_MANAGE')")
public class SuperAdminReferralPrivacyController {

    private final ReferralPrivacyService privacyService;
    private final UserRepository userRepository;

    @GetMapping("/policies")
    public ResponseEntity<ApiResponse<List<ReferralRetentionPolicyDto>>> getRetentionPolicies() {
        List<ReferralRetentionPolicyDto> policies = privacyService.getRetentionPolicies();
        return ResponseEntity.ok(ApiResponse.success("Retention policies retrieved successfully", policies));
    }

    @PutMapping("/policies/{id}")
    public ResponseEntity<ApiResponse<ReferralRetentionPolicyDto>> updateRetentionPolicy(
            @PathVariable Long id,
            @Valid @RequestBody UpdateReferralRetentionPolicyRequest request
    ) {
        ReferralRetentionPolicyDto updated = privacyService.updateRetentionPolicy(id, request);
        return ResponseEntity.ok(ApiResponse.success("Retention policy updated successfully", updated));
    }

    @PostMapping("/retention/execute")
    public ResponseEntity<ApiResponse<RetentionSweepResultDto>> executeRetentionSweep(
            @Valid @RequestBody(required = false) ExecuteRetentionSweepRequest request,
            Authentication authentication
    ) {
        boolean dryRun = request != null && request.isDryRun();
        int batchSize = request != null ? request.getBatchSize() : 100;
        String initiator = authentication != null ? authentication.getName() : "SUPER_ADMIN";

        log.info("SuperAdmin triggering retention sweep: dryRun={}, batchSize={}, initiator={}",
                dryRun, batchSize, initiator);
        RetentionSweepResultDto result = privacyService.executeRetentionSweep(dryRun, batchSize, initiator);
        return ResponseEntity.ok(ApiResponse.success("Retention sweep completed", result));
    }

    @GetMapping("/requests")
    public ResponseEntity<ApiResponse<PageResponse<ReferralPrivacyRequestDto>>> getAllPrivacyRequests(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, 100);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<ReferralPrivacyRequestDto> requests = privacyService.getAllPrivacyRequests(pageable);
        return ResponseEntity.ok(ApiResponse.success("All privacy requests retrieved", PageResponse.of(requests)));
    }

    @PostMapping("/requests/{id}/execute")
    public ResponseEntity<ApiResponse<ReferralPrivacyRequestDto>> executePrivacyRequest(
            @PathVariable Long id,
            Authentication authentication
    ) {
        log.info("SuperAdmin executing privacy request ID={}", id);
        ReferralPrivacyRequestDto result = privacyService.executePrivacyRequest(id, authentication);
        return ResponseEntity.ok(ApiResponse.success("Privacy request executed successfully", result));
    }

    @PostMapping("/legal-holds")
    public ResponseEntity<ApiResponse<ReferralLegalHoldDto>> applyLegalHold(
            @Valid @RequestBody ApplyLegalHoldRequest request,
            Authentication authentication
    ) {
        User admin = resolveAdmin(authentication);
        ReferralLegalHoldDto result = privacyService.applyLegalHold(request, admin.getId(), admin.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Legal hold placed successfully", result));
    }

    @PostMapping("/legal-holds/{id}/release")
    public ResponseEntity<ApiResponse<ReferralLegalHoldDto>> releaseLegalHold(
            @PathVariable Long id,
            @Valid @RequestBody ReleaseLegalHoldRequest request,
            Authentication authentication
    ) {
        User admin = resolveAdmin(authentication);
        ReferralLegalHoldDto result = privacyService.releaseLegalHold(id, request, admin.getId());
        return ResponseEntity.ok(ApiResponse.success("Legal hold released successfully", result));
    }

    @GetMapping("/classification-catalog")
    public ResponseEntity<ApiResponse<List<ReferralDataClassificationDto>>> getClassificationCatalog() {
        List<ReferralDataClassificationDto> catalog = privacyService.getClassificationCatalog();
        return ResponseEntity.ok(ApiResponse.success("Authoritative data classification inventory retrieved", catalog));
    }

    private User resolveAdmin(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return User.builder().id(0L).email("superadmin@hyrrapp.internal").build();
        }
        return userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .orElse(User.builder().id(0L).email(authentication.getName()).build());
    }
}

