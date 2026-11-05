package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.security.NotificationPrincipal;
import com.hyrrapp.notification.service.SuperAdminNotificationControlCenterService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Module 16: Super Admin Notification Control Center, Global Registry & Operational Dashboard Controller.
 *
 * Exposes read-only, privacy-sanitized, Super Admin operational visibility endpoints.
 * Mapped under both /api/[v1/]admin/notification-control-center and
 * /api/[v1/]admin/notification-deliveries/control-center for seamless gateway compatibility.
 */
@Slf4j
@RestController
@RequestMapping({
        "/api/admin/notification-control-center",
        "/api/v1/admin/notification-control-center",
        "/api/admin/notification-deliveries/control-center",
        "/api/v1/admin/notification-deliveries/control-center"
})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
public class SuperAdminNotificationControlCenterController {

    private final SuperAdminNotificationControlCenterService controlCenterService;

    @GetMapping("/registry")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getGlobalRegistry(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String producer,
            @RequestParam(required = false) String purpose,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "type") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication,
            HttpServletRequest request
    ) {
        auditAdminRead("READ_GLOBAL_NOTIFICATION_REGISTRY", authentication, request,
                "search=" + (search != null ? search : "") + ",producer=" + (producer != null ? producer : "")
                        + ",purpose=" + (purpose != null ? purpose : "") + ",page=" + page + ",size=" + size);

        Map<String, Object> registry = controlCenterService.getGlobalRegistry(
                search, producer, purpose, channel, status, sortBy, sortDir, page, size);
        return ResponseEntity.ok(ApiResponse.success("Global notification registry retrieved successfully", registry));
    }

    @GetMapping("/inventory")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getServiceInventory(
            Authentication authentication,
            HttpServletRequest request
    ) {
        auditAdminRead("READ_NOTIFICATION_SERVICE_INVENTORY", authentication, request, "scope=all_components");
        Map<String, Object> inventory = controlCenterService.getServiceInventory();
        return ResponseEntity.ok(ApiResponse.success("Notification service and dependency inventory retrieved successfully", inventory));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getOperationalDashboard(
            @RequestParam(defaultValue = "24h") String window,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            Authentication authentication,
            HttpServletRequest request
    ) {
        auditAdminRead("READ_NOTIFICATION_OPERATIONAL_DASHBOARD", authentication, request,
                "window=" + window + ",from=" + (from != null ? from : "") + ",to=" + (to != null ? to : ""));

        Map<String, Object> dashboard = controlCenterService.getDashboardSummary(window, from, to);
        return ResponseEntity.ok(ApiResponse.success("Notification operational dashboard metrics retrieved successfully", dashboard));
    }

    @GetMapping("/failures")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSanitizedFailures(
            @RequestParam(defaultValue = "7d") String window,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "ALL") String source,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication,
            HttpServletRequest request
    ) {
        auditAdminRead("READ_SANITIZED_NOTIFICATION_FAILURES", authentication, request,
                "window=" + window + ",source=" + source + ",page=" + page + ",size=" + size);

        Map<String, Object> failures = controlCenterService.getSanitizedFailures(window, from, to, source, page, size);
        return ResponseEntity.ok(ApiResponse.success("Sanitized notification failure records retrieved successfully", failures));
    }

    private void auditAdminRead(String action, Authentication authentication, HttpServletRequest request, String queryContext) {
        String actorId = "UNKNOWN";
        String actorRole = "UNKNOWN";
        if (authentication != null) {
            if (authentication.getPrincipal() instanceof NotificationPrincipal principal) {
                actorId = String.valueOf(principal.getId());
                actorRole = principal.getRole();
            } else {
                actorId = authentication.getName();
                actorRole = authentication.getAuthorities().toString();
            }
        }
        String correlationId = request != null ? request.getHeader("X-Correlation-Id") : null;
        log.info("NOTIFICATION_CONTROL_CENTER_AUDIT action={} actorId={} actorRole={} correlationId={} uri={} query={}",
                action,
                actorId,
                actorRole,
                correlationId != null ? correlationId : "NONE",
                request != null ? request.getRequestURI() : "UNKNOWN",
                queryContext);
    }
}

