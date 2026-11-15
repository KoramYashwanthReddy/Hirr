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
public class TicketFollowUpRecordDto {
    private String followUpId;
    private Long ticketId;
    private String publicReference;
    private Long requesterUserId;
    private String requesterEmail;
    private String requesterName;
    private String message;
    private Instant createdAt;
}

