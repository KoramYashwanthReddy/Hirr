package com.hyrrapp.common.tenant.isolation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateCrossCompanyAuthRequest {
    @NotNull(message = "Source company ID is required")
    private Long sourceCompanyId;

    @NotNull(message = "Target company ID is required")
    private Long targetCompanyId;

    @NotNull(message = "Granted user ID is required")
    private Long grantedUserId;

    @NotBlank(message = "Granted user email is required")
    private String grantedUserEmail;

    @NotBlank(message = "Operation scope is required")
    private String operationScope; // SPECIALIST_SUPPORT, BILLING_AUDIT, ESCALATION_REVIEW, PARTNER_INTEGRATION

    @NotBlank(message = "Purpose is required")
    private String purpose;

    @NotNull(message = "Duration in hours is required")
    private Integer durationHours;
}

