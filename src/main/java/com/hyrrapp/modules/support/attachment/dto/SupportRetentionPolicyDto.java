package com.hyrrapp.modules.support.attachment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRetentionPolicyDto {
    private String policyId;
    private String name;
    private String description;
    private String scope;
    private String companyId;
    private String category;
    private Integer retentionDays;
    private String calculationBasis;
    private String expiryAction;
    private Boolean allowHoldOverride;
    private String status;
    private Integer version;
    private Instant effectiveFrom;
    private Instant createdAt;
    private Instant updatedAt;
}
