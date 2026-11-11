package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.PolicyVersionStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_policy_versions",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_ref_policy_company_code_version",
                        columnNames = {"company_id", "policy_code", "version_number"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralPolicyVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "policy_code", nullable = false, length = 64)
    private String policyCode;

    @Column(name = "policy_name", nullable = false, length = 255)
    private String policyName;

    @Column(name = "version_number", nullable = false)
    @Builder.Default
    private Integer versionNumber = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private PolicyVersionStatus status = PolicyVersionStatus.DRAFT;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "cooling_off_period_days", nullable = false)
    @Builder.Default
    private Integer coolingOffPeriodDays = 180;

    @Column(name = "attribution_window_days", nullable = false)
    @Builder.Default
    private Integer attributionWindowDays = 90;

    @Column(name = "probation_period_days", nullable = false)
    @Builder.Default
    private Integer probationPeriodDays = 90;

    @Column(name = "require_campaign_approval", nullable = false)
    @Builder.Default
    private Boolean requireCampaignApproval = true;

    @Column(name = "enforce_separation_of_duties", nullable = false)
    @Builder.Default
    private Boolean enforceSeparationOfDuties = true;

    @Column(name = "allow_external_sourcers", nullable = false)
    @Builder.Default
    private Boolean allowExternalSourcers = false;

    @Column(name = "require_email_domain_match", nullable = false)
    @Builder.Default
    private Boolean requireEmailDomainMatch = true;

    @Column(name = "max_annual_bounty_payout", precision = 14, scale = 2)
    private BigDecimal maxAnnualBountyPayout;

    @Column(name = "max_campaign_duration_days")
    @Builder.Default
    private Integer maxCampaignDurationDays = 365;

    @Column(name = "require_job_association", nullable = false)
    @Builder.Default
    private Boolean requireJobAssociation = true;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "published_by_user_id")
    private Long publishedByUserId;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "retired_by_user_id")
    private Long retiredByUserId;

    @Column(name = "retired_at")
    private LocalDateTime retiredAt;

    @Column(name = "policy_checksum", length = 64)
    private String policyChecksum;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.status == null) {
            this.status = PolicyVersionStatus.DRAFT;
        }
        if (this.versionNumber == null) {
            this.versionNumber = 1;
        }
        if (this.coolingOffPeriodDays == null) {
            this.coolingOffPeriodDays = 180;
        }
        if (this.attributionWindowDays == null) {
            this.attributionWindowDays = 90;
        }
        if (this.probationPeriodDays == null) {
            this.probationPeriodDays = 90;
        }
        if (this.requireCampaignApproval == null) {
            this.requireCampaignApproval = true;
        }
        if (this.enforceSeparationOfDuties == null) {
            this.enforceSeparationOfDuties = true;
        }
        if (this.allowExternalSourcers == null) {
            this.allowExternalSourcers = false;
        }
        if (this.requireEmailDomainMatch == null) {
            this.requireEmailDomainMatch = true;
        }
        if (this.requireJobAssociation == null) {
            this.requireJobAssociation = true;
        }
        if (this.maxCampaignDurationDays == null) {
            this.maxCampaignDurationDays = 365;
        }
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Calculates the deterministic SHA-256 cryptographic checksum of canonical policy terms.
     */
    public String calculateChecksum() {
        String canonicalTerms = String.join(":",
                String.valueOf(companyId),
                String.valueOf(policyCode),
                String.valueOf(versionNumber),
                String.valueOf(coolingOffPeriodDays),
                String.valueOf(attributionWindowDays),
                String.valueOf(probationPeriodDays),
                String.valueOf(requireCampaignApproval),
                String.valueOf(enforceSeparationOfDuties),
                String.valueOf(allowExternalSourcers),
                String.valueOf(requireEmailDomainMatch),
                String.valueOf(maxAnnualBountyPayout != null ? maxAnnualBountyPayout.stripTrailingZeros().toPlainString() : "NULL"),
                String.valueOf(maxCampaignDurationDays),
                String.valueOf(requireJobAssociation)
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
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}

