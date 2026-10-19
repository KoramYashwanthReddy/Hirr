package com.hyrrapp.modules.recommendation.analytics.dto;

import com.hyrrapp.modules.recommendation.analytics.model.SampleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Observational comparison between two recommendation ranking algorithm versions.
 * Note: Observational comparisons must not be conflated with randomized A/B experiments.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RankingVersionComparisonDto {

    private String baselineVersion;
    private String candidateVersion;

    private int baselineSampleCount;
    private int candidateSampleCount;

    // Metrics Comparison
    private double baselineCtr;
    private double candidateCtr;
    private double ctrDeltaPercentage;

    private double baselinePrecisionAtK;
    private double candidatePrecisionAtK;
    private double precisionDeltaPercentage;

    private double baselineNdcgAtK;
    private double candidateNdcgAtK;
    private double ndcgDeltaPercentage;

    private double baselineMrr;
    private double candidateMrr;
    private double mrrDeltaPercentage;

    private double baselineDiversity;
    private double candidateDiversity;
    private double diversityDeltaPercentage;

    private double baselineFreshnessRate;
    private double candidateFreshnessRate;
    private double freshnessDeltaPercentage;

    private SampleStatus sampleStatus;
    private boolean isStatisticallyConclusive;
    private String experimentalNotice;
    private LocalDateTime comparedAt;
}
