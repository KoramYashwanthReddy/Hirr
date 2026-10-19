package com.hyrrapp.modules.billing.risk.dto;

import com.hyrrapp.modules.billing.risk.RiskPolicyStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskPolicyDto {

    private String policyId;
    private String policyName;
    private String description;
    private Integer version;
    private RiskPolicyStatus status;
    private Boolean enabled;
    private String applicableOperations;
    private Integer lowThreshold;
    private Integer mediumThreshold;
    private Integer highThreshold;
    private String rulesConfigJson;
    private String createdBy;
    private String publishedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
