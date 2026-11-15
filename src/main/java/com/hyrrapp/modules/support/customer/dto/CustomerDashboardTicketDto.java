package com.hyrrapp.modules.support.customer.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerDashboardTicketDto {
    private Long id;
    private String publicReference;
    private String subject;
    private String description;
    private String categoryName;
    private String subcategoryName;
    private String priority;
    private String severity;
    private String status;
    private String waitingReason;
    private String companyId;
    private boolean hasResolution;
    private String resolutionSummary;
    private String resolutionType;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant resolvedAt;
}

