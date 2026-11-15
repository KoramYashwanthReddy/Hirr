package com.hyrrapp.modules.support.experience.service.impl;

import com.hyrrapp.modules.support.experience.dto.*;
import com.hyrrapp.modules.support.experience.entity.FeedbackResponseEntity;
import com.hyrrapp.modules.support.experience.entity.RepeatContactEntity;
import com.hyrrapp.modules.support.experience.repository.FeedbackInvitationRepository;
import com.hyrrapp.modules.support.experience.repository.FeedbackResponseRepository;
import com.hyrrapp.modules.support.experience.repository.RepeatContactRepository;
import com.hyrrapp.modules.support.experience.repository.SurveyRepository;
import com.hyrrapp.modules.support.experience.service.CustomerExperienceAnalyticsService;
import com.hyrrapp.modules.support.experience.service.CustomerExperienceDashboardService;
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
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerExperienceDashboardServiceImpl implements CustomerExperienceDashboardService {

    private final SurveyRepository surveyRepository;
    private final FeedbackInvitationRepository invitationRepository;
    private final FeedbackResponseRepository responseRepository;
    private final RepeatContactRepository repeatContactRepository;
    private final CustomerExperienceAnalyticsService analyticsService;
    private final SupportTicketService ticketService;

    @Override
    @Transactional(readOnly = true)
    public CustomerExperienceDashboardDto getDashboard(String companyId, String reportingPeriod, LocalDateTime customStart, LocalDateTime customEnd) {
        String period = (reportingPeriod != null && !reportingPeriod.isBlank()) ? reportingPeriod.toUpperCase() : "LAST_30_DAYS";

        LocalDateTime start;
        LocalDateTime end = LocalDateTime.now();

        switch (period) {
            case "CURRENT_MONTH":
                start = LocalDate.now().with(TemporalAdjusters.firstDayOfMonth()).atStartOfDay();
                break;
            case "PREVIOUS_MONTH":
                LocalDate prev = LocalDate.now().minusMonths(1);
                start = prev.with(TemporalAdjusters.firstDayOfMonth()).atStartOfDay();
                end = prev.with(TemporalAdjusters.lastDayOfMonth()).atTime(LocalTime.MAX);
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

        Double avgCsat = analyticsService.calculateAverageCsat(companyId, start, end);
        Double csatPos = analyticsService.calculateCsatPositiveRate(companyId, start, end);

        CustomerEffortAnalyticsDto cesDto = analyticsService.getCustomerEffortAnalytics(companyId, start, end);
        Double avgCes = cesDto.getNormalizedScore();

        Double respRate = analyticsService.calculateResponseRate(companyId, start, end);

        long sentInvites = invitationRepository.countEligibleSentInvitations(companyId, start, end);
        long completedResps = responseRepository.countCompletedResponses(companyId, start, end);

        RepeatContactAnalyticsDto rcDto = analyticsService.getRepeatContactAnalytics(companyId, start, end);
        Double repeatRate = rcDto.getRepeatContactRate();
        Long totalRepeats = rcDto.getClassifiedRepeatContacts();
        Long totalContacts = rcDto.getEligibleCustomerContacts();

        long activeSurveys = surveyRepository.findByStatus("PUBLISHED").size();

        List<SatisfactionTrendDto> trends = analyticsService.getTrends(companyId, start, end, "DAILY");
        List<CategoryBreakdownDto> breakdowns = analyticsService.getCategoryBreakdowns(companyId, start, end);

        // Sentiment Distribution
        List<FeedbackResponseEntity> responses = responseRepository.findResponsesForPeriod(companyId, start, end);
        Map<String, Long> sentimentDist = responses.stream()
                .collect(Collectors.groupingBy(r -> r.getSentiment() != null ? r.getSentiment() : "NEUTRAL", Collectors.counting()));

        // Repeat Reasons Distribution
        List<RepeatContactEntity> repeats = repeatContactRepository.findRepeatContactsForPeriod(companyId, start, end);
        Map<String, Long> reasonsDist = repeats.stream()
                .collect(Collectors.groupingBy(RepeatContactEntity::getMatchingMethod, Collectors.counting()));

        return CustomerExperienceDashboardDto.builder()
                .averageCsatScore(avgCsat)
                .csatPositivePercentage(csatPos)
                .averageCesScore(avgCes)
                .cesDirectionLabel(cesDto.getDirectionExplanation())
                .feedbackResponseRate(respRate)
                .totalInvitationsSent(sentInvites)
                .totalResponsesCompleted(completedResps)
                .repeatContactRate(repeatRate)
                .totalRepeatContactsDetected(totalRepeats)
                .totalContactsEvaluated(totalContacts)
                .activeSurveysCount(activeSurveys)
                .satisfactionTrends(trends)
                .categoryBreakdowns(breakdowns)
                .sentimentDistribution(sentimentDist)
                .repeatContactReasons(reasonsDist)
                .generatedAt(LocalDateTime.now())
                .build();
    }
}

