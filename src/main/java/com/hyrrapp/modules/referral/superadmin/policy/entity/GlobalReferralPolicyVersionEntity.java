package com.hyrrapp.modules.referral.superadmin.policy.entity;

import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "global_referral_policy_versions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_grp_version", columnNames = {"policy_id", "version_number"})
        },
        indexes = {
                @Index(name = "idx_grpv_policy_id", columnList = "policy_id"),
                @Index(name = "idx_grpv_key_ver", columnList = "policy_key, version_number"),
                @Index(name = "idx_grpv_status", columnList = "status"),
                @Index(name = "idx_grpv_effective", columnList = "status, effective_from, effective_until")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GlobalReferralPolicyVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private GlobalReferralPolicyEntity policy;

    @Column(name = "policy_key", nullable = false, length = 64)
    private String policyKey;

    @Column(name = "version_number", nullable = false)
    @Builder.Default
    private Integer versionNumber = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private GlobalPolicyStatus status = GlobalPolicyStatus.DRAFT;

    @Column(name = "change_rationale", columnDefinition = "TEXT")
    private String changeRationale;

    // =========================================================================
    // 1. ELIGIBILITY & ATTRIBUTION CONTROLS
    // =========================================================================

    @Column(name = "cooling_off_period_days", nullable = false)
    @Builder.Default
    private Integer coolingOffPeriodDays = 180;

    @Column(name = "attribution_window_days", nullable = false)
    @Builder.Default
    private Integer attributionWindowDays = 90;

    @Column(name = "probation_period_days", nullable = false)
    @Builder.Default
    private Integer probationPeriodDays = 90;

    @Column(name = "allow_external_sourcers", nullable = false)
    @Builder.Default
    private Boolean allowExternalSourcers = false;

    @Column(name = "require_email_domain_match", nullable = false)
    @Builder.Default
    private Boolean requireEmailDomainMatch = true;

    @Column(name = "attribution_model", nullable = false, length = 32)
    @Builder.Default
    private String attributionModel = "FIRST_TOUCH";

    @Column(name = "max_campaign_duration_days", nullable = false)
    @Builder.Default
    private Integer maxCampaignDurationDays = 365;

    @Column(name = "require_job_association", nullable = false)
    @Builder.Default
    private Boolean requireJobAssociation = true;

    // =========================================================================
    // 2. HIRR CREDITS REWARD REWARD QUANTITIES (Strictly HC, non-monetary)
    // =========================================================================

    @Column(name = "base_reward_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal baseRewardCredits = BigDecimal.ZERO;

    @Column(name = "interview_micro_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal interviewMicroCredits = BigDecimal.ZERO;

    @Column(name = "hiring_milestone_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal hiringMilestoneCredits = BigDecimal.ZERO;

    @Column(name = "max_credit_cap", precision = 16, scale = 2)
    private BigDecimal maxCreditCap;

    // =========================================================================
    // 3. MATURATION & EXPIRATION CONTROLS
    // =========================================================================

    @Column(name = "retention_days", nullable = false)
    @Builder.Default
    private Integer retentionDays = 90;

    @Column(name = "expiration_days", nullable = false)
    @Builder.Default
    private Integer expirationDays = 365;

    @Column(name = "expiration_policy_type", nullable = false, length = 48)
    @Builder.Default
    private String expirationPolicyType = "DAYS_FROM_AVAILABILITY";

    // =========================================================================
    // 4. EFFECTIVE PERIOD
    // =========================================================================

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_until")
    private LocalDateTime effectiveUntil;

    // =========================================================================
    // 5. AUDIT & METADATA
    // =========================================================================

    @Column(name = "published_by_user_id")
    private Long publishedByUserId;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "retired_by_user_id")
    private Long retiredByUserId;

    @Column(name = "retired_at")
    private LocalDateTime retiredAt;

    @Column(name = "version_checksum", length = 64)
    private String versionChecksum;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * Calculates the deterministic cryptographic SHA-256 checksum of policy terms.
     */
    public String calculateChecksum() {
        String canonicalTerms = String.join(":",
                String.valueOf(policyKey),
                String.valueOf(versionNumber),
                String.valueOf(coolingOffPeriodDays),
                String.valueOf(attributionWindowDays),
                String.valueOf(probationPeriodDays),
                String.valueOf(allowExternalSourcers),
                String.valueOf(requireEmailDomainMatch),
                String.valueOf(attributionModel),
                String.valueOf(maxCampaignDurationDays),
                String.valueOf(requireJobAssociation),
                baseRewardCredits != null ? baseRewardCredits.stripTrailingZeros().toPlainString() : "0",
                interviewMicroCredits != null ? interviewMicroCredits.stripTrailingZeros().toPlainString() : "0",
                hiringMilestoneCredits != null ? hiringMilestoneCredits.stripTrailingZeros().toPlainString() : "0",
                maxCreditCap != null ? maxCreditCap.stripTrailingZeros().toPlainString() : "NONE",
                String.valueOf(retentionDays),
                String.valueOf(expirationDays),
                String.valueOf(expirationPolicyType),
                String.valueOf(effectiveFrom),
                String.valueOf(effectiveUntil)
        );

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonicalTerms.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 digest algorithm unavailable", e);
        }
    }
}

