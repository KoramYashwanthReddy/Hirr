package com.hyrrapp.modules.referral.maturation.entity;

import com.hyrrapp.modules.referral.maturation.enums.DeadlineConvention;
import com.hyrrapp.modules.referral.maturation.enums.RetentionPolicyStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_reward_retention_policies",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_ref_ret_pol_code_ver",
                        columnNames = {"policy_code", "company_id", "version_number"}
                )
        },
        indexes = {
                @Index(name = "idx_ref_ret_pol_comp", columnList = "company_id"),
                @Index(name = "idx_ref_ret_pol_camp", columnList = "campaign_id"),
                @Index(name = "idx_ref_ret_pol_status", columnList = "status"),
                @Index(name = "idx_ref_ret_pol_dates", columnList = "effective_from, effective_until")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralRewardRetentionPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_code", nullable = false, length = 64)
    private String policyCode;

    @Column(name = "policy_name", nullable = false, length = 128)
    private String policyName;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "retention_days", nullable = false)
    @Builder.Default
    private Integer retentionDays = 90;

    @Column(name = "version_number", nullable = false)
    @Builder.Default
    private Integer versionNumber = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private RetentionPolicyStatus status = RetentionPolicyStatus.ACTIVE;

    @Column(name = "effective_from", nullable = false)
    @Builder.Default
    private LocalDateTime effectiveFrom = LocalDateTime.now();

    @Column(name = "effective_until")
    private LocalDateTime effectiveUntil;

    @Column(name = "requires_joining_confirmation", nullable = false)
    @Builder.Default
    private Boolean requiresJoiningConfirmation = true;

    @Column(name = "disqualify_on_early_termination", nullable = false)
    @Builder.Default
    private Boolean disqualifyOnEarlyTermination = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "deadline_convention", nullable = false, length = 32)
    @Builder.Default
    private DeadlineConvention deadlineConvention = DeadlineConvention.END_OF_DAY;

    @Column(name = "time_zone", nullable = false, length = 32)
    @Builder.Default
    private String timeZone = "UTC";

    @Column(name = "description", length = 512)
    private String description;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

