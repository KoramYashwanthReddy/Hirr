package com.hyrrapp.modules.support.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationDeliveryDto {
    private String deliveryId;
    private String notificationRecordId;
    private String channel;
    private String destination;
    private String status;
    private String failureCategory;
    private String failureSummary;
    private Instant deliveredAt;
    private Instant createdAt;
}

