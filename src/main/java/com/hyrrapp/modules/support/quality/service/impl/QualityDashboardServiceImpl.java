package com.hyrrapp.modules.support.quality.service.impl;

import com.hyrrapp.modules.support.quality.dto.QualityDashboardMetricsDto;
import com.hyrrapp.modules.support.quality.repository.*;
import com.hyrrapp.modules.support.quality.service.QualityDashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class QualityDashboardServiceImpl implements QualityDashboardService {

    private final QualityReviewRepository reviewRepository;
    private final QualityReviewDisputeRepository disputeRepository;
    private final QualityCalibrationSessionRepository calibrationRepository;
    private final QualityFormRepository formRepository;

    @Override
    @Transactional(readOnly = true)
    public QualityDashboardMetricsDto getDashboardMetrics() {
        long assigned = reviewRepository.countByStatus("ASSIGNED");
        long inProgress = reviewRepository.countByStatus("IN_PROGRESS");
        long submitted = reviewRepository.countByStatus("SUBMITTED");
        long disputed = disputeRepository.countByStatus("SUBMITTED") + disputeRepository.countByStatus("UNDER_ADJUDICATION");
        long approved = reviewRepository.countByStatus("APPROVED");
        long criticalFailures = reviewRepository.countByCriticalFailureTrue();
        long activeCalibrations = calibrationRepository.countByStatus("IN_PROGRESS");
        long formsCount = formRepository.count();

        Double avgScore = reviewRepository.getAverageApprovedScore();
        if (avgScore != null) {
            avgScore = BigDecimal.valueOf(avgScore).setScale(2, RoundingMode.HALF_UP).doubleValue();
        }

        Map<String, Integer> accuracyDist = new HashMap<>();
        var rawDist = reviewRepository.getAccuracyDistribution();
        if (rawDist != null) {
            for (Object[] row : rawDist) {
                if (row.length >= 2 && row[0] != null && row[1] != null) {
                    accuracyDist.put((String) row[0], ((Number) row[1]).intValue());
                }
            }
        }

        return QualityDashboardMetricsDto.builder()
                .reviewsAwaitingAssignment(assigned)
                .reviewsInProgress(inProgress)
                .reviewsAwaitingApproval(submitted)
                .disputedReviews(disputed)
                .approvedReviews(approved)
                .averageQualityScore(avgScore)
                .criticalFailuresCount(criticalFailures)
                .activeCalibrationSessions(activeCalibrations)
                .totalFormsCount(formsCount)
                .accuracyDistribution(accuracyDist)
                .build();
    }
}

