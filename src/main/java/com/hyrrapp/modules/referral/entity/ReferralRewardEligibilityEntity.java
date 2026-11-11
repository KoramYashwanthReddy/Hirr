package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.RewardEligibilityStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "referral_reward_eligibilities")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralRewardEligibilityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "referral_submission_id", nullable = false, unique = true)
    private Long referralSubmissionId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "referrer_user_id", nullable = false)
    private Long referrerUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_status", nullable = false, length = 50)
    @Builder.Default
    private RewardEligibilityStatus rewardStatus = RewardEligibilityStatus.PENDING_QUALIFICATION;

    @Column(name = "bounty_amount", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal bountyAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "hired_at")
    private LocalDateTime hiredAt;

    @Column(name = "probation_end_date")
    private LocalDateTime probationEndDate;

    @Column(name = "is_hired", nullable = false)
    @Builder.Default
    private Boolean isHired = false;

    @Column(name = "is_probation_passed", nullable = false)
    @Builder.Default
    private Boolean isProbationPassed = false;

    @Column(name = "early_resigned", nullable = false)
    @Builder.Default
    private Boolean earlyResigned = false;

    @Column(name = "resignation_date")
    private LocalDateTime resignationDate;

    @Column(name = "qualification_notes", columnDefinition = "TEXT")
    private String qualificationNotes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

