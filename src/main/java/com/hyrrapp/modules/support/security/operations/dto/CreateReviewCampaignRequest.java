package com.hyrrapp.modules.support.security.operations.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateReviewCampaignRequest {

    @NotBlank(message = "Campaign name cannot be blank")
    private String name;

    private String description;

    @NotBlank(message = "Scope type cannot be blank")
    private String scopeType; // GLOBAL_PRIVILEGED, COMPANY_SCOPED, SUPPORT_ADMIN, SERVICE_IDENTITY, SENSITIVE_PERMISSIONS

    private Long companyId;

    @NotNull(message = "Due date cannot be null")
    private OffsetDateTime dueDate;
}

