package com.hyrrapp.modules.support.quality.service.impl;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.quality.dto.AgentScorecardDto;
import com.hyrrapp.modules.support.quality.entity.QualityCriterionResponseEntity;
import com.hyrrapp.modules.support.quality.entity.QualityReviewEntity;
import com.hyrrapp.modules.support.quality.repository.QualityCriterionResponseRepository;
import com.hyrrapp.modules.support.quality.repository.QualityReviewRepository;
import com.hyrrapp.modules.support.quality.service.AgentScorecardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentScorecardServiceImpl implements AgentScorecardService {

    private final QualityReviewRepository reviewRepository;
    private final QualityCriterionResponseRepository responseRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public AgentScorecardDto getAgentScorecard(Long agentId, String reportingPeriod, LocalDateTime customStart, LocalDateTime customEnd) {
        String period = (reportingPeriod != null && !reportingPeriod.isBlank()) ? reportingPeriod.toUpperCase() : "LAST_30_DAYS";

        LocalDateTime start;
        LocalDateTime end = LocalDateTime.now();

        switch (period) {
            case "CURRENT_MONTH":
                LocalDate firstOfMonth = LocalDate.now().with(TemporalAdjusters.firstDayOfMonth());
                start = firstOfMonth.atStartOfDay();
                break;
            case "PREVIOUS_MONTH":
                LocalDate prevMonth = LocalDate.now().minusMonths(1);
                start = prevMonth.with(TemporalAdjusters.firstDayOfMonth()).atStartOfDay();
                end = prevMonth.with(TemporalAdjusters.lastDayOfMonth()).atTime(LocalTime.MAX);
                break;
            case "LAST_90_DAYS":
                start = end.minusDays(90);
                break;
            case "CUSTOM":
                start = customStart != null ? customStart : end.minusDays(30);
                end = customEnd != null ? customEnd : LocalDateTime.now();
                break;
            case "LAST_30_DAYS":
            default:
                start = end.minusDays(30);
                break;
        }

        String agentName = userRepository.findById(agentId)
                .map(u -> (u.getFirstName() != null ? u.getFirstName() + " " : "") + (u.getLastName() != null ? u.getLastName() : ""))
                .filter(s -> !s.isBlank())
                .orElse("Support Agent #" + agentId);

        // Fetch eligible reviews (only APPROVED or SUBMITTED)
        List<QualityReviewEntity> eligibleReviews = reviewRepository.findEligibleReviewsForAgentScorecard(agentId, start, end);

        if (eligibleReviews.isEmpty()) {
            return AgentScorecardDto.builder()
                    .agentId(agentId)
                    .agentName(agentName)
                    .reportingPeriod(period)
                    .periodStart(start)
                    .periodEnd(end)
                    .totalEligibleReviews(0)
                    .averageQualityScore(null) // Explicitly null to distinguish from 0.0
                    .medianQualityScore(null)
                    .passRatePercentage(null)
                    .criticalFailuresCount(0)
                    .criticalFailureRate(0.0)
                    .insufficientData(true)
                    .categoryAverages(Collections.emptyMap())
                    .accuracyDistribution(Collections.emptyMap())
                    .reviewStatusCounts(Collections.emptyMap())
                    .build();
        }

        int total = eligibleReviews.size();
        List<Double> scores = eligibleReviews.stream()
                .map(QualityReviewEntity::getFinalScore)
                .filter(Objects::nonNull)
                .sorted()
                .collect(Collectors.toList());

        double avgScore = scores.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        avgScore = BigDecimal.valueOf(avgScore).setScale(2, RoundingMode.HALF_UP).doubleValue();

        double medianScore = 0.0;
        if (!scores.isEmpty()) {
            int mid = scores.size() / 2;
            medianScore = (scores.size() % 2 == 1)
                    ? scores.get(mid)
                    : (scores.get(mid - 1) + scores.get(mid)) / 2.0;
            medianScore = BigDecimal.valueOf(medianScore).setScale(2, RoundingMode.HALF_UP).doubleValue();
        }

        long passedCount = eligibleReviews.stream().filter(r -> Boolean.TRUE.equals(r.getPassed())).count();
        double passRate = BigDecimal.valueOf(((double) passedCount / (double) total) * 100.0).setScale(2, RoundingMode.HALF_UP).doubleValue();

        int critFailCount = (int) eligibleReviews.stream().filter(r -> Boolean.TRUE.equals(r.getCriticalFailure())).count();
        double critFailRate = BigDecimal.valueOf(((double) critFailCount / (double) total) * 100.0).setScale(2, RoundingMode.HALF_UP).doubleValue();

        Map<String, Integer> accuracyDist = new HashMap<>();
        Map<String, Integer> statusCounts = new HashMap<>();
        for (var r : eligibleReviews) {
            String acc = r.getResolutionAccuracy() != null ? r.getResolutionAccuracy() : "ACCURATE";
            accuracyDist.put(acc, accuracyDist.getOrDefault(acc, 0) + 1);

            String st = r.getStatus();
            statusCounts.put(st, statusCounts.getOrDefault(st, 0) + 1);
        }

        // Calculate Category Averages across all responses in these reviews
        Map<String, List<Double>> categoryPercentages = new HashMap<>();
        for (var r : eligibleReviews) {
            List<QualityCriterionResponseEntity> resps = responseRepository.findByReview_ReviewId(r.getReviewId());
            for (var resp : resps) {
                if (Boolean.TRUE.equals(resp.getIsNotApplicable()) || resp.getMaxPoints() <= 0.0) continue;
                double pct = (resp.getAwardedPoints() / resp.getMaxPoints()) * 100.0;
                categoryPercentages.computeIfAbsent(resp.getCriterionCategory(), k -> new ArrayList<>()).add(pct);
            }
        }

        Map<String, Double> categoryAverages = new HashMap<>();
        for (var entry : categoryPercentages.entrySet()) {
            double cAvg = entry.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            categoryAverages.put(entry.getKey(), BigDecimal.valueOf(cAvg).setScale(2, RoundingMode.HALF_UP).doubleValue());
        }

        return AgentScorecardDto.builder()
                .agentId(agentId)
                .agentName(agentName)
                .reportingPeriod(period)
                .periodStart(start)
                .periodEnd(end)
                .totalEligibleReviews(total)
                .averageQualityScore(avgScore)
                .medianQualityScore(medianScore)
                .passRatePercentage(passRate)
                .criticalFailuresCount(critFailCount)
                .criticalFailureRate(critFailRate)
                .insufficientData(false)
                .categoryAverages(categoryAverages)
                .accuracyDistribution(accuracyDist)
                .reviewStatusCounts(statusCounts)
                .build();
    }
}

