package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.CandidateJobMatchRepository;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import com.hyrrapp.modules.recommendation.service.impl.CandidateJobMatchingServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDate;
import java.util.*;

import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Recommendation Engine - Module 16: Candidate-to-Job Matching Service Tests")
class CandidateJobMatchingServiceTest {

    @Mock
    private RecommendationSecurityValidator securityValidator;
    @Mock
    private RecommendationConfigService configService;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private UserExperienceRepository userExperienceRepository;
    @Mock
    private UserEducationRepository userEducationRepository;
    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;
    @Mock
    private UserCareerGoalRepository careerGoalRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private CandidateJobMatchRepository matchRepository;
    @Mock
    private UserRecommendationPreferenceRepository preferenceRepository;
    @Mock
    private CacheService cacheService;
    @Mock
    private RedisKeyService redisKeyService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private CandidateJobMatchingServiceImpl matchingService;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal recruiterPrincipal;
    private JobPosting activeJob;
    private User candidateUser;
    private UserProfile candidateProfile;

    @BeforeEach
    void setUp() {
        matchingService = new CandidateJobMatchingServiceImpl(
                securityValidator,
                configService,
                jobPostingRepository,
                userRepository,
                userProfileRepository,
                userSkillRepository,
                userExperienceRepository,
                userEducationRepository,
                jobPreferenceRepository,
                careerGoalRepository,
                jobApplicationRepository,
                matchRepository,
                preferenceRepository,
                cacheService,
                redisKeyService,
                cacheInvalidationService
        );

        candidatePrincipal = UserPrincipal.builder()
                .id(100L)
                .email("candidate@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(200L)
                .email("recruiter@hirrapp.com")
                .role(Role.RECRUITER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        activeJob = JobPosting.builder()
                .id(1L)
                .companyId(10L)
                .company("Acme Corp")
                .title("Senior Java Backend Engineer")
                .skills("Java, Spring Boot, Docker, PostgreSQL")
                .experienceLevel("Senior Level (3-6 years)")
                .location("Hyderabad (Remote)")
                .employmentType("FULL_TIME")
                .department("Engineering")
                .status("ACTIVE")
                .build();

        candidateUser = User.builder()
                .id(100L)
                .email("candidate@hirrapp.com")
                .role(Role.USER)
                .active(true)
                .build();

        candidateProfile = UserProfile.builder()
                .id(1L)
                .user(candidateUser)
                .headline("Senior Java Backend Developer")
                .city("Hyderabad")
                .country("India")
                .currentPosition("Java Developer")
                .publicVisibility(true)
                .build();
    }

    @Test
    @DisplayName("evaluateJobCompatibility - High match when all required dimensions align")
    void evaluateJobCompatibility_Success_AllDimensionsMatched() {
        when(configService.isEngineEnabled(null)).thenReturn(true);
        when(configService.isCategoryEnabled(RecommendationCategory.JOBS, null)).thenReturn(true);
        when(preferenceRepository.findByUserId(100L)).thenReturn(Optional.empty());

        when(redisKeyService.getCandidateJobCompatibilityKey(100L, 1L)).thenReturn("hirr:rec:match:u:100:j:1");
        when(cacheService.get("hirr:rec:match:u:100:j:1", JobCompatibilityResponseDto.class)).thenReturn(Optional.empty());

        when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(activeJob));
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(candidateProfile));

        // Candidate Skills
        Skill javaSkill = Skill.builder().id(10L).name("Java").build();
        Skill springSkill = Skill.builder().id(11L).name("Spring Boot").build();
        Skill dockerSkill = Skill.builder().id(12L).name("Docker").build();
        Skill pgSkill = Skill.builder().id(13L).name("PostgreSQL").build();

        UserSkill us1 = UserSkill.builder().id(1L).user(candidateUser).skill(javaSkill).verifiedStatus("VERIFIED").build();
        UserSkill us2 = UserSkill.builder().id(2L).user(candidateUser).skill(springSkill).verifiedStatus("VERIFIED").build();
        UserSkill us3 = UserSkill.builder().id(3L).user(candidateUser).skill(dockerSkill).verifiedStatus("DECLARED").build();
        UserSkill us4 = UserSkill.builder().id(4L).user(candidateUser).skill(pgSkill).verifiedStatus("DECLARED").build();
        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(us1, us2, us3, us4));

        // Experience: 4 years
        UserExperience exp = UserExperience.builder()
                .id(1L)
                .user(candidateUser)
                .title("Senior Backend Developer")
                .companyName("Acme Corp")
                .startYear(LocalDate.now().getYear() - 4)
                .currentlyWorking(true)
                .build();
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(List.of(exp));

        // Education
        UserEducation edu = UserEducation.builder()
                .id(1L)
                .user(candidateUser)
                .school("University")
                .degree("Bachelor of Technology")
                .fieldOfStudy("Computer Science")
                .startYear(2018)
                .endYear(2022)
                .build();
        when(userEducationRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(List.of(edu));

        // Preferences
        UserJobPreference pref = UserJobPreference.builder()
                .id(1L)
                .user(candidateUser)
                .jobCategory("Engineering")
                .employmentTypes(Set.of("FULL_TIME"))
                .preferredLocations(Set.of("Hyderabad"))
                .workModes(Set.of("REMOTE"))
                .desiredJobTitles(Set.of("Senior Java Backend Engineer"))
                .build();
        when(jobPreferenceRepository.findByUserId(100L)).thenReturn(Optional.of(pref));

        when(careerGoalRepository.findByUserId(100L)).thenReturn(Collections.emptyList());
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(100L)).thenReturn(Collections.emptyList());

        JobCompatibilityResponseDto result = matchingService.evaluateJobCompatibility(candidatePrincipal, 1L);

        assertThat(result).isNotNull();
        assertThat(result.getJobId()).isEqualTo(1L);
        assertThat(result.getCompatibilityScore()).isGreaterThanOrEqualTo(80.0);
        assertThat(result.getCompatibilityLevel()).isEqualTo("EXCELLENT_MATCH");
        assertThat(result.getMatchedRequiredSkills()).contains("Java", "Spring Boot", "Docker");
        assertThat(result.getMissingRequiredSkills()).isEmpty();
        assertThat(result.getRequiredSkillsCoverage()).isGreaterThanOrEqualTo(85.0);
        assertThat(result.getKeyStrengths()).isNotEmpty();

        // Verify Redis caching
        verify(cacheService).set(eq("hirr:rec:match:u:100:j:1"), any(JobCompatibilityResponseDto.class), anyLong());
    }

    @Test
    @DisplayName("evaluateJobCompatibility - Identifies missing skills and lowers score appropriately")
    void evaluateJobCompatibility_WithMissingSkills_IdentifiesGaps() {
        when(configService.isEngineEnabled(null)).thenReturn(true);
        when(configService.isCategoryEnabled(RecommendationCategory.JOBS, null)).thenReturn(true);
        when(preferenceRepository.findByUserId(100L)).thenReturn(Optional.empty());

        when(redisKeyService.getCandidateJobCompatibilityKey(100L, 1L)).thenReturn("hirr:rec:match:u:100:j:1");
        when(cacheService.get("hirr:rec:match:u:100:j:1", JobCompatibilityResponseDto.class)).thenReturn(Optional.empty());

        when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(activeJob));
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(candidateProfile));

        // Candidate only has unrelated Graphic Design skill
        Skill unrelatedSkill = Skill.builder().id(99L).name("Graphic Design").build();
        UserSkill us1 = UserSkill.builder().id(1L).user(candidateUser).skill(unrelatedSkill).verifiedStatus("DECLARED").build();
        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(us1));

        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(Collections.emptyList());
        when(userEducationRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(Collections.emptyList());
        when(jobPreferenceRepository.findByUserId(100L)).thenReturn(Optional.empty());
        when(careerGoalRepository.findByUserId(100L)).thenReturn(Collections.emptyList());
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(100L)).thenReturn(Collections.emptyList());

        JobCompatibilityResponseDto result = matchingService.evaluateJobCompatibility(candidatePrincipal, 1L);

        assertThat(result).isNotNull();
        assertThat(result.getMissingRequiredSkills()).contains("Java", "Spring Boot", "Docker");
        assertThat(result.getMissingPreferredSkills()).contains("PostgreSQL");
        assertThat(result.getSkillGapsToAddress()).isNotEmpty();
        assertThat(result.getCompatibilityScore()).isLessThan(60.0);
    }

    @Test
    @DisplayName("evaluateJobCompatibility - Inactive job returns insufficient data response")
    void evaluateJobCompatibility_InactiveJob_ReturnsInsufficientData() {
        when(configService.isEngineEnabled(null)).thenReturn(true);
        when(configService.isCategoryEnabled(RecommendationCategory.JOBS, null)).thenReturn(true);
        when(preferenceRepository.findByUserId(100L)).thenReturn(Optional.empty());

        JobPosting inactiveJob = JobPosting.builder()
                .id(2L)
                .title("Inactive Role")
                .status("CLOSED")
                .build();
        when(jobPostingRepository.findById(2L)).thenReturn(Optional.of(inactiveJob));

        JobCompatibilityResponseDto result = matchingService.evaluateJobCompatibility(candidatePrincipal, 2L);
        assertThat(result).isNotNull();
        assertThat(result.isInsufficientData()).isTrue();
        assertThat(result.getOverallExplanation()).contains("no longer active");
    }

    @Test
    @DisplayName("getCompatibleCandidatesForJob - Recruiter tenant isolation enforced")
    void getCompatibleCandidatesForJob_RecruiterTenantIsolation_Enforced() {
        JobPosting otherCompanyJob = JobPosting.builder()
                .id(5L)
                .companyId(999L) // different company
                .title("Target Job")
                .status("ACTIVE")
                .build();
        when(jobPostingRepository.findById(5L)).thenReturn(Optional.of(otherCompanyJob));
        doThrow(new AccessDeniedException("Access denied: Tenant isolation failure"))
                .when(securityValidator).assertCompanyRecruiterAccess(recruiterPrincipal, 999L);

        assertThatThrownBy(() -> matchingService.getCompatibleCandidatesForJob(recruiterPrincipal, 5L, PageRequest.of(0, 10)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Tenant isolation failure");

        verify(securityValidator).assertCompanyRecruiterAccess(recruiterPrincipal, 999L);
        verify(securityValidator).assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, recruiterPrincipal);
    }

    @Test
    @DisplayName("getCompatibleCandidatesForJob - Admin accounts and private profiles excluded")
    void getCompatibleCandidatesForJob_ExcludesAdminUsersAndPrivateProfiles() {
        when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(activeJob));

        User candidate1 = User.builder().id(101L).role(Role.USER).active(true).build();
        User adminUser = User.builder().id(102L).role(Role.ADMIN).active(true).build();
        User candidatePrivate = User.builder().id(103L).role(Role.USER).active(true).build();

        Page<User> usersPage = new PageImpl<>(List.of(candidate1, adminUser, candidatePrivate));
        when(userRepository.findByRoleInAndActiveTrue(any(), any())).thenReturn(usersPage);

        UserProfile p1 = UserProfile.builder().user(candidate1).headline("Java Dev").city("Hyderabad").publicVisibility(true).build();
        UserProfile pPrivate = UserProfile.builder().user(candidatePrivate).headline("Secret Dev").publicVisibility(false).build();
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(List.of(p1, pPrivate));

        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(Collections.emptyList());
        when(userExperienceRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());
        when(userEducationRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());
        when(jobPreferenceRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());
        when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(Collections.emptyList());

        PageResponse<CandidateRecommendationDto> result = matchingService.getCompatibleCandidatesForJob(recruiterPrincipal, 1L, PageRequest.of(0, 10));

        assertThat(result).isNotNull();
        List<Long> resultUserIds = result.getContent().stream().map(CandidateRecommendationDto::getCandidateId).toList();
        assertThat(resultUserIds).contains(101L);
        assertThat(resultUserIds).doesNotContain(102L); // ADMIN must be strictly excluded
        assertThat(resultUserIds).doesNotContain(103L); // Private profile strictly excluded
    }
}
