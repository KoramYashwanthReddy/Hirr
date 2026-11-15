package com.hyrrapp.modules.support.customer.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerTicketTimelineResponse {
    private String publicReference;
    private Long ticketId;
    private String subject;
    private String status;
    private String priority;
    private String categoryName;
    private String companyId;
    private boolean hasResolution;
    private String resolutionSummary;
    private Instant createdAt;
    private Instant updatedAt;
    private List<CustomerDashboardActivityDto> events;
    private String conversationStatus;
}

