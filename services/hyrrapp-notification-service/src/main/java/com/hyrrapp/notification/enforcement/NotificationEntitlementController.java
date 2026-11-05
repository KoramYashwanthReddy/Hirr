package com.hyrrapp.notification.enforcement;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.catalog.NotificationFeatureId;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Module 28: Notification Entitlement, Quota & Rate Limit REST API.
 * Provides endpoints for inspecting quota consumption and pre-evaluating entitlements.
 */
@Slf4j
@RestController
@RequestMapping({"/api/notification-entitlements", "/api/v1/notification-entitlements"})
@RequiredArgsConstructor
public class NotificationEntitlementController {

    private final NotificationEntitlementEnforcer enforcer;
    private final NotificationUsageAccountingService usageAccountingService;
    private final NotificationRateLimiter rateLimiter;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EvaluateEntitlementRequest {
        @NotBlank(message = "Feature ID is required")
        private String featureId;
        private Long tenantId;
        private Long userId;
        private String idempotencyKey;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EntitlementDecisionResponseDto {
        private boolean allowed;
        private String featureId;
        private String featureKey;
        private Long companyId;
        private Long userId;
        private String reasonCode;
        private String message;
        private String activePlan;
        private String reservationId;
        private boolean cached;
        private boolean degraded;

        public static EntitlementDecisionResponseDto fromDecision(NotificationEntitlementDecision d) {
            return EntitlementDecisionResponseDto.builder()
                    .allowed(d.isAllowed())
                    .featureId(d.getFeatureId() != null ? d.getFeatureId().name() : null)
                    .featureKey(d.getFeatureKey())
                    .companyId(d.getCompanyId())
                    .userId(d.getUserId())
                    .reasonCode(d.getReasonCode() != null ? d.getReasonCode().name() : null)
                    .message(d.getMessage())
                    .activePlan(d.getActivePlan())
                    .reservationId(d.getReservationId())
                    .cached(d.isCached())
                    .degraded(d.isDegraded())
                    .build();
        }
    }

    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<EntitlementDecisionResponseDto>> evaluateEntitlement(
            @RequestBody EvaluateEntitlementRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader
    ) {
        NotificationFeatureId featureId;
        try {
            featureId = NotificationFeatureId.valueOf(request.getFeatureId().trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Invalid feature ID: " + request.getFeatureId()));
        }

        Long tenantId = request.getTenantId() != null ? request.getTenantId() : InternalTenantContext.getCompanyId();
        String idempotencyKey = request.getIdempotencyKey() != null ? request.getIdempotencyKey() : idempotencyKeyHeader;

        NotificationEntitlementDecision decision = enforcer.enforce(
                featureId, tenantId, request.getUserId(), idempotencyKey);

        if (!decision.isAllowed()) {
            EntitlementDecisionResponseDto data = EntitlementDecisionResponseDto.fromDecision(decision);
            ApiResponse<EntitlementDecisionResponseDto> errorResponse = ApiResponse.<EntitlementDecisionResponseDto>builder()
                    .success(false)
                    .code(decision.getReasonCode() != null ? decision.getReasonCode().name() : "DENIED")
                    .message(decision.getMessage())
                    .data(data)
                    .build();

            if (decision.getReasonCode() == EntitlementReasonCode.RATE_LIMIT_EXCEEDED) {
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .header("Retry-After", "60")
                        .body(errorResponse);
            } else if (decision.getReasonCode() == EntitlementReasonCode.FEATURE_NOT_ENTITLED ||
                    decision.getReasonCode() == EntitlementReasonCode.SUBSCRIPTION_INACTIVE ||
                    decision.getReasonCode() == EntitlementReasonCode.USAGE_LIMIT_REACHED) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(errorResponse);
            }
        }

        return ResponseEntity.ok(ApiResponse.success(
                "Entitlement evaluation completed", EntitlementDecisionResponseDto.fromDecision(decision)));
    }

    @GetMapping("/usage/{featureKey}")
    public ResponseEntity<ApiResponse<UsageStatusDto>> getUsageStatus(
            @PathVariable String featureKey,
            @RequestParam(required = false) Long tenantId
    ) {
        Long effectiveTenantId = tenantId != null ? tenantId : InternalTenantContext.getCompanyId();
        if (effectiveTenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant ID is required to inspect usage quota"));
        }

        UsageStatusDto status = usageAccountingService.getUsageStatus(effectiveTenantId, featureKey);
        return ResponseEntity.ok(ApiResponse.success("Usage quota status retrieved successfully", status));
    }

    @GetMapping("/rate-limit-status")
    public ResponseEntity<ApiResponse<NotificationRateLimitResult>> getRateLimitStatus(
            @RequestParam String tier,
            @RequestParam(required = false) Long tenantId
    ) {
        Long effectiveTenantId = tenantId != null ? tenantId : InternalTenantContext.getCompanyId();
        NotificationRateLimitResult result = rateLimiter.evaluateTenantRateLimit(effectiveTenantId, "status_check", tier);
        return ResponseEntity.ok(ApiResponse.success("Rate limit status retrieved successfully", result));
    }
}
