package com.hyrrapp.modules.referral.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.referral.notification.dto.ReferralNotificationCatalogItemResponse;
import com.hyrrapp.modules.referral.notification.dto.ReferralNotificationLogResponse;
import com.hyrrapp.modules.referral.notification.service.ReferralNotificationDeliveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * SuperAdmin REST Controller for Referral Notification Catalog and Delivery Diagnostics (Module 94).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/superadmin/referrals/notifications")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_SYSTEM_MANAGE')")
public class SuperAdminReferralNotificationController {

    private final ReferralNotificationDeliveryService notificationDeliveryService;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<List<ReferralNotificationCatalogItemResponse>>> getCatalog() {
        log.info("SuperAdmin fetching referral notification catalog definitions");
        List<ReferralNotificationCatalogItemResponse> catalog = notificationDeliveryService.getCatalogItems();
        return ResponseEntity.ok(ApiResponse.success("Referral notification catalog retrieved successfully", catalog));
    }

    @GetMapping("/delivery-logs")
    public ResponseEntity<ApiResponse<PageResponse<ReferralNotificationLogResponse>>> getDeliveryLogs(
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) String eventId,
            @RequestParam(required = false) NotificationType notificationType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("SuperAdmin searching delivery logs: tenantId={}, eventId={}, type={}, page={}, size={}",
                tenantId, eventId, notificationType, page, size);
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, 100);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<ReferralNotificationLogResponse> logs = notificationDeliveryService.searchDeliveryLogs(
                tenantId, eventId, notificationType, pageable);
        return ResponseEntity.ok(ApiResponse.success("Delivery logs retrieved successfully", PageResponse.of(logs)));
    }
}

