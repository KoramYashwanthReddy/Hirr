package com.hyrrapp.modules.support.ticket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTicketRequest {

    @NotBlank(message = "Subject is required")
    @Size(min = 3, max = 255, message = "Subject must be between 3 and 255 characters")
    private String subject;

    @NotBlank(message = "Description is required")
    @Size(min = 10, max = 5000, message = "Description must be between 10 and 5000 characters")
    private String description;

    /**
     * Optional company tenant identifier if submitted on behalf of a company.
     * Validated server-side against the actor's verified company memberships.
     */
    private String companyId;

    @Builder.Default
    private String priority = "NORMAL";

    @Builder.Default
    private String channel = "WEB_PORTAL";

    // Module 22 Classification fields
    private Long categoryId;
    private Long subcategoryId;
    private List<String> tags;
    private Map<String, Object> customFields;

    // Module 23 Priority, Severity, Urgency & Customer Impact fields
    private String severity;
    private String urgency;
    private String customerImpact;
    private String customerReportedUrgency;
    private String customerReportedImpact;
    private String priorityOverrideReason;
}
