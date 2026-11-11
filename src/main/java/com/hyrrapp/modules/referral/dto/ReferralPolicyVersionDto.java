package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.PolicyVersionStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralPolicyVersionDto {
    private Long id;
    private Long companyId;
    private String policyCode;
    private String policyName;
    private Integer versionNumber;
    private PolicyVersionStatus status;
    private String description;
    private Integer coolingOffPeriodDays;
    private Integer attributionWindowDays;
    private Integer probationPeriodDays;
    private Boolean requireCampaignApproval;
    private Boolean enforceSeparationOfDuties;
    private Boolean allowExternalSourcers;
    private Boolean requireEmailDomainMatch;
    private BigDecimal maxAnnualBountyPayout;
    private Integer maxCampaignDurationDays;
    private Boolean requireJobAssociation;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Long publishedByUserId;
    private LocalDateTime publishedAt;
    private Long retiredByUserId;
    private LocalDateTime retiredAt;
    private String policyChecksum;
    private Long createdByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

