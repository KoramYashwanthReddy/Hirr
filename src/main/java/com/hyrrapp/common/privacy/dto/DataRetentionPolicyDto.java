package com.hyrrapp.common.privacy.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class DataRetentionPolicyDto {
    private Long id;
    private String policyId;
    private String policyName;
    private String categoryCode;
    private String companyScope;
    private Integer retentionDurationDays;
    private String triggeringEvent;
    private String postRetentionAction;
    private Boolean isActive;
    private Integer version;
    private Instant createdAt;
    private Instant updatedAt;
}

