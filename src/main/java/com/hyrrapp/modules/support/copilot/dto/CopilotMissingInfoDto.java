package com.hyrrapp.modules.support.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotMissingInfoDto {
    private String findingId;
    private String ticketReference;
    private String companyId;
    private String missingCategory;
    private String description;
    private String whyItMatters;
    private String suggestedQuestion;
    private String necessity; // REQUIRED, OPTIONAL
    private String supportingContext;
    private String status; // OPEN, INCLUDED_IN_DRAFT, DISMISSED
    private String dismissedBy;
    private String dismissalReason;
    private Instant createdAt;
    private Instant updatedAt;
}

