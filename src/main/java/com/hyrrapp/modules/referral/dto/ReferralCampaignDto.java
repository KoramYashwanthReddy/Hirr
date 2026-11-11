package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * Authoritative representation of a referral campaign for Module 10: Campaign Lifecycle Management.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCampaignDto {

    private Long id;
    private Long companyId;
    private String campaignCode;
    private String name;
    private String description;
    private ReferralType referralType;
    private ReferralCampaignStatus status;
    private BigDecimal bountyAmount;
    private String currency;
    private BigDecimal maxBountyCap;
    private com.hyrrapp.modules.referral.credits.enums.RewardUnitType rewardUnitType;
    private BigDecimal defaultCreditReward;
    private BigDecimal maxCreditRewardCap;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private Long ownerUserId;
    private Long createdByUserId;
    private Long updatedByUserId;
    private String adminNotes;
    private LocalDateTime activatedAt;
    private LocalDateTime closedAt;
    private LocalDateTime suspendedAt;
    private String suspensionReason;
    private LocalDateTime cancelledAt;
    private String cancellationReason;
    private LocalDateTime archivedAt;
    private Long policyVersionId;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Set<ReferralCampaignStatus> allowedNextStatuses;

    // Module 78: Enriched Recruiter Workspace & Participation Indicators
    private Long associatedJobsCount;
    private Long activeJobsCount;
    private Long totalReferralsCount;
    private Long progressingReferralsCount;
    private Long completedReferralsCount;
    private Boolean rewardConfigAuthorized;
    private Boolean canManageCampaign;
}

