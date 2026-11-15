package com.hyrrapp.modules.support.privacy.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateRetentionPolicyRequest {

    private String policyId;

    @NotBlank(message = "Policy name is required")
    private String policyName;

    @NotBlank(message = "Resource category is required")
    private String resourceCategory; // SUPPORT_TICKETS, ATTACHMENTS, EXECUTIVE_EXPORTS, CUSTOMER_FEEDBACK, NOTIFICATIONS

    private String companyScope; // Default GLOBAL or caller company

    @NotNull(message = "Retention duration days is required")
    @Min(value = 1, message = "Retention duration must be at least 1 day")
    private Integer retentionDurationDays;

    @NotBlank(message = "Retention anchor is required")
    private String retentionAnchor; // RECORD_CREATION, LAST_ACTIVITY, CASE_CLOSURE, ACCOUNT_CLOSURE

    @NotBlank(message = "Post retention action is required")
    private String postRetentionAction; // SECURE_DELETE, ANONYMIZE, FIELD_REDACT, RESTRICT_ACCESS

    private Boolean isActive;
}

