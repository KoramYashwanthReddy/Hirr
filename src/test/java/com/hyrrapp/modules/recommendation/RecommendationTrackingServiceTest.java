package com.hyrrapp.modules.recommendation;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.ActivityRecordRequest;
import com.hyrrapp.modules.recommendation.dto.request.BatchActivityRequest;
import com.hyrrapp.modules.recommendation.dto.request.BatchImpressionRequest;
import com.hyrrapp.modules.recommendation.dto.request.ImpressionRecordRequest;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationActivityDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationActivity;
import com.hyrrapp.modules.recommendation.entity.RecommendationImpression;
import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.impl.RecommendationTrackingServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 07: Recommendation Tracking Service Tests")
class RecommendationTrackingServiceTest {

    @Mock
    private RecommendationImpressionRepository impressionRepository;

    @Mock
    private RecommendationActivityRepository activityRepository;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private RecommendationMapper recommendationMapper;
    private RecommendationTrackingServiceImpl trackingService;

    private UserPrincipal candidateUser;
    private UserPrincipal adminUser;

    @BeforeEach
    void setUp() {
        lenient().when(cacheInvalidationServiceProvider.getIfAvailable()).thenReturn(cacheInvalidationService);
        recommendationMapper = new RecommendationMapper();

        trackingService = new RecommendationTrackingServiceImpl(
                impressionRepository,
                activityRepository,
                securityValidator,
                recommendationMapper,
                cacheInvalidationServiceProvider
        );

        candidateUser = UserPrincipal.builder()
                .id(101L)
                .email("candidate@hyrrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminUser = UserPrincipal.builder()
                .id(999L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();
    }

    @Test
    @DisplayName("Should record a single recommendation impression successfully")
    void shouldRecordSingleImpression() {
        ImpressionRecordRequest request = ImpressionRecordRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .position(0)
                .dwellTimeMs(1200L)
                .sourcePlacement("HERO_FEED")
                .idempotencyKey("rec:job:501:key1")
                .build();

        when(impressionRepository.findByUserIdAndIdempotencyKey(101L, "rec:job:501:key1"))
                .thenReturn(Optional.empty());
        when(impressionRepository.save(any(RecommendationImpression.class))).thenAnswer(i -> {
            RecommendationImpression imp = i.getArgument(0);
            imp.setId(1L);
            return imp;
        });

        RecommendationImpression result = trackingService.recordImpression(candidateUser, request);

        assertNotNull(result);
        assertEquals(101L, result.getUserId());
        assertEquals(RecommendationCategory.JOBS, result.getCategory());
        assertEquals(501L, result.getTargetId());
        assertEquals(0, result.getPosition());
        assertEquals(1200L, result.getDwellTimeMs());
        verify(securityValidator).assertUserNotAdmin(candidateUser);
        verify(impressionRepository).save(any(RecommendationImpression.class));
    }

    @Test
    @DisplayName("Should deduplicate impression when matching idempotency key already exists")
    void shouldDeduplicateImpressionOnKeyMatch() {
        RecommendationImpression existing = RecommendationImpression.builder()
                .id(10L)
                .userId(101L)
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .idempotencyKey("rec:job:501:key1")
                .build();

        when(impressionRepository.findByUserIdAndIdempotencyKey(101L, "rec:job:501:key1"))
                .thenReturn(Optional.of(existing));

        ImpressionRecordRequest request = ImpressionRecordRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .idempotencyKey("rec:job:501:key1")
                .build();

        RecommendationImpression result = trackingService.recordImpression(candidateUser, request);

        assertNotNull(result);
        assertEquals(10L, result.getId());
        verify(impressionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should record batch impressions and filter duplicate keys")
    void shouldRecordBatchImpressionsWithDeduplication() {
        ImpressionRecordRequest imp1 = ImpressionRecordRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(101L)
                .idempotencyKey("k1")
                .build();

        ImpressionRecordRequest imp2 = ImpressionRecordRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(102L)
                .idempotencyKey("k2")
                .build();

        // Already exists in DB:
        when(impressionRepository.existsByUserIdAndIdempotencyKey(101L, "k1")).thenReturn(false);
        when(impressionRepository.existsByUserIdAndIdempotencyKey(101L, "k2")).thenReturn(true);

        when(impressionRepository.saveAll(any())).thenAnswer(i -> i.getArgument(0));

        BatchImpressionRequest batchRequest = BatchImpressionRequest.builder()
                .impressions(List.of(imp1, imp2))
                .batchId("b-123")
                .sourcePlacement("SEARCH_FEED")
                .build();

        List<RecommendationImpression> saved = trackingService.recordBatchImpressions(candidateUser, batchRequest);

        assertNotNull(saved);
        assertEquals(1, saved.size());
        assertEquals(101L, saved.get(0).getTargetId());
        verify(impressionRepository).saveAll(any());
    }

    @Test
    @DisplayName("Should reject batch exceeding maximum size limit of 100")
    void shouldRejectBatchExceedingLimit() {
        List<ImpressionRecordRequest> oversized = new ArrayList<>();
        for (int i = 0; i < 101; i++) {
            oversized.add(ImpressionRecordRequest.builder()
                    .category(RecommendationCategory.JOBS)
                    .targetId((long) i)
                    .build());
        }

        BatchImpressionRequest request = BatchImpressionRequest.builder()
                .impressions(oversized)
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                trackingService.recordBatchImpressions(candidateUser, request));
    }

    @Test
    @DisplayName("Should record interaction activity and invalidate cache on positive signal")
    void shouldRecordActivityAndInvalidateCache() {
        ActivityRecordRequest request = ActivityRecordRequest.builder()
                .activityType(RecommendationActivityType.JOB_RECOMMENDATION_CLICKED)
                .category(RecommendationCategory.JOBS)
                .targetId(505L)
                .position(2)
                .idempotencyKey("click:505")
                .build();

        when(activityRepository.findByUserIdAndIdempotencyKey(101L, "click:505"))
                .thenReturn(Optional.empty());
        when(activityRepository.save(any(RecommendationActivity.class))).thenAnswer(i -> {
            RecommendationActivity act = i.getArgument(0);
            act.setId(100L);
            return act;
        });

        RecommendationActivityDto result = trackingService.recordActivity(candidateUser, request);

        assertNotNull(result);
        assertEquals(100L, result.getId());
        assertEquals(RecommendationActivityType.JOB_RECOMMENDATION_CLICKED, result.getActivityType());
        verify(activityRepository).save(any(RecommendationActivity.class));
        verify(cacheInvalidationService).invalidateUserDashboard(101L);
    }

    @Test
    @DisplayName("Should record batch activities and deduplicate keys")
    void shouldRecordBatchActivities() {
        ActivityRecordRequest act1 = ActivityRecordRequest.builder()
                .activityType(RecommendationActivityType.JOB_VIEWED)
                .category(RecommendationCategory.JOBS)
                .targetId(701L)
                .idempotencyKey("act-1")
                .build();

        when(activityRepository.existsByUserIdAndIdempotencyKey(101L, "act-1")).thenReturn(false);
        when(activityRepository.saveAll(any())).thenAnswer(i -> i.getArgument(0));

        BatchActivityRequest request = BatchActivityRequest.builder()
                .activities(List.of(act1))
                .batchId("batch-act-1")
                .build();

        List<RecommendationActivityDto> result = trackingService.recordBatchActivities(candidateUser, request);

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(RecommendationActivityType.JOB_VIEWED, result.get(0).getActivityType());
    }

    @Test
    @DisplayName("Should forbid ADMIN user from recording impressions or activities")
    void shouldForbidAdminRole() {
        doThrow(new AccessDeniedException("Administrative accounts excluded"))
                .when(securityValidator).assertUserNotAdmin(adminUser);

        ImpressionRecordRequest impRequest = ImpressionRecordRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(101L)
                .build();

        assertThrows(AccessDeniedException.class, () ->
                trackingService.recordImpression(adminUser, impRequest));

        ActivityRecordRequest actRequest = ActivityRecordRequest.builder()
                .activityType(RecommendationActivityType.JOB_VIEWED)
                .category(RecommendationCategory.JOBS)
                .targetId(101L)
                .build();

        assertThrows(AccessDeniedException.class, () ->
                trackingService.recordActivity(adminUser, actRequest));
    }
}
