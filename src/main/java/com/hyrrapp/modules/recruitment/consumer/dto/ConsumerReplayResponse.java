package com.hyrrapp.modules.recruitment.consumer.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Result of an operator-initiated replay command (Module 30).
 */
@Data
@Builder
public class ConsumerReplayResponse {
    private Long inboxId;
    private String eventId;
    private String consumerName;
    private String previousStatus;
    private String newStatus;
    private String message;
    private LocalDateTime replayedAt;
}

