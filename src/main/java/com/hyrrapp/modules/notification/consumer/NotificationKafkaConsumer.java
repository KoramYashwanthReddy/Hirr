package com.hyrrapp.modules.notification.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.kafka.ConsumerAcknowledgment;
import com.hyrrapp.common.kafka.ReliableKafkaConsumerAdapter;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Production-ready Consumer for Notification Service (Module 21).
 *
 * Implements durable inbox deduplication, aggregate-ordered processing,
 * and reliable manual offset acknowledgment.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationKafkaConsumer {

    public static final String CONSUMER_NAME = "hyrrapp-notification-service.event-consumer";

    private final ReliableKafkaConsumerAdapter consumerAdapter;
    private final NotificationService notificationService;

    public void onMessage(EventEnvelope<Map<String, Object>> envelope,
                          String topic,
                          int partition,
                          long offset,
                          String messageKey,
                          ConsumerAcknowledgment acknowledgment) {

        consumerAdapter.processRecord(
                envelope,
                CONSUMER_NAME,
                topic != null ? topic : "hyrrapp.notification.event.v1",
                partition,
                offset,
                messageKey,
                acknowledgment,
                this::handleNotificationEvent
        );
    }

    public void handleNotificationEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            return;
        }

        Map<String, Object> payload = envelope.getPayload();
        Long recipientId = null;
        if (payload.containsKey("userId")) {
            Object raw = payload.get("userId");
            if (raw instanceof Number num) {
                recipientId = num.longValue();
            } else if (raw instanceof String str) {
                try {
                    recipientId = Long.parseLong(str.trim());
                } catch (Exception ignored) {
                }
            }
        }

        if (recipientId == null && envelope.getAggregateId() != null) {
            try {
                recipientId = Long.parseLong(envelope.getAggregateId());
            } catch (Exception ignored) {
            }
        }

        if (recipientId == null) {
            log.warn("Cannot dispatch notification: recipientId missing in payload for eventId: {}",
                    envelope.getEventId());
            return;
        }

        String title = (String) payload.getOrDefault("title", "HirrApp System Notification");
        String message = (String) payload.getOrDefault("message", "You have an update regarding your recruitment activity.");

        Long relatedId = null;
        if (envelope.getAggregateId() != null) {
            try {
                relatedId = Long.parseLong(envelope.getAggregateId().trim());
            } catch (Exception ignored) {
            }
        }

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(recipientId)
                .type(NotificationType.GENERAL)
                .title(title)
                .message(message)
                .relatedResourceType(RelatedResourceType.GENERAL)
                .relatedResourceId(relatedId)
                .idempotencyKey("kafka-" + envelope.getEventId())
                .build();

        notificationService.createNotification(command);
        log.info("Notification successfully created from Kafka event [{}]: recipient={}",
                envelope.getEventId(), recipientId);
    }
}
