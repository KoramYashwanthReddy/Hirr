package com.hyrrapp.modules.velocity.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.anomaly.util.TrustedNetworkResolver;
import com.hyrrapp.modules.referral.security.ReferralEvaluationAccessPolicy;
import com.hyrrapp.modules.velocity.dto.*;
import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.service.ReferralVelocityService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
public class ReferralVelocityController {

    private static final java.util.Set<String> ALLOWED_SORTS = java.util.Set.of("id", "createdAt", "updatedAt", "policyCode");

    private final ReferralVelocityService velocityService;
    private final TrustedNetworkResolver networkResolver;

    private Long scopedCompany(Long requestedCompanyId, Authentication authentication) {
        UserPrincipal principal = ReferralEvaluationAccessPolicy.requirePrincipal(authentication);
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            return requestedCompanyId;
        }
        TenantContextDescriptor context = TenantContextHolder.getContext();
        if (context == null || context.getTenantId() == null || !principal.getId().equals(context.getUserId())
                || (requestedCompanyId != null && !requestedCompanyId.equals(context.getTenantId()))) {
            throw new AccessDeniedException("A verified company context is required for referral velocity administration");
        }
        return context.getTenantId();
    }

    private Pageable boundedPage(int page, int size, String sort, java.util.Set<String> allowedSorts) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("Page must be non-negative and size must be between 1 and 100");
        }
        String[] parts = sort.split(",", -1);
        if (parts.length > 2 || !allowedSorts.contains(parts[0])
                || (parts.length == 2 && !parts[1].equalsIgnoreCase("asc") && !parts[1].equalsIgnoreCase("desc"))) {
            throw new BadRequestException("Unsupported referral velocity sort");
        }
        Sort.Direction direction = parts.length == 2 && parts[1].equalsIgnoreCase("asc")
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort ordering = Sort.by(direction, parts[0]);
        if (!parts[0].equals("id")) ordering = ordering.and(Sort.by(direction, "id"));
        return PageRequest.of(page, size, ordering);
    }

    // =========================================================================
    // 1. VELOCITY CHECK ENDPOINT (APPLICATION / INTERNAL / CLIENT)
    // =========================================================================

    @PostMapping({"/api/v1/referrals/velocity/check", "/api/referrals/velocity/check"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<VelocityDecisionDto>> checkVelocity(
            @Valid @RequestBody VelocityCheckRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest
    ) {
        UserPrincipal principal = ReferralEvaluationAccessPolicy.requirePrincipal(authentication);
        request.setActorId(ReferralEvaluationAccessPolicy.requireOwnSubject(request.getActorId(), principal));
        request.setCompanyId(ReferralEvaluationAccessPolicy.verifiedCompany(request.getCompanyId(), principal));
        if (request.getResourceId() != null && !request.getResourceId().isBlank()) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Client-selected resources are not supported by this evaluation endpoint");
        }
        request.setResourceId(null);
        request.setClientIp(networkResolver.resolveClientIp(httpRequest));

        log.info("Evaluating referral velocity for activity={}", request.getActivityType());
        VelocityDecisionDto decision = velocityService.checkSelfVelocity(request);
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
            @RequestParam(defaultValue = "id,desc") String sort,
            Authentication authentication
    ) {
        Pageable pageable = boundedPage(page, size, sort, ALLOWED_SORTS);

        Page<ReferralVelocityPolicyDto> result = velocityService.getPolicies(scopedCompany(companyId, authentication), activityType, pageable);
        return ResponseEntity.ok(ApiResponse.success("Policies retrieved successfully", PageResponse.of(result)));
    }

    @GetMapping({"/api/v1/admin/referral-velocity/policies/{policyId}", "/api/admin/referral-velocity/policies/{policyId}"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralVelocityPolicyDto>> getPolicyById(
            @PathVariable Long policyId,
            Authentication authentication
    ) {
        ReferralVelocityPolicyDto dto = velocityService.getPolicyById(policyId);
        Long scope = scopedCompany(null, authentication);
        if (scope != null && dto.getCompanyId() != null && !scope.equals(dto.getCompanyId())) {
            throw new AccessDeniedException("Referral velocity policy belongs to another company");
        }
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
            @RequestParam(required = false) Long companyId,
            Authentication authentication
    ) {
        ReferralVelocityMetricsDto metrics = velocityService.getMetrics(scopedCompany(companyId, authentication));
        return ResponseEntity.ok(ApiResponse.success("Velocity metrics retrieved successfully", metrics));
    }

    @GetMapping({"/api/v1/admin/referral-velocity/events", "/api/admin/referral-velocity/events"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<ReferralVelocityEventDto>>> getEvents(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) VelocityActivityType activityType,
            @RequestParam(required = false) VelocityEnforcementAction action,
            @RequestParam(required = false) String actorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id,desc") String sort,
            Authentication authentication
    ) {
        Pageable pageable = boundedPage(page, size, sort, java.util.Set.of("id", "createdAt", "actorId", "activityType"));

        Page<ReferralVelocityEventDto> events = velocityService.getEvents(scopedCompany(companyId, authentication), activityType, action, actorId, pageable);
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
            @RequestParam(defaultValue = "id,desc") String sort,
            Authentication authentication
    ) {
        Pageable pageable = boundedPage(page, size, sort, java.util.Set.of("id", "createdAt", "blockedAt", "blockedUntil"));

        Page<ReferralVelocityEnforcementDto> result = velocityService.getEnforcements(scopedCompany(companyId, authentication), active, activityType, actorId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Enforcements retrieved successfully", PageResponse.of(result)));
    }

    @PostMapping({"/api/v1/admin/referral-velocity/enforcements/{id}/release", "/api/admin/referral-velocity/enforcements/{id}/release"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralVelocityEnforcementDto>> releaseEnforcement(
            @PathVariable Long id,
            @Valid @RequestBody ReleaseEnforcementRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = ReferralEvaluationAccessPolicy.requirePrincipal(authentication);
        String releasedBy = principal.getUsername();

        log.info("Releasing velocity enforcement id={} by actor={}", id, releasedBy);
        ReferralVelocityEnforcementDto released = velocityService.releaseEnforcement(id, releasedBy, request);
        return ResponseEntity.ok(ApiResponse.success("Enforcement block released successfully", released));
    }
}

