package com.hyrrapp.modules.notification.service;

import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class NotificationSsePublisherTest {

    @Test
    void registersAndPublishesNotificationsPerUser() {
        NotificationSsePublisher publisher = new NotificationSsePublisher();
        SseEmitter emitter = publisher.register("Owner@Company.com");

        assertNotNull(emitter);
        assertEquals(1, publisher.activeSubscriberCount("owner@company.com"));

        NotificationResponse payload = NotificationResponse.builder()
                .id(101L)
                .type(NotificationType.INVITATION_ACCEPTED)
                .title("Invitation Accepted")
                .message("New team member joined")
                .status(NotificationStatus.UNREAD)
                .build();

        publisher.publish("owner@company.com", payload);
        assertEquals(1, publisher.activeSubscriberCount("owner@company.com"));

        emitter.complete();
    }
}
