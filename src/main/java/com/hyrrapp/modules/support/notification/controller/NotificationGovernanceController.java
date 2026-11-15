package com.hyrrapp.modules.support.notification.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.notification.dto.*;
import com.hyrrapp.modules.support.notification.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/notifications")
@RequiredArgsConstructor
public class NotificationGovernanceController {

    private final NotificationTemplateService templateService;
    private final NotificationPreferenceService preferenceService;
    private final NotificationDispatchService dispatchService;
    private final NotificationDashboardService dashboardService;

    // -------------------------------------------------------------------------
    // 1. Notification Templates
    // -------------------------------------------------------------------------
    @GetMapping("/templates")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryGovernance()")
    public ResponseEntity<List<NotificationTemplateDto>> getTemplates(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(templateService.getAllTemplates(category, status));
    }

    @GetMapping("/templates/{templateId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryGovernance()")
    public ResponseEntity<NotificationTemplateDto> getTemplateById(@PathVariable String templateId) {
        return ResponseEntity.ok(templateService.getTemplateById(templateId));
    }

    @PostMapping("/templates")
    @PreAuthorize("@supportSecurityEvaluator.canManageNotificationTemplates()")
    public ResponseEntity<NotificationTemplateDto> createTemplate(
            @Valid @RequestBody CreateTemplateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(templateService.createTemplate(request, actor));
    }

    @PutMapping("/templates/{templateId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageNotificationTemplates()")
    public ResponseEntity<NotificationTemplateDto> updateTemplate(
            @PathVariable String templateId,
            @Valid @RequestBody UpdateTemplateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(templateService.updateTemplate(templateId, request, actor));
    }

    @PostMapping("/templates/{templateId}/publish")
    @PreAuthorize("@supportSecurityEvaluator.canPublishNotificationTemplate()")
    public ResponseEntity<NotificationTemplateDto> publishTemplate(
            @PathVariable String templateId,
            @RequestBody(required = false) PublishTemplateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(templateService.publishTemplate(templateId, request, actor));
    }

    @PostMapping("/templates/preview")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryGovernance()")
    public ResponseEntity<TemplatePreviewResponse> previewTemplate(@RequestBody TemplatePreviewRequest request) {
        return ResponseEntity.ok(templateService.previewTemplate(request));
    }

    // -------------------------------------------------------------------------
    // 2. Preferences & Policies
    // -------------------------------------------------------------------------
    @GetMapping("/preferences")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<NotificationPreferenceDto>> getPreferences(
            @AuthenticationPrincipal UserPrincipal principal) {
        Long userId = principal != null ? principal.getId() : 1L;
        return ResponseEntity.ok(preferenceService.getPreferencesForUser(userId));
    }

    @PutMapping("/preferences")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<NotificationPreferenceDto> updatePreference(
            @Valid @RequestBody UpdatePreferenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        Long userId = principal != null ? principal.getId() : 1L;
        return ResponseEntity.ok(preferenceService.updatePreference(userId, request));
    }

    @GetMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryGovernance()")
    public ResponseEntity<List<NotificationPolicyDto>> getPolicies() {
        return ResponseEntity.ok(preferenceService.getAllPolicies());
    }

    // -------------------------------------------------------------------------
    // 3. Dispatch & Delivery
    // -------------------------------------------------------------------------
    @PostMapping("/dispatch")
    @PreAuthorize("@supportSecurityEvaluator.canDispatchNotifications()")
    public ResponseEntity<NotificationRecordDto> dispatchNotification(
            @Valid @RequestBody DispatchNotificationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(dispatchService.dispatchNotification(request));
    }

    @GetMapping("/deliveries")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryGovernance()")
    public ResponseEntity<Page<NotificationDeliveryDto>> getDeliveries(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(dispatchService.getDeliveries(pageable));
    }

    // -------------------------------------------------------------------------
    // 4. Recipient Inbox
    // -------------------------------------------------------------------------
    @GetMapping("/inbox")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Page<NotificationRecordDto>> getInbox(
            @RequestParam(required = false, defaultValue = "false") Boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Long userId = principal != null ? principal.getId() : 1L;
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(dispatchService.getInbox(userId, unreadOnly, pageable));
    }

    @GetMapping("/inbox/unread-count")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UnreadCountDto> getUnreadCount(
            @AuthenticationPrincipal UserPrincipal principal) {
        Long userId = principal != null ? principal.getId() : 1L;
        return ResponseEntity.ok(dispatchService.getUnreadCount(userId));
    }

    @PutMapping("/inbox/{recordId}/read")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<NotificationRecordDto> markAsRead(
            @PathVariable String recordId,
            @AuthenticationPrincipal UserPrincipal principal) {
        Long userId = principal != null ? principal.getId() : 1L;
        return ResponseEntity.ok(dispatchService.markAsRead(recordId, userId));
    }

    @PutMapping("/inbox/read-all")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Integer> markAllAsRead(
            @AuthenticationPrincipal UserPrincipal principal) {
        Long userId = principal != null ? principal.getId() : 1L;
        return ResponseEntity.ok(dispatchService.markAllAsRead(userId));
    }

    // -------------------------------------------------------------------------
    // 5. Dashboard Metrics
    // -------------------------------------------------------------------------
    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryGovernance()")
    public ResponseEntity<NotificationDashboardDto> getDashboardMetrics() {
        return ResponseEntity.ok(dashboardService.getDashboardMetrics());
    }
}

