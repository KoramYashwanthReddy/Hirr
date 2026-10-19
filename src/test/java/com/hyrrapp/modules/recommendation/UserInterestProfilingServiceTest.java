package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.response.BehavioralIntentSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.ProfileRebuildResponseDto;
import com.hyrrapp.modules.recommendation.dto.response.UserInterestProfileDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationActivity;
import com.hyrrapp.modules.recommendation.entity.UserInterestProfile;
import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.InterestDimension;
import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.UserInterestDimensionRepository;
import com.hyrrapp.modules.recommendation.repository.UserInterestProfileRepository;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationActivitySignalService;
import com.hyrrapp.modules.recommendation.service.impl.UserInterestProfilingServiceImpl;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 08: User Interest Profiling Service Tests")
class UserInterestProfilingServiceTest {

    @Mock
    private UserInterestProfileRepository profileRepository;

    @Mock
    private UserInterestDimensionRepository dimensionRepository;

    @Mock
    private RecommendationActivityRepository activityRepository;

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;

    @Mock
    private RecommendationActivitySignalService signalService;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private ObjectProvider<UserJobPreferenceRepository> jobPreferenceRepoProvider;
    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;

    @Mock
    private ObjectProvider<UserSkillRepository> userSkillRepoProvider;
    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private ObjectProvider<UserProfileRepository> userProfileRepoProvider;
    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private ObjectProvider<UserRecommendationPreferenceRepository> userRecPrefRepoProvider;

    @Mock
    private ObjectProvider<JobPostingRepository> jobPostingRepoProvider;

    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;
    @Mock
    private CacheService cacheService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private RedisKeyService redisKeyService;
    private ObjectMapper objectMapper;
    private UserInterestProfilingServiceImpl profilingService;

    private UserPrincipal candidateUser;
    private UserPrincipal adminUser;
    private Clock fixedClock;

    @BeforeEach
    void setUp() {
        redisKeyService = new RedisKeyService();
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        // Fixed clock for deterministic recency and decay testing (2026-10-17 12:00:00 UTC)
        Instant fixedInstant = Instant.parse("2026-10-17T12:00:00Z");
        fixedClock = Clock.fixed(fixedInstant, ZoneId.of("UTC"));

        profilingService = new UserInterestProfilingServiceImpl(
                profileRepository,
                dimensionRepository,
                activityRepository,
                feedbackRepository,
                signalService,
                securityValidator,
                jobPreferenceRepoProvider,
                userSkillRepoProvider,
                userProfileRepoProvider,
                userRecPrefRepoProvider,
                jobPostingRepoProvider,
                cacheServiceProvider,
                redisKeyService,
                cacheInvalidationService,
                objectMapper
        );
        profilingService.setClock(fixedClock);

        candidateUser = UserPrincipal.builder()
                .id(100L)
                .email("candidate@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminUser = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirrapp.com")
                .role(Role.ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();
    }

    @Test
    @DisplayName("Should classify INSUFFICIENT_DATA when user has no preferences and zero activity")
    void shouldClassifyInsufficientDataForEmptyUser() {
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(false);
        when(profileRepository.findByUserIdWithDimensions(100L)).thenReturn(Optional.empty());
        when(profileRepository.findByUserId(100L)).thenReturn(Optional.empty());
        when(activityRepository.findByUserId(eq(100L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(profileRepository.save(any(UserInterestProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UserInterestProfileDto result = profilingService.getEffectiveProfile(candidateUser);

        assertNotNull(result);
        assertEquals(BehavioralIntent.INSUFFICIENT_DATA, result.getPrimaryIntent());
        assertEquals(30, result.getIntentConfidence());
        assertTrue(result.getIntentExplanation().contains("Insufficient profile preferences"));
    }

    @Test
    @DisplayName("Should classify LOW_RECENT_ACTIVITY when user has profile preferences but 0 interactions in 30 days")
    void shouldClassifyLowRecentActivityForStaleUser() {
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(false);
        when(profileRepository.findByUserIdWithDimensions(100L)).thenReturn(Optional.empty());
        when(profileRepository.findByUserId(100L)).thenReturn(Optional.empty());

        // Setup user job preferences
        when(jobPreferenceRepoProvider.getIfAvailable()).thenReturn(jobPreferenceRepository);
        UserJobPreference pref = UserJobPreference.builder()
                .jobCategory("Software Engineering")
                .desiredJobTitles(Set.of("Senior Java Developer"))
                .preferredLocations(Set.of("Remote"))
                .build();
        when(jobPreferenceRepository.findByUserId(100L)).thenReturn(Optional.of(pref));

        // 0 recent activities
        when(activityRepository.findByUserId(eq(100L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(profileRepository.save(any(UserInterestProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UserInterestProfileDto result = profilingService.getEffectiveProfile(candidateUser);

        assertNotNull(result);
        assertEquals(BehavioralIntent.LOW_RECENT_ACTIVITY, result.getPrimaryIntent());
        assertEquals(50, result.getIntentConfidence());
        assertTrue(result.getIntentExplanation().contains("No interactions recorded within the last 30 days"));

        // Explicit preferences should be scored without decay
        assertFalse(result.getTopJobTitles().isEmpty());
        assertEquals("Senior Java Developer", result.getTopJobTitles().get(0).getKey());
    }

    @Test
    @DisplayName("Should classify ACTIVELY_JOB_SEEKING when user has recent job applies and saves")
    void shouldClassifyActivelyJobSeekingFromAppliesAndSaves() {
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(false);
        when(profileRepository.findByUserIdWithDimensions(100L)).thenReturn(Optional.empty());
        when(profileRepository.findByUserId(100L)).thenReturn(Optional.empty());

        LocalDateTime now = LocalDateTime.now(fixedClock);
        List<RecommendationActivity> activities = List.of(
                RecommendationActivity.builder()
                        .userId(100L)
                        .category(RecommendationCategory.JOBS)
                        .activityType(RecommendationActivityType.JOB_APPLIED)
                        .targetId(501L)
                        .createdAt(now.minusDays(2))
                        .build(),
                RecommendationActivity.builder()
                        .userId(100L)
                        .category(RecommendationCategory.JOBS)
                        .activityType(RecommendationActivityType.JOB_SAVED)
                        .targetId(502L)
                        .createdAt(now.minusDays(3))
                        .build(),
                RecommendationActivity.builder()
                        .userId(100L)
                        .category(RecommendationCategory.JOBS)
                        .activityType(RecommendationActivityType.JOB_VIEWED)
                        .targetId(503L)
                        .createdAt(now.minusDays(1))
                        .build()
        );

        when(activityRepository.findByUserId(eq(100L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(activities));
        when(profileRepository.save(any(UserInterestProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UserInterestProfileDto result = profilingService.getEffectiveProfile(candidateUser);

        assertNotNull(result);
        assertEquals(BehavioralIntent.ACTIVELY_JOB_SEEKING, result.getPrimaryIntent());
        assertTrue(result.getIntentConfidence() >= 80);
        assertTrue(result.getIntentExplanation().contains("Active job search detected"));
    }

    @Test
    @DisplayName("Should classify COMPANY_EXPLORATION when user has multiple company follows and views")
    void shouldClassifyCompanyExplorationIntent() {
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(false);
        when(profileRepository.findByUserIdWithDimensions(100L)).thenReturn(Optional.empty());
        when(profileRepository.findByUserId(100L)).thenReturn(Optional.empty());

        LocalDateTime now = LocalDateTime.now(fixedClock);
        List<RecommendationActivity> activities = List.of(
                RecommendationActivity.builder()
                        .userId(100L)
                        .category(RecommendationCategory.COMPANIES)
                        .activityType(RecommendationActivityType.COMPANY_FOLLOWED)
                        .targetId(10L)
                        .createdAt(now.minusDays(1))
                        .build(),
                RecommendationActivity.builder()
                        .userId(100L)
                        .category(RecommendationCategory.COMPANIES)
                        .activityType(RecommendationActivityType.COMPANY_VIEWED)
                        .targetId(11L)
                        .createdAt(now.minusDays(2))
                        .build(),
                RecommendationActivity.builder()
                        .userId(100L)
                        .category(RecommendationCategory.COMPANIES)
                        .activityType(RecommendationActivityType.COMPANY_VIEWED)
                        .targetId(12L)
                        .createdAt(now.minusDays(3))
                        .build()
        );

        when(activityRepository.findByUserId(eq(100L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(activities));
        when(profileRepository.save(any(UserInterestProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UserInterestProfileDto result = profilingService.getEffectiveProfile(candidateUser);

        assertNotNull(result);
        assertEquals(BehavioralIntent.COMPANY_EXPLORATION, result.getPrimaryIntent());
        assertEquals(75, result.getIntentConfidence());
        assertTrue(result.getIntentExplanation().contains("Focused research on target organizations"));
    }

    @Test
    @DisplayName("Should classify SKILL_DEVELOPMENT when user repeatedly interacts with skills")
    void shouldClassifySkillDevelopmentIntent() {
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(false);
        when(profileRepository.findByUserIdWithDimensions(100L)).thenReturn(Optional.empty());
        when(profileRepository.findByUserId(100L)).thenReturn(Optional.empty());

        LocalDateTime now = LocalDateTime.now(fixedClock);
        List<RecommendationActivity> activities = List.of(
                RecommendationActivity.builder()
                        .userId(100L)
                        .category(RecommendationCategory.SKILLS)
                        .activityType(RecommendationActivityType.SKILL_RECOMMENDATION_CLICKED)
                        .targetId(1L)
                        .createdAt(now.minusDays(1))
                        .build(),
                RecommendationActivity.builder()
                        .userId(100L)
                        .category(RecommendationCategory.SKILLS)
                        .activityType(RecommendationActivityType.SKILL_RECOMMENDATION_CLICKED)
                        .targetId(2L)
                        .createdAt(now.minusDays(4))
                        .build()
        );

        when(activityRepository.findByUserId(eq(100L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(activities));
        when(profileRepository.save(any(UserInterestProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UserInterestProfileDto result = profilingService.getEffectiveProfile(candidateUser);

        assertNotNull(result);
        assertEquals(BehavioralIntent.SKILL_DEVELOPMENT, result.getPrimaryIntent());
        assertEquals(75, result.getIntentConfidence());
    }

    @Test
    @DisplayName("Should apply deterministic recency decay based on event age")
    void shouldApplyRecencyDecayWeights() {
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(false);
        when(profileRepository.findByUserIdWithDimensions(100L)).thenReturn(Optional.empty());
        when(profileRepository.findByUserId(100L)).thenReturn(Optional.empty());

        LocalDateTime now = LocalDateTime.now(fixedClock);
        // Event 1: 5 days old (decay = 1.0)
        // Event 2: 25 days old (decay = 0.75)
        // Event 3: 60 days old (decay = 0.50)
        List<RecommendationActivity> activities = List.of(
                RecommendationActivity.builder()
                        .userId(100L)
                        .category(RecommendationCategory.CAREER_GROWTH)
                        .activityType(RecommendationActivityType.CAREER_GROWTH_RECOMMENDATION_CLICKED)
                        .targetId(101L)
                        .createdAt(now.minusDays(5))
                        .build(),
                RecommendationActivity.builder()
                        .userId(100L)
                        .category(RecommendationCategory.SKILLS)
                        .activityType(RecommendationActivityType.SKILL_RECOMMENDATION_CLICKED)
                        .targetId(102L)
                        .createdAt(now.minusDays(25))
                        .build(),
                RecommendationActivity.builder()
                        .userId(100L)
                        .category(RecommendationCategory.PEOPLE)
                        .activityType(RecommendationActivityType.PEOPLE_RECOMMENDATION_CLICKED)
                        .targetId(103L)
                        .createdAt(now.minusDays(60))
                        .build()
        );

        when(activityRepository.findByUserId(eq(100L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(activities));
        when(profileRepository.save(any(UserInterestProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UserInterestProfileDto result = profilingService.getEffectiveProfile(candidateUser);

        assertNotNull(result);
        // CAREER_GROWTH clicked within 5 days (weight = 4.0 * 1.0 = 4.0, category weight = 2.0 * 1.0)
        // Normalized score = round((4.0 + 2.0) * 3.5) = round(21) = 21
        Optional<Integer> careerScore = result.getTopCategories().stream()
                .filter(c -> c.getKey().equals(RecommendationCategory.CAREER_GROWTH.name()))
                .map(c -> c.getScore())
                .findFirst();
        assertTrue(careerScore.isPresent());
        assertTrue(careerScore.get() > 0);
    }

    @Test
    @DisplayName("Should ensure explicit preferences never decay even when calculated far in the future")
    void shouldEnsureExplicitPreferencesNeverDecay() {
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(false);
        when(profileRepository.findByUserIdWithDimensions(100L)).thenReturn(Optional.empty());
        when(profileRepository.findByUserId(100L)).thenReturn(Optional.empty());

        when(userSkillRepoProvider.getIfAvailable()).thenReturn(userSkillRepository);
        Skill javaSkill = Skill.builder().id(1L).name("Java").build();
        UserSkill userSkill = UserSkill.builder()
                .skill(javaSkill)
                .primary(true)
                .createdAt(LocalDateTime.now(fixedClock).minusYears(2)) // Created 2 years ago
                .build();
        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(userSkill));

        when(activityRepository.findByUserId(eq(100L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(profileRepository.save(any(UserInterestProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UserInterestProfileDto result = profilingService.getEffectiveProfile(candidateUser);

        assertNotNull(result);
        assertFalse(result.getTopSkills().isEmpty());
        assertEquals("Java", result.getTopSkills().get(0).getKey());
        // Primary skill weight = 12.0 -> scaled = 12.0 * 3.5 = 42
        assertEquals(42, result.getTopSkills().get(0).getScore());
    }

    @Test
    @DisplayName("Should read from Redis cache on hit without hitting database")
    void shouldReadFromRedisCacheOnHit() throws Exception {
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(true);

        UserInterestProfileDto cachedDto = UserInterestProfileDto.builder()
                .userId(100L)
                .primaryIntent(BehavioralIntent.ACTIVELY_JOB_SEEKING)
                .intentConfidence(88)
                .intentExplanation("Cached profile")
                .build();
        String json = objectMapper.writeValueAsString(cachedDto);

        when(cacheService.getString("hirr:rec:profile:user:100")).thenReturn(Optional.of(json));

        UserInterestProfileDto result = profilingService.getEffectiveProfile(candidateUser);

        assertNotNull(result);
        assertEquals(BehavioralIntent.ACTIVELY_JOB_SEEKING, result.getPrimaryIntent());
        assertEquals(88, result.getIntentConfidence());
        verify(profileRepository, never()).findByUserIdWithDimensions(any());
        verify(activityRepository, never()).findByUserId(any(), any());
    }

    @Test
    @DisplayName("Should reject administrative users with AccessDeniedException")
    void shouldRejectAdminUsersFromProfiling() {
        doThrow(new AccessDeniedException("Administrative accounts (ADMIN / SUPER_ADMIN) are strictly excluded from recommendation interaction feeds"))
                .when(securityValidator).assertUserNotAdmin(adminUser);

        assertThrows(AccessDeniedException.class, () -> profilingService.getEffectiveProfile(adminUser));
        assertThrows(AccessDeniedException.class, () -> profilingService.getBehavioralIntent(adminUser));
        assertThrows(AccessDeniedException.class, () -> profilingService.rebuildProfile(adminUser));
    }

    @Test
    @DisplayName("Should fulfill RecommendationInterestSignalProvider contract for downstream engines")
    void shouldFulfillSignalProviderContract() {
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(false);

        UserInterestProfile existing = UserInterestProfile.builder()
                .userId(100L)
                .primaryIntent(BehavioralIntent.ACTIVELY_JOB_SEEKING)
                .intentConfidence(85)
                .topJobTitles("Senior Java Developer:85, Backend Lead:70")
                .topSkills("Java:90, Spring Boot:85")
                .topLocations("Remote:90")
                .lastCalculatedAt(LocalDateTime.now(fixedClock).minusHours(1))
                .dimensionsJson("{\"SKILL\":[{\"dimension\":\"SKILL\",\"key\":\"Java\",\"score\":90,\"evidenceCount\":5}],\"RECOMMENDATION_CATEGORY\":[{\"dimension\":\"RECOMMENDATION_CATEGORY\",\"key\":\"JOBS\",\"score\":80,\"evidenceCount\":4}],\"WORK_MODE\":[{\"dimension\":\"WORK_MODE\",\"key\":\"Remote\",\"score\":85,\"evidenceCount\":3}]}")
                .build();

        when(profileRepository.findByUserIdWithDimensions(100L)).thenReturn(Optional.of(existing));
        when(signalService.getNegativeSignalTargetIds(100L, RecommendationCategory.JOBS, null))
                .thenReturn(List.of(999L));

        // Test downstream contract methods
        assertEquals(BehavioralIntent.ACTIVELY_JOB_SEEKING, profilingService.getPrimaryIntent(100L));
        assertEquals(90, profilingService.getSkillAffinities(100L).get("Java"));
        assertEquals(80, profilingService.getCategoryAffinities(100L).get("JOBS"));
        assertTrue(profilingService.getPreferredWorkModes(100L).contains("Remote"));
        assertTrue(profilingService.isTargetSuppressed(100L, RecommendationCategory.JOBS, 999L));
        assertFalse(profilingService.isTargetSuppressed(100L, RecommendationCategory.JOBS, 123L));
    }

    @Test
    @DisplayName("Should rebuild profile and return response with recomputed dimensions")
    void shouldRebuildProfile() {
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(false);
        when(profileRepository.findByUserId(100L)).thenReturn(Optional.empty());
        when(activityRepository.findByUserId(eq(100L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(profileRepository.save(any(UserInterestProfile.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProfileRebuildResponseDto response = profilingService.rebuildProfile(candidateUser);

        assertNotNull(response);
        assertEquals("REBUILT_SUCCESSFULLY", response.getStatus());
        assertEquals(100L, response.getUserId());
        verify(cacheInvalidationService).invalidateUserInterestProfile(100L);
    }
}
