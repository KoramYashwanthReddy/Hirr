package com.hyrrapp.common.event.catalog.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Payload contract for "notification.dispatched" (EVT-NOT-001).
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NotificationDispatchedPayload {
    private String notificationId;
    private Long recipientUserId;
    private String channel;
    private String notificationType;
    private Long relatedResourceId;
    private Instant dispatchedAt;
    private String deliveryStatus;
}
