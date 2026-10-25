package com.hyrrapp.common.contract.event.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Payload for "notification.dispatched" Kafka domain event.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NotificationDispatchedEventPayload {
    private String notificationId;
    private Long recipientUserId;
    private String recipientEmail;
    private String title;
    private String channel;
    private String templateId;
    private Instant dispatchedAt;
}
