package com.hyrrapp.modules.support.privacy.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateLegalHoldRequest {

    private String holdId;

    @NotBlank(message = "Hold name is required")
    private String holdName;

    @NotBlank(message = "Target resource type is required")
    private String targetResourceType; // SUPPORT_TICKETS, ATTACHMENTS, CUSTOMER_RECORDS, ALL

    @NotBlank(message = "Target identifier is required")
    private String targetIdentifier; // ticketId, customerId/email, or '*'

    private String companyScope; // Default GLOBAL or caller company

    @NotBlank(message = "Reason is required")
    private String reason;
}

