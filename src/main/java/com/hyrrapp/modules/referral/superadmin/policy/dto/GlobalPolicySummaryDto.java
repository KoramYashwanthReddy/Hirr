package com.hyrrapp.modules.referral.superadmin.policy.dto;

import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyCategory;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GlobalPolicySummaryDto {
    private Long id;
    private String policyKey;
    private String name;
    private GlobalPolicyCategory category;
    private String description;
    private Integer activeVersionNumber;
    private GlobalPolicyStatus currentStatus;
    private int totalVersions;
    private LocalDateTime updatedAt;
}

