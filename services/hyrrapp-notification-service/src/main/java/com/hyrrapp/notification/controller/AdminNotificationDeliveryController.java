package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.dto.NotificationDeliveryResponse;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping({"/api/admin/notification-deliveries", "/api/v1/admin/notification-deliveries"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'INTERNAL_SERVICE')")
public class AdminNotificationDeliveryController {

    private final NotificationDeliveryRecordRepository deliveryRecordRepository;

    private static final int MAX_PAGE_SIZE = 100;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<NotificationDeliveryResponse>>> getDeliveries(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) NotificationDeliveryRecord.DeliveryStatus status,
            @RequestParam(required = false) NotificationChannel channel,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(boundedPage, boundedSize, Sort.by(direction, "createdAt"));

        Page<NotificationDeliveryRecord> records = deliveryRecordRepository.filterDeliveries(search, status, channel, pageable);
        PageResponse<NotificationDeliveryResponse> response = PageResponse.of(records, NotificationDeliveryResponse::fromEntity);
        return ResponseEntity.ok(ApiResponse.success("Notification deliveries retrieved successfully", response));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDeliveryStats() {
        long queued = deliveryRecordRepository.countByStatus(NotificationDeliveryRecord.DeliveryStatus.QUEUED);
        long sent = deliveryRecordRepository.countByStatus(NotificationDeliveryRecord.DeliveryStatus.SENT);
        long delivered = deliveryRecordRepository.countByStatus(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
        long failed = deliveryRecordRepository.countByStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
        long total = deliveryRecordRepository.count();

        Map<String, Object> stats = Map.of(
                "queued", queued,
                "sent", sent,
                "delivered", delivered,
                "failed", failed,
                "totalTracked", total
        );

        return ResponseEntity.ok(ApiResponse.success("Notification delivery stats retrieved successfully", stats));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<NotificationDeliveryResponse>> getDeliveryById(@PathVariable Long id) {
        NotificationDeliveryRecord record = deliveryRecordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationDeliveryRecord", "id", id));
        return ResponseEntity.ok(ApiResponse.success("Notification delivery retrieved successfully", NotificationDeliveryResponse.fromEntity(record)));
    }
}
