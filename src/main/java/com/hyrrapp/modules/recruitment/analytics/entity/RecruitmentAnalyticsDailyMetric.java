package com.hyrrapp.modules.recruitment.analytics.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Pre-aggregated daily recruitment read-model snapshot (Module 35).
 * Enables sub-millisecond funnel, conversion, and operational trend queries
 * without performing repetitive multi-table joins or table scans.
 */
@Entity
@Table(
        name = "recruitment_analytics_daily_metrics",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_recruitment_daily_company_date", columnNames = {"company_id", "metric_date"})
        },
        indexes = {
                @Index(name = "idx_recruitment_daily_company_date", columnList = "company_id, metric_date"),
                @Index(name = "idx_recruitment_daily_date", columnList = "metric_date")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentAnalyticsDailyMetric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "metric_date", nullable = false)
    private LocalDate metricDate;

    @Builder.Default
    @Column(name = "applications_received", nullable = false)
    private int applicationsReceived = 0;

    @Builder.Default
    @Column(name = "screenings_completed", nullable = false)
    private int screeningsCompleted = 0;

    @Builder.Default
    @Column(name = "interviews_scheduled", nullable = false)
    private int interviewsScheduled = 0;

    @Builder.Default
    @Column(name = "interviews_completed", nullable = false)
    private int interviewsCompleted = 0;

    @Builder.Default
    @Column(name = "interviews_cancelled", nullable = false)
    private int interviewsCancelled = 0;

    @Builder.Default
    @Column(name = "offers_generated", nullable = false)
    private int offersGenerated = 0;

    @Builder.Default
    @Column(name = "offers_delivered", nullable = false)
    private int offersDelivered = 0;

    @Builder.Default
    @Column(name = "offers_accepted", nullable = false)
    private int offersAccepted = 0;

    @Builder.Default
    @Column(name = "offers_rejected", nullable = false)
    private int offersRejected = 0;

    @Builder.Default
    @Column(name = "offers_expired", nullable = false)
    private int offersExpired = 0;

    @Builder.Default
    @Column(name = "hires_confirmed", nullable = false)
    private int hiresConfirmed = 0;

    @Builder.Default
    @Column(name = "rejections_issued", nullable = false)
    private int rejectionsIssued = 0;

    @Builder.Default
    @Column(name = "withdrawals_recorded", nullable = false)
    private int withdrawalsRecorded = 0;

    @Builder.Default
    @Column(name = "avg_time_to_interview_hours", precision = 10, scale = 2)
    private BigDecimal avgTimeToInterviewHours = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "avg_time_to_offer_hours", precision = 10, scale = 2)
    private BigDecimal avgTimeToOfferHours = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "avg_time_to_hire_hours", precision = 10, scale = 2)
    private BigDecimal avgTimeToHireHours = BigDecimal.ZERO;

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

