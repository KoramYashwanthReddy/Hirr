package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.notification.dto.NotificationPolicyRequest;
import com.hyrrapp.notification.dto.NotificationPolicyResponse;
import com.hyrrapp.notification.dto.NotificationPolicyVersionResponse;
import com.hyrrapp.notification.dto.PolicyDecisionResponse;
import com.hyrrapp.notification.dto.PolicyEvaluationRequest;
import com.hyrrapp.notification.entity.PolicyLifecycleStatus;
import com.hyrrapp.notification.entity.PolicyScopeType;
import com.hyrrapp.notification.security.NotificationPrincipal;
import com.hyrrapp.notification.service.NotificationPolicyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Module 17: Administrative Notification Policy Management, Validation, Dry-Run Preview & Rollback API.
 *
 * Global policies require SUPERADMIN / SUPER_ADMIN / ADMIN privileges.
 * Tenant-scoped policies may also be managed by an authenticated COMPANY_ADMIN strictly for their own tenantId.
 */
@Slf4j
@RestController
@RequestMapping({"/api/admin/notification-policies", "/api/v1/admin/notification-policies"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')")
public class NotificationPolicyAdminController {

    private final NotificationPolicyService policyService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<NotificationPolicyResponse>>> listPolicies(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) PolicyLifecycleStatus status,
            @RequestParam(required = false) PolicyScopeType scopeType,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication
    ) {
        ActorContext actor = resolveActor(authentication);
        Long effectiveTenantFilter = tenantId;
        if (actor.isCompanyAdminOnly()) {
            if (tenantId != null && !Objects.equals(tenantId, actor.companyId())) {
                throw new AccessDeniedException("COMPANY_ADMIN cannot list policies belonging to another tenant");
            }
            effectiveTenantFilter = actor.companyId();
        }

        PageResponse<NotificationPolicyResponse> result = policyService.listPolicies(
                search, status, scopeType, effectiveTenantFilter, page, size);
        return ResponseEntity.ok(ApiResponse.success("Notification policies retrieved successfully", result));
    }

    @GetMapping("/{policyKey}")
    public ResponseEntity<ApiResponse<NotificationPolicyResponse>> getPolicy(
            @PathVariable String policyKey,
            Authentication authentication
    ) {
        ActorContext actor = resolveActor(authentication);
        NotificationPolicyResponse policy = policyService.getPolicyByKey(policyKey);
        if (actor.isCompanyAdminOnly() && policy.getTenantId() != null
                && !Objects.equals(policy.getTenantId(), actor.companyId())) {
            throw new AccessDeniedException("COMPANY_ADMIN cannot view another tenant's notification policy");
        }
        return ResponseEntity.ok(ApiResponse.success("Notification policy retrieved successfully", policy));
    }

    @GetMapping("/{policyKey}/history")
    public ResponseEntity<ApiResponse<List<NotificationPolicyVersionResponse>>> getPolicyHistory(
            @PathVariable String policyKey,
            Authentication authentication
    ) {
        ActorContext actor = resolveActor(authentication);
        NotificationPolicyResponse policy = policyService.getPolicyByKey(policyKey);
        if (actor.isCompanyAdminOnly() && policy.getTenantId() != null
                && !Objects.equals(policy.getTenantId(), actor.companyId())) {
            throw new AccessDeniedException("COMPANY_ADMIN cannot view another tenant's policy history");
        }
        List<NotificationPolicyVersionResponse> history = policyService.getPolicyHistory(policyKey);
        return ResponseEntity.ok(ApiResponse.success("Notification policy version history retrieved successfully", history));
    }

    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<Map<String, Object>>> validatePolicy(
            @Valid @RequestBody NotificationPolicyRequest request,
            Authentication authentication
    ) {
        ActorContext actor = resolveActor(authentication);
        if (actor.isCompanyAdminOnly()) {
            if (request.getScopeType() != PolicyScopeType.TENANT_SCOPED
                    || !Objects.equals(request.getTenantId(), actor.companyId())) {
                throw new AccessDeniedException("COMPANY_ADMIN may only validate TENANT_SCOPED policies for their own tenant");
            }
        }
        Map<String, Object> validation = policyService.validatePolicyRequest(request);
        return ResponseEntity.ok(ApiResponse.success("Notification policy configuration is valid", validation));
    }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<PolicyDecisionResponse>> previewPolicy(
            @Valid @RequestBody PolicyEvaluationRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        ActorContext actor = resolveActor(authentication);
        if (actor.isCompanyAdminOnly()) {
            if (request.getTenantId() != null && !Objects.equals(request.getTenantId(), actor.companyId())) {
                throw new AccessDeniedException("COMPANY_ADMIN may only preview policy evaluations for their own tenant");
            }
            request.setCallerTenantId(actor.companyId());
            request.setTenantId(actor.companyId());
        }
        if (request.getCorrelationId() == null && servletRequest != null) {
            request.setCorrelationId(servletRequest.getHeader("X-Correlation-Id"));
        }
        PolicyDecisionResponse decision = policyService.preview(request);
        return ResponseEntity.ok(ApiResponse.success("Dry-run policy preview evaluated with zero side effects", decision));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<NotificationPolicyResponse>> createDraftPolicy(
            @Valid @RequestBody NotificationPolicyRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        ActorContext actor = resolveActor(authentication);
        String correlationId = servletRequest != null ? servletRequest.getHeader("X-Correlation-Id") : null;
        NotificationPolicyResponse created = policyService.createDraftPolicy(
                request, actor.actorId(), actor.role(), actor.companyId(), correlationId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Notification policy draft created successfully", created));
    }

    @PutMapping("/{policyKey}")
    public ResponseEntity<ApiResponse<NotificationPolicyResponse>> updatePolicy(
            @PathVariable String policyKey,
            @Valid @RequestBody NotificationPolicyRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        ActorContext actor = resolveActor(authentication);
        String correlationId = servletRequest != null ? servletRequest.getHeader("X-Correlation-Id") : null;
        NotificationPolicyResponse updated = policyService.updatePolicyDraft(
                policyKey, request, actor.actorId(), actor.role(), actor.companyId(), correlationId);
        return ResponseEntity.ok(ApiResponse.success("Notification policy updated with new version snapshot", updated));
    }

    @PostMapping("/{policyKey}/activate")
    public ResponseEntity<ApiResponse<NotificationPolicyResponse>> activatePolicy(
            @PathVariable String policyKey,
            @RequestParam(required = false) Long expectedLockVersion,
            @RequestParam(required = false) String reason,
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        ActorContext actor = resolveActor(authentication);
        String correlationId = servletRequest != null ? servletRequest.getHeader("X-Correlation-Id") : null;
        NotificationPolicyResponse activated = policyService.activatePolicy(
                policyKey, expectedLockVersion, reason, actor.actorId(), actor.role(), actor.companyId(), correlationId);
        return ResponseEntity.ok(ApiResponse.success("Notification policy activated atomically", activated));
    }

    @PostMapping("/{policyKey}/deactivate")
    public ResponseEntity<ApiResponse<NotificationPolicyResponse>> deactivatePolicy(
            @PathVariable String policyKey,
            @RequestParam(required = false) String reason,
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        ActorContext actor = resolveActor(authentication);
        String correlationId = servletRequest != null ? servletRequest.getHeader("X-Correlation-Id") : null;
        NotificationPolicyResponse deactivated = policyService.deactivatePolicy(
                policyKey, reason, actor.actorId(), actor.role(), actor.companyId(), correlationId);
        return ResponseEntity.ok(ApiResponse.success("Notification policy deactivated", deactivated));
    }

    @PostMapping("/{policyKey}/rollback/{targetVersion}")
    public ResponseEntity<ApiResponse<NotificationPolicyResponse>> rollbackPolicy(
            @PathVariable String policyKey,
            @PathVariable int targetVersion,
            @RequestParam(required = false) String reason,
            Authentication authentication,
            HttpServletRequest servletRequest
    ) {
        ActorContext actor = resolveActor(authentication);
        String correlationId = servletRequest != null ? servletRequest.getHeader("X-Correlation-Id") : null;
        NotificationPolicyResponse rolledBack = policyService.rollbackPolicy(
                policyKey, targetVersion, reason, actor.actorId(), actor.role(), actor.companyId(), correlationId);
        return ResponseEntity.ok(ApiResponse.success("Notification policy rolled back to version v" + targetVersion, rolledBack));
    }

    private record ActorContext(String actorId, String role, Long companyId) {
        boolean isCompanyAdminOnly() {
            String r = role != null ? role.toUpperCase(Locale.ROOT) : "";
            return r.contains("COMPANY_ADMIN")
                    && !r.contains("SUPERADMIN")
                    && !r.contains("SUPER_ADMIN")
                    && !r.contains("INTERNAL_SERVICE");
        }
    }

    private ActorContext resolveActor(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof NotificationPrincipal principal) {
            return new ActorContext(
                    principal.getId() != null ? String.valueOf(principal.getId()) : principal.getUsername(),
                    principal.getRole(),
                    principal.getCompanyId()
            );
        }
        if (authentication != null) {
            return new ActorContext(authentication.getName(), authentication.getAuthorities().toString(), null);
        }
        return new ActorContext("ANONYMOUS", "NONE", null);
    }
}

