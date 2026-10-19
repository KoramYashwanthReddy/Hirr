package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationDismissalRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationDismissalStatusDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.impl.RecommendationFeedbackServiceImpl;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationFeedbackServiceTest {

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private UserSavedJobRepository savedJobRepository;
    @Mock
    private RecommendationSecurityValidator securityValidator;
    @Mock
    private RedisKeyService redisKeyService;
    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;
    @Mock
    private ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;
    @Mock
    private CacheService cacheService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private RecommendationFeedbackServiceImpl feedbackService;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        lenient().when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        lenient().when(cacheInvalidationServiceProvider.getIfAvailable()).thenReturn(cacheInvalidationService);
        lenient().when(redisKeyService.getRecommendationSuppressedKey(anyLong(), anyString()))
                .thenAnswer(inv -> "hirr:rec:suppressed:" + inv.getArgument(0) + ":" + inv.getArgument(1).toString().toLowerCase());

        feedbackService = new RecommendationFeedbackServiceImpl(
                feedbackRepository,
                jobPostingRepository,
                jobApplicationRepository,
                savedJobRepository,
                securityValidator,
                redisKeyService,
                cacheServiceProvider,
                cacheInvalidationServiceProvider,
                eventPublisher,
                objectMapper
        );

        candidatePrincipal = UserPrincipal.builder()
                .id(42L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("admin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .build();
    }

    @Test
    @DisplayName("Should submit negative feedback and record active suppression")
    void shouldSubmitNegativeFeedbackAndSuppress() {
        when(jobPostingRepository.existsById(101L)).thenReturn(true);
        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(42L, RecommendationCategory.JOBS, 101L))
                .thenReturn(Optional.empty());

        when(feedbackRepository.save(any(RecommendationFeedback.class)))
                .thenAnswer(inv -> {
                    RecommendationFeedback f = inv.getArgument(0);
                    f.setId(1L);
                    return f;
                });

        RecommendationFeedbackRequest request = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(101L)
                .feedbackType(FeedbackType.NOT_RELEVANT)
                .reason("Mismatched tech stack")
                .recommendationTrackingId("track-101")
                .build();

        RecommendationFeedback feedback = feedbackService.submitFeedback(candidatePrincipal, request);

        assertThat(feedback).isNotNull();
        assertThat(feedback.getFeedbackType()).isEqualTo(FeedbackType.NOT_RELEVANT);
        assertThat(feedback.isActive()).isTrue();
        assertThat(feedback.getDismissedAt()).isNotNull();

        verify(securityValidator).assertUserNotAdmin(candidatePrincipal);
        verify(jobPostingRepository).existsById(101L);
        verify(feedbackRepository).save(any(RecommendationFeedback.class));
        verify(cacheService).delete("hirr:rec:suppressed:42:jobs");
        verify(cacheInvalidationService).invalidateRecommendationFeedback(42L, "JOBS");
        verify(eventPublisher).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("Should submit positive feedback and mark active as false so target is not suppressed")
    void shouldSubmitPositiveFeedbackWithoutSuppression() {
        when(jobPostingRepository.existsById(102L)).thenReturn(true);
        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(42L, RecommendationCategory.JOBS, 102L))
                .thenReturn(Optional.empty());

        when(feedbackRepository.save(any(RecommendationFeedback.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecommendationFeedbackRequest request = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(102L)
                .feedbackType(FeedbackType.POSITIVE_FEEDBACK)
                .reason("Great role")
                .build();

        RecommendationFeedback feedback = feedbackService.submitFeedback(candidatePrincipal, request);

        assertThat(feedback.isActive()).isFalse();
        assertThat(feedback.getDismissedAt()).isNull();
    }

    @Test
    @DisplayName("Should handle ALREADY_APPLIED feedback and verify against application repository")
    void shouldHandleAlreadyAppliedFeedback() {
        when(jobPostingRepository.existsById(103L)).thenReturn(true);
        when(jobApplicationRepository.existsByIdAndUserId(103L, 42L)).thenReturn(true);
        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(42L, RecommendationCategory.JOBS, 103L))
                .thenReturn(Optional.empty());

        when(feedbackRepository.save(any(RecommendationFeedback.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecommendationFeedbackRequest request = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(103L)
                .feedbackType(FeedbackType.ALREADY_APPLIED)
                .reason("Applied on company website")
                .build();

        RecommendationFeedback feedback = feedbackService.submitFeedback(candidatePrincipal, request);

        assertThat(feedback.getFeedbackType()).isEqualTo(FeedbackType.ALREADY_APPLIED);
        assertThat(feedback.isActive()).isTrue();
        verify(jobApplicationRepository).existsByIdAndUserId(103L, 42L);
    }

    @Test
    @DisplayName("Should handle idempotent feedback submissions without rewriting")
    void shouldHandleIdempotentSubmission() {
        when(jobPostingRepository.existsById(104L)).thenReturn(true);
        RecommendationFeedback existing = RecommendationFeedback.builder()
                .id(5L)
                .userId(42L)
                .category(RecommendationCategory.JOBS)
                .targetId(104L)
                .feedbackType(FeedbackType.WRONG_SKILLS)
                .active(true)
                .reason("Requires Go")
                .build();

        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(42L, RecommendationCategory.JOBS, 104L))
                .thenReturn(Optional.of(existing));

        RecommendationFeedbackRequest request = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(104L)
                .feedbackType(FeedbackType.WRONG_SKILLS)
                .reason("Requires Go")
                .build();

        RecommendationFeedback feedback = feedbackService.submitFeedback(candidatePrincipal, request);

        assertThat(feedback.getId()).isEqualTo(5L);
        verify(feedbackRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when target job does not exist")
    void shouldThrowWhenJobNotFound() {
        when(jobPostingRepository.existsById(999L)).thenReturn(false);

        RecommendationFeedbackRequest request = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(999L)
                .feedbackType(FeedbackType.NOT_RELEVANT)
                .build();

        assertThatThrownBy(() -> feedbackService.submitFeedback(candidatePrincipal, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Job posting not found");
    }

    @Test
    @DisplayName("Should reject admin users attempting to provide personal recommendation feedback")
    void shouldRejectAdminUsers() {
        doThrow(new AccessDeniedException("Administrative accounts are excluded"))
                .when(securityValidator).assertUserNotAdmin(adminPrincipal);

        RecommendationFeedbackRequest request = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(101L)
                .feedbackType(FeedbackType.RELEVANT)
                .build();

        assertThatThrownBy(() -> feedbackService.submitFeedback(adminPrincipal, request))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Should dismiss recommendation with duration TTL")
    void shouldDismissWithDurationDays() {
        when(jobPostingRepository.existsById(105L)).thenReturn(true);
        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(42L, RecommendationCategory.JOBS, 105L))
                .thenReturn(Optional.empty());

        when(feedbackRepository.save(any(RecommendationFeedback.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecommendationDismissalRequest request = RecommendationDismissalRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(105L)
                .feedbackType(FeedbackType.HIDE_RECOMMENDATION)
                .reason("Temporary hide")
                .durationDays(14)
                .build();

        RecommendationFeedback feedback = feedbackService.dismissRecommendation(candidatePrincipal, request);

        assertThat(feedback.isActive()).isTrue();
        assertThat(feedback.getFeedbackType()).isEqualTo(FeedbackType.HIDE_RECOMMENDATION);
        assertThat(feedback.getDismissedAt()).isNotNull();
        assertThat(feedback.getExpiresAt()).isNotNull();
        assertThat(feedback.getExpiresAt()).isAfter(LocalDateTime.now().plusDays(13));
    }

    @Test
    @DisplayName("Should restore dismissed recommendation and deactivate suppression")
    void shouldRestoreDismissedRecommendation() {
        RecommendationFeedback dismissed = RecommendationFeedback.builder()
                .id(10L)
                .userId(42L)
                .category(RecommendationCategory.JOBS)
                .targetId(106L)
                .feedbackType(FeedbackType.DISMISS)
                .active(true)
                .dismissedAt(LocalDateTime.now().minusDays(1))
                .build();

        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(42L, RecommendationCategory.JOBS, 106L))
                .thenReturn(Optional.of(dismissed));

        when(feedbackRepository.save(any(RecommendationFeedback.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecommendationFeedback restored = feedbackService.restoreDismissal(candidatePrincipal, RecommendationCategory.JOBS, 106L);

        assertThat(restored.isActive()).isFalse();
        assertThat(restored.getDismissedAt()).isNull();
        assertThat(restored.getExpiresAt()).isNull();

        verify(cacheService).delete("hirr:rec:suppressed:42:jobs");
        verify(cacheInvalidationService).invalidateRecommendationFeedback(42L, "JOBS");
    }

    @Test
    @DisplayName("Should check whether target is suppressed based on active state and TTL")
    void shouldCheckSuppressionStatus() {
        // Mock Redis cache returning suppressed IDs
        when(cacheService.getString("hirr:rec:suppressed:42:jobs"))
                .thenReturn(Optional.of("[101, 102]"));

        boolean is101Suppressed = feedbackService.isSuppressed(42L, RecommendationCategory.JOBS, 101L);
        boolean is999Suppressed = feedbackService.isSuppressed(42L, RecommendationCategory.JOBS, 999L);

        assertThat(is101Suppressed).isTrue();
        assertThat(is999Suppressed).isFalse();
    }

    @Test
    @DisplayName("Should fetch suppressed target IDs from DB and populate cache on cache miss")
    void shouldFetchSuppressedFromDbOnCacheMiss() {
        when(cacheService.getString("hirr:rec:suppressed:42:jobs")).thenReturn(Optional.empty());
        when(feedbackRepository.findActiveSuppressedTargetIds(eq(42L), eq(RecommendationCategory.JOBS), any(), any()))
                .thenReturn(List.of(201L, 202L));

        Set<Long> suppressed = feedbackService.getSuppressedTargetIds(42L, RecommendationCategory.JOBS);

        assertThat(suppressed).containsExactlyInAnyOrder(201L, 202L);
        verify(cacheService).setString(eq("hirr:rec:suppressed:42:jobs"), anyString(), eq(3600L));
    }

    @Test
    @DisplayName("Should return detailed dismissal status DTO")
    void shouldReturnDetailedDismissalStatus() {
        RecommendationFeedback feedback = RecommendationFeedback.builder()
                .userId(42L)
                .category(RecommendationCategory.JOBS)
                .targetId(107L)
                .feedbackType(FeedbackType.WRONG_LOCATION)
                .reason("Too far from home")
                .active(true)
                .dismissedAt(LocalDateTime.now().minusHours(2))
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build();

        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(42L, RecommendationCategory.JOBS, 107L))
                .thenReturn(Optional.of(feedback));

        RecommendationDismissalStatusDto status = feedbackService.getDismissalStatus(
                candidatePrincipal, RecommendationCategory.JOBS, 107L);

        assertThat(status.isSuppressed()).isTrue();
        assertThat(status.isActive()).isTrue();
        assertThat(status.isExpired()).isFalse();
        assertThat(status.getFeedbackType()).isEqualTo(FeedbackType.WRONG_LOCATION);
        assertThat(status.getReason()).isEqualTo("Too far from home");
    }

    @Test
    @DisplayName("Should paginate user feedback history")
    void shouldPaginateUserFeedbackHistory() {
        Page<RecommendationFeedback> page = new PageImpl<>(List.of(
                RecommendationFeedback.builder().id(1L).userId(42L).build()
        ));

        when(feedbackRepository.findByUserIdAndCategoryAndActive(eq(42L), eq(RecommendationCategory.JOBS), eq(true), any()))
                .thenReturn(page);

        Page<RecommendationFeedback> result = feedbackService.getUserFeedbackHistory(
                candidatePrincipal, RecommendationCategory.JOBS, true, PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);
        verify(securityValidator).assertUserNotAdmin(candidatePrincipal);
    }
}
