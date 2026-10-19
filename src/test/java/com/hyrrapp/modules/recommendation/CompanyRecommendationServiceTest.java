package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.BlockRepository;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.dto.CompanyRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CompanyRecommendationRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CareerIntelligenceService;
import com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService;
import com.hyrrapp.modules.recommendation.service.RecommendationInterestSignalProvider;
import com.hyrrapp.modules.recommendation.service.RecommendationPreferenceService;
import com.hyrrapp.modules.recommendation.service.impl.CompanyRecommendationServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 13: Company Recommendation Engine Tests")
class CompanyRecommendationServiceTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private FollowRepository followRepository;

    @Mock
    private BlockRepository blockRepository;

    @Mock
    private RecommendationPreferenceService preferenceService;

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;

    @Mock
    private RecommendationFeedbackService feedbackService;

    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private ObjectProvider<CareerIntelligenceService> careerIntelligenceServiceProvider;

    @Mock
    private ObjectProvider<RecommendationInterestSignalProvider> interestSignalProvider;

    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;

    @Mock
    private RedisKeyService redisKeyService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private RecommendationMapper recommendationMapper;
    private RecommendationConfigProperties configProperties;
    private ObjectMapper objectMapper;

    private CompanyRecommendationServiceImpl companyRecommendationService;
    private UserPrincipal testPrincipal;
    private User testUser;

    @BeforeEach
    void setUp() {
        recommendationMapper = new RecommendationMapper();
        configProperties = new RecommendationConfigProperties();
        objectMapper = new ObjectMapper();

        testPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("candidate@example.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        testUser = User.builder()
                .id(100L)
                .email("candidate@example.com")
                .firstName("Alex")
                .lastName("Dev")
                .role(Role.USER)
                .build();

        companyRecommendationService = new CompanyRecommendationServiceImpl(
                companyRepository,
                jobPostingRepository,
                followRepository,
                blockRepository,
                preferenceService,
                feedbackRepository,
                feedbackService,
                jobPreferenceRepository,
                userProfileRepository,
                userSkillRepository,
                securityValidator,
                recommendationMapper,
                careerIntelligenceServiceProvider,
                interestSignalProvider,
                cacheServiceProvider,
                redisKeyService,
                cacheInvalidationService,
                configProperties,
                objectMapper
        );
    }

    @Test
    @DisplayName("Should bar ADMIN principals from receiving company recommendations")
    void shouldBarAdminUsers() {
        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        doThrow(new AccessDeniedException("Administrative accounts are restricted from recommendation feeds"))
                .when(securityValidator).assertUserNotAdmin(adminPrincipal);

        assertThatThrownBy(() -> companyRecommendationService.getRecommendedCompanies(adminPrincipal, PageRequest.of(0, 10)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Administrative accounts are restricted");

        verify(securityValidator).assertUserNotAdmin(adminPrincipal);
        verifyNoInteractions(companyRepository);
    }

    @Test
    @DisplayName("Should return empty feed when COMPANIES recommendation category is globally disabled")
    void shouldReturnEmptyWhenDisabledGlobally() {
        configProperties.setCompaniesEnabled(false);

        PageResponse<CompanyRecommendationDto> response =
                companyRecommendationService.getRecommendedCompanies(testPrincipal, PageRequest.of(0, 10));

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isEmpty();
        verifyNoInteractions(companyRepository);
    }

    @Test
    @DisplayName("Should return empty feed when user has excluded COMPANIES category in preferences")
    void shouldReturnEmptyWhenUserExcludedCategory() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .excludedCategories(List.of("COMPANIES"))
                .build();
        when(preferenceService.getPreferences(100L)).thenReturn(prefs);

        PageResponse<CompanyRecommendationDto> response =
                companyRecommendationService.getRecommendedCompanies(testPrincipal, PageRequest.of(0, 10));

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isEmpty();
        verifyNoInteractions(companyRepository);
    }

    @Test
    @DisplayName("Should recommend companies accurately matching user skills, target title, industry, and location")
    void shouldRecommendMatchingCompaniesWithJobs() {
        // Setup user context
        UserProfile profile = UserProfile.builder()
                .id(1L)
                .user(testUser)
                .industry("Technology")
                .city("Hyderabad")
                .state("Telangana")
                .country("India")
                .build();
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(profile));

        UserJobPreference jobPref = UserJobPreference.builder()
                .id(1L)
                .user(testUser)
                .jobCategory("Technology")
                .desiredJobTitles(Set.of("Backend Engineer", "Java Developer"))
                .preferredLocations(Set.of("Hyderabad"))
                .workModes(Set.of("HYBRID", "REMOTE"))
                .build();
        when(jobPreferenceRepository.findByUserId(100L)).thenReturn(Optional.of(jobPref));

        Skill javaSkill = Skill.builder().id(1L).name("Java").build();
        Skill springSkill = Skill.builder().id(2L).name("Spring Boot").build();
        UserSkill us1 = UserSkill.builder().id(1L).user(testUser).skill(javaSkill).build();
        UserSkill us2 = UserSkill.builder().id(2L).user(testUser).skill(springSkill).build();
        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(us1, us2));

        // Setup companies:
        // Company A: Technology, Hyderabad, has 2 active Java jobs -> High score
        Company compA = Company.builder()
                .id(10L)
                .name("TechCorp Solutions")
                .industry("Technology")
                .city("Hyderabad")
                .country("India")
                .status("ACTIVE")
                .verification("VERIFIED")
                .description("Leading enterprise platform builder")
                .build();

        // Company B: Retail, Mumbai, has no jobs -> Low score / discovery baseline
        Company compB = Company.builder()
                .id(20L)
                .name("RetailMart")
                .industry("Retail")
                .city("Mumbai")
                .country("India")
                .status("ACTIVE")
                .verification("VERIFIED")
                .description("National grocery chain")
                .build();

        when(companyRepository.findEligibleRecommendationCompanies()).thenReturn(List.of(compA, compB));

        JobPosting job1 = JobPosting.builder()
                .id(501L)
                .companyId(10L)
                .title("Senior Backend Engineer")
                .skills("Java, Spring Boot, PostgreSQL")
                .location("Hyderabad, India (Hybrid)")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now().minusDays(3))
                .build();

        JobPosting job2 = JobPosting.builder()
                .id(502L)
                .companyId(10L)
                .title("Java Developer")
                .skills("Java, Microservices")
                .location("Remote")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now().minusDays(5))
                .build();

        when(jobPostingRepository.findActiveJobsByCompanyIds(anySet())).thenReturn(List.of(job1, job2));

        PageResponse<CompanyRecommendationDto> result =
                companyRecommendationService.getRecommendedCompanies(testPrincipal, PageRequest.of(0, 10));

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(2);

        // Comp A should rank higher than Comp B
        CompanyRecommendationDto first = result.getContent().get(0);
        assertThat(first.getCompanyId()).isEqualTo(10L);
        assertThat(first.getName()).isEqualTo("TechCorp Solutions");
        assertThat(first.getOpenRolesCount()).isEqualTo(2L);
        assertThat(first.getMatchScore()).isGreaterThan(70);
        assertThat(first.getExplanation()).contains("Actively hiring");
        assertThat(first.getMatchHighlights()).anyMatch(h -> h.contains("Technology"));

        // Comp B has 0 open roles but remains discoverable as verified employer
        CompanyRecommendationDto second = result.getContent().get(1);
        assertThat(second.getCompanyId()).isEqualTo(20L);
        assertThat(second.getOpenRolesCount()).isEqualTo(0L);
        assertThat(second.getMatchScore()).isLessThan(first.getMatchScore());
        assertThat(second.getExplanation()).contains("explore for future career opportunities");
    }

    @Test
    @DisplayName("Should strictly exclude dismissed and suppressed companies (Module 10)")
    void shouldExcludeDismissedCompanies() {
        when(feedbackService.getSuppressedTargetIds(100L, RecommendationCategory.COMPANIES))
                .thenReturn(Set.of(30L));

        Company comp1 = Company.builder().id(30L).name("Dismissed Co").status("ACTIVE").verification("VERIFIED").build();
        Company comp2 = Company.builder().id(40L).name("Allowed Co").status("ACTIVE").verification("VERIFIED").build();

        when(companyRepository.findEligibleRecommendationCompanies()).thenReturn(List.of(comp1, comp2));
        when(jobPostingRepository.findActiveJobsByCompanyIds(anySet())).thenReturn(Collections.emptyList());

        PageResponse<CompanyRecommendationDto> result =
                companyRecommendationService.getRecommendedCompanies(testPrincipal, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getCompanyId()).isEqualTo(40L);
    }

    @Test
    @DisplayName("Should exclude companies that user has blocked or that blocked the user")
    void shouldExcludeBlockedCompanies() {
        when(blockRepository.findBlockedTargetIds(any(), eq(100L), any())).thenReturn(List.of(50L));
        when(blockRepository.findBlockerActorIds(any(), eq(100L), any())).thenReturn(List.of(60L));

        Company compBlockedByUser = Company.builder().id(50L).name("Blocked By User").status("ACTIVE").verification("VERIFIED").build();
        Company compBlockedUser = Company.builder().id(60L).name("Blocked The User").status("ACTIVE").verification("VERIFIED").build();
        Company cleanComp = Company.builder().id(70L).name("Good Co").status("ACTIVE").verification("VERIFIED").build();

        when(companyRepository.findEligibleRecommendationCompanies()).thenReturn(List.of(compBlockedByUser, compBlockedUser, cleanComp));
        when(jobPostingRepository.findActiveJobsByCompanyIds(anySet())).thenReturn(Collections.emptyList());

        PageResponse<CompanyRecommendationDto> result =
                companyRecommendationService.getRecommendedCompanies(testPrincipal, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getCompanyId()).isEqualTo(70L);
    }

    @Test
    @DisplayName("Should filter by hasMatchingJobs when requested")
    void shouldFilterByHasMatchingJobs() {
        Company compWithJobs = Company.builder().id(80L).name("Hiring Co").status("ACTIVE").verification("VERIFIED").build();
        Company compNoJobs = Company.builder().id(90L).name("Quiet Co").status("ACTIVE").verification("VERIFIED").build();

        when(companyRepository.findEligibleRecommendationCompanies()).thenReturn(List.of(compWithJobs, compNoJobs));

        JobPosting job = JobPosting.builder().id(801L).companyId(80L).title("Dev").status("ACTIVE").build();
        when(jobPostingRepository.findActiveJobsByCompanyIds(anySet())).thenReturn(List.of(job));

        CompanyRecommendationRequest req = CompanyRecommendationRequest.builder()
                .hasMatchingJobs(true)
                .build();

        PageResponse<CompanyRecommendationDto> result =
                companyRecommendationService.getRecommendedCompanies(testPrincipal, req, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getCompanyId()).isEqualTo(80L);
    }

    @Test
    @DisplayName("Should handle missing company attributes gracefully without NPE")
    void shouldHandleMissingAttributes() {
        Company bareCompany = Company.builder()
                .id(99L)
                .name("Bare Minimum Inc")
                .status("ACTIVE")
                .verification("VERIFIED")
                .industry(null)
                .city(null)
                .description(null)
                .logoUrl(null)
                .website(null)
                .build();

        when(companyRepository.findEligibleRecommendationCompanies()).thenReturn(List.of(bareCompany));
        when(jobPostingRepository.findActiveJobsByCompanyIds(anySet())).thenReturn(Collections.emptyList());

        PageResponse<CompanyRecommendationDto> result =
                companyRecommendationService.getRecommendedCompanies(testPrincipal, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        CompanyRecommendationDto dto = result.getContent().get(0);
        assertThat(dto.getCompanyId()).isEqualTo(99L);
        assertThat(dto.getName()).isEqualTo("Bare Minimum Inc");
        assertThat(dto.getMatchScore()).isBetween(0, 100);
        assertThat(dto.getExplanation()).isNotBlank();
    }
}
