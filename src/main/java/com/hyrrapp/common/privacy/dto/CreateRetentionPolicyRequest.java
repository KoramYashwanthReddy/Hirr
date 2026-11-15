package com.hyrrapp.common.privacy.dto;

import lombok.Data;

@Data
public class CreateRetentionPolicyRequest {
    private String policyName;
    private String categoryCode;
    private String companyScope;
    private Integer retentionDurationDays;
    private String triggeringEvent;
    private String postRetentionAction;
}

