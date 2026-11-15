package com.hyrrapp.modules.support.ticket.lifecycle.mutation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolutionConfirmationRecordDto {
    private String confirmationId;
    private Long ticketId;
    private String publicReference;
    private String resolutionId;
    private String outcome;
    private String explanation;
    private Long actorUserId;
    private String actorEmail;
    private String actorName;
    private Instant createdAt;
}

