package com.hyrrapp.notification.decision;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Module 31: REST API Controller for Notification Decision Evaluation & Dry-Run Previews.
 * Provides diagnostic introspection and policy testing endpoints for administrators,
 * integration clients, and explainability monitors (Module 32).
 */
@Slf4j
@RestController
@RequestMapping({"/api/notification-decisions", "/api/v1/notification-decisions"})
@RequiredArgsConstructor
public class NotificationDecisionController {

    private final NotificationDecisionEngine decisionEngine;

    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<NotificationDecisionResult>> evaluateDecision(
            @Valid @RequestBody NotificationDecisionRequest request
    ) {
        // Enforce tenant boundary
        Long activeTenant = InternalTenantContext.getCompanyId();
        if (activeTenant != null && request.getTenantId() != null && !activeTenant.equals(request.getTenantId())) {
            log.warn("Access denied: Caller tenant {} attempted decision evaluation for company {}",
                    activeTenant, request.getTenantId());
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.<NotificationDecisionResult>builder()
                            .success(false)
                            .message("Access denied: Tenant isolation violation")
                            .code("FORBIDDEN")
                            .build());
        }

        NotificationDecisionResult result = decisionEngine.evaluate(request);
        HttpStatus status = result.getOutcome() == NotificationDecisionOutcome.REJECTED
                ? HttpStatus.FORBIDDEN
                : HttpStatus.OK;

        return ResponseEntity.status(status)
                .body(ApiResponse.<NotificationDecisionResult>builder()
                        .success(result.getOutcome() != NotificationDecisionOutcome.REJECTED)
                        .message("Decision evaluated with outcome: " + result.getOutcome())
                        .data(result)
                        .build());
    }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<NotificationDecisionResult>> previewDecision(
            @Valid @RequestBody NotificationDecisionRequest request
    ) {
        Long activeTenant = InternalTenantContext.getCompanyId();
        if (activeTenant != null && request.getTenantId() != null && !activeTenant.equals(request.getTenantId())) {
            log.warn("Access denied: Caller tenant {} attempted decision preview for company {}",
                    activeTenant, request.getTenantId());
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.<NotificationDecisionResult>builder()
                            .success(false)
                            .message("Access denied: Tenant isolation violation")
                            .code("FORBIDDEN")
                            .build());
        }

        NotificationDecisionResult result = decisionEngine.preview(request);
        return ResponseEntity.ok(ApiResponse.<NotificationDecisionResult>builder()
                .success(true)
                .message("Decision preview evaluated with outcome: " + result.getOutcome())
                .data(result)
                .build());
    }
}
