package com.hyrrapp.modules.support.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketReportItemDto {
    private Long id;
    private String publicReference;
    private String subject;
    private String status;
    private String priority;
    private String categoryName;
    private String channel;
    private String requesterEmail;
    private String requesterName;
    private String companyId;
    private Instant createdAt;
    private Instant resolvedAt;
    private Long durationMinutes;
    private Integer reopenCount;
    private String assignedAgentName;
}

