package com.hyrrapp.modules.support.privacy.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RetentionPolicyDto {

    private String policyId;
    private String policyName;
    private String resourceCategory;
    private String companyScope;
    private Integer retentionDurationDays;
    private String retentionAnchor;
    private String postRetentionAction;
    private Boolean isActive;
    private Integer version;
    private Instant createdAt;
    private Instant updatedAt;
}

