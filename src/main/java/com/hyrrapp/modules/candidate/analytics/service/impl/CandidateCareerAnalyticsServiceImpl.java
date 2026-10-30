package com.hyrrapp.modules.candidate.analytics.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.candidate.analytics.dto.*;
import com.hyrrapp.modules.candidate.analytics.entity.CandidateAnalyticsPreferences;
import com.hyrrapp.modules.candidate.analytics.repository.CandidateAnalyticsPreferencesRepository;
import com.hyrrapp.modules.candidate.analytics.service.CandidateCareerAnalyticsService;
import com.hyrrapp.modules.candidate.interviewprep.repository.CandidateInterviewPracticeSessionRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateCareerAnalyticsServiceImpl implements CandidateCareerAnalyticsService {

    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationStatusHistoryRepository statusHistoryRepository;
    private final InterviewRepository interviewRepository;
    private final JobOfferRepository jobOfferRepository;
    private final CandidateAnalyticsPreferencesRepository preferencesRepository;
    private final UserRepository userRepository;
    private final FeatureEntitlementMatrixService matrixService;
    private final CandidateInterviewPracticeSessionRepository practiceSessionRepository;

    private static final DateTimeFormatter MONTH_KEY_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final DateTimeFormatter MONTH_LABEL_FMT = DateTimeFormatter.ofPattern("MMM yyyy");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    @Transactional(readOnly = true)
    public CandidateAnalyticsOverviewDto getOverview(Long userId, AnalyticsTimeWindow window, LocalDateTime customStart, LocalDateTime customEnd) {
        verifyUserExists(userId);
        TimeRange range = resolveTimeRange(userId, window, customStart, customEnd);

        List<JobApplication> applications = getApplicationsInRange(userId, range);
        List<Interview> interviews = getInterviewsInRange(userId, range);
        List<JobOffer> offers = getOffersInRange(userId, range);
        List<ApplicationStatusHistory> histories = statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(userId, Pageable.unpaged());

        long totalApps = applications.size();
        long screeningApps = 0;
        long interviewApps = 0;
        long offerApps = 0;
        long hiredApps = 0;
        long rejectedApps = 0;
        long withdrawnApps = 0;
        long activeApps = 0;

        for (JobApplication app : applications) {
            ApplicationStatus st = app.getStatus();
            if (st == ApplicationStatus.SCREENING) screeningApps++;
            else if (st == ApplicationStatus.INTERVIEW) interviewApps++;
            else if (st == ApplicationStatus.OFFER) offerApps++;
            else if (st == ApplicationStatus.REJECTED) rejectedApps++;
            else if (st == ApplicationStatus.WITHDRAWN) withdrawnApps++;

            if (st == ApplicationStatus.APPLIED || st == ApplicationStatus.SCREENING || st == ApplicationStatus.INTERVIEW || st == ApplicationStatus.OFFER) {
                activeApps++;
            }
        }

        // Hired count derived from status, offers accepted, or status history
        hiredApps = applications.stream().filter(a -> a.getStatus() == ApplicationStatus.HIRED).count();
        if (hiredApps == 0) {
            hiredApps = offers.stream().filter(o -> o.getStatus() == OfferStatus.ACCEPTED).count();
        }

        // Rates
        long progressedCount = applications.stream().filter(a -> a.getStatus() != ApplicationStatus.APPLIED).count();
        double responseRate = totalApps > 0 ? round1Decimal((double) progressedCount / totalApps * 100.0) : 0.0;

        Set<Long> appsWithInterviews = interviews.stream()
                .filter(i -> i.getApplication() != null)
                .map(i -> i.getApplication().getId())
                .collect(Collectors.toSet());
        for (JobApplication a : applications) {
            if (a.getStatus() == ApplicationStatus.INTERVIEW || a.getStatus() == ApplicationStatus.OFFER || a.getStatus() == ApplicationStatus.HIRED) {
                appsWithInterviews.add(a.getId());
            }
        }
        double interviewRate = totalApps > 0 ? round1Decimal((double) appsWithInterviews.size() / totalApps * 100.0) : 0.0;

        Set<Long> appsWithOffers = offers.stream()
                .filter(o -> o.getApplicationId() != null)
                .map(JobOffer::getApplicationId)
                .collect(Collectors.toSet());
        for (JobApplication a : applications) {
            if (a.getStatus() == ApplicationStatus.OFFER || a.getStatus() == ApplicationStatus.HIRED) {
                appsWithOffers.add(a.getId());
            }
        }
        double offerRate = totalApps > 0 ? round1Decimal((double) appsWithOffers.size() / totalApps * 100.0) : 0.0;

        long acceptedOffers = offers.stream().filter(o -> o.getStatus() == OfferStatus.ACCEPTED).count();
        long totalOffersReceived = offers.size();
        double offerAcceptanceRate = totalOffersReceived > 0 ? round1Decimal((double) acceptedOffers / totalOffersReceived * 100.0) : (offerApps > 0 ? 0.0 : 0.0);

        // Interview breakdown
        long totalInterviews = interviews.size();
        long completedInterviews = interviews.stream().filter(i -> i.getStatus() == InterviewStatus.COMPLETED).count();
        long upcomingInterviews = interviews.stream().filter(i -> i.getStatus() == InterviewStatus.SCHEDULED).count();
        long cancelledInterviews = interviews.stream().filter(i -> i.getStatus() == InterviewStatus.CANCELLED).count();

        // Response times
        ResponseTimeMetricsDto respMetrics = calculateResponseTimes(userId, applications, histories, interviews);

        // Target progress
        CandidateAnalyticsPreferences prefs = getOrCreatePreferencesEntity(userId);
        LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long appsThisMonth = applications.stream().filter(a -> a.getCreatedAt() != null && !a.getCreatedAt().isBefore(startOfMonth)).count();
        long interviewsThisMonth = interviews.stream().filter(i -> i.getScheduledAt() != null && !i.getScheduledAt().isBefore(startOfMonth)).count();

        double appProgressPct = prefs.getTargetApplicationsMonthly() > 0 ?
                round1Decimal((double) appsThisMonth / prefs.getTargetApplicationsMonthly() * 100.0) : 100.0;
        double interviewProgressPct = prefs.getTargetInterviewsMonthly() > 0 ?
                round1Decimal((double) interviewsThisMonth / prefs.getTargetInterviewsMonthly() * 100.0) : 100.0;

        return CandidateAnalyticsOverviewDto.builder()
                .candidateId(userId)
                .timeWindow(range.windowName)
                .windowStart(range.start)
                .windowEnd(range.end)
                .totalApplications(totalApps)
                .activeApplications(activeApps)
                .screeningApplications(screeningApps)
                .interviewApplications(interviewApps)
                .offerApplications(offerApps)
                .hiredApplications(hiredApps)
                .rejectedApplications(rejectedApps)
                .withdrawnApplications(withdrawnApps)
                .responseRate(responseRate)
                .interviewRate(interviewRate)
                .offerRate(offerRate)
                .offerAcceptanceRate(offerAcceptanceRate)
                .totalInterviews(totalInterviews)
                .completedInterviews(completedInterviews)
                .upcomingInterviews(upcomingInterviews)
                .cancelledInterviews(cancelledInterviews)
                .avgDaysToFirstResponse(respMetrics.getAvgDaysToFirstResponse())
                .avgDaysToFirstInterview(respMetrics.getAvgDaysToFirstInterview())
                .avgDaysToFinalDecision(respMetrics.getAvgDaysToFinalDecision())
                .responseTimeSampleSize(respMetrics.getApplicationsWithResponse())
                .targetApplicationsMonthly(prefs.getTargetApplicationsMonthly())
                .actualApplicationsThisMonth((int) appsThisMonth)
                .applicationTargetProgressPct(appProgressPct)
                .targetInterviewsMonthly(prefs.getTargetInterviewsMonthly())
                .actualInterviewsThisMonth((int) interviewsThisMonth)
                .interviewTargetProgressPct(interviewProgressPct)
                .calculatedAt(LocalDateTime.now())
                .methodologyNote("Deterministic recruitment calculations based strictly on verified applicant tracking records. HirrApp does not use automated AI estimations.")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationFunnelMetricsDto getApplicationFunnel(Long userId, AnalyticsTimeWindow window, LocalDateTime customStart, LocalDateTime customEnd) {
        verifyUserExists(userId);
        TimeRange range = resolveTimeRange(userId, window, customStart, customEnd);

        List<JobApplication> applications = getApplicationsInRange(userId, range);
        List<Interview> interviews = getInterviewsInRange(userId, range);
        List<JobOffer> offers = getOffersInRange(userId, range);
        List<ApplicationStatusHistory> histories = statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(userId, Pageable.unpaged());

        long totalApps = applications.size();

        // Stage 1: Applied (100% of applications in window)
        long stage1Count = totalApps;

        // Stage 2: Screening (reached Screening or further)
        Map<Long, List<ApplicationStatusHistory>> historyByApp = histories.stream()
                .filter(h -> h.getApplication() != null)
                .collect(Collectors.groupingBy(h -> h.getApplication().getId()));

        Set<Long> reachedScreening = new HashSet<>();
        Set<Long> reachedInterview = new HashSet<>();
        Set<Long> reachedOffer = new HashSet<>();
        Set<Long> reachedHired = new HashSet<>();

        for (JobApplication a : applications) {
            Long appId = a.getId();
            ApplicationStatus st = a.getStatus();

            if (st != ApplicationStatus.APPLIED) {
                reachedScreening.add(appId);
            }
            if (st == ApplicationStatus.INTERVIEW || st == ApplicationStatus.OFFER || st == ApplicationStatus.HIRED) {
                reachedInterview.add(appId);
            }
            if (st == ApplicationStatus.OFFER || st == ApplicationStatus.HIRED) {
                reachedOffer.add(appId);
            }
            if (st == ApplicationStatus.HIRED) {
                reachedHired.add(appId);
            }

            // Check history transitions
            List<ApplicationStatusHistory> appHist = historyByApp.getOrDefault(appId, Collections.emptyList());
            for (ApplicationStatusHistory h : appHist) {
                ApplicationStatus ns = h.getNewStatus();
                if (ns != null) {
                    if (ns == ApplicationStatus.SCREENING || ns == ApplicationStatus.SHORTLISTED || ns == ApplicationStatus.INTERVIEW || ns == ApplicationStatus.OFFER || ns == ApplicationStatus.HIRED) {
                        reachedScreening.add(appId);
                    }
                    if (ns == ApplicationStatus.INTERVIEW || ns == ApplicationStatus.OFFER || ns == ApplicationStatus.HIRED) {
                        reachedInterview.add(appId);
                    }
                    if (ns == ApplicationStatus.OFFER || ns == ApplicationStatus.HIRED) {
                        reachedOffer.add(appId);
                    }
                    if (ns == ApplicationStatus.HIRED) {
                        reachedHired.add(appId);
                    }
                }
            }
        }

        // Also add applications from interviews and offers
        for (Interview i : interviews) {
            if (i.getApplication() != null) {
                reachedScreening.add(i.getApplication().getId());
                reachedInterview.add(i.getApplication().getId());
            }
        }
        for (JobOffer o : offers) {
            if (o.getApplicationId() != null) {
                reachedScreening.add(o.getApplicationId());
                reachedInterview.add(o.getApplicationId());
                reachedOffer.add(o.getApplicationId());
                if (o.getStatus() == OfferStatus.ACCEPTED) {
                    reachedHired.add(o.getApplicationId());
                }
            }
        }

        long stage2Count = reachedScreening.size();
        long stage3Count = reachedInterview.size();
        long stage4Count = reachedOffer.size();
        long stage5Count = reachedHired.size();

        // Enforce funnel monotonicity (Stage N <= Stage N-1)
        if (stage2Count > stage1Count) stage2Count = stage1Count;
        if (stage3Count > stage2Count) stage3Count = stage2Count;
        if (stage4Count > stage3Count) stage4Count = stage3Count;
        if (stage5Count > stage4Count) stage5Count = stage4Count;

        List<ApplicationFunnelStageDto> stages = new ArrayList<>();

        stages.add(buildStageDto("APPLIED", "Applications Submitted", 1, stage1Count, stage1Count, totalApps));
        stages.add(buildStageDto("SCREENING", "Screening & Review", 2, stage2Count, stage1Count, totalApps));
        stages.add(buildStageDto("INTERVIEW", "Interview Rounds", 3, stage3Count, stage2Count, totalApps));
        stages.add(buildStageDto("OFFER", "Formal Job Offers", 4, stage4Count, stage3Count, totalApps));
        stages.add(buildStageDto("HIRED", "Offer Accepted / Hired", 5, stage5Count, stage4Count, totalApps));

        double overallConversion = totalApps > 0 ? round1Decimal((double) stage5Count / totalApps * 100.0) : 0.0;

        // Find stage with maximum drop-off
        String keyDropOff = "SCREENING";
        long maxDrop = -1;
        for (int i = 1; i < stages.size(); i++) {
            if (stages.get(i).getDropOffCount() > maxDrop) {
                maxDrop = stages.get(i).getDropOffCount();
                keyDropOff = stages.get(i).getStageKey();
            }
        }

        return ApplicationFunnelMetricsDto.builder()
                .candidateId(userId)
                .timeWindow(range.windowName)
                .totalApplications(totalApps)
                .stages(stages)
                .overallFunnelConversionRate(overallConversion)
                .keyStageDropOff(keyDropOff)
                .calculatedAt(LocalDateTime.now())
                .calculationExplanation("Conversion rates represent progression through successive hiring milestones. Strictly rule-based calculations without AI estimation.")
                .build();
    }

    private ApplicationFunnelStageDto buildStageDto(String key, String label, int order, long count, long prevCount, long totalApps) {
        double pctTotal = totalApps > 0 ? round1Decimal((double) count / totalApps * 100.0) : 0.0;
        double conversionPrev = prevCount > 0 ? round1Decimal((double) count / prevCount * 100.0) : 0.0;
        long dropOff = Math.max(0, prevCount - count);

        return ApplicationFunnelStageDto.builder()
                .stageKey(key)
                .stageLabel(label)
                .order(order)
                .count(count)
                .percentageOfTotal(pctTotal)
                .conversionFromPrevious(order == 1 ? 100.0 : conversionPrev)
                .dropOffCount(order == 1 ? 0 : dropOff)
                .avgDaysInStage(null)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewAnalyticsSummaryDto getInterviewAnalytics(Long userId, AnalyticsTimeWindow window, LocalDateTime customStart, LocalDateTime customEnd) {
        verifyUserExists(userId);
        TimeRange range = resolveTimeRange(userId, window, customStart, customEnd);
        List<Interview> interviews = getInterviewsInRange(userId, range);

        long totalInterviews = interviews.size();
        long completed = 0;
        long scheduled = 0;
        long cancelled = 0;
        long totalDuration = 0;
        int durationCount = 0;

        Map<String, Long> roundBreakdown = new TreeMap<>();
        Map<String, Long> formatBreakdown = new TreeMap<>();
        Map<String, Long> statusBreakdown = new TreeMap<>();

        for (Interview i : interviews) {
            InterviewStatus st = i.getStatus();
            statusBreakdown.put(st.name(), statusBreakdown.getOrDefault(st.name(), 0L) + 1);

            if (st == InterviewStatus.COMPLETED) completed++;
            else if (st == InterviewStatus.SCHEDULED) scheduled++;
            else if (st == InterviewStatus.CANCELLED) cancelled++;

            if (i.getDurationMinutes() != null && i.getDurationMinutes() > 0) {
                totalDuration += i.getDurationMinutes();
                durationCount++;
            }

            String round = i.getRound() != null ? i.getRound().name() : "GENERAL";
            roundBreakdown.put(round, roundBreakdown.getOrDefault(round, 0L) + 1);

            String format = i.getInterviewType() != null ? i.getInterviewType().name() : "VIRTUAL";
            formatBreakdown.put(format, formatBreakdown.getOrDefault(format, 0L) + 1);
        }

        double completionRate = (totalInterviews - cancelled) > 0 ?
                round1Decimal((double) completed / (totalInterviews - cancelled) * 100.0) : 0.0;
        double avgDuration = durationCount > 0 ? round1Decimal((double) totalDuration / durationCount) : 45.0;

        // Practice logs count from Module 52 if available
        long practiceSessions = 0;
        int practiceMinutes = 0;
        try {
            if (practiceSessionRepository != null) {
                practiceSessions = practiceSessionRepository.countSessionsByCandidate(userId);
                practiceMinutes = (int) practiceSessionRepository.sumPracticeDurationMinutesByCandidate(userId);
            }
        } catch (Exception e) {
            log.debug("Practice repository aggregation ignored or empty: {}", e.getMessage());
        }

        return InterviewAnalyticsSummaryDto.builder()
                .candidateId(userId)
                .totalInterviews(totalInterviews)
                .completedInterviews(completed)
                .scheduledUpcoming(scheduled)
                .cancelledInterviews(cancelled)
                .completionRate(completionRate)
                .avgDurationMinutes(avgDuration)
                .roundBreakdown(roundBreakdown)
                .formatBreakdown(formatBreakdown)
                .statusBreakdown(statusBreakdown)
                .totalPracticeSessionsLogged(practiceSessions)
                .totalPracticeMinutesLogged(practiceMinutes)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseTimeMetricsDto getResponseTimeMetrics(Long userId, AnalyticsTimeWindow window, LocalDateTime customStart, LocalDateTime customEnd) {
        verifyUserExists(userId);
        TimeRange range = resolveTimeRange(userId, window, customStart, customEnd);
        List<JobApplication> applications = getApplicationsInRange(userId, range);
        List<ApplicationStatusHistory> histories = statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(userId, Pageable.unpaged());
        List<Interview> interviews = getInterviewsInRange(userId, range);

        return calculateResponseTimes(userId, applications, histories, interviews);
    }

    private ResponseTimeMetricsDto calculateResponseTimes(Long userId, List<JobApplication> applications,
                                                         List<ApplicationStatusHistory> histories,
                                                         List<Interview> interviews) {
        Map<Long, List<ApplicationStatusHistory>> histByApp = histories.stream()
                .filter(h -> h.getApplication() != null)
                .collect(Collectors.groupingBy(h -> h.getApplication().getId()));

        Map<Long, List<Interview>> interviewsByApp = interviews.stream()
                .filter(i -> i.getApplication() != null)
                .collect(Collectors.groupingBy(i -> i.getApplication().getId()));

        List<Double> daysToFirstResponse = new ArrayList<>();
        List<Double> daysToInterview = new ArrayList<>();
        List<Double> daysToFinalDecision = new ArrayList<>();

        Map<String, Long> buckets = new LinkedHashMap<>();
        buckets.put("UNDER_3_DAYS", 0L);
        buckets.put("DAYS_3_TO_7", 0L);
        buckets.put("DAYS_8_TO_14", 0L);
        buckets.put("DAYS_15_TO_30", 0L);
        buckets.put("OVER_30_DAYS", 0L);

        int awaitingResponse = 0;

        for (JobApplication app : applications) {
            LocalDateTime appliedAt = app.getCreatedAt();
            if (appliedAt == null) continue;

            LocalDateTime firstProgression = null;

            // Check history for progression beyond APPLIED
            List<ApplicationStatusHistory> appHist = histByApp.getOrDefault(app.getId(), Collections.emptyList());
            for (ApplicationStatusHistory h : appHist) {
                if (h.getChangedAt() != null && h.getNewStatus() != null && h.getNewStatus() != ApplicationStatus.APPLIED) {
                    if (firstProgression == null || h.getChangedAt().isBefore(firstProgression)) {
                        firstProgression = h.getChangedAt();
                    }
                }
            }

            // Check earliest interview scheduled or created
            List<Interview> appInterviews = interviewsByApp.getOrDefault(app.getId(), Collections.emptyList());
            for (Interview i : appInterviews) {
                LocalDateTime intTime = i.getScheduledAt() != null ? i.getScheduledAt() : i.getCreatedAt();
                if (intTime != null) {
                    if (firstProgression == null || intTime.isBefore(firstProgression)) {
                        firstProgression = intTime;
                    }
                    double dInt = Math.max(0.0, Duration.between(appliedAt, intTime).toMillis() / (86400000.0));
                    daysToInterview.add(dInt);
                }
            }

            if (firstProgression != null) {
                double days = Math.max(0.1, Duration.between(appliedAt, firstProgression).toMillis() / (86400000.0));
                daysToFirstResponse.add(days);

                if (days < 3.0) buckets.put("UNDER_3_DAYS", buckets.get("UNDER_3_DAYS") + 1);
                else if (days < 7.0) buckets.put("DAYS_3_TO_7", buckets.get("DAYS_3_TO_7") + 1);
                else if (days < 14.0) buckets.put("DAYS_8_TO_14", buckets.get("DAYS_8_TO_14") + 1);
                else if (days < 30.0) buckets.put("DAYS_15_TO_30", buckets.get("DAYS_15_TO_30") + 1);
                else buckets.put("OVER_30_DAYS", buckets.get("OVER_30_DAYS") + 1);
            } else {
                if (app.getStatus() == ApplicationStatus.APPLIED) {
                    awaitingResponse++;
                }
            }

            // Terminal decision (REJECTED, OFFER, HIRED, WITHDRAWN)
            if (app.getStatus() == ApplicationStatus.REJECTED || app.getStatus() == ApplicationStatus.OFFER || app.getStatus() == ApplicationStatus.HIRED) {
                LocalDateTime terminalTime = app.getUpdatedAt() != null ? app.getUpdatedAt() : LocalDateTime.now();
                double dDec = Math.max(0.1, Duration.between(appliedAt, terminalTime).toMillis() / (86400000.0));
                daysToFinalDecision.add(dDec);
            }
        }

        Collections.sort(daysToFirstResponse);

        Double avgFirst = daysToFirstResponse.isEmpty() ? null :
                round1Decimal(daysToFirstResponse.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));
        Double medianFirst = daysToFirstResponse.isEmpty() ? null :
                round1Decimal(calculateMedian(daysToFirstResponse));
        Double minFirst = daysToFirstResponse.isEmpty() ? null :
                round1Decimal(daysToFirstResponse.getFirst());
        Double maxFirst = daysToFirstResponse.isEmpty() ? null :
                round1Decimal(daysToFirstResponse.getLast());

        Double avgInterview = daysToInterview.isEmpty() ? null :
                round1Decimal(daysToInterview.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));
        Double avgDecision = daysToFinalDecision.isEmpty() ? null :
                round1Decimal(daysToFinalDecision.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));

        return ResponseTimeMetricsDto.builder()
                .candidateId(userId)
                .totalApplicationsSampled(applications.size())
                .applicationsWithResponse(daysToFirstResponse.size())
                .applicationsAwaitingResponse(awaitingResponse)
                .avgDaysToFirstResponse(avgFirst)
                .medianDaysToFirstResponse(medianFirst)
                .minDaysToFirstResponse(minFirst)
                .maxDaysToFirstResponse(maxFirst)
                .avgDaysToFirstInterview(avgInterview)
                .avgDaysToFinalDecision(avgDecision)
                .responseTimeBuckets(buckets)
                .methodologyNote("Derived from elapsed time between application submission and verified employer status update or interview scheduling.")
                .build();
    }

    private double calculateMedian(List<Double> sortedList) {
        int size = sortedList.size();
        if (size == 0) return 0.0;
        if (size % 2 == 1) {
            return sortedList.get(size / 2);
        }
        return (sortedList.get(size / 2 - 1) + sortedList.get(size / 2)) / 2.0;
    }

    private FeatureAccessEvaluationDto evaluateCandidateFeature(Long userId, String featureCode) {
        if (matrixService == null) return null;
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return null;
        return matrixService.evaluateAccess(user, featureCode, null, user.getId(), null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TimeSeriesDataPointDto> getTimeSeries(Long userId, int lookbackMonths) {
        verifyUserExists(userId);
        if (lookbackMonths <= 0 || lookbackMonths > 24) {
            lookbackMonths = 6;
        }

        // Feature gate for long lookback
        if (lookbackMonths > 3) {
            FeatureAccessEvaluationDto eval = evaluateCandidateFeature(userId, "CANDIDATE_CAREER_ANALYTICS_ADVANCED");
            if (eval != null && !eval.isOverallAllowed()) {
                lookbackMonths = 3; // Clamp to free lookback
            }
        }

        YearMonth currentYm = YearMonth.now();
        List<YearMonth> months = new ArrayList<>();
        for (int i = lookbackMonths - 1; i >= 0; i--) {
            months.add(currentYm.minusMonths(i));
        }

        LocalDateTime earliestStart = months.getFirst().atDay(1).atStartOfDay();
        List<JobApplication> allApps = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        List<Interview> allInterviews = interviewRepository.findByApplicationUserIdOrderByCreatedAtDesc(userId, Pageable.unpaged());
        List<JobOffer> allOffers = jobOfferRepository.findByCandidateId(userId);

        Map<String, TimeSeriesDataPointDto> map = new LinkedHashMap<>();
        for (YearMonth ym : months) {
            String key = ym.format(MONTH_KEY_FMT);
            String label = ym.format(MONTH_LABEL_FMT);
            map.put(key, TimeSeriesDataPointDto.builder()
                    .periodKey(key)
                    .periodLabel(label)
                    .applicationsSubmitted(0)
                    .interviewsScheduled(0)
                    .offersReceived(0)
                    .rejectionsReceived(0)
                    .build());
        }

        for (JobApplication a : allApps) {
            if (a.getCreatedAt() != null && !a.getCreatedAt().isBefore(earliestStart)) {
                String key = YearMonth.from(a.getCreatedAt()).format(MONTH_KEY_FMT);
                TimeSeriesDataPointDto pt = map.get(key);
                if (pt != null) {
                    pt.setApplicationsSubmitted(pt.getApplicationsSubmitted() + 1);
                    if (a.getStatus() == ApplicationStatus.REJECTED) {
                        pt.setRejectionsReceived(pt.getRejectionsReceived() + 1);
                    }
                }
            }
        }

        for (Interview i : allInterviews) {
            LocalDateTime sched = i.getScheduledAt() != null ? i.getScheduledAt() : i.getCreatedAt();
            if (sched != null && !sched.isBefore(earliestStart)) {
                String key = YearMonth.from(sched).format(MONTH_KEY_FMT);
                TimeSeriesDataPointDto pt = map.get(key);
                if (pt != null) {
                    pt.setInterviewsScheduled(pt.getInterviewsScheduled() + 1);
                }
            }
        }

        for (JobOffer o : allOffers) {
            LocalDateTime created = o.getCreatedAt() != null ? o.getCreatedAt() : LocalDateTime.now();
            if (!created.isBefore(earliestStart)) {
                String key = YearMonth.from(created).format(MONTH_KEY_FMT);
                TimeSeriesDataPointDto pt = map.get(key);
                if (pt != null) {
                    pt.setOffersReceived(pt.getOffersReceived() + 1);
                }
            }
        }

        return new ArrayList<>(map.values());
    }

    @Override
    @Transactional(readOnly = true)
    public PeriodComparisonDto comparePeriods(Long userId, String periodA, String periodB) {
        verifyUserExists(userId);
        FeatureAccessEvaluationDto eval = evaluateCandidateFeature(userId, "CANDIDATE_CAREER_ANALYTICS_ADVANCED");
        if (eval != null && !eval.isOverallAllowed()) {
            throw new AccessDeniedException("Period comparison requires a Pro or Premium subscription. " + (eval.getDenialReason() != null ? eval.getDenialReason() : ""));
        }

        TimeRange rangeA = resolveNamedPeriod(userId, periodA != null ? periodA : "CURRENT_MONTH");
        TimeRange rangeB = resolveNamedPeriod(userId, periodB != null ? periodB : "PREVIOUS_MONTH");

        CandidateAnalyticsOverviewDto metricsA = getOverview(userId, AnalyticsTimeWindow.CUSTOM, rangeA.start, rangeA.end);
        CandidateAnalyticsOverviewDto metricsB = getOverview(userId, AnalyticsTimeWindow.CUSTOM, rangeB.start, rangeB.end);

        return PeriodComparisonDto.builder()
                .currentPeriodLabel(rangeA.windowName)
                .previousPeriodLabel(rangeB.windowName)
                .applicationsSubmitted(buildComparison(metricsA.getTotalApplications(), metricsB.getTotalApplications()))
                .interviewsConducted(buildComparison(metricsA.getTotalInterviews(), metricsB.getTotalInterviews()))
                .offersReceived(buildComparison(metricsA.getOfferApplications(), metricsB.getOfferApplications()))
                .responseRatePct(buildComparison(metricsA.getResponseRate(), metricsB.getResponseRate()))
                .interviewRatePct(buildComparison(metricsA.getInterviewRate(), metricsB.getInterviewRate()))
                .build();
    }

    private PeriodComparisonDto.ComparisonMetric buildComparison(double current, double previous) {
        double delta = round1Decimal(current - previous);
        Double pctDelta;
        String direction;

        if (previous == 0.0) {
            if (current == 0.0) {
                pctDelta = 0.0;
                direction = "FLAT";
            } else {
                pctDelta = 100.0;
                direction = "UP";
            }
        } else {
            pctDelta = round1Decimal(((current - previous) / previous) * 100.0);
            direction = delta > 0 ? "UP" : (delta < 0 ? "DOWN" : "FLAT");
        }

        return PeriodComparisonDto.ComparisonMetric.builder()
                .currentValue(current)
                .previousValue(previous)
                .absoluteDelta(delta)
                .percentageDelta(pctDelta)
                .direction(direction)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AnalyticsDrillDownPageDto getDrillDown(Long userId, String stageOrStatus, Pageable pageable) {
        verifyUserExists(userId);
        List<JobApplication> allApps = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        List<Interview> allInterviews = interviewRepository.findByApplicationUserIdOrderByCreatedAtDesc(userId, Pageable.unpaged());
        List<JobOffer> allOffers = jobOfferRepository.findByCandidateId(userId);
        List<ApplicationStatusHistory> histories = statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(userId, Pageable.unpaged());

        Map<Long, List<Interview>> interviewsByApp = allInterviews.stream()
                .filter(i -> i.getApplication() != null)
                .collect(Collectors.groupingBy(i -> i.getApplication().getId()));

        Map<Long, JobOffer> offerByApp = allOffers.stream()
                .filter(o -> o.getApplicationId() != null)
                .collect(Collectors.toMap(JobOffer::getApplicationId, o -> o, (a, b) -> a));

        Map<Long, List<ApplicationStatusHistory>> histByApp = histories.stream()
                .filter(h -> h.getApplication() != null)
                .collect(Collectors.groupingBy(h -> h.getApplication().getId()));

        String filter = stageOrStatus != null ? stageOrStatus.trim().toUpperCase() : "ALL";

        List<JobApplication> filtered = allApps.stream().filter(app -> {
            if ("ALL".equals(filter)) return true;
            if ("ACTIVE".equals(filter)) {
                return app.getStatus() == ApplicationStatus.APPLIED ||
                       app.getStatus() == ApplicationStatus.SCREENING ||
                       app.getStatus() == ApplicationStatus.INTERVIEW ||
                       app.getStatus() == ApplicationStatus.OFFER;
            }
            if ("SCREENING".equals(filter)) {
                return app.getStatus() == ApplicationStatus.SCREENING || histByApp.getOrDefault(app.getId(), Collections.emptyList()).stream().anyMatch(h -> h.getNewStatus() == ApplicationStatus.SCREENING || h.getNewStatus() == ApplicationStatus.SHORTLISTED);
            }
            if ("INTERVIEW".equals(filter)) {
                return app.getStatus() == ApplicationStatus.INTERVIEW || !interviewsByApp.getOrDefault(app.getId(), Collections.emptyList()).isEmpty();
            }
            if ("OFFER".equals(filter)) {
                return app.getStatus() == ApplicationStatus.OFFER || offerByApp.containsKey(app.getId());
            }
            if ("REJECTED".equals(filter)) {
                return app.getStatus() == ApplicationStatus.REJECTED;
            }
            if ("WITHDRAWN".equals(filter)) {
                return app.getStatus() == ApplicationStatus.WITHDRAWN;
            }
            if ("HIRED".equals(filter)) {
                return app.getStatus() == ApplicationStatus.HIRED || (offerByApp.containsKey(app.getId()) && offerByApp.get(app.getId()).getStatus() == OfferStatus.ACCEPTED);
            }
            return app.getStatus().name().equalsIgnoreCase(filter);
        }).toList();

        int totalElements = filtered.size();
        int pageNumber = pageable.getPageNumber();
        int pageSize = pageable.getPageSize();
        int fromIndex = Math.min(pageNumber * pageSize, totalElements);
        int toIndex = Math.min(fromIndex + pageSize, totalElements);

        List<JobApplication> subList = (fromIndex <= toIndex) ? filtered.subList(fromIndex, toIndex) : Collections.emptyList();

        List<AnalyticsDrillDownItemDto> items = subList.stream().map(app -> {
            long daysSince = app.getCreatedAt() != null ?
                    Duration.between(app.getCreatedAt(), LocalDateTime.now()).toDays() : 0;

            Double daysToResponse = null;
            List<ApplicationStatusHistory> appHist = histByApp.getOrDefault(app.getId(), Collections.emptyList());
            for (ApplicationStatusHistory h : appHist) {
                if (h.getChangedAt() != null && h.getNewStatus() != null && h.getNewStatus() != ApplicationStatus.APPLIED) {
                    daysToResponse = round1Decimal(Math.max(0.1, Duration.between(app.getCreatedAt(), h.getChangedAt()).toMillis() / (86400000.0)));
                    break;
                }
            }

            int interviewCount = interviewsByApp.getOrDefault(app.getId(), Collections.emptyList()).size();
            JobOffer offer = offerByApp.get(app.getId());

            return AnalyticsDrillDownItemDto.builder()
                    .applicationId(app.getId())
                    .jobTitle(app.getJobTitle())
                    .companyName(app.getCompanyName())
                    .location(app.getLocation())
                    .employmentType(app.getEmploymentType() != null ? app.getEmploymentType().name() : "N/A")
                    .status(app.getStatus().name())
                    .appliedAt(app.getCreatedAt())
                    .updatedAt(app.getUpdatedAt())
                    .daysSinceApplied(daysSince)
                    .daysToFirstResponse(daysToResponse)
                    .interviewCount(interviewCount)
                    .hasOffer(offer != null || app.getStatus() == ApplicationStatus.OFFER)
                    .offerStatus(offer != null ? offer.getStatus().name() : (app.getStatus() == ApplicationStatus.OFFER ? "PENDING" : null))
                    .build();
        }).toList();

        int totalPages = pageSize > 0 ? (int) Math.ceil((double) totalElements / pageSize) : 1;

        return AnalyticsDrillDownPageDto.builder()
                .stageOrStatusFilter(filter)
                .items(items)
                .pageNumber(pageNumber)
                .pageSize(pageSize)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .hasNext(pageNumber + 1 < totalPages)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportAnalyticsCsv(Long userId, AnalyticsTimeWindow window, LocalDateTime customStart, LocalDateTime customEnd) {
        verifyUserExists(userId);
        FeatureAccessEvaluationDto eval = evaluateCandidateFeature(userId, "CANDIDATE_CAREER_ANALYTICS_ADVANCED");
        if (eval != null && !eval.isOverallAllowed()) {
            throw new AccessDeniedException("CSV analytics export is available exclusively to Pro and Premium subscribers. " + (eval.getDenialReason() != null ? eval.getDenialReason() : ""));
        }

        TimeRange range = resolveTimeRange(userId, window, customStart, customEnd);
        List<JobApplication> applications = getApplicationsInRange(userId, range);
        List<Interview> interviews = getInterviewsInRange(userId, range);
        List<JobOffer> offers = getOffersInRange(userId, range);
        List<ApplicationStatusHistory> histories = statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(userId, Pageable.unpaged());

        Map<Long, List<Interview>> interviewsByApp = interviews.stream()
                .filter(i -> i.getApplication() != null)
                .collect(Collectors.groupingBy(i -> i.getApplication().getId()));

        Map<Long, JobOffer> offerByApp = offers.stream()
                .filter(o -> o.getApplicationId() != null)
                .collect(Collectors.toMap(JobOffer::getApplicationId, o -> o, (a, b) -> a));

        Map<Long, List<ApplicationStatusHistory>> histByApp = histories.stream()
                .filter(h -> h.getApplication() != null)
                .collect(Collectors.groupingBy(h -> h.getApplication().getId()));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8)) {
            // Write BOM for Excel UTF-8 compatibility
            out.write(0xEF);
            out.write(0xBB);
            out.write(0xBF);

            // Header
            writer.println("Application ID,Company Name,Job Title,Location,Employment Type,Current Status,Applied Date,Days Since Applied,Days To First Response,Interview Count,Has Job Offer,Offer Status,Last Updated");

            for (JobApplication app : applications) {
                long daysSince = app.getCreatedAt() != null ? Duration.between(app.getCreatedAt(), LocalDateTime.now()).toDays() : 0;
                Double daysToResponse = null;
                List<ApplicationStatusHistory> appHist = histByApp.getOrDefault(app.getId(), Collections.emptyList());
                for (ApplicationStatusHistory h : appHist) {
                    if (h.getChangedAt() != null && h.getNewStatus() != null && h.getNewStatus() != ApplicationStatus.APPLIED) {
                        daysToResponse = round1Decimal(Math.max(0.1, Duration.between(app.getCreatedAt(), h.getChangedAt()).toMillis() / (86400000.0)));
                        break;
                    }
                }
                int intCount = interviewsByApp.getOrDefault(app.getId(), Collections.emptyList()).size();
                JobOffer offer = offerByApp.get(app.getId());

                String line = String.format("%s,%s,%s,%s,%s,%s,%s,%d,%s,%d,%s,%s,%s",
                        escapeCsv(String.valueOf(app.getId())),
                        escapeCsv(app.getCompanyName()),
                        escapeCsv(app.getJobTitle()),
                        escapeCsv(app.getLocation() != null ? app.getLocation() : "N/A"),
                        escapeCsv(app.getEmploymentType() != null ? app.getEmploymentType().name() : "N/A"),
                        escapeCsv(app.getStatus().name()),
                        escapeCsv(app.getCreatedAt() != null ? app.getCreatedAt().format(DATE_TIME_FMT) : ""),
                        daysSince,
                        daysToResponse != null ? String.valueOf(daysToResponse) : "Awaiting",
                        intCount,
                        (offer != null || app.getStatus() == ApplicationStatus.OFFER) ? "YES" : "NO",
                        escapeCsv(offer != null ? offer.getStatus().name() : (app.getStatus() == ApplicationStatus.OFFER ? "PENDING" : "NONE")),
                        escapeCsv(app.getUpdatedAt() != null ? app.getUpdatedAt().format(DATE_TIME_FMT) : "")
                );
                writer.println(line);
            }
        } catch (Exception e) {
            log.error("Failed to generate CSV export for user {}: {}", userId, e.getMessage(), e);
            throw new RuntimeException("Failed to generate analytics CSV: " + e.getMessage(), e);
        }

        return out.toByteArray();
    }

    private String escapeCsv(String input) {
        if (input == null) return "\"\"";
        String val = input;
        // Prevent CSV Formula Injection: prepend ' if value starts with =, +, -, @, tab, or CR
        if (!val.isEmpty()) {
            char first = val.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                val = "'" + val;
            }
        }
        val = val.replace("\"", "\"\"");
        return "\"" + val + "\"";
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateAnalyticsPreferencesDto getPreferences(Long userId) {
        verifyUserExists(userId);
        CandidateAnalyticsPreferences prefs = getOrCreatePreferencesEntity(userId);
        return toPreferencesDto(prefs);
    }

    @Override
    @Transactional
    public CandidateAnalyticsPreferencesDto updatePreferences(Long userId, CandidateAnalyticsPreferencesDto dto) {
        verifyUserExists(userId);
        CandidateAnalyticsPreferences prefs = getOrCreatePreferencesEntity(userId);

        if (dto.getDefaultPeriod() != null) {
            String p = dto.getDefaultPeriod().trim().toUpperCase();
            if (p.equals("LAST_30_DAYS") || p.equals("LAST_90_DAYS") || p.equals("LAST_6_MONTHS") || p.equals("LAST_YEAR") || p.equals("ALL_TIME")) {
                prefs.setDefaultPeriod(p);
            } else {
                throw new BadRequestException("Invalid defaultPeriod: " + dto.getDefaultPeriod());
            }
        }
        if (dto.getTargetApplicationsMonthly() != null && dto.getTargetApplicationsMonthly() >= 0) {
            prefs.setTargetApplicationsMonthly(dto.getTargetApplicationsMonthly());
        }
        if (dto.getTargetInterviewsMonthly() != null && dto.getTargetInterviewsMonthly() >= 0) {
            prefs.setTargetInterviewsMonthly(dto.getTargetInterviewsMonthly());
        }
        if (dto.getBenchmarkVisibility() != null) {
            prefs.setBenchmarkVisibility(dto.getBenchmarkVisibility());
        }

        prefs = preferencesRepository.save(prefs);
        return toPreferencesDto(prefs);
    }

    @Override
    @Transactional(readOnly = true)
    public AnalyticsEntitlementsDto getEntitlements(Long userId) {
        verifyUserExists(userId);
        FeatureAccessEvaluationDto basicEval = evaluateCandidateFeature(userId, "CANDIDATE_CAREER_ANALYTICS");
        FeatureAccessEvaluationDto advEval = evaluateCandidateFeature(userId, "CANDIDATE_CAREER_ANALYTICS_ADVANCED");

        boolean basic = basicEval == null || basicEval.isOverallAllowed();
        boolean advanced = advEval != null && advEval.isOverallAllowed();

        return AnalyticsEntitlementsDto.builder()
                .planCode(advanced ? "PRO" : "FREE")
                .basicAnalyticsEnabled(basic)
                .advancedAnalyticsEnabled(advanced)
                .canExportCsv(advanced)
                .canUseCustomDateRanges(advanced)
                .canComparePeriods(advanced)
                .maxLookbackDays(advanced ? -1 : 90)
                .upgradePrompt(advanced ? null : "Upgrade to Pro to unlock custom date windows, historical cohort comparison, and full CSV exports.")
                .build();
    }

    private CandidateAnalyticsPreferences getOrCreatePreferencesEntity(Long userId) {
        return preferencesRepository.findByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
            CandidateAnalyticsPreferences newPrefs = CandidateAnalyticsPreferences.builder()
                    .user(user)
                    .defaultPeriod("LAST_90_DAYS")
                    .targetApplicationsMonthly(10)
                    .targetInterviewsMonthly(3)
                    .benchmarkVisibility(true)
                    .build();
            return preferencesRepository.save(newPrefs);
        });
    }

    private CandidateAnalyticsPreferencesDto toPreferencesDto(CandidateAnalyticsPreferences p) {
        return CandidateAnalyticsPreferencesDto.builder()
                .id(p.getId())
                .userId(p.getUser().getId())
                .defaultPeriod(p.getDefaultPeriod())
                .targetApplicationsMonthly(p.getTargetApplicationsMonthly())
                .targetInterviewsMonthly(p.getTargetInterviewsMonthly())
                .benchmarkVisibility(p.getBenchmarkVisibility())
                .updatedAt(p.getUpdatedAt())
                .build();
    }

    private List<JobApplication> getApplicationsInRange(Long userId, TimeRange range) {
        List<JobApplication> all = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        return all.stream()
                .filter(a -> a.getCreatedAt() != null &&
                        !a.getCreatedAt().isBefore(range.start) &&
                        !a.getCreatedAt().isAfter(range.end))
                .toList();
    }

    private List<Interview> getInterviewsInRange(Long userId, TimeRange range) {
        List<Interview> all = interviewRepository.findByApplicationUserIdOrderByCreatedAtDesc(userId, Pageable.unpaged());
        return all.stream()
                .filter(i -> {
                    LocalDateTime t = i.getScheduledAt() != null ? i.getScheduledAt() : i.getCreatedAt();
                    return t != null && !t.isBefore(range.start) && !t.isAfter(range.end);
                })
                .toList();
    }

    private List<JobOffer> getOffersInRange(Long userId, TimeRange range) {
        List<JobOffer> all = jobOfferRepository.findByCandidateId(userId);
        return all.stream()
                .filter(o -> {
                    LocalDateTime t = o.getCreatedAt() != null ? o.getCreatedAt() : LocalDateTime.now();
                    return !t.isBefore(range.start) && !t.isAfter(range.end);
                })
                .toList();
    }

    private TimeRange resolveTimeRange(Long userId, AnalyticsTimeWindow window, LocalDateTime customStart, LocalDateTime customEnd) {
        LocalDateTime now = LocalDateTime.now();
        if (window == null) {
            CandidateAnalyticsPreferences prefs = getOrCreatePreferencesEntity(userId);
            try {
                window = AnalyticsTimeWindow.valueOf(prefs.getDefaultPeriod());
            } catch (Exception e) {
                window = AnalyticsTimeWindow.LAST_90_DAYS;
            }
        }

        if (window == AnalyticsTimeWindow.CUSTOM) {
            FeatureAccessEvaluationDto eval = evaluateCandidateFeature(userId, "CANDIDATE_CAREER_ANALYTICS_ADVANCED");
            if (eval != null && !eval.isOverallAllowed()) {
                throw new AccessDeniedException("Custom date ranges require Pro or Premium. " + (eval.getDenialReason() != null ? eval.getDenialReason() : ""));
            }
            LocalDateTime start = customStart != null ? customStart : now.minusDays(90);
            LocalDateTime end = customEnd != null ? customEnd : now;
            if (start.isAfter(end)) {
                throw new BadRequestException("Start date cannot be after end date");
            }
            return new TimeRange("Custom Range", start, end);
        }

        if (window == AnalyticsTimeWindow.ALL_TIME) {
            return new TimeRange("All Time", LocalDateTime.of(1970, 1, 1, 0, 0), now);
        }

        int days = window.getDays();
        // Check 90 day free limit for lookback
        if (days > 90) {
            FeatureAccessEvaluationDto eval = evaluateCandidateFeature(userId, "CANDIDATE_CAREER_ANALYTICS_ADVANCED");
            if (eval != null && !eval.isOverallAllowed()) {
                days = 90; // Clamp down for free users
                window = AnalyticsTimeWindow.LAST_90_DAYS;
            }
        }

        String label = switch (window) {
            case LAST_30_DAYS -> "Last 30 Days";
            case LAST_90_DAYS -> "Last 90 Days";
            case LAST_6_MONTHS -> "Last 6 Months";
            case LAST_YEAR -> "Last 12 Months";
            default -> "Last " + days + " Days";
        };

        return new TimeRange(label, now.minusDays(days), now);
    }

    private TimeRange resolveNamedPeriod(Long userId, String periodName) {
        LocalDateTime now = LocalDateTime.now();
        if ("CURRENT_MONTH".equalsIgnoreCase(periodName)) {
            LocalDateTime start = LocalDate.now().withDayOfMonth(1).atStartOfDay();
            return new TimeRange("Current Month", start, now);
        } else if ("PREVIOUS_MONTH".equalsIgnoreCase(periodName)) {
            LocalDate firstOfPrev = LocalDate.now().minusMonths(1).withDayOfMonth(1);
            LocalDateTime start = firstOfPrev.atStartOfDay();
            LocalDateTime end = firstOfPrev.plusMonths(1).atStartOfDay().minusSeconds(1);
            return new TimeRange("Previous Month", start, end);
        } else if ("PRIOR_30_DAYS".equalsIgnoreCase(periodName)) {
            return new TimeRange("Prior 30-60 Days", now.minusDays(60), now.minusDays(30));
        } else if ("LAST_30_DAYS".equalsIgnoreCase(periodName)) {
            return new TimeRange("Last 30 Days", now.minusDays(30), now);
        }
        return new TimeRange(periodName, now.minusDays(30), now);
    }

    private void verifyUserExists(Long userId) {
        if (userId == null || !userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("Candidate user not found with id: " + userId);
        }
    }

    private double round1Decimal(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    private static class TimeRange {
        final String windowName;
        final LocalDateTime start;
        final LocalDateTime end;

        TimeRange(String windowName, LocalDateTime start, LocalDateTime end) {
            this.windowName = windowName;
            this.start = start;
            this.end = end;
        }
    }
}
