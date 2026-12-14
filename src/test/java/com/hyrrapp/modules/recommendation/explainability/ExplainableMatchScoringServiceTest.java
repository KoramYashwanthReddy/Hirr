package com.hyrrapp.modules.recommendation.explainability;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.entity.CandidateJobMatch;
import com.hyrrapp.modules.recommendation.explainability.dto.ExplainableMatchResultDto;
import com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus;
import com.hyrrapp.modules.recommendation.explainability.service.impl.ExplainableMatchScoringServiceImpl;
import com.hyrrapp.modules.recommendation.repository.CandidateJobMatchRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import com.hyrrapp.modules.resumeintelligence.review.repository.ResumeExtractionStagingRepository;
import com.hyrrapp.modules.resumeintelligence.timeline.service.ResumeEmploymentTimelineService;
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
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 18: Explainable Match Scoring Service Unit Tests")
class ExplainableMatchScoringServiceTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileJsonStore userProfileRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private UserExperienceRepository userExperienceRepository;

    @Mock
    private UserEducationRepository userEducationRepository;

    @Mock
    private UserJobPreferencesJsonStore jobPreferenceRepository;

    @Mock
    private UserCareerGoalsJsonStore careerGoalRepository;

    @Mock
    private CandidateJobMatchRepository matchRepository;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private CacheService cacheService;

    @Mock
    private RedisKeyService redisKeyService;

    @Mock
    private ObjectProvider<UserProfilePrivacyRepository> privacyProvider;

    @Mock
    private ObjectProvider<ResumeEmploymentTimelineService> timelineProvider;

    @Mock
    private ObjectProvider<ResumeExtractionStagingRepository> stagingProvider;

    @Mock
    private ResumeExtractionStagingRepository stagingRepository;

    private ObjectMapper objectMapper = new ObjectMapper();

    private ExplainableMatchScoringServiceImpl scoringService;

    private User candidateUser;
    private UserPrincipal candidatePrincipal;
    private User recruiterUser;
    private UserPrincipal recruiterPrincipal;
    private JobPosting activeJob;

    @BeforeEach
    void setUp() {
        scoringService = new ExplainableMatchScoringServiceImpl(
                jobPostingRepository,
                userRepository,
                userProfileRepository,
                userSkillRepository,
                userExperienceRepository,
                userEducationRepository,
                jobPreferenceRepository,
                careerGoalRepository,
                matchRepository,
                securityValidator,
                cacheService,
                redisKeyService,
                objectMapper,
                privacyProvider,
                timelineProvider,
                stagingProvider
        );

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .firstName("Jane")
                .lastName("Doe")
                .role(Role.USER)
                .active(true)
                .build();
        candidatePrincipal = UserPrincipal.create(candidateUser);

        recruiterUser = User.builder()
                .id(202L)
                .email("recruiter@acme.com")
                .firstName("Robert")
                .lastName("Recruiter")
                .role(Role.RECRUITER)
                .active(true)
                .build();
        recruiterPrincipal = UserPrincipal.create(recruiterUser);

        activeJob = JobPosting.builder()
                .id(501L)
                .companyId(10L)
                .company("Acme Corp")
                .title("Senior Backend Engineer")
                .status("ACTIVE")
                .requiredSkills("Java, Spring Boot, PostgreSQL, Docker")
                .preferredSkills("Kubernetes, AWS")
                .experienceLevel("Senior")
                .location("Bangalore")
                .employmentType("Full-time")
                .department("Engineering")
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build();

        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(activeJob));
        when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
        when(matchRepository.findByCandidateIdAndJobId(eq(101L), eq(501L))).thenReturn(Optional.empty());
        when(matchRepository.save(any(CandidateJobMatch.class))).thenAnswer(i -> {
            CandidateJobMatch m = i.getArgument(0);
            if (m.getId() == null) m.setId(999L);
            return m;
        });
        when(stagingProvider.getIfAvailable()).thenReturn(stagingRepository);
        when(stagingRepository.findByCandidateIdAndStatusOrderByCreatedAtDesc(eq(101L), eq(ReviewWorkflowStatus.SUBMITTED)))
                .thenReturn(Collections.emptyList());
    }

    @Test
    @DisplayName("evaluateExplainableMatch: Produces deterministic score and requirement breakdown for candidate")
    void testEvaluateExplainableMatch_CandidateSelfEvaluation() {
        // Candidate profile setup
        UserProfile profile = UserProfile.builder()
                .id(1L)
                .user(candidateUser)
                .headline("Senior Java Backend Engineer")
                .publicVisibility(true)
                .build();
        when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(profile));

        Skill javaSkill = Skill.builder().id(1L).name("Java").build();
        Skill springSkill = Skill.builder().id(2L).name("Spring Boot").build();
        Skill dockerSkill = Skill.builder().id(3L).name("Docker").build();

        UserSkill us1 = UserSkill.builder().id(10L).user(candidateUser).skill(javaSkill).verifiedStatus("VERIFIED").build();
        UserSkill us2 = UserSkill.builder().id(11L).user(candidateUser).skill(springSkill).verifiedStatus("VERIFIED").build();
        UserSkill us3 = UserSkill.builder().id(12L).user(candidateUser).skill(dockerSkill).verifiedStatus("UNVERIFIED").build();
        when(userSkillRepository.findByUserIdWithSkill(101L)).thenReturn(List.of(us1, us2, us3));

        UserExperience exp = UserExperience.builder()
                .id(20L)
                .user(candidateUser)
                .title("Senior Developer")
                .companyName("Tech Corp")
                .startYear(2018)
                .endYear(2024)
                .build();
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(List.of(exp));

        UserEducation edu = UserEducation.builder()
                .id(30L)
                .user(candidateUser)
                .degree("Bachelor of Technology")
                .fieldOfStudy("Computer Science")
                .build();
        when(userEducationRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(List.of(edu));

        ExplainableMatchResultDto result = scoringService.evaluateExplainableMatch(candidatePrincipal, 501L, null, true);

        assertThat(result).isNotNull();
        assertThat(result.getScore()).isGreaterThan(70.0);
        assertThat(result.getScoringRuleVersion()).isEqualTo("v18.1.0");
        assertThat(result.getDataCompleteness()).isEqualTo("COMPLETE");
        assertThat(result.getDimensions()).hasSize(7);
        assertThat(result.getRequirements()).isNotEmpty();

        // Check required skill evaluations
        assertThat(result.getRequirements()).anyMatch(r ->
                r.getCanonicalName().equalsIgnoreCase("Java") && r.getStatus() == RequirementEvaluationStatus.MATCHED);
        assertThat(result.getRequirements()).anyMatch(r ->
                r.getCanonicalName().equalsIgnoreCase("PostgreSQL")
                        && r.getStatus() == RequirementEvaluationStatus.NOT_DEMONSTRATED
                        && "UNSTATED".equals(r.getEvidenceSource()));

        verify(matchRepository).save(any(CandidateJobMatch.class));
    }

    @Test
    @DisplayName("evaluateExplainableMatch: Marks unstated skills as not demonstrated with unverified evidence")
    void testEvaluateExplainableMatch_MissingSkillsTreatedAsUnknown() {
        when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.empty());
        when(userSkillRepository.findByUserIdWithSkill(101L)).thenReturn(Collections.emptyList());
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(Collections.emptyList());

        ExplainableMatchResultDto result = scoringService.evaluateExplainableMatch(candidatePrincipal, 501L, null, true);

        assertThat(result).isNotNull();
        assertThat(result.getDataCompleteness()).isEqualTo("INSUFFICIENT_DATA");
        assertThat(result.isProvisional()).isTrue();

        // Every required skill remains unverified; absence of evidence is not a confirmed deficiency.
        assertThat(result.getRequirements()).allMatch(r ->
                r.getCategory() != com.hyrrapp.modules.recommendation.explainability.enums.RequirementCategory.REQUIRED_SKILL
                        || (r.getStatus() == RequirementEvaluationStatus.NOT_DEMONSTRATED
                            && "UNSTATED".equals(r.getEvidenceSource())));
    }

    @Test
    @DisplayName("evaluateExplainableMatch: Flags PROVISIONAL and attaches warning when unreviewed staging data exists")
    void testEvaluateExplainableMatch_ProvisionalWhenUnreviewedDataPending() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(88L)
                .candidate(candidateUser)
                .status(ReviewWorkflowStatus.SUBMITTED)
                .build();
        when(stagingRepository.findByCandidateIdAndStatusOrderByCreatedAtDesc(eq(101L), eq(ReviewWorkflowStatus.SUBMITTED)))
                .thenReturn(List.of(staging));

        ExplainableMatchResultDto result = scoringService.evaluateExplainableMatch(candidatePrincipal, 501L, null, true);

        assertThat(result.isProvisional()).isTrue();
        assertThat(result.getWarnings()).anyMatch(w -> w.contains("pending candidate review"));
    }

    @Test
    @DisplayName("evaluateExplainableMatch: Recruiter authorized for candidate in same company requisition")
    void testEvaluateExplainableMatch_RecruiterAuthorized() {
        doNothing().when(securityValidator).assertCompanyRecruiterAccess(eq(recruiterPrincipal), eq(10L));

        ExplainableMatchResultDto result = scoringService.evaluateExplainableMatch(recruiterPrincipal, 501L, 101L, true);

        assertThat(result).isNotNull();
        assertThat(result.getCandidateId()).isEqualTo(101L);
        verify(securityValidator).assertCompanyRecruiterAccess(eq(recruiterPrincipal), eq(10L));
    }

    @Test
    @DisplayName("evaluateExplainableMatch: Recruiter unauthorized throws AccessDeniedException")
    void testEvaluateExplainableMatch_RecruiterUnauthorizedCompany() {
        doThrow(new AccessDeniedException("Access denied to company jobs"))
                .when(securityValidator).assertCompanyRecruiterAccess(eq(recruiterPrincipal), eq(10L));

        assertThatThrownBy(() -> scoringService.evaluateExplainableMatch(recruiterPrincipal, 501L, 101L, true))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied");
    }

    @Test
    @DisplayName("evaluateExplainableMatch: Inactive job posting returns 0 score with INSUFFICIENT_DATA")
    void testEvaluateExplainableMatch_InactiveJob() {
        activeJob.setStatus("CLOSED");

        ExplainableMatchResultDto result = scoringService.evaluateExplainableMatch(candidatePrincipal, 501L, null, true);

        assertThat(result.getScore()).isEqualTo(0.0);
        assertThat(result.getCompatibilityLevel()).isEqualTo("INSUFFICIENT_DATA");
        assertThat(result.getWarnings()).anyMatch(w -> w.contains("no longer active"));
    }

    @Test
    @DisplayName("invalidateMatch: Evicts cache and deletes persisted match record")
    void testInvalidateMatch() {
        scoringService.invalidateMatch(101L, 501L);

        verify(matchRepository).deleteByCandidateIdAndJobId(101L, 501L);
        verify(cacheService).delete("rec:explainable_match:cand_101:job_501");
    }
}

