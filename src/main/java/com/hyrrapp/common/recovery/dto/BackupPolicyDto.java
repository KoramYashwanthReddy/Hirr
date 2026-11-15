package com.hyrrapp.common.recovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackupPolicyDto {
    private String policyId;
    private String name;
    private String dataCategory;
    private String strategy;
    private String cronExpression;
    private Integer retentionDays;
    private String verificationLevel;
    private Boolean encryptionRequired;
    private String destination;
    private Boolean enabled;
    private String description;
    private String createdBy;
    private String updatedBy;
    private String createdAt;
    private String updatedAt;
}

