package com.hyrrapp.recommendation;

import com.hyrrapp.recommendation.repository.InboxEventRepository;
import com.hyrrapp.recommendation.service.RecommendationEventConsumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
public class RecommendationEventConsumerTest {

    @Autowired
    private RecommendationEventConsumer eventConsumer;

    @Autowired
    private InboxEventRepository inboxRepository;

    @Test
    @DisplayName("Event Ingestion: JobPublished and Inbox Deduplication")
    void testJobPublishedEventAndDeduplication() {
        String eventId = "evt-job-publish-test-001";
        boolean firstProcessed = eventConsumer.handleJobPublishedEvent(
                eventId,
                301L,
                "Cloud Architect",
                50L,
                "Cloud Corp",
                "Java, Spring Boot, AWS",
                "Remote",
                "REMOTE",
                "FULL_TIME",
                "SENIOR"
        );

        assertTrue(firstProcessed, "First event delivery should process successfully");
        assertTrue(inboxRepository.existsByEventId(eventId), "Inbox should record processed event ID");

        // Duplicate event with same ID
        boolean duplicateProcessed = eventConsumer.handleJobPublishedEvent(
                eventId,
                301L,
                "Cloud Architect",
                50L,
                "Cloud Corp",
                "Java, Spring Boot, AWS",
                "Remote",
                "REMOTE",
                "FULL_TIME",
                "SENIOR"
        );

        assertFalse(duplicateProcessed, "Duplicate event delivery should be rejected by inbox idempotency guard");
    }

    @Test
    @DisplayName("Event Ingestion: JobClosed and ProfileUpdated Events")
    void testJobClosedAndProfileUpdated() {
        String jobClosedId = "evt-job-closed-002";
        boolean closedProcessed = eventConsumer.handleJobClosedEvent(jobClosedId, 301L);
        assertTrue(closedProcessed);
        assertTrue(inboxRepository.existsByEventId(jobClosedId));

        String profileUpdatedId = "evt-profile-updated-003";
        boolean profileProcessed = eventConsumer.handleProfileUpdatedEvent(
                profileUpdatedId,
                15L,
                "Jane Doe",
                "Full Stack Architect",
                7.5,
                true
        );
        assertTrue(profileProcessed);
        assertTrue(inboxRepository.existsByEventId(profileUpdatedId));
    }
}
