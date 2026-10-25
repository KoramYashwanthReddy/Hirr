package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.NotificationDispatchRequest;
import com.hyrrapp.notification.dto.NotificationResponse;
import com.hyrrapp.notification.dto.WebhookDispatchRequest;
import com.hyrrapp.notification.entity.NotificationEvent;
import com.hyrrapp.notification.entity.WebhookDeliveryRecord;
import com.hyrrapp.notification.service.NotificationDeliveryService;
import com.hyrrapp.notification.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/internal/notifications", "/internal/v1/notifications"})
@RequiredArgsConstructor
public class InternalNotificationController {

    private final NotificationDeliveryService deliveryService;
    private final NotificationService notificationService;

    @PostMapping("/dispatch")
    public ResponseEntity<ApiResponse<NotificationEvent>> dispatchInternal(
            @Valid @RequestBody NotificationDispatchRequest request) {
        NotificationEvent event = deliveryService.dispatchNotification(request);
        return ResponseEntity.ok(ApiResponse.success("Notification dispatched successfully", event));
    }

    @PostMapping("/create")
    public ResponseEntity<ApiResponse<NotificationResponse>> createInternal(
            @Valid @RequestBody CreateNotificationCommand command) {
        NotificationResponse response = notificationService.createNotification(command);
        return ResponseEntity.ok(ApiResponse.success("Notification created successfully", response));
    }

    @PostMapping("/webhook")
    public ResponseEntity<ApiResponse<WebhookDeliveryRecord>> dispatchWebhookInternal(
            @Valid @RequestBody WebhookDispatchRequest request) {
        WebhookDeliveryRecord record = deliveryService.dispatchWebhook(request);
        return ResponseEntity.ok(ApiResponse.success("Webhook dispatched successfully", record));
    }
}
