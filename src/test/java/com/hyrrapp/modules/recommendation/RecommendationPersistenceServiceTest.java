package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.entity.RecommendationImpression;
import com.hyrrapp.modules.recommendation.entity.UserSavedJob;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recommendation.service.impl.RecommendationPersistenceServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("RecommendationPersistenceService Unit & Security Tests")
class RecommendationPersistenceServiceTest {

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;

    @Mock
    private RecommendationImpressionRepository impressionRepository;

    @Mock
    private UserSavedJobRepository savedJobRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @InjectMocks
    private RecommendationPersistenceServiceImpl persistenceService;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal adminPrincipal;
    private UserPrincipal superAdminPrincipal;

    @BeforeEach
    void setUp() {
        candidatePrincipal = UserPrincipal.builder()
                .id(101L)
                .email("jobseeker@example.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(Collections.emptyList())
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(998L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .enabled(true)
                .authorities(Collections.emptyList())
                .build();

        superAdminPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("superadmin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(Collections.emptyList())
                .build();
    }

    @Test
    @DisplayName("Should record new recommendation feedback successfully")
    void shouldRecordNewFeedbackSuccessfully() {
        RecommendationFeedbackRequest request = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .feedbackType(FeedbackType.RELEVANT)
                .reason("Matches my tech stack")
                .recommendationTrackingId("trk-job-501")
                .build();

        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(101L, RecommendationCategory.JOBS, 501L))
                .thenReturn(Optional.empty());
        when(feedbackRepository.save(any(RecommendationFeedback.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecommendationFeedback result = persistenceService.recordFeedback(candidatePrincipal, request);

        assertThat(result).isNotNull();
        assertThat(result.getUserId()).isEqualTo(101L);
        assertThat(result.getCategory()).isEqualTo(RecommendationCategory.JOBS);
        assertThat(result.getTargetId()).isEqualTo(501L);
        assertThat(result.getFeedbackType()).isEqualTo(FeedbackType.RELEVANT);
        assertThat(result.getReason()).isEqualTo("Matches my tech stack");
        assertThat(result.getTrackingId()).isEqualTo("trk-job-501");
        verify(feedbackRepository, times(1)).save(any(RecommendationFeedback.class));
    }

    @Test
    @DisplayName("Should update existing feedback state when repeated (state upsert)")
    void shouldUpdateExistingFeedbackState() {
        RecommendationFeedback existing = RecommendationFeedback.builder()
                .id(1L)
                .userId(101L)
                .category(RecommendationCategory.COMPANIES)
                .targetId(42L)
                .feedbackType(FeedbackType.DISMISS)
                .reason("Old reason")
                .build();

        RecommendationFeedbackRequest updateRequest = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.COMPANIES)
                .targetId(42L)
                .feedbackType(FeedbackType.RELEVANT)
                .reason("Changed my mind, very interested now")
                .recommendationTrackingId("trk-comp-42-new")
                .build();

        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(101L, RecommendationCategory.COMPANIES, 42L))
                .thenReturn(Optional.of(existing));
        when(feedbackRepository.save(any(RecommendationFeedback.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RecommendationFeedback result = persistenceService.recordFeedback(candidatePrincipal, updateRequest);

        assertThat(result.getFeedbackType()).isEqualTo(FeedbackType.RELEVANT);
        assertThat(result.getReason()).isEqualTo("Changed my mind, very interested now");
        assertThat(result.getTrackingId()).isEqualTo("trk-comp-42-new");
    }

    @Test
    @DisplayName("Should save job and invalidate cache when feedback type is SAVE for JOBS category")
    void shouldSaveJobWhenFeedbackIsSave() {
        RecommendationFeedbackRequest request = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(777L)
                .feedbackType(FeedbackType.SAVE)
                .build();

        JobPosting jobPosting = JobPosting.builder().id(777L).savedCount(0).build();

        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(101L, RecommendationCategory.JOBS, 777L))
                .thenReturn(Optional.empty());
        when(feedbackRepository.save(any(RecommendationFeedback.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(savedJobRepository.findByUserIdAndJobId(101L, 777L)).thenReturn(Optional.empty());
        when(savedJobRepository.save(any(UserSavedJob.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(jobPostingRepository.findById(777L)).thenReturn(Optional.of(jobPosting));

        RecommendationFeedback result = persistenceService.recordFeedback(candidatePrincipal, request);

        assertThat(result).isNotNull();
        verify(savedJobRepository, times(1)).save(any(UserSavedJob.class));
        verify(jobPostingRepository, times(1)).save(argThat(j -> j.getSavedCount() == 1));
        verify(cacheInvalidationService, times(1)).invalidateUserDashboard(101L);
    }

    @Test
    @DisplayName("Should strictly reject ADMIN accounts from recommendation feedback with AccessDeniedException")
    void shouldRejectAdminFromFeedback() {
        RecommendationFeedbackRequest request = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(123L)
                .feedbackType(FeedbackType.RELEVANT)
                .build();

        assertThatThrownBy(() -> persistenceService.recordFeedback(adminPrincipal, request))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Administrative accounts (ADMIN / SUPER_ADMIN) are strictly excluded");

        assertThatThrownBy(() -> persistenceService.recordFeedback(superAdminPrincipal, request))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Administrative accounts (ADMIN / SUPER_ADMIN) are strictly excluded");
    }

    @Test
    @DisplayName("Should strictly reject unauthenticated or null principal")
    void shouldRejectUnauthenticatedPrincipal() {
        RecommendationFeedbackRequest request = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(123L)
                .feedbackType(FeedbackType.RELEVANT)
                .build();

        assertThatThrownBy(() -> persistenceService.recordFeedback(null, request))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Authentication required");
    }

    @Test
    @DisplayName("Should record single and bulk recommendation impressions")
    void shouldRecordImpressions() {
        when(impressionRepository.save(any(RecommendationImpression.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(impressionRepository.saveAll(anyList()))
                .thenAnswer(inv -> inv.getArgument(0));

        RecommendationImpression single = persistenceService.recordImpression(
                101L,
                RecommendationCategory.PEOPLE,
                301L,
                "trk-p-301",
                "DISCOVERY_PEOPLE"
        );
        assertThat(single).isNotNull();
        assertThat(single.getUserId()).isEqualTo(101L);
        assertThat(single.getTargetId()).isEqualTo(301L);

        List<RecommendationImpression> bulk = persistenceService.recordBulkImpressions(
                101L,
                RecommendationCategory.JOBS,
                List.of(10L, 20L, 30L),
                "bulk-trk",
                "JOBS_FEED"
        );
        assertThat(bulk).hasSize(3);
    }

    @Test
    @DisplayName("Should unsave job and decrement count safely")
    void shouldUnsaveJobSafely() {
        JobPosting jobPosting = JobPosting.builder().id(555L).savedCount(5).build();

        when(savedJobRepository.existsByUserIdAndJobId(101L, 555L)).thenReturn(true);
        when(jobPostingRepository.findById(555L)).thenReturn(Optional.of(jobPosting));

        persistenceService.unsaveJob(candidatePrincipal, 555L);

        verify(savedJobRepository, times(1)).deleteByUserIdAndJobId(101L, 555L);
        verify(jobPostingRepository, times(1)).save(argThat(j -> j.getSavedCount() == 4));
        verify(cacheInvalidationService, times(1)).invalidateUserDashboard(101L);
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when saving non-existent job")
    void shouldThrowWhenJobNotFound() {
        when(jobPostingRepository.existsById(9999L)).thenReturn(false);

        assertThatThrownBy(() -> persistenceService.saveJob(candidatePrincipal, 9999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Job posting not found with ID: 9999");
    }
}
