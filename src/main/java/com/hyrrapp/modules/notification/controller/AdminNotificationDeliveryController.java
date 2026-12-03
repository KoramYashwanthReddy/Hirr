package com.hyrrapp.modules.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.mapper.EmailMapper;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping({"/api/admin/notification-deliveries", "/api/v1/admin/notification-deliveries"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN')")
public class AdminNotificationDeliveryController {

    private final EmailMessageRepository emailMessageRepository;

    private static final int MAX_PAGE_SIZE = 100;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<EmailResponse>>> getDeliveries(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) EmailType emailType,
            @RequestParam(required = false) EmailStatus status,
            @RequestParam(required = false) String relatedResourceType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(boundedPage, boundedSize, Sort.by(direction, "createdAt"));

        Page<EmailMessage> resultPage = emailMessageRepository.filterNotifications(
                search, emailType, status, relatedResourceType, pageable);

        PageResponse<EmailResponse> response = EmailMapper.toPageResponse(resultPage);
        return ResponseEntity.ok(ApiResponse.success("Notification deliveries retrieved successfully", response));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDeliveryStats() {
        long queued = emailMessageRepository.countByStatus(EmailStatus.QUEUED);
        long sending = emailMessageRepository.countByStatus(EmailStatus.SENDING);
        long sent = emailMessageRepository.countByStatus(EmailStatus.SENT);
        long failed = emailMessageRepository.countByStatus(EmailStatus.FAILED);
        long retryScheduled = emailMessageRepository.countByStatus(EmailStatus.RETRY_SCHEDULED);

        Map<String, Object> stats = Map.of(
                "queued", queued,
                "sending", sending,
                "sent", sent,
                "failed", failed,
                "retryScheduled", retryScheduled,
                "totalTracked", queued + sending + sent + failed + retryScheduled
        );
        return ResponseEntity.ok(ApiResponse.success("Notification delivery statistics retrieved successfully", stats));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmailResponse>> getDeliveryById(@PathVariable Long id) {
        EmailMessage emailMessage = emailMessageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationDelivery", "id", id));
        return ResponseEntity.ok(ApiResponse.success("Notification delivery details retrieved successfully",
                EmailMapper.toResponse(emailMessage)));
    }
}
