package com.hyrrapp.modules.velocity.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.velocity.dto.*;
import com.hyrrapp.modules.velocity.entity.ReferralVelocityEventEntity;
import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.service.ReferralVelocityService;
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

@Slf4j
@RestController
@RequiredArgsConstructor
public class ReferralVelocityController {

    private final ReferralVelocityService velocityService;

    private UserPrincipal extractPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            return p;
        }
        return null;
    }

    // =========================================================================
    // 1. VELOCITY CHECK ENDPOINT (APPLICATION / INTERNAL / CLIENT)
    // =========================================================================

    @PostMapping({"/api/v1/referrals/velocity/check", "/api/referrals/velocity/check"})
    public ResponseEntity<ApiResponse<VelocityDecisionDto>> checkVelocity(
            @Valid @RequestBody VelocityCheckRequest request,
            Authentication authentication
    ) {
        if (request.getActorId() == null || request.getActorId().isBlank()) {
            UserPrincipal principal = extractPrincipal(authentication);
            if (principal != null) {
                request.setActorId(String.valueOf(principal.getId()));
            }
        }

        log.info("Evaluating referral velocity for activity={}, actor={}", request.getActivityType(), request.getActorId());
        VelocityDecisionDto decision = velocityService.checkVelocity(request);
        return ResponseEntity.ok(ApiResponse.success("Velocity check evaluated successfully", decision));
    }

    // =========================================================================
    // 2. ADMIN POLICY MANAGEMENT ENDPOINTS
    // =========================================================================

    @GetMapping({"/api/v1/admin/referral-velocity/policies", "/api/admin/referral-velocity/policies"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<ReferralVelocityPolicyDto>>> getPolicies(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) VelocityActivityType activityType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id,desc") String sort
    ) {
        String[] sortParts = sort.split(",");
        Sort sortObj = Sort.by(
                sortParts.length > 1 && "asc".equalsIgnoreCase(sortParts[1]) ? Sort.Direction.ASC : Sort.Direction.DESC,
                sortParts[0]
        );
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), sortObj);

        Page<ReferralVelocityPolicyDto> result = velocityService.getPolicies(companyId, activityType, pageable);
        return ResponseEntity.ok(ApiResponse.success("Policies retrieved successfully", PageResponse.of(result)));
    }

    @GetMapping({"/api/v1/admin/referral-velocity/policies/{policyId}", "/api/admin/referral-velocity/policies/{policyId}"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralVelocityPolicyDto>> getPolicyById(
            @PathVariable Long policyId
    ) {
        ReferralVelocityPolicyDto dto = velocityService.getPolicyById(policyId);
        return ResponseEntity.ok(ApiResponse.success("Policy retrieved successfully", dto));
    }

    @PostMapping({"/api/v1/admin/referral-velocity/policies", "/api/admin/referral-velocity/policies"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralVelocityPolicyDto>> createPolicy(
            @Valid @RequestBody CreateVelocityPolicyRequest request
    ) {
        log.info("Creating new referral velocity policy code={}", request.getPolicyCode());
        ReferralVelocityPolicyDto created = velocityService.createPolicy(request);
        return ResponseEntity.ok(ApiResponse.success("Velocity policy created successfully", created));
    }

    @PutMapping({"/api/v1/admin/referral-velocity/policies/{policyId}", "/api/admin/referral-velocity/policies/{policyId}"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralVelocityPolicyDto>> updatePolicy(
            @PathVariable Long policyId,
            @Valid @RequestBody UpdateVelocityPolicyRequest request
    ) {
        log.info("Updating referral velocity policy id={}", policyId);
        ReferralVelocityPolicyDto updated = velocityService.updatePolicy(policyId, request);
        return ResponseEntity.ok(ApiResponse.success("Velocity policy updated successfully", updated));
    }

    @PatchMapping({"/api/v1/admin/referral-velocity/policies/{policyId}/status", "/api/admin/referral-velocity/policies/{policyId}/status"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralVelocityPolicyDto>> togglePolicyStatus(
            @PathVariable Long policyId,
            @RequestParam boolean active
    ) {
        log.info("Toggling velocity policy id={} status to active={}", policyId, active);
        ReferralVelocityPolicyDto updated = velocityService.togglePolicyStatus(policyId, active);
        return ResponseEntity.ok(ApiResponse.success("Velocity policy status updated successfully", updated));
    }

    // =========================================================================
    // 3. ADMIN METRICS & TELEMETRY EVENTS
    // =========================================================================

    @GetMapping({"/api/v1/admin/referral-velocity/metrics", "/api/admin/referral-velocity/metrics"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralVelocityMetricsDto>> getMetrics(
            @RequestParam(required = false) Long companyId
    ) {
        ReferralVelocityMetricsDto metrics = velocityService.getMetrics(companyId);
        return ResponseEntity.ok(ApiResponse.success("Velocity metrics retrieved successfully", metrics));
    }

    @GetMapping({"/api/v1/admin/referral-velocity/events", "/api/admin/referral-velocity/events"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<ReferralVelocityEventEntity>>> getEvents(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) VelocityActivityType activityType,
            @RequestParam(required = false) VelocityEnforcementAction action,
            @RequestParam(required = false) String actorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id,desc") String sort
    ) {
        String[] sortParts = sort.split(",");
        Sort sortObj = Sort.by(
                sortParts.length > 1 && "asc".equalsIgnoreCase(sortParts[1]) ? Sort.Direction.ASC : Sort.Direction.DESC,
                sortParts[0]
        );
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), sortObj);

        Page<ReferralVelocityEventEntity> events = velocityService.getEvents(companyId, activityType, action, actorId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Velocity events retrieved successfully", PageResponse.of(events)));
    }

    // =========================================================================
    // 4. ADMIN ENFORCEMENT & MANUAL UNBLOCK ENDPOINTS
    // =========================================================================

    @GetMapping({"/api/v1/admin/referral-velocity/enforcements", "/api/admin/referral-velocity/enforcements"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<ReferralVelocityEnforcementDto>>> getEnforcements(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) VelocityActivityType activityType,
            @RequestParam(required = false) String actorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id,desc") String sort
    ) {
        String[] sortParts = sort.split(",");
        Sort sortObj = Sort.by(
                sortParts.length > 1 && "asc".equalsIgnoreCase(sortParts[1]) ? Sort.Direction.ASC : Sort.Direction.DESC,
                sortParts[0]
        );
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), sortObj);

        Page<ReferralVelocityEnforcementDto> result = velocityService.getEnforcements(companyId, active, activityType, actorId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Enforcements retrieved successfully", PageResponse.of(result)));
    }

    @PostMapping({"/api/v1/admin/referral-velocity/enforcements/{id}/release", "/api/admin/referral-velocity/enforcements/{id}/release"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralVelocityEnforcementDto>> releaseEnforcement(
            @PathVariable Long id,
            @Valid @RequestBody ReleaseEnforcementRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        String releasedBy = principal != null ? principal.getUsername() : "ADMIN";

        log.info("Releasing velocity enforcement id={} by actor={}", id, releasedBy);
        ReferralVelocityEnforcementDto released = velocityService.releaseEnforcement(id, releasedBy, request);
        return ResponseEntity.ok(ApiResponse.success("Enforcement block released successfully", released));
    }
}

