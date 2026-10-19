package com.hyrrapp.modules.recommendation.event.service.impl;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.event.RecommendationFeedbackEvent;
import com.hyrrapp.modules.recommendation.event.dto.RecommendationEventMetricsDto;
import com.hyrrapp.modules.recommendation.event.dto.RecommendationEventProcessingResult;
import com.hyrrapp.modules.recommendation.event.dto.TriggerRecommendationRefreshRequest;
import com.hyrrapp.modules.recommendation.event.service.RecommendationEventUpdateService;
import com.hyrrapp.modules.recommendation.repository.CandidateJobMatchRepository;
import com.hyrrapp.modules.recommendation.scheduler.dto.EnqueueRecommendationTaskRequest;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskType;
import com.hyrrapp.modules.recommendation.scheduler.service.RecommendationBackgroundTaskService;
import com.hyrrapp.modules.recommendation.service.UserInterestProfilingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Production implementation of Module 27: Event-Driven Recommendation Updates & Domain Event Integration.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationEventUpdateServiceImpl implements RecommendationEventUpdateService {

    private final CacheInvalidationService cacheInvalidationService;
    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;
    private final ObjectProvider<CandidateJobMatchRepository> matchRepositoryProvider;
    private final ObjectProvider<UserInterestProfilingService> interestProfilingServiceProvider;

    @Autowired(required = false)
    private RecommendationBackgroundTaskService backgroundTaskService;

    private static final long DEDUPLICATION_TTL_SECONDS = 86400L; // 24 hours

    // Metrics counters
    private final AtomicLong totalEventsReceived = new AtomicLong(0);
    private final AtomicLong totalEventsProcessed = new AtomicLong(0);
    private final AtomicLong totalDuplicatesIgnored = new AtomicLong(0);
    private final AtomicLong totalEventsFailed = new AtomicLong(0);
    private final AtomicLong totalExecutionTimeMs = new AtomicLong(0);

    private final ConcurrentMap<String, AtomicLong> eventTypeCounts = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, AtomicLong> categoryInvalidationCounts = new ConcurrentHashMap<>();

    private volatile String lastProcessedEventId;
    private volatile String lastProcessedEventType;
    private volatile LocalDateTime lastProcessedAt;

    @Override
    @Transactional
    public RecommendationEventProcessingResult processDomainEvent(DomainEvent event) {
        long startTime = System.currentTimeMillis();
        totalEventsReceived.incrementAndGet();

        if (event == null || event.getEventType() == null) {
            return RecommendationEventProcessingResult.builder()
                    .status("IGNORED_UNRELATED")
                    .errorMessage("Event or EventType is null")
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        String eventId = event.getEventId() != null ? event.getEventId() : UUID.randomUUID().toString();
        EventType eventType = event.getEventType();
        eventTypeCounts.computeIfAbsent(eventType.name(), k -> new AtomicLong(0)).incrementAndGet();

        // 1. Idempotency Check: prevent duplicate side effects
        if (isEventProcessed(eventId)) {
            totalDuplicatesIgnored.incrementAndGet();
            log.debug("Skipping duplicate domain event id: {}", eventId);
            return RecommendationEventProcessingResult.builder()
                    .eventId(eventId)
                    .eventType(eventType)
                    .status("DUPLICATE_SKIPPED")
                    .aggregateId(event.getAggregateId())
                    .userId(event.getUserId())
                    .executionTimeMs(System.currentTimeMillis() - startTime)
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        RecommendationEventProcessingResult.RecommendationEventProcessingResultBuilder resultBuilder =
                RecommendationEventProcessingResult.builder()
                        .eventId(eventId)
                        .eventType(eventType)
                        .aggregateId(event.getAggregateId())
                        .userId(event.getUserId())
                        .timestamp(LocalDateTime.now());

        List<RecommendationCategory> affectedCategories = new ArrayList<>();
        List<String> invalidatedPatterns = new ArrayList<>();
        List<String> recalculatedEntities = new ArrayList<>();

        Long companyId = extractLong(event.getPayload(), "companyId");
        Long jobId = extractLong(event.getPayload(), "jobId");
        if (jobId == null && "JOB_POSTING".equalsIgnoreCase(event.getAggregateType())) {
            jobId = event.getAggregateId();
        }
        resultBuilder.companyId(companyId);

        try {
            // 2. Business Event to Recommendation Dependency Mapping
            switch (eventType) {
                case JOB_POSTING_CLOSED, JOB_POSTING_DELETED -> {
                    affectedCategories.addAll(List.of(
                            RecommendationCategory.JOBS,
                            RecommendationCategory.SIMILAR_JOBS,
                            RecommendationCategory.CANDIDATES,
                            RecommendationCategory.HIRING_ACTIONS
                    ));

                    if (jobId != null) {
                        cacheInvalidationService.invalidateSimilarJobs(jobId);
                        cacheInvalidationService.invalidateCandidateJobMatch(null, jobId);
                        cacheInvalidationService.invalidateJobCache(companyId, jobId);
                        invalidatedPatterns.add("hirr:rec:similar:job:" + jobId + ":*");
                        invalidatedPatterns.add("hirr:rec:match:*:j:" + jobId + "*");

                        // Critical database eligibility cleanup
                        CandidateJobMatchRepository matchRepo = matchRepositoryProvider.getIfAvailable();
                        if (matchRepo != null) {
                            matchRepo.deleteByJobId(jobId);
                            recalculatedEntities.add("CandidateJobMatch[jobId=" + jobId + "] PURGED");
                        }
                    }
                    if (companyId != null) {
                        cacheInvalidationService.invalidateCandidateDiscovery(companyId);
                        cacheInvalidationService.invalidateHiringActions(null, companyId);
                        invalidatedPatterns.add("hirr:rec:cand:disc:c:" + companyId + ":*");
                        invalidatedPatterns.add("hirr:rec:act:c:" + companyId + ":*");
                    }
                }

                case JOB_POSTING_CREATED, JOB_POSTING_PUBLISHED, JOB_POSTING_UPDATED -> {
                    affectedCategories.addAll(List.of(
                            RecommendationCategory.JOBS,
                            RecommendationCategory.SIMILAR_JOBS,
                            RecommendationCategory.CANDIDATES,
                            RecommendationCategory.COMPANIES
                    ));

                    if (jobId != null) {
                        cacheInvalidationService.invalidateSimilarJobs(jobId);
                        cacheInvalidationService.invalidateCandidateJobMatch(null, jobId);
                        cacheInvalidationService.invalidateJobCache(companyId, jobId);
                        invalidatedPatterns.add("hirr:rec:similar:job:" + jobId + ":*");
                        invalidatedPatterns.add("hirr:rec:match:*:j:" + jobId + "*");
                    }
                    if (companyId != null) {
                        cacheInvalidationService.invalidateCandidateDiscovery(companyId);
                        cacheInvalidationService.invalidateCompanyRecommendations(null);
                        invalidatedPatterns.add("hirr:rec:cand:disc:c:" + companyId + ":*");
                        invalidatedPatterns.add("hirr:rec:companies:*");
                    }

                    if (backgroundTaskService != null && jobId != null) {
                        try {
                            backgroundTaskService.enqueueTask(EnqueueRecommendationTaskRequest.builder()
                                    .taskType(RecommendationTaskType.REFRESH_CANDIDATE_MATCHES)
                                    .jobId(jobId)
                                    .companyId(companyId)
                                    .priority(4)
                                    .correlationId(eventId)
                                    .build());
                        } catch (Exception ex) {
                            log.debug("Failed to enqueue background candidate matching for job {}: {}", jobId, ex.getMessage());
                        }
                    }
                }

                case CANDIDATE_SKILLS_UPDATED, USER_PROFILE_UPDATED -> {
                    Long targetUserId = event.getUserId() != null ? event.getUserId() : event.getAggregateId();
                    affectedCategories.addAll(List.of(
                            RecommendationCategory.JOBS,
                            RecommendationCategory.SKILLS,
                            RecommendationCategory.CANDIDATES,
                            RecommendationCategory.CAREER_GROWTH
                    ));

                    if (targetUserId != null) {
                        cacheInvalidationService.invalidateUserInterestProfile(targetUserId);
                        cacheInvalidationService.invalidateJobRecommendations(targetUserId);
                        cacheInvalidationService.invalidateSkillRecommendations(targetUserId);
                        cacheInvalidationService.invalidateUnifiedFeed(targetUserId);
                        cacheInvalidationService.invalidateSimilarCandidates(targetUserId);
                        cacheInvalidationService.invalidateCandidateJobMatch(targetUserId, null);

                        invalidatedPatterns.add("hirr:rec:profiles:u:" + targetUserId);
                        invalidatedPatterns.add("hirr:rec:jobs:" + targetUserId + ":*");
                        invalidatedPatterns.add("hirr:rec:skills:" + targetUserId + ":*");
                        invalidatedPatterns.add("hirr:rec:unified:*:u:" + targetUserId + ":*");

                        // Recompute candidate matching data & user interest profile
                        CandidateJobMatchRepository matchRepo = matchRepositoryProvider.getIfAvailable();
                        if (matchRepo != null) {
                            matchRepo.deleteByCandidateId(targetUserId);
                            recalculatedEntities.add("CandidateJobMatch[candidateId=" + targetUserId + "] PURGED");
                        }

                        UserInterestProfilingService profilingService = interestProfilingServiceProvider.getIfAvailable();
                        if (profilingService != null) {
                            profilingService.calculateAndSaveProfile(targetUserId);
                            recalculatedEntities.add("UserInterestProfile[userId=" + targetUserId + "] RECOMPUTED");
                        }

                        if (backgroundTaskService != null) {
                            try {
                                backgroundTaskService.enqueueTask(EnqueueRecommendationTaskRequest.builder()
                                        .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                                        .userId(targetUserId)
                                        .priority(4)
                                        .correlationId(eventId)
                                        .build());
                            } catch (Exception ex) {
                                log.debug("Failed to enqueue background user recommendations refresh for user {}: {}", targetUserId, ex.getMessage());
                            }
                        }
                    }
                }

                case APPLICATION_SUBMITTED -> {
                    Long applicantUserId = event.getUserId();
                    affectedCategories.addAll(List.of(
                            RecommendationCategory.JOBS,
                            RecommendationCategory.HIRING_ACTIONS,
                            RecommendationCategory.CANDIDATES
                    ));

                    if (applicantUserId != null) {
                        cacheInvalidationService.invalidateJobRecommendations(applicantUserId);
                        cacheInvalidationService.invalidateUnifiedFeed(applicantUserId);
                        invalidatedPatterns.add("hirr:rec:jobs:" + applicantUserId + ":*");
                        invalidatedPatterns.add("hirr:rec:unified:*:u:" + applicantUserId + ":*");
                    }
                    if (companyId != null) {
                        cacheInvalidationService.invalidateHiringActions(null, companyId);
                        cacheInvalidationService.invalidateCandidateDiscovery(companyId);
                        invalidatedPatterns.add("hirr:rec:act:c:" + companyId + ":*");
                        invalidatedPatterns.add("hirr:rec:cand:disc:c:" + companyId + ":*");
                    }
                }

                case APPLICATION_STATUS_CHANGED, STAGE_CHANGED -> {
                    Long applicantUserId = event.getUserId();
                    affectedCategories.addAll(List.of(
                            RecommendationCategory.HIRING_ACTIONS,
                            RecommendationCategory.INTERVIEW_PREPARATION
                    ));

                    if (applicantUserId != null) {
                        cacheInvalidationService.invalidateUnifiedFeed(applicantUserId);
                    }
                    if (companyId != null) {
                        cacheInvalidationService.invalidateHiringActions(null, companyId);
                        cacheInvalidationService.invalidateInterviewPrep(applicantUserId, companyId);
                        invalidatedPatterns.add("hirr:rec:act:c:" + companyId + ":*");
                        invalidatedPatterns.add("hirr:rec:iprep:c:" + companyId + ":*");
                    }
                }

                case INTERVIEW_COMPLETED -> {
                    Long interviewId = event.getAggregateId();
                    Long candidateUserId = event.getUserId();
                    affectedCategories.addAll(List.of(
                            RecommendationCategory.INTERVIEW_PREPARATION,
                            RecommendationCategory.HIRING_ACTIONS
                    ));

                    if (interviewId != null) {
                        cacheInvalidationService.invalidateInterviewDossier(interviewId);
                        invalidatedPatterns.add("hirr:rec:iprep:dossier:i:" + interviewId + ":*");
                    }
                    cacheInvalidationService.invalidateInterviewPrep(candidateUserId, companyId);
                    if (companyId != null) {
                        cacheInvalidationService.invalidateHiringActions(null, companyId);
                        invalidatedPatterns.add("hirr:rec:act:c:" + companyId + ":*");
                    }
                }

                case COMPANY_VERIFICATION_STATUS_CHANGED -> {
                    affectedCategories.addAll(List.of(
                            RecommendationCategory.COMPANIES,
                            RecommendationCategory.CANDIDATES
                    ));
                    if (companyId != null) {
                        cacheInvalidationService.invalidateCompanyVerification(companyId);
                        cacheInvalidationService.invalidateCandidateDiscovery(companyId);
                        invalidatedPatterns.add("hirr:rec:cand:disc:c:" + companyId + ":*");
                    }
                    cacheInvalidationService.invalidateCompanyRecommendations(null);
                    invalidatedPatterns.add("hirr:rec:companies:*");
                }

                case RECOMMENDATION_PREFERENCES_CHANGED -> {
                    Long prefUserId = event.getUserId();
                    affectedCategories.addAll(List.of(
                            RecommendationCategory.JOBS,
                            RecommendationCategory.COMPANIES,
                            RecommendationCategory.PEOPLE,
                            RecommendationCategory.SKILLS
                    ));
                    if (prefUserId != null) {
                        cacheInvalidationService.invalidateJobRecommendations(prefUserId);
                        cacheInvalidationService.invalidateCompanyRecommendations(prefUserId);
                        cacheInvalidationService.invalidatePeopleRecommendations(prefUserId);
                        cacheInvalidationService.invalidateSkillRecommendations(prefUserId);
                        cacheInvalidationService.invalidateUnifiedFeed(prefUserId);
                        cacheInvalidationService.invalidateUserInterestProfile(prefUserId);
                        invalidatedPatterns.add("hirr:rec:*:u:" + prefUserId + ":*");
                    }
                }

                case RECOMMENDATION_REFRESH_REQUESTED -> {
                    Long refreshUserId = event.getUserId();
                    if (refreshUserId != null) {
                        cacheInvalidationService.invalidateJobRecommendations(refreshUserId);
                        cacheInvalidationService.invalidateUnifiedFeed(refreshUserId);
                        cacheInvalidationService.invalidateUserInterestProfile(refreshUserId);
                        invalidatedPatterns.add("hirr:rec:unified:*:u:" + refreshUserId + ":*");

                        UserInterestProfilingService profilingService = interestProfilingServiceProvider.getIfAvailable();
                        if (profilingService != null) {
                            profilingService.calculateAndSaveProfile(refreshUserId);
                            recalculatedEntities.add("UserInterestProfile[userId=" + refreshUserId + "] RECOMPUTED");
                        }
                    }
                }

                default -> {
                    log.debug("Event type {} does not require recommendation invalidation", eventType);
                    return RecommendationEventProcessingResult.builder()
                            .eventId(eventId)
                            .eventType(eventType)
                            .status("IGNORED_UNRELATED")
                            .executionTimeMs(System.currentTimeMillis() - startTime)
                            .timestamp(LocalDateTime.now())
                            .build();
                }
            }

            // Record category counts
            for (RecommendationCategory cat : affectedCategories) {
                categoryInvalidationCounts.computeIfAbsent(cat.name(), k -> new AtomicLong(0)).incrementAndGet();
            }

            // Mark event as processed in Redis
            markEventProcessed(eventId);

            long elapsed = System.currentTimeMillis() - startTime;
            totalEventsProcessed.incrementAndGet();
            totalExecutionTimeMs.addAndGet(elapsed);

            lastProcessedEventId = eventId;
            lastProcessedEventType = eventType.name();
            lastProcessedAt = LocalDateTime.now();

            log.info("Processed domain event [{}] id: {} in {}ms (affected: {})",
                    eventType, eventId, elapsed, affectedCategories);

            return resultBuilder
                    .status("PROCESSED")
                    .affectedCategories(affectedCategories)
                    .invalidatedKeyPatterns(invalidatedPatterns)
                    .recalculatedEntities(recalculatedEntities)
                    .executionTimeMs(elapsed)
                    .build();

        } catch (Exception ex) {
            totalEventsFailed.incrementAndGet();
            long elapsed = System.currentTimeMillis() - startTime;
            log.error("Failed to process recommendation domain event [{}]: {}", eventType, ex.getMessage(), ex);
            return resultBuilder
                    .status("FAILED")
                    .errorMessage(ex.getMessage())
                    .executionTimeMs(elapsed)
                    .build();
        }
    }

    @Override
    @Transactional
    public RecommendationEventProcessingResult processFeedbackEvent(RecommendationFeedbackEvent event) {
        long startTime = System.currentTimeMillis();
        totalEventsReceived.incrementAndGet();

        if (event == null || event.getUserId() == null) {
            return RecommendationEventProcessingResult.builder()
                    .status("IGNORED_UNRELATED")
                    .errorMessage("Feedback event or userId is null")
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        String eventId = "fb-" + event.getUserId() + "-" + event.getCategory() + "-" + event.getTargetId() + "-" + System.currentTimeMillis();
        String catName = event.getCategory() != null ? event.getCategory().name() : null;

        try {
            cacheInvalidationService.invalidateRecommendationFeedback(event.getUserId(), catName);
            cacheInvalidationService.invalidateUnifiedFeed(event.getUserId());

            if (event.getCategory() != null) {
                categoryInvalidationCounts.computeIfAbsent(event.getCategory().name(), k -> new AtomicLong(0)).incrementAndGet();
            }

            long elapsed = System.currentTimeMillis() - startTime;
            totalEventsProcessed.incrementAndGet();
            totalExecutionTimeMs.addAndGet(elapsed);

            lastProcessedEventId = eventId;
            lastProcessedEventType = "RECOMMENDATION_FEEDBACK";
            lastProcessedAt = LocalDateTime.now();

            log.debug("Processed RecommendationFeedbackEvent for userId={} category={} in {}ms",
                    event.getUserId(), catName, elapsed);

            return RecommendationEventProcessingResult.builder()
                    .eventId(eventId)
                    .status("PROCESSED")
                    .userId(event.getUserId())
                    .affectedCategories(event.getCategory() != null ? List.of(event.getCategory()) : Collections.emptyList())
                    .invalidatedKeyPatterns(List.of("hirr:rec:suppressed:" + event.getUserId() + ":*", "hirr:rec:unified:*:u:" + event.getUserId() + ":*"))
                    .executionTimeMs(elapsed)
                    .timestamp(LocalDateTime.now())
                    .build();
        } catch (Exception ex) {
            totalEventsFailed.incrementAndGet();
            long elapsed = System.currentTimeMillis() - startTime;
            log.error("Failed to process recommendation feedback event for userId {}: {}", event.getUserId(), ex.getMessage());
            return RecommendationEventProcessingResult.builder()
                    .eventId(eventId)
                    .status("FAILED")
                    .errorMessage(ex.getMessage())
                    .executionTimeMs(elapsed)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    @Override
    @Transactional
    public RecommendationEventProcessingResult triggerManualRefresh(TriggerRecommendationRefreshRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Refresh request cannot be null");
        }

        DomainEvent refreshEvent = DomainEvent.builder()
                .eventId("manual-refresh-" + UUID.randomUUID())
                .eventType(EventType.RECOMMENDATION_REFRESH_REQUESTED)
                .aggregateType("USER")
                .aggregateId(request.getUserId())
                .userId(request.getUserId())
                .payload(Map.of(
                        "companyId", request.getCompanyId() != null ? request.getCompanyId() : 0L,
                        "jobId", request.getJobId() != null ? request.getJobId() : 0L,
                        "forceRebuildProfile", request.isForceRebuildProfile()
                ))
                .build();

        if (backgroundTaskService != null && request.getUserId() != null) {
            try {
                backgroundTaskService.enqueueTask(EnqueueRecommendationTaskRequest.builder()
                        .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                        .userId(request.getUserId())
                        .companyId(request.getCompanyId())
                        .jobId(request.getJobId())
                        .priority(2)
                        .correlationId(refreshEvent.getEventId())
                        .build());
            } catch (Exception ex) {
                log.debug("Failed to enqueue background task for manual refresh: {}", ex.getMessage());
            }
        }

        return processDomainEvent(refreshEvent);
    }

    @Override
    public boolean isEventProcessed(String eventId) {
        if (eventId == null || eventId.isBlank()) {
            return false;
        }
        try {
            String key = redisKeyService.getRecommendationEventProcessedKey(eventId);
            Optional<String> val = cacheService.get(key, String.class);
            return val != null && val.isPresent();
        } catch (Exception ex) {
            log.warn("Redis check for event idempotency failed: {}. Proceeding with processing.", ex.getMessage());
            return false;
        }
    }

    private void markEventProcessed(String eventId) {
        if (eventId == null) return;
        try {
            String key = redisKeyService.getRecommendationEventProcessedKey(eventId);
            cacheService.set(key, "PROCESSED", DEDUPLICATION_TTL_SECONDS);
        } catch (Exception ex) {
            log.warn("Failed to mark event {} as processed in Redis: {}", eventId, ex.getMessage());
        }
    }

    @Override
    public RecommendationEventMetricsDto getMetrics() {
        long processed = totalEventsProcessed.get();
        long totalTime = totalExecutionTimeMs.get();
        double avgTime = processed > 0 ? (double) totalTime / processed : 0.0;

        Map<String, Long> types = new HashMap<>();
        eventTypeCounts.forEach((k, v) -> types.put(k, v.get()));

        Map<String, Long> cats = new HashMap<>();
        categoryInvalidationCounts.forEach((k, v) -> cats.put(k, v.get()));

        return RecommendationEventMetricsDto.builder()
                .totalEventsReceived(totalEventsReceived.get())
                .totalEventsProcessed(processed)
                .totalDuplicatesIgnored(totalDuplicatesIgnored.get())
                .totalEventsFailed(totalEventsFailed.get())
                .averageProcessingTimeMs(Math.round(avgTime * 100.0) / 100.0)
                .lastProcessedEventId(lastProcessedEventId)
                .lastProcessedEventType(lastProcessedEventType)
                .lastProcessedAt(lastProcessedAt)
                .eventTypeCounts(types)
                .categoryInvalidationCounts(cats)
                .build();
    }

    @Override
    public void resetMetrics() {
        totalEventsReceived.set(0);
        totalEventsProcessed.set(0);
        totalDuplicatesIgnored.set(0);
        totalEventsFailed.set(0);
        totalExecutionTimeMs.set(0);
        eventTypeCounts.clear();
        categoryInvalidationCounts.clear();
        lastProcessedEventId = null;
        lastProcessedEventType = null;
        lastProcessedAt = null;
        log.info("Reset recommendation event integration metrics");
    }

    private Long extractLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) return null;
        Object val = payload.get(key);
        if (val instanceof Number n) return n.longValue();
        if (val instanceof String s && !s.isBlank()) {
            try { return Long.parseLong(s.trim()); } catch (Exception ignored) {}
        }
        return null;
    }
}
