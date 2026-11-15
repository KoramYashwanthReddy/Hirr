package com.hyrrapp.modules.jobs.responsiveness.entity;

import com.hyrrapp.modules.jobs.responsiveness.enums.PublicDisplayMode;
import com.hyrrapp.modules.jobs.responsiveness.enums.ResponsivenessEvidenceSufficiency;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Module 38: Materialized / audit snapshot of historical responsiveness aggregation.
 */
@Entity
@Table(name = "recruiter_responsiveness_snapshots", indexes = {
        @Index(name = "idx_rrs_company_window", columnList = "company_id, observation_window_days"),
        @Index(name = "idx_rrs_job_window", columnList = "job_id, observation_window_days"),
        @Index(name = "idx_rrs_calculated_at", columnList = "calculated_at"),
        @Index(name = "idx_rrs_expires_at", columnList = "expires_at")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterResponsivenessSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "observation_window_days", nullable = false)
    @Builder.Default
    private Integer observationWindowDays = 180;

    @Column(name = "total_applications_observed", nullable = false)
    @Builder.Default
    private Integer totalApplicationsObserved = 0;

    @Column(name = "eligible_applications_count", nullable = false)
    @Builder.Default
    private Integer eligibleApplicationsCount = 0;

    @Column(name = "responded_applications_count", nullable = false)
    @Builder.Default
    private Integer respondedApplicationsCount = 0;

    @Column(name = "unanswered_applications_count", nullable = false)
    @Builder.Default
    private Integer unansweredApplicationsCount = 0;

    @Column(name = "withdrawn_applications_count", nullable = false)
    @Builder.Default
    private Integer withdrawnApplicationsCount = 0;

    @Column(name = "response_rate_pct", precision = 5, scale = 2)
    private BigDecimal responseRatePct;

    @Column(name = "median_response_days", precision = 6, scale = 2)
    private BigDecimal medianResponseDays;

    @Column(name = "median_response_hours", precision = 7, scale = 2)
    private BigDecimal medianResponseHours;

    @Column(name = "average_response_days", precision = 6, scale = 2)
    private BigDecimal averageResponseDays;

    @Column(name = "average_response_hours", precision = 7, scale = 2)
    private BigDecimal averageResponseHours;

    @Column(name = "compliance_rate_pct", precision = 5, scale = 2)
    private BigDecimal complianceRatePct;

    @Enumerated(EnumType.STRING)
    @Column(name = "evidence_sufficiency", nullable = false, length = 30)
    private ResponsivenessEvidenceSufficiency evidenceSufficiency;

    @Enumerated(EnumType.STRING)
    @Column(name = "public_display_mode", nullable = false, length = 30)
    private PublicDisplayMode publicDisplayMode;

    @Column(name = "is_publicly_displayable", nullable = false)
    @Builder.Default
    private Boolean isPubliclyDisplayable = false;

    @Column(name = "evidence_caveat_text", columnDefinition = "TEXT")
    private String evidenceCaveatText;

    @Column(name = "methodology_version", nullable = false, length = 20)
    @Builder.Default
    private String methodologyVersion = "v38.1.0";

    @Column(name = "calculated_at", nullable = false)
    @Builder.Default
    private LocalDateTime calculatedAt = LocalDateTime.now();

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @PrePersist
    protected void onPrePersist() {
        if (this.calculatedAt == null) this.calculatedAt = LocalDateTime.now();
        if (this.expiresAt == null) this.expiresAt = this.calculatedAt.plusHours(6);
    }
}

