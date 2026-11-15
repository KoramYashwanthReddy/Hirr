package com.hyrrapp.modules.jobs.responsiveness.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.jobs.responsiveness.enums.PublicDisplayMode;
import com.hyrrapp.modules.jobs.responsiveness.enums.ResponsivenessEvidenceSufficiency;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Module 38: Exhaustive responsiveness measurement detail DTO.
 * Explicitly breaks down eligible, responded, and unanswered applications,
 * distinguishes median and average calculations, and exposes evidence sufficiency rules.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResponsivenessMeasurementDetailDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private Long companyId;
    private String companyName;

    // Observation population parameters
    private Integer observationWindowDays;
    private LocalDateTime observationWindowStart;
    private LocalDateTime observationWindowEnd;

    // Volume breakdown
    private Integer totalApplicationsInWindow;
    private Integer eligibleApplicationsCount;
    private Integer respondedApplicationsCount;
    private Integer unansweredApplicationsCount;
    private Integer withdrawnApplicationsCount;

    // Rate calculations
    private Double responseRatePct;

    // Time-to-First-Response statistics (computed only over responded applications)
    private Double medianFirstResponseDays;
    private Double medianFirstResponseHours;
    private Double averageFirstResponseDays;
    private Double averageFirstResponseHours;

    // Commitment comparison (if active commitment exists)
    private Double complianceRatePct;
    private String commitmentStatus;
    private String commitmentTargetFormatted;

    // Evidence sufficiency & confidence rules
    private ResponsivenessEvidenceSufficiency evidenceSufficiency;
    private String evidenceSufficiencyLabel;
    private PublicDisplayMode publicDisplayMode;
    private Boolean isPubliclyDisplayable;
    private String evidenceCaveatText;
    private String methodologyExplanation;

    private LocalDateTime calculatedAt;
}

