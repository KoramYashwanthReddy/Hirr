package com.hyrrapp.modules.support.experience.service.impl;

import com.hyrrapp.modules.support.experience.dto.*;
import com.hyrrapp.modules.support.experience.entity.FeedbackResponseEntity;
import com.hyrrapp.modules.support.experience.entity.RepeatContactEntity;
import com.hyrrapp.modules.support.experience.repository.FeedbackInvitationRepository;
import com.hyrrapp.modules.support.experience.repository.FeedbackResponseRepository;
import com.hyrrapp.modules.support.experience.repository.RepeatContactRepository;
import com.hyrrapp.modules.support.experience.service.CustomerExperienceAnalyticsService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerExperienceAnalyticsServiceImpl implements CustomerExperienceAnalyticsService {

    private final FeedbackResponseRepository responseRepository;
    private final FeedbackInvitationRepository invitationRepository;
    private final RepeatContactRepository repeatContactRepository;
    private final SupportTicketService ticketService;

    @Override
    @Transactional(readOnly = true)
    public Double calculateAverageCsat(String companyId, LocalDateTime start, LocalDateTime end) {
        LocalDateTime s = (start != null) ? start : LocalDateTime.now().minusDays(30);
        LocalDateTime e = (end != null) ? end : LocalDateTime.now();

        Double avg = responseRepository.calculateAverageNormalizedCsat(companyId, s, e);
        if (avg == null) return null;
        return BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    @Override
    @Transactional(readOnly = true)
    public Double calculateCsatPositiveRate(String companyId, LocalDateTime start, LocalDateTime end) {
        LocalDateTime s = (start != null) ? start : LocalDateTime.now().minusDays(30);
        LocalDateTime e = (end != null) ? end : LocalDateTime.now();

        List<FeedbackResponseEntity> responses = responseRepository.findResponsesForPeriod(companyId, s, e);
        if (responses.isEmpty()) return null;

        long positiveCount = responses.stream()
                .filter(r -> r.getNormalizedCsatScore() != null && r.getNormalizedCsatScore() >= 75.0)
                .count();

        double rate = ((double) positiveCount / (double) responses.size()) * 100.0;
        return BigDecimal.valueOf(rate).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerEffortAnalyticsDto getCustomerEffortAnalytics(String companyId, LocalDateTime start, LocalDateTime end) {
        LocalDateTime s = (start != null) ? start : LocalDateTime.now().minusDays(30);
        LocalDateTime e = (end != null) ? end : LocalDateTime.now();

        List<FeedbackResponseEntity> responses = responseRepository.findResponsesForPeriod(companyId, s, e);
        long sampleSize = responses.stream().filter(r -> r.getNormalizedCesScore() != null).count();

        if (sampleSize == 0) {
            return CustomerEffortAnalyticsDto.builder()
                    .averageScore(null)
                    .normalizedScore(null)
                    .configuredDirection("HIGHER_IS_EASIER")
                    .directionExplanation("No feedback responses collected yet for this period.")
                    .sampleSize(0L)
                    .scoreDistribution(Collections.emptyMap())
                    .categoryAverages(Collections.emptyMap())
                    .insufficientData(true)
                    .build();
        }

        Double avgNormalized = responseRepository.calculateAverageNormalizedCes(companyId, s, e);
        double normRounded = avgNormalized != null
                ? BigDecimal.valueOf(avgNormalized).setScale(2, RoundingMode.HALF_UP).doubleValue()
                : 0.0;

        double rawAvg = responses.stream()
                .map(FeedbackResponseEntity::getRawCesScore)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.0);
        double rawRounded = BigDecimal.valueOf(rawAvg).setScale(2, RoundingMode.HALF_UP).doubleValue();

        Map<Integer, Long> scoreDist = new HashMap<>();
        for (FeedbackResponseEntity r : responses) {
            if (r.getRawCesScore() != null) {
                int roundedScore = (int) Math.round(r.getRawCesScore());
                scoreDist.put(roundedScore, scoreDist.getOrDefault(roundedScore, 0L) + 1L);
            }
        }

        return CustomerEffortAnalyticsDto.builder()
                .averageScore(rawRounded)
                .normalizedScore(normRounded)
                .configuredDirection("HIGHER_IS_EASIER")
                .directionExplanation("Calculated where 100% represents minimal customer effort (maximum ease of resolution).")
                .sampleSize(sampleSize)
                .scoreDistribution(scoreDist)
                .categoryAverages(Collections.emptyMap())
                .insufficientData(sampleSize < 3)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public RepeatContactAnalyticsDto getRepeatContactAnalytics(String companyId, LocalDateTime start, LocalDateTime end) {
        LocalDateTime s = (start != null) ? start : LocalDateTime.now().minusDays(30);
        LocalDateTime e = (end != null) ? end : LocalDateTime.now();

        List<RepeatContactEntity> repeatContacts = repeatContactRepository.findRepeatContactsForPeriod(companyId, s, e);
        long repeatCount = repeatContacts.stream().filter(rc -> !"DISMISSED".equals(rc.getStatus())).count();

        // Count total eligible tickets in period
        List<TicketDto> allTickets = ticketService.getAllTickets();
        long eligibleContacts = allTickets.stream()
                .filter(t -> companyId == null || companyId.equals(t.getCompanyId()))
                .count();

        if (eligibleContacts == 0) {
            return RepeatContactAnalyticsDto.builder()
                    .eligibleCustomerContacts(0L)
                    .classifiedRepeatContacts(0L)
                    .repeatContactRate(null)
                    .averageElapsedHours(null)
                    .confirmedResolutionFailures(0L)
                    .matchingMethodDistribution(Collections.emptyMap())
                    .confidenceDistribution(Collections.emptyMap())
                    .categoryDistribution(Collections.emptyMap())
                    .insufficientData(true)
                    .build();
        }

        double rate = ((double) repeatCount / (double) eligibleContacts) * 100.0;
        double roundedRate = BigDecimal.valueOf(rate).setScale(2, RoundingMode.HALF_UP).doubleValue();

        double avgElapsed = repeatContacts.stream()
                .map(RepeatContactEntity::getElapsedHours)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.0);
        double roundedElapsed = BigDecimal.valueOf(avgElapsed).setScale(2, RoundingMode.HALF_UP).doubleValue();

        long confirmedFailures = repeatContacts.stream()
                .filter(rc -> Boolean.TRUE.equals(rc.getIsResolutionFailure()))
                .count();

        Map<String, Long> methodDist = repeatContacts.stream()
                .filter(rc -> rc.getMatchingMethod() != null)
                .collect(Collectors.groupingBy(RepeatContactEntity::getMatchingMethod, Collectors.counting()));

        Map<String, Long> confDist = repeatContacts.stream()
                .filter(rc -> rc.getMatchingConfidence() != null)
                .collect(Collectors.groupingBy(RepeatContactEntity::getMatchingConfidence, Collectors.counting()));

        return RepeatContactAnalyticsDto.builder()
                .eligibleCustomerContacts(eligibleContacts)
                .classifiedRepeatContacts(repeatCount)
                .repeatContactRate(roundedRate)
                .averageElapsedHours(roundedElapsed)
                .confirmedResolutionFailures(confirmedFailures)
                .matchingMethodDistribution(methodDist)
                .confidenceDistribution(confDist)
                .categoryDistribution(Collections.emptyMap())
                .insufficientData(eligibleContacts < 3)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Double calculateResponseRate(String companyId, LocalDateTime start, LocalDateTime end) {
        LocalDateTime s = (start != null) ? start : LocalDateTime.now().minusDays(30);
        LocalDateTime e = (end != null) ? end : LocalDateTime.now();

        long sentInvitations = invitationRepository.countEligibleSentInvitations(companyId, s, e);
        if (sentInvitations == 0) {
            return null; // Denominator zero => null/no-data
        }

        long completedResponses = responseRepository.countCompletedResponses(companyId, s, e);
        double rate = ((double) completedResponses / (double) sentInvitations) * 100.0;
        return BigDecimal.valueOf(rate).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SatisfactionTrendDto> getTrends(String companyId, LocalDateTime start, LocalDateTime end, String interval) {
        LocalDateTime s = (start != null) ? start : LocalDateTime.now().minusDays(30);
        LocalDateTime e = (end != null) ? end : LocalDateTime.now();

        List<FeedbackResponseEntity> responses = responseRepository.findResponsesForPeriod(companyId, s, e);
        List<RepeatContactEntity> repeatContacts = repeatContactRepository.findRepeatContactsForPeriod(companyId, s, e);

        // Group responses by day
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        Map<String, List<FeedbackResponseEntity>> byDay = responses.stream()
                .collect(Collectors.groupingBy(r -> r.getSubmittedAt().format(dtf)));

        Map<String, Long> repeatsByDay = repeatContacts.stream()
                .collect(Collectors.groupingBy(rc -> rc.getDetectionTimestamp().format(dtf), Collectors.counting()));

        List<SatisfactionTrendDto> trends = new ArrayList<>();
        LocalDate curr = s.toLocalDate();
        LocalDate endDay = e.toLocalDate();

        while (!curr.isAfter(endDay)) {
            String dayKey = curr.format(dtf);
            List<FeedbackResponseEntity> dayResps = byDay.getOrDefault(dayKey, Collections.emptyList());

            Double dayCsat = null;
            Double dayCes = null;
            if (!dayResps.isEmpty()) {
                double avgCsat = dayResps.stream()
                        .map(FeedbackResponseEntity::getNormalizedCsatScore)
                        .filter(Objects::nonNull)
                        .mapToDouble(Double::doubleValue)
                        .average().orElse(0.0);
                dayCsat = BigDecimal.valueOf(avgCsat).setScale(2, RoundingMode.HALF_UP).doubleValue();

                double avgCes = dayResps.stream()
                        .map(FeedbackResponseEntity::getNormalizedCesScore)
                        .filter(Objects::nonNull)
                        .mapToDouble(Double::doubleValue)
                        .average().orElse(0.0);
                dayCes = BigDecimal.valueOf(avgCes).setScale(2, RoundingMode.HALF_UP).doubleValue();
            }

            long dayRepeats = repeatsByDay.getOrDefault(dayKey, 0L);

            trends.add(SatisfactionTrendDto.builder()
                    .periodLabel(dayKey)
                    .averageCsat(dayCsat)
                    .averageCes(dayCes)
                    .responseCount((long) dayResps.size())
                    .repeatContactCount(dayRepeats)
                    .build());

            curr = curr.plusDays(1);
        }

        return trends;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryBreakdownDto> getCategoryBreakdowns(String companyId, LocalDateTime start, LocalDateTime end) {
        LocalDateTime s = (start != null) ? start : LocalDateTime.now().minusDays(30);
        LocalDateTime e = (end != null) ? end : LocalDateTime.now();

        List<FeedbackResponseEntity> responses = responseRepository.findResponsesForPeriod(companyId, s, e);
        List<RepeatContactEntity> repeats = repeatContactRepository.findRepeatContactsForPeriod(companyId, s, e);

        // Pre-fetch tickets to map category
        Map<String, String> ticketCategoryMap = new HashMap<>();
        for (var t : ticketService.getAllTickets()) {
            String cat = t.getCategoryName() != null ? t.getCategoryName() : (t.getCategoryCode() != null ? t.getCategoryCode() : "General Support");
            ticketCategoryMap.put(t.getPublicReference(), cat);
        }

        Map<String, List<FeedbackResponseEntity>> byCat = new HashMap<>();
        for (var r : responses) {
            String cat = ticketCategoryMap.getOrDefault(r.getTicketReference(), "General Support");
            byCat.computeIfAbsent(cat, k -> new ArrayList<>()).add(r);
        }

        Map<String, Long> repeatsByCat = new HashMap<>();
        for (var rc : repeats) {
            String cat = ticketCategoryMap.getOrDefault(rc.getSubsequentTicketReference(), "General Support");
            repeatsByCat.put(cat, repeatsByCat.getOrDefault(cat, 0L) + 1L);
        }

        List<CategoryBreakdownDto> result = new ArrayList<>();
        for (var entry : byCat.entrySet()) {
            String cat = entry.getKey();
            List<FeedbackResponseEntity> catResps = entry.getValue();

            double avgCsat = catResps.stream()
                    .map(FeedbackResponseEntity::getNormalizedCsatScore)
                    .filter(Objects::nonNull)
                    .mapToDouble(Double::doubleValue)
                    .average().orElse(0.0);
            avgCsat = BigDecimal.valueOf(avgCsat).setScale(2, RoundingMode.HALF_UP).doubleValue();

            double avgCes = catResps.stream()
                    .map(FeedbackResponseEntity::getNormalizedCesScore)
                    .filter(Objects::nonNull)
                    .mapToDouble(Double::doubleValue)
                    .average().orElse(0.0);
            avgCes = BigDecimal.valueOf(avgCes).setScale(2, RoundingMode.HALF_UP).doubleValue();

            long repCount = repeatsByCat.getOrDefault(cat, 0L);
            double repRate = catResps.isEmpty() ? 0.0 : ((double) repCount / (double) catResps.size()) * 100.0;
            repRate = BigDecimal.valueOf(repRate).setScale(2, RoundingMode.HALF_UP).doubleValue();

            result.add(CategoryBreakdownDto.builder()
                    .category(cat)
                    .averageCsat(avgCsat)
                    .averageCes(avgCes)
                    .feedbackCount((long) catResps.size())
                    .repeatContactCount(repCount)
                    .repeatContactRate(repRate)
                    .build());
        }

        return result;
    }
}

