package com.hyrrapp.common.recovery.dto;

import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBackupPolicyRequest {
    private String name;
    private String dataCategory;
    private String strategy;
    private String cronExpression;
    @Positive
    private Integer retentionDays;
    private String verificationLevel;
    private Boolean encryptionRequired;
    private String destination;
    private Boolean enabled;
    private String description;
}

