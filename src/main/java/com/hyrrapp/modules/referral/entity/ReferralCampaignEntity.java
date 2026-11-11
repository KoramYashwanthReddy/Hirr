package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_campaigns",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_camp_code_company", columnNames = {"company_id", "campaign_code"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCampaignEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_code", nullable = false, length = 64)
    private String campaignCode;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "referral_type", nullable = false, length = 50)
    @Builder.Default
    private ReferralType referralType = ReferralType.EMPLOYEE_INTERNAL;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private ReferralCampaignStatus status = ReferralCampaignStatus.DRAFT;

    @Column(name = "bounty_amount", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal bountyAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "max_bounty_cap", precision = 14, scale = 2)
    private BigDecimal maxBountyCap;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_unit_type", nullable = false, length = 32)
    @Builder.Default
    private com.hyrrapp.modules.referral.credits.enums.RewardUnitType rewardUnitType =
            com.hyrrapp.modules.referral.credits.enums.RewardUnitType.HIRR_CREDITS;

    @Column(name = "default_credit_reward", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal defaultCreditReward = BigDecimal.ZERO;

    @Column(name = "max_credit_reward_cap", precision = 16, scale = 2)
    private BigDecimal maxCreditRewardCap;

    @Column(name = "start_date", nullable = false)
    private LocalDateTime startDate;

    @Column(name = "end_date")
    private LocalDateTime endDate;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @Column(name = "admin_notes", columnDefinition = "TEXT")
    private String adminNotes;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "suspended_at")
    private LocalDateTime suspendedAt;

    @Column(name = "suspension_reason", columnDefinition = "TEXT")
    private String suspensionReason;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "archived_at")
    private LocalDateTime archivedAt;

    @Column(name = "policy_version_id")
    private Long policyVersionId;

    @Column(name = "promoted_boost_active", nullable = false)
    @Builder.Default
    private Boolean promotedBoostActive = false;

    @Column(name = "promotion_priority_score", nullable = false)
    @Builder.Default
    private Integer promotionPriorityScore = 0;

    @Column(name = "promotion_expires_at")
    private LocalDateTime promotionExpiresAt;

    @Column(name = "last_credit_redemption_ref", length = 64)
    private String lastCreditRedemptionRef;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.status == null) {
            this.status = ReferralCampaignStatus.DRAFT;
        }
        if (this.version == null) {
            this.version = 0L;
        }
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
