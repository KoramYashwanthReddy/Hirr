package com.hyrrapp.modules.recommendation.explainability.service;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.BlockRepository;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import com.hyrrapp.modules.recommendation.explainability.dto.ExplanationFactorDto;
import com.hyrrapp.modules.recommendation.explainability.dto.MatchReasonDetailDto;
import com.hyrrapp.modules.recommendation.explainability.dto.RecommendationExplanationDto;
import com.hyrrapp.modules.recommendation.explainability.model.ExplanationFactorCategory;
import com.hyrrapp.modules.recommendation.explainability.model.FactorStatus;
import com.hyrrapp.modules.recommendation.explainability.service.impl.RecommendationExplainabilityServiceImpl;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationExplainabilityServiceTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private UserJobPreferenceRepository userJobPreferenceRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private FollowRepository followRepository;

    @Mock
    private BlockRepository blockRepository;

    @Mock
    private CandidateJobMatchingService candidateJobMatchingService;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private RedisKeyService redisKeyService;

    @Mock
    private CacheService cacheService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private RecommendationExplainabilityServiceImpl explainabilityService;
    private UserPrincipal candidatePrincipal;

    @BeforeEach
    void setUp() {
        explainabilityService = new RecommendationExplainabilityServiceImpl(
                jobPostingRepository,
                userProfileRepository,
                userSkillRepository,
                userJobPreferenceRepository,
                companyRepository,
                followRepository,
                blockRepository,
                candidateJobMatchingService,
                securityValidator,
                redisKeyService,
                cacheService,
                cacheInvalidationService
        );

        candidatePrincipal = UserPrincipal.builder()
                .id(10L)
                .email("candidate@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
    }

    @Test
    @DisplayName("Should generate evidence-grounded explanation for job recommendation with matched skills and location")
    void testExplainJobRecommendationWithMatchedSkills() {
        Long jobId = 101L;
        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Senior Java Engineer")
                .company("Acme Global")
                .location("Hyderabad, India")
                .skills("Java, Spring Boot, PostgreSQL, Docker")
                .employmentType("Full-time")
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));

        UserSkill skill1 = UserSkill.builder().skill(Skill.builder().name("Java").build()).build();
        UserSkill skill2 = UserSkill.builder().skill(Skill.builder().name("Spring Boot").build()).build();
        when(userSkillRepository.findByUserIdWithSkill(10L)).thenReturn(List.of(skill1, skill2));

        UserJobPreference preference = UserJobPreference.builder()
                .preferredLocations(Set.of("Hyderabad"))
                .build();
        when(userJobPreferenceRepository.findByUserId(10L)).thenReturn(Optional.of(preference));

        Map<String, Object> signals = Map.of("freshnessBoost", 12.5);

        RecommendationExplanationDto explanation = explainabilityService.explainRecommendation(
                candidatePrincipal,
                RecommendationCategory.JOBS,
                jobId,
                signals
        );

        assertThat(explanation).isNotNull();
        assertThat(explanation.getRecommendationId()).isEqualTo("job:101");
        assertThat(explanation.getCategory()).isEqualTo(RecommendationCategory.JOBS);
        assertThat(explanation.getScoreSemantics()).isEqualTo(ScoreSemantics.JOB_RELEVANCE_SCORE);
        assertThat(explanation.getHeadline()).contains("Matches 2 skills");

        // Factors check
        Optional<ExplanationFactorDto> skillFactor = explanation.getFactors().stream()
                .filter(f -> f.getCategory() == ExplanationFactorCategory.SKILL_ALIGNMENT)
                .findFirst();
        assertThat(skillFactor).isPresent();
        assertThat(skillFactor.get().getStatus()).isEqualTo(FactorStatus.MATCHED);
        assertThat(skillFactor.get().getMatchedValues()).contains("Java", "Spring Boot");
        assertThat(skillFactor.get().getMissingOrUnverifiedValues()).contains("PostgreSQL", "Docker");

        Optional<ExplanationFactorDto> freshFactor = explanation.getFactors().stream()
                .filter(f -> f.getCategory() == ExplanationFactorCategory.TEMPORAL_FRESHNESS)
                .findFirst();
        assertThat(freshFactor).isPresent();
        assertThat(freshFactor.get().getEvidenceDescription()).contains("+12.5 ranking bonus");

        assertThat(explanation.getCaveatsAndFairness()).isNotEmpty();
    }

    @Test
    @DisplayName("Should treat missing candidate skills as UNVERIFIED rather than penalizing as incompetence")
    void testExplainJobWithNoDeclaredSkillsUnverified() {
        Long jobId = 102L;
        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Cloud Architect")
                .company("CloudCorp")
                .skills("Kubernetes, AWS")
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(userSkillRepository.findByUserIdWithSkill(10L)).thenReturn(Collections.emptyList());
        when(userJobPreferenceRepository.findByUserId(10L)).thenReturn(Optional.empty());

        RecommendationExplanationDto explanation = explainabilityService.explainRecommendation(
                candidatePrincipal,
                RecommendationCategory.JOBS,
                jobId,
                null
        );

        Optional<ExplanationFactorDto> skillFactor = explanation.getFactors().stream()
                .filter(f -> f.getCategory() == ExplanationFactorCategory.SKILL_ALIGNMENT)
                .findFirst();

        assertThat(skillFactor).isPresent();
        assertThat(skillFactor.get().getStatus()).isEqualTo(FactorStatus.UNVERIFIED);
        assertThat(skillFactor.get().getEvidenceDescription()).contains("No direct skill intersection recorded on your profile");
        assertThat(explanation.getConfidenceLevel()).isEqualTo("MEDIUM");
    }

    @Test
    @DisplayName("Should generate candidate-to-job match reason detail with 7-dimension alignment")
    void testExplainCandidateJobMatch() {
        Long jobId = 201L;
        Long candidateId = 55L;

        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Full Stack Developer")
                .company("Stripe")
                .companyId(100L)
                .location("Remote")
                .employmentType("Full-time")
                .build();

        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));

        UserProfile profile = UserProfile.builder()
                .firstName("Sarah")
                .lastName("Connor")
                .headline("Senior Full Stack Engineer")
                .publicVisibility(true)
                .build();
        when(userProfileRepository.findByUserId(candidateId)).thenReturn(Optional.of(profile));

        CandidateRecommendationDto matchDto = CandidateRecommendationDto.builder()
                .candidateId(candidateId)
                .fullName("Sarah Connor")
                .yearsOfExperience(5.5)
                .compatibilityScore(88.0)
                .compatibilityLevel("STRONG_MATCH")
                .matchedSkills(List.of("React", "Node.js", "TypeScript"))
                .missingSkills(List.of("GraphQL"))
                .experienceAlignment("Senior experience aligns with requisition requirements.")
                .build();

        UserPrincipal recruiter = UserPrincipal.builder()
                .id(99L)
                .email("recruiter@stripe.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        when(candidateJobMatchingService.evaluateCandidateForJob(recruiter, jobId, candidateId))
                .thenReturn(matchDto);

        MatchReasonDetailDto matchReason = explainabilityService.explainCandidateJobMatch(recruiter, jobId, candidateId);

        assertThat(matchReason).isNotNull();
        assertThat(matchReason.getJobId()).isEqualTo(jobId);
        assertThat(matchReason.getCandidateId()).isEqualTo(candidateId);
        assertThat(matchReason.getOverallCompatibilityScore()).isEqualTo(88.0);
        assertThat(matchReason.getDimensions()).hasSizeGreaterThanOrEqualTo(3);

        assertThat(matchReason.getKeyStrengths()).anyMatch(s -> s.contains("React, Node.js, TypeScript"));
        assertThat(matchReason.getDevelopmentOpportunities()).anyMatch(s -> s.contains("GraphQL"));
        assertThat(matchReason.getActionableRecommendation()).contains("Qualified candidate suitable for technical screening");
    }

    @Test
    @DisplayName("Should reject candidate explanation when profile visibility is private and caller is unauthorized")
    void testPrivateCandidateProfileThrowsAccessDenied() {
        Long candidateId = 66L;
        UserProfile profile = UserProfile.builder()
                .firstName("Private")
                .lastName("User")
                .publicVisibility(false)
                .recruiterSignal(false)
                .build();

        when(userProfileRepository.findByUserId(candidateId)).thenReturn(Optional.of(profile));

        assertThatThrownBy(() -> explainabilityService.explainRecommendation(
                candidatePrincipal,
                RecommendationCategory.CANDIDATES,
                candidateId,
                null
        )).isInstanceOf(AccessDeniedException.class)
          .hasMessageContaining("visibility is restricted");
    }

    @Test
    @DisplayName("Should generate company recommendation explanation with affinity and follow status")
    void testExplainCompanyRecommendation() {
        Long companyId = 301L;
        Company company = Company.builder()
                .id(companyId)
                .name("InnovateX")
                .industry("Fintech")
                .build();

        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(followRepository.existsByFollowerIdAndTargetTypeAndTargetId(10L, TargetType.COMPANY, companyId))
                .thenReturn(false);

        RecommendationExplanationDto explanation = explainabilityService.explainRecommendation(
                candidatePrincipal,
                RecommendationCategory.COMPANIES,
                companyId,
                null
        );

        assertThat(explanation).isNotNull();
        assertThat(explanation.getCategory()).isEqualTo(RecommendationCategory.COMPANIES);
        assertThat(explanation.getScoreSemantics()).isEqualTo(ScoreSemantics.COMPANY_AFFINITY_SCORE);
        assertThat(explanation.getHeadline()).contains("Company in your field: InnovateX");
    }

    @Test
    @DisplayName("Should throw AccessDeniedException when target user in people recommendation is blocked")
    void testExplainPeopleRecommendationBlockedThrowsException() {
        Long targetUserId = 404L;
        when(blockRepository.isBlockedBidirectional(any(), eq(10L), any(), eq(targetUserId))).thenReturn(true);

        assertThatThrownBy(() -> explainabilityService.explainRecommendation(
                candidatePrincipal,
                RecommendationCategory.PEOPLE,
                targetUserId,
                null
        )).isInstanceOf(AccessDeniedException.class)
          .hasMessageContaining("blocked");
    }

    @Test
    @DisplayName("Should generate workflow urgency explanation for hiring actions and interview prep")
    void testExplainHiringActionAndInterviewPrep() {
        RecommendationExplanationDto actionExpl = explainabilityService.explainRecommendation(
                candidatePrincipal,
                RecommendationCategory.HIRING_ACTIONS,
                501L,
                null
        );

        assertThat(actionExpl.getCategory()).isEqualTo(RecommendationCategory.HIRING_ACTIONS);
        assertThat(actionExpl.getScoreSemantics()).isEqualTo(ScoreSemantics.ACTION_PRIORITY);
        assertThat(actionExpl.getHeadline()).contains("Priority Hiring Pipeline Action");

        RecommendationExplanationDto prepExpl = explainabilityService.explainRecommendation(
                candidatePrincipal,
                RecommendationCategory.INTERVIEW_PREPARATION,
                601L,
                null
        );

        assertThat(prepExpl.getCategory()).isEqualTo(RecommendationCategory.INTERVIEW_PREPARATION);
        assertThat(prepExpl.getScoreSemantics()).isEqualTo(ScoreSemantics.INTERVIEW_PREPARATION_PRIORITY);
        assertThat(prepExpl.getHeadline()).contains("Interview Evaluation Briefing");
    }

    @Test
    @DisplayName("Should return all supported factor categories")
    void testGetSupportedFactorCategories() {
        List<ExplanationFactorCategory> categories = explainabilityService.getSupportedFactorCategories();
        assertThat(categories).contains(
                ExplanationFactorCategory.SKILL_ALIGNMENT,
                ExplanationFactorCategory.LOCATION_PREFERENCE,
                ExplanationFactorCategory.EXPERIENCE_ALIGNMENT,
                ExplanationFactorCategory.WORKFLOW_URGENCY,
                ExplanationFactorCategory.TEMPORAL_FRESHNESS
        );
    }
}
