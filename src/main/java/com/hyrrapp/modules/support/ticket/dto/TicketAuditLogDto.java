package com.hyrrapp.modules.support.ticket.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketAuditLogDto {
    private String auditId;
    private Long ticketId;
    private String publicReference;
    private Long actorUserId;
    private String actorEmail;
    private String action;
    private String outcome;
    private String details;
    private String clientIp;
    private Instant timestamp;
}

