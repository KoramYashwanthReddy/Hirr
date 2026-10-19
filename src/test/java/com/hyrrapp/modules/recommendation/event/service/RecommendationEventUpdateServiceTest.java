package com.hyrrapp.modules.recommendation.event.service;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.event.RecommendationFeedbackEvent;
import com.hyrrapp.modules.recommendation.event.dto.RecommendationEventMetricsDto;
import com.hyrrapp.modules.recommendation.event.dto.RecommendationEventProcessingResult;
import com.hyrrapp.modules.recommendation.event.dto.TriggerRecommendationRefreshRequest;
import com.hyrrapp.modules.recommendation.event.service.impl.RecommendationEventUpdateServiceImpl;
import com.hyrrapp.modules.recommendation.repository.CandidateJobMatchRepository;
import com.hyrrapp.modules.recommendation.service.UserInterestProfilingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationEventUpdateServiceTest {

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private CacheService cacheService;

    @Mock
    private RedisKeyService redisKeyService;

    @Mock
    private ObjectProvider<CandidateJobMatchRepository> matchRepositoryProvider;

    @Mock
    private ObjectProvider<UserInterestProfilingService> interestProfilingServiceProvider;

    @Mock
    private CandidateJobMatchRepository matchRepository;

    @Mock
    private UserInterestProfilingService interestProfilingService;

    private RecommendationEventUpdateServiceImpl updateService;

    @BeforeEach
    void setUp() {
        updateService = new RecommendationEventUpdateServiceImpl(
                cacheInvalidationService,
                cacheService,
                redisKeyService,
                matchRepositoryProvider,
                interestProfilingServiceProvider
        );
        lenient().when(matchRepositoryProvider.getIfAvailable()).thenReturn(matchRepository);
        lenient().when(interestProfilingServiceProvider.getIfAvailable()).thenReturn(interestProfilingService);
        lenient().when(redisKeyService.getRecommendationEventProcessedKey(anyString()))
                .thenAnswer(i -> "hirr:rec:event:processed:" + i.getArgument(0));
        lenient().when(cacheService.get(anyString(), eq(String.class))).thenReturn(Optional.empty());
        updateService.resetMetrics();
    }

    @Test
    @DisplayName("JOB_POSTING_CLOSED purges candidate matches and evicts related caches")
    void processDomainEvent_jobClosed_purgesMatchesAndEvicts() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-job-close-1")
                .eventType(EventType.JOB_POSTING_CLOSED)
                .aggregateType("JOB_POSTING")
                .aggregateId(101L)
                .payload(Map.of("companyId", 50L, "jobId", 101L))
                .build();

        when(cacheService.get(eq("hirr:rec:event:processed:evt-job-close-1"), eq(String.class)))
                .thenReturn(Optional.empty());

        RecommendationEventProcessingResult result = updateService.processDomainEvent(event);

        assertNotNull(result);
        assertEquals("PROCESSED", result.getStatus());
        assertTrue(result.getAffectedCategories().contains(RecommendationCategory.JOBS));
        assertTrue(result.getAffectedCategories().contains(RecommendationCategory.SIMILAR_JOBS));
        assertTrue(result.getAffectedCategories().contains(RecommendationCategory.CANDIDATES));

        verify(cacheInvalidationService).invalidateSimilarJobs(101L);
        verify(cacheInvalidationService).invalidateCandidateJobMatch(null, 101L);
        verify(cacheInvalidationService).invalidateJobCache(50L, 101L);
        verify(cacheInvalidationService).invalidateCandidateDiscovery(50L);
        verify(cacheInvalidationService).invalidateHiringActions(null, 50L);
        verify(matchRepository).deleteByJobId(101L);

        verify(cacheService).set(eq("hirr:rec:event:processed:evt-job-close-1"), eq("PROCESSED"), anyLong());
    }

    @Test
    @DisplayName("JOB_POSTING_CREATED evicts similar jobs, candidate matching and discovery")
    void processDomainEvent_jobCreated_evictsRelatedCaches() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-job-create-1")
                .eventType(EventType.JOB_POSTING_CREATED)
                .aggregateType("JOB_POSTING")
                .aggregateId(202L)
                .payload(Map.of("companyId", 60L, "jobId", 202L))
                .build();

        RecommendationEventProcessingResult result = updateService.processDomainEvent(event);

        assertNotNull(result);
        assertEquals("PROCESSED", result.getStatus());
        verify(cacheInvalidationService).invalidateSimilarJobs(202L);
        verify(cacheInvalidationService).invalidateCandidateJobMatch(null, 202L);
        verify(cacheInvalidationService).invalidateJobCache(60L, 202L);
        verify(cacheInvalidationService).invalidateCandidateDiscovery(60L);
        verify(cacheInvalidationService).invalidateCompanyRecommendations(null);
    }

    @Test
    @DisplayName("CANDIDATE_SKILLS_UPDATED recalculates interest profile and purges stale candidate matches")
    void processDomainEvent_skillsUpdated_recomputesProfileAndPurgesMatches() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-skill-upd-1")
                .eventType(EventType.CANDIDATE_SKILLS_UPDATED)
                .aggregateType("USER")
                .aggregateId(77L)
                .userId(77L)
                .build();

        RecommendationEventProcessingResult result = updateService.processDomainEvent(event);

        assertNotNull(result);
        assertEquals("PROCESSED", result.getStatus());
        verify(cacheInvalidationService).invalidateUserInterestProfile(77L);
        verify(cacheInvalidationService).invalidateJobRecommendations(77L);
        verify(cacheInvalidationService).invalidateSkillRecommendations(77L);
        verify(cacheInvalidationService).invalidateUnifiedFeed(77L);
        verify(cacheInvalidationService).invalidateSimilarCandidates(77L);
        verify(cacheInvalidationService).invalidateCandidateJobMatch(77L, null);

        verify(matchRepository).deleteByCandidateId(77L);
        verify(interestProfilingService).calculateAndSaveProfile(77L);
    }

    @Test
    @DisplayName("APPLICATION_SUBMITTED invalidates candidate job recommendations and company hiring actions")
    void processDomainEvent_applicationSubmitted_evictsJobAndActions() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-app-sub-1")
                .eventType(EventType.APPLICATION_SUBMITTED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(501L)
                .userId(15L)
                .payload(Map.of("companyId", 88L, "jobId", 300L))
                .build();

        RecommendationEventProcessingResult result = updateService.processDomainEvent(event);

        assertNotNull(result);
        assertEquals("PROCESSED", result.getStatus());
        verify(cacheInvalidationService).invalidateJobRecommendations(15L);
        verify(cacheInvalidationService).invalidateUnifiedFeed(15L);
        verify(cacheInvalidationService).invalidateHiringActions(null, 88L);
        verify(cacheInvalidationService).invalidateCandidateDiscovery(88L);
    }

    @Test
    @DisplayName("INTERVIEW_COMPLETED invalidates interview dossiers and prep recommendations")
    void processDomainEvent_interviewCompleted_evictsInterviewPrep() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-int-comp-1")
                .eventType(EventType.INTERVIEW_COMPLETED)
                .aggregateType("INTERVIEW")
                .aggregateId(900L)
                .userId(25L)
                .payload(Map.of("companyId", 99L))
                .build();

        RecommendationEventProcessingResult result = updateService.processDomainEvent(event);

        assertNotNull(result);
        assertEquals("PROCESSED", result.getStatus());
        verify(cacheInvalidationService).invalidateInterviewDossier(900L);
        verify(cacheInvalidationService).invalidateInterviewPrep(25L, 99L);
        verify(cacheInvalidationService).invalidateHiringActions(null, 99L);
    }

    @Test
    @DisplayName("Idempotency: Repeated processing of the same eventId is skipped cleanly")
    void processDomainEvent_duplicateEventId_isSkipped() {
        when(cacheService.get(eq("hirr:rec:event:processed:evt-dupe-1"), eq(String.class)))
                .thenReturn(Optional.of("PROCESSED"));

        DomainEvent event = DomainEvent.builder()
                .eventId("evt-dupe-1")
                .eventType(EventType.JOB_POSTING_UPDATED)
                .aggregateId(101L)
                .build();

        RecommendationEventProcessingResult result = updateService.processDomainEvent(event);

        assertNotNull(result);
        assertEquals("DUPLICATE_SKIPPED", result.getStatus());
        verifyNoInteractions(cacheInvalidationService);
        verifyNoInteractions(matchRepository);
    }

    @Test
    @DisplayName("RecommendationFeedbackEvent evicts suppression cache and unified feed")
    void processFeedbackEvent_evictsSuppressionAndUnifiedFeed() {
        RecommendationFeedbackEvent fbEvent = RecommendationFeedbackEvent.builder()
                .userId(33L)
                .category(RecommendationCategory.JOBS)
                .targetId(100L)
                .feedbackType(FeedbackType.NOT_INTERESTED)
                .active(true)
                .timestamp(LocalDateTime.now())
                .build();

        RecommendationEventProcessingResult result = updateService.processFeedbackEvent(fbEvent);

        assertNotNull(result);
        assertEquals("PROCESSED", result.getStatus());
        verify(cacheInvalidationService).invalidateRecommendationFeedback(33L, "JOBS");
        verify(cacheInvalidationService).invalidateUnifiedFeed(33L);
    }

    @Test
    @DisplayName("Manual refresh request orchestrates targeted cache invalidation and profile rebuild")
    void triggerManualRefresh_orchestratesTargetedRefresh() {
        TriggerRecommendationRefreshRequest req = TriggerRecommendationRefreshRequest.builder()
                .userId(44L)
                .forceRebuildProfile(true)
                .build();

        RecommendationEventProcessingResult result = updateService.triggerManualRefresh(req);

        assertNotNull(result);
        assertEquals("PROCESSED", result.getStatus());
        verify(cacheInvalidationService).invalidateJobRecommendations(44L);
        verify(cacheInvalidationService).invalidateUnifiedFeed(44L);
        verify(cacheInvalidationService).invalidateUserInterestProfile(44L);
        verify(interestProfilingService).calculateAndSaveProfile(44L);
    }

    @Test
    @DisplayName("Operational metrics accurately record event counters and latencies")
    void getMetrics_accuratelyReportsCounters() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-metric-1")
                .eventType(EventType.COMPANY_VERIFICATION_STATUS_CHANGED)
                .aggregateId(10L)
                .payload(Map.of("companyId", 10L))
                .build();

        updateService.processDomainEvent(event);

        RecommendationEventMetricsDto metrics = updateService.getMetrics();
        assertNotNull(metrics);
        assertEquals(1, metrics.getTotalEventsReceived());
        assertEquals(1, metrics.getTotalEventsProcessed());
        assertEquals(0, metrics.getTotalEventsFailed());
        assertEquals(0, metrics.getTotalDuplicatesIgnored());
        assertTrue(metrics.getEventTypeCounts().containsKey("COMPANY_VERIFICATION_STATUS_CHANGED"));
    }
}
