package com.hyrrapp.common.audit.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRetentionPolicyRequest {
    private String policyName;
    private Integer retentionDurationDays;
    private String legalBasis;
    private String postRetentionAction;
    private Boolean active;
}

