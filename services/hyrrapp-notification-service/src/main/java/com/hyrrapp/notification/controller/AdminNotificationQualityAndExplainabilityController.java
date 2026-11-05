package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.decision.NotificationDecisionOutcome;
import com.hyrrapp.notification.explainability.AdminDecisionExplanationResponse;
import com.hyrrapp.notification.explainability.NotificationExplainabilityService;
import com.hyrrapp.notification.feedback.FeedbackType;
import com.hyrrapp.notification.feedback.NotificationFeedbackResponse;
import com.hyrrapp.notification.feedback.NotificationFeedbackService;
import com.hyrrapp.notification.quality.NotificationQualityMetricsResponse;
import com.hyrrapp.notification.quality.NotificationQualityMetricsService;
import com.hyrrapp.notification.security.NotificationPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
@RequestMapping({
        "/api/admin",
        "/api/v1/admin"
})
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
public class AdminNotificationQualityAndExplainabilityController {

    private final NotificationExplainabilityService explainabilityService;
    private final NotificationQualityMetricsService qualityMetricsService;
    private final NotificationFeedbackService feedbackService;

    private static final int MAX_PAGE_SIZE = 100;

    private boolean isSuperAdmin(Authentication authentication) {
        if (authentication == null) return false;
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPERADMIN") ||
                               a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                               a.getAuthority().equals("ROLE_INTERNAL_SERVICE"));
    }

    private Pageable createPageable(int page, int size, String sortDirection, String defaultField) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(boundedPage, boundedSize, Sort.by(direction, defaultField));
    }

    @GetMapping("/notification-decisions/audit")
    public ResponseEntity<ApiResponse<PageResponse<AdminDecisionExplanationResponse>>> searchDecisionAudits(
            @RequestParam(required = false) NotificationDecisionOutcome outcome,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "desc") String sortDirection,
            Authentication authentication
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        if (isSuperAdmin(authentication) && tenantId == null) {
            // Super Admin can view all or filter by tenant if header provided
        }

        Pageable pageable = createPageable(page, size, sortDirection, "evaluatedAt");
        PageResponse<AdminDecisionExplanationResponse> response = explainabilityService.searchDecisionAudits(
                tenantId, userId, outcome, eventType, pageable);

        return ResponseEntity.ok(ApiResponse.success("Decision audits retrieved successfully", response));
    }

    @GetMapping("/notification-decisions/{decisionId}")
    public ResponseEntity<ApiResponse<AdminDecisionExplanationResponse>> getDecisionExplanation(
            @PathVariable String decisionId,
            Authentication authentication
    ) {
        Long callerTenantId = InternalTenantContext.getCompanyId();
        boolean superAdmin = isSuperAdmin(authentication);

        AdminDecisionExplanationResponse explanation = explainabilityService.getAdminDecisionExplanation(
                decisionId, callerTenantId, superAdmin);

        return ResponseEntity.ok(ApiResponse.success("Decision explanation retrieved successfully", explanation));
    }

    @GetMapping("/notification-quality/metrics")
    public ResponseEntity<ApiResponse<NotificationQualityMetricsResponse>> getQualityMetrics(
            @RequestParam(defaultValue = "24h") String window,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            Authentication authentication
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        NotificationQualityMetricsResponse metrics = qualityMetricsService.getQualityMetrics(
                window, from, to, tenantId);

        return ResponseEntity.ok(ApiResponse.success("Delivery quality metrics retrieved successfully", metrics));
    }

    @GetMapping("/notification-feedback")
    public ResponseEntity<ApiResponse<PageResponse<NotificationFeedbackResponse>>> getTenantFeedback(
            @RequestParam(required = false) FeedbackType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        Pageable pageable = createPageable(page, size, sortDirection, "createdAt");
        PageResponse<NotificationFeedbackResponse> response = feedbackService.getTenantFeedback(tenantId, type, pageable);

        return ResponseEntity.ok(ApiResponse.success("Notification feedback records retrieved successfully", response));
    }
}

