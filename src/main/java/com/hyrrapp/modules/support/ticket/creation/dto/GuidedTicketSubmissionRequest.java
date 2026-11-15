package com.hyrrapp.modules.support.ticket.creation.dto;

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
public class GuidedTicketSubmissionRequest {

    @NotBlank(message = "Ticket subject is required")
    @Size(min = 3, max = 255, message = "Ticket subject must be between 3 and 255 characters")
    private String subject;

    @NotBlank(message = "Ticket description is required")
    @Size(min = 10, max = 5000, message = "Ticket description must be between 10 and 5000 characters")
    private String description;

    /**
     * Optional company tenant context. Validated against requester membership.
     */
    private String companyId;

    private Long categoryId;
    private Long subcategoryId;

    private List<String> tags;
    private Map<String, Object> customFields;

    // Customer-reported fields (validated safely on server)
    private String customerReportedUrgency;
    private String customerReportedImpact;

    // Privileged fields (only accepted from support agents)
    private String priority;
    private String severity;
    private String priorityOverrideReason;

    private String channel;
    private String idempotencyKey;
}

