package com.hyrrapp.modules.support.ticket.lifecycle.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketTransitionResultDto {
    private String publicReference;
    private String previousStatus;
    private String newStatus;
    private long version;
    private Instant transitionTimestamp;
    private Long actorUserId;
    private String actorEmail;
    private String transitionKey;
    private String reason;
    private String resolutionSummary;
    private String details;
    private boolean terminal;
}

