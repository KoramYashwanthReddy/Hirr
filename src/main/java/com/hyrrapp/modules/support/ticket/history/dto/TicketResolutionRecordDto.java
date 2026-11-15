package com.hyrrapp.modules.support.ticket.history.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketResolutionRecordDto {
    private String resolutionId;
    private Long ticketId;
    private String publicReference;
    private String resolutionSummary;
    private String resolutionCategory;
    private String resolutionMethod;
    private Long resolvedByUserId;
    private String resolvedByEmail;
    private String resolvedByName;
    private String supportingEvidenceUrl;
    private int resolutionVersion;
    private Instant createdAt;
    private Instant updatedAt;
}

