package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationPreferenceService;
import com.hyrrapp.modules.recommendation.service.impl.JobRecommendationServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 06: Job Recommendation Service Tests")
class JobRecommendationServiceTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private RecommendationPreferenceService preferenceService;

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;

    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private UserSavedJobRepository savedJobRepository;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    private RecommendationMapper recommendationMapper;
    private JobRecommendationServiceImpl jobRecommendationService;

    private UserPrincipal testUser;
    private UserPrincipal adminUser;
    private Pageable pageable;

    @BeforeEach
    void setUp() {
        recommendationMapper = new RecommendationMapper();
        jobRecommendationService = new JobRecommendationServiceImpl(
                jobPostingRepository,
                preferenceService,
                feedbackRepository,
                jobPreferenceRepository,
                userSkillRepository,
                savedJobRepository,
                securityValidator,
                recommendationMapper
        );

        testUser = UserPrincipal.builder()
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

        pageable = PageRequest.of(0, 10);
    }

    @Test
    @DisplayName("Should return empty page when JOBS category is excluded in user preferences")
    void shouldReturnEmptyWhenJobsCategoryExcluded() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .excludedCategories(List.of("JOBS"))
                .build();
        when(preferenceService.getPreferences(101L)).thenReturn(prefs);

        PageResponse<JobRecommendationDto> response = jobRecommendationService.getRecommendedJobs(testUser, pageable);

        assertNotNull(response);
        assertEquals(0, response.getTotalElements());
        assertTrue(response.getContent().isEmpty());
        verify(jobPostingRepository, never()).findAll();
    }

    @Test
    @DisplayName("Should filter out jobs dismissed or rejected in feedback")
    void shouldExcludeDismissedJobs() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(50)
                .build();
        when(preferenceService.getPreferences(101L)).thenReturn(prefs);

        JobPosting job1 = JobPosting.builder().id(1L).title("Backend Engineer").status("ACTIVE").skills("Java, Spring").build();
        JobPosting job2 = JobPosting.builder().id(2L).title("Frontend Engineer").status("ACTIVE").skills("React, CSS").build();
        when(jobPostingRepository.findAll()).thenReturn(List.of(job1, job2));

        // User dismissed job #2
        when(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(101L, RecommendationCategory.JOBS, FeedbackType.DISMISS))
                .thenReturn(List.of(2L));
        when(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(101L, RecommendationCategory.JOBS, FeedbackType.NOT_RELEVANT))
                .thenReturn(Collections.emptyList());
        when(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(101L, RecommendationCategory.JOBS, FeedbackType.NOT_INTERESTED))
                .thenReturn(Collections.emptyList());

        PageResponse<JobRecommendationDto> response = jobRecommendationService.getRecommendedJobs(testUser, pageable);

        assertNotNull(response);
        assertEquals(1, response.getTotalElements());
        assertEquals(1L, response.getContent().get(0).getJobId());
    }

    @Test
    @DisplayName("Should filter out jobs scoring below minMatchScoreThreshold")
    void shouldFilterJobsBelowThreshold() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(80) // High threshold
                .build();
        when(preferenceService.getPreferences(101L)).thenReturn(prefs);

        // Job 1 has baseline score 65, no matches -> 65 (below 80)
        JobPosting job1 = JobPosting.builder().id(1L).title("QA Engineer").status("ACTIVE").build();
        when(jobPostingRepository.findAll()).thenReturn(List.of(job1));

        PageResponse<JobRecommendationDto> response = jobRecommendationService.getRecommendedJobs(testUser, pageable);

        assertNotNull(response);
        assertEquals(0, response.getTotalElements());
    }

    @Test
    @DisplayName("Should boost score for preferred job types and locations")
    void shouldBoostScoreForPreferences() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(60)
                .preferredJobTypes(List.of("FULL_TIME"))
                .preferredLocations(List.of("San Francisco"))
                .build();
        when(preferenceService.getPreferences(101L)).thenReturn(prefs);

        JobPosting job = JobPosting.builder()
                .id(1L)
                .title("Senior Java Developer")
                .employmentType("FULL_TIME")
                .location("San Francisco, CA")
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findAll()).thenReturn(List.of(job));

        PageResponse<JobRecommendationDto> response = jobRecommendationService.getRecommendedJobs(testUser, pageable);

        assertNotNull(response);
        assertEquals(1, response.getTotalElements());
        JobRecommendationDto item = response.getContent().get(0);
        // Base 65 + 10 (job type) + 15 (location) = 90
        assertEquals(90, item.getMatchScore());
        assertTrue(item.getMatchHighlights().contains("Matches FULL_TIME"));
        assertTrue(item.getMatchHighlights().contains("Preferred Location"));
    }

    @Test
    @DisplayName("Should forbid ADMIN from querying job recommendations")
    void shouldForbidAdminRole() {
        doThrow(new AccessDeniedException("Administrative accounts are excluded"))
                .when(securityValidator).assertUserNotAdmin(adminUser);

        assertThrows(AccessDeniedException.class, () ->
                jobRecommendationService.getRecommendedJobs(adminUser, pageable));
    }
}
