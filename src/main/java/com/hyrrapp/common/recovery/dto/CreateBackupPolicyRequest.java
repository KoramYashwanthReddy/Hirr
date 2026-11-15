package com.hyrrapp.common.recovery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateBackupPolicyRequest {

    @NotBlank(message = "policyId is required")
    private String policyId;

    @NotBlank(message = "name is required")
    private String name;

    @NotBlank(message = "dataCategory is required")
    private String dataCategory;

    private String strategy;

    @NotBlank(message = "cronExpression is required")
    private String cronExpression;

    @NotNull(message = "retentionDays is required")
    @Positive
    private Integer retentionDays;

    private String verificationLevel;
    private Boolean encryptionRequired;
    private String destination;
    private Boolean enabled;
    private String description;
}

