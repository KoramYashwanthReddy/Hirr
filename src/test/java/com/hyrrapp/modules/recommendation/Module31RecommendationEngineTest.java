package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.policy.dto.PolicyEvaluationResult;
import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import com.hyrrapp.modules.billing.policy.enums.PolicyDecisionOutcome;
import com.hyrrapp.modules.billing.policy.service.SubscriptionAwarePolicyService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recommendation.dto.*;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDiscoveryFilterRequest;
import com.hyrrapp.modules.recommendation.dto.request.HiringActionFilterRequest;
import com.hyrrapp.modules.recommendation.enums.CandidateActionPriority;
import com.hyrrapp.modules.recommendation.enums.CandidateActionType;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CandidateCareerInsightsService;
import com.hyrrapp.modules.recommendation.service.CandidateDiscoveryService;
import com.hyrrapp.modules.recommendation.service.DeterministicRelevanceScoringEngine;
import com.hyrrapp.modules.recommendation.service.HiringActionRecommendationService;
import com.hyrrapp.modules.recommendation.service.NextBestActionEngine;
import com.hyrrapp.modules.recommendation.service.impl.CandidateCareerInsightsServiceImpl;
import com.hyrrapp.modules.recommendation.service.impl.DeterministicRelevanceScoringEngineImpl;
import com.hyrrapp.modules.recommendation.service.impl.NextBestActionEngineImpl;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserExperienceRepository;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise verification suite for Module 31:
 * Recommendation Service, Relevance Scoring, Career Insights & Next-Best-Action Engine.
 */
@ExtendWith(MockitoExtension.class)
public class Module31RecommendationEngineTest {

    // Dependencies for Scoring Engine
    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private UserSkillRepository userSkillRepository;
    @Mock private UserExperienceRepository userExperienceRepository;
    @Mock private UserJobPreferenceRepository userJobPreferenceRepository;

    // Dependencies for Career Insights & Next-Best-Action
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private InterviewRepository interviewRepository;
    @Mock private JobOfferRepository jobOfferRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private HiringActionRecommendationService hiringActionService;
    @Mock private RecommendationSecurityValidator securityValidator;
    @Mock private SubscriptionAwarePolicyService subscriptionAwarePolicyService;
    @Mock private ObjectProvider<SubscriptionAwarePolicyService> policyServiceProvider;

    private DeterministicRelevanceScoringEngine scoringEngine;
    private CandidateCareerInsightsService candidateInsightsService;
    private NextBestActionEngine nextBestActionEngine;

    @BeforeEach
    void setUp() {
        scoringEngine = new DeterministicRelevanceScoringEngineImpl(
                jobPostingRepository,
                userProfileRepository,
                userSkillRepository,
                userExperienceRepository,
                userJobPreferenceRepository
        );

        candidateInsightsService = new CandidateCareerInsightsServiceImpl(
                userProfileRepository,
                userSkillRepository,
                userJobPreferenceRepository,
                jobApplicationRepository,
                interviewRepository,
                jobOfferRepository
        );

        lenient().when(policyServiceProvider.getIfAvailable()).thenReturn(subscriptionAwarePolicyService);

        nextBestActionEngine = new NextBestActionEngineImpl(
                candidateInsightsService,
                hiringActionService,
                securityValidator,
                companyMemberRepository,
                policyServiceProvider
        );
    }

    // =========================================================================
    // 1. Deterministic Relevance Scoring & Reproducibility Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Deterministic Relevance Scoring Engine")
    class DeterministicRelevanceScoringTests {

        @Test
        @DisplayName("Case 01: Perfect match produces bounded 100.0 score")
        void case01_perfectMatch_produces100Score() {
            List<String> candSkills = List.of("Java", "Spring Boot", "Docker", "PostgreSQL");
            Double candExp = 5.0;
            String candLoc = "Bangalore";
            String candWm = "REMOTE";
            String candEmp = "FULL_TIME";

            List<String> reqSkills = List.of("java", "spring-boot");
            List<String> prefSkills = List.of("docker", "postgresql");
            Double reqExp = 3.0;
            String jobLoc = "Bangalore";
            String jobWm = "REMOTE";
            String jobEmp = "FULL_TIME";

            DeterministicRelevanceScoreDto result = scoringEngine.calculateScore(
                    candSkills, candExp, candLoc, candWm, candEmp,
                    reqSkills, prefSkills, reqExp, jobLoc, jobWm, jobEmp
            );

            assertThat(result.getTotalScore()).isEqualTo(100.0);
            assertThat(result.getRequiredSkillsScore()).isEqualTo(40.0);
            assertThat(result.getPreferredSkillsScore()).isEqualTo(20.0);
            assertThat(result.getExperienceScore()).isEqualTo(20.0);
            assertThat(result.getLocationWorkModeScore()).isEqualTo(10.0);
            assertThat(result.getEmploymentTypeScore()).isEqualTo(10.0);
            assertThat(result.isEligible()).isTrue();
            assertThat(result.getScoringPolicyVersion()).isEqualTo("v1.0-deterministic");
        }

        @Test
        @DisplayName("Case 02: Partial skills match scores proportionally")
        void case02_partialSkillsMatch_scoresProportionally() {
            List<String> candSkills = List.of("Java");
            Double candExp = 4.0;

            List<String> reqSkills = List.of("Java", "Spring Boot", "Kubernetes", "AWS"); // 1 of 4 = 10.0 pts
            List<String> prefSkills = List.of("Docker", "Kafka"); // 0 of 2 = 0.0 pts
            Double reqExp = 4.0; // 20.0 pts

            DeterministicRelevanceScoreDto result = scoringEngine.calculateScore(
                    candSkills, candExp, "Pune", "HYBRID", "FULL_TIME",
                    reqSkills, prefSkills, reqExp, "Pune", "HYBRID", "FULL_TIME"
            );

            // 10.0 (req) + 0.0 (pref) + 20.0 (exp) + 10.0 (loc/wm) + 10.0 (emp) = 50.0
            assertThat(result.getRequiredSkillsScore()).isEqualTo(10.0);
            assertThat(result.getPreferredSkillsScore()).isEqualTo(0.0);
            assertThat(result.getExperienceScore()).isEqualTo(20.0);
            assertThat(result.getTotalScore()).isEqualTo(50.0);
            assertThat(result.getMissingRequiredSkills()).containsExactlyInAnyOrder("spring boot", "kubernetes", "aws");
        }

        @Test
        @DisplayName("Case 03: Experience below minimum scales proportionally")
        void case03_experienceBelowRequirement_scalesProportionally() {
            List<String> candSkills = List.of("Java", "Spring Boot");
            Double candExp = 2.0; // 2 yrs
            Double reqExp = 4.0;  // 4 yrs -> 2/4 * 20.0 = 10.0 pts

            DeterministicRelevanceScoreDto result = scoringEngine.calculateScore(
                    candSkills, candExp, "Mumbai", "REMOTE", "FULL_TIME",
                    List.of("java", "spring boot"), Collections.emptyList(), reqExp, "Mumbai", "REMOTE", "FULL_TIME"
            );

            assertThat(result.getExperienceScore()).isEqualTo(10.0);
            assertThat(result.getExperienceDeltaYears()).isEqualTo(-2.0);
        }

        @Test
        @DisplayName("Case 04: Synonym normalization matches equivalents without opaque AI")
        void case04_synonymNormalization_matchesEquivalents() {
            List<String> candSkills = List.of("core java", "springboot", "k8s", "postgres");
            List<String> reqSkills = List.of("Java", "Spring Boot", "Kubernetes", "PostgreSQL");

            DeterministicRelevanceScoreDto result = scoringEngine.calculateScore(
                    candSkills, 5.0, "Remote", "REMOTE", "FULL_TIME",
                    reqSkills, Collections.emptyList(), 3.0, "Remote", "REMOTE", "FULL_TIME"
            );

            assertThat(result.getMatchedRequiredSkills()).hasSize(4);
            assertThat(result.getRequiredSkillsScore()).isEqualTo(40.0);
        }

        @Test
        @DisplayName("Case 05: Reproducibility verification: identical inputs produce exact same score across runs")
        void case05_reproducibilityVerification_identicalOutputs() {
            List<String> candSkills = List.of("Java", "SQL");
            List<String> reqSkills = List.of("Java", "Python", "SQL");

            DeterministicRelevanceScoreDto run1 = scoringEngine.calculateScore(
                    candSkills, 3.0, "Delhi", "ONSITE", "FULL_TIME",
                    reqSkills, Collections.emptyList(), 3.0, "Delhi", "ONSITE", "FULL_TIME"
            );

            DeterministicRelevanceScoreDto run2 = scoringEngine.calculateScore(
                    candSkills, 3.0, "Delhi", "ONSITE", "FULL_TIME",
                    reqSkills, Collections.emptyList(), 3.0, "Delhi", "ONSITE", "FULL_TIME"
            );

            assertThat(run1.getTotalScore()).isEqualTo(run2.getTotalScore());
            assertThat(run1.getRequiredSkillsScore()).isEqualTo(run2.getRequiredSkillsScore());
            assertThat(run1.getExplanations()).isEqualTo(run2.getExplanations());
        }

        @Test
        @DisplayName("Case 06: Missing candidate data does not default to perfect score")
        void case06_missingData_doesNotDefaultToPerfectScore() {
            DeterministicRelevanceScoreDto result = scoringEngine.calculateScore(
                    Collections.emptyList(), 0.0, null, null, null,
                    List.of("Java", "Spring"), List.of("Docker"), 5.0, "Hyderabad", "ONSITE", "FULL_TIME"
            );

            assertThat(result.getRequiredSkillsScore()).isEqualTo(0.0);
            assertThat(result.getPreferredSkillsScore()).isEqualTo(0.0);
            assertThat(result.getExperienceScore()).isEqualTo(0.0);
            assertThat(result.getTotalScore()).isLessThan(30.0);
            assertThat(result.isEligible()).isFalse();
        }
    }

    // =========================================================================
    // 2. Candidate Career Insights Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Candidate Career Insights Engine")
    class CandidateCareerInsightsTests {

        @Test
        @DisplayName("Case 07: Profile completeness insight generated when fields missing")
        void case07_profileCompletenessInsight_generatedWhenFieldsMissing() {
            Long candidateId = 101L;
            UserProfile profile = UserProfile.builder()
                    .headline(null) // missing
                    .aboutSummary("Experienced backend dev")
                    .city("Bangalore")
                    .currentPosition(null) // missing
                    .build();

            when(userProfileRepository.findByUserId(candidateId)).thenReturn(Optional.of(profile));
            when(userSkillRepository.findByUserId(candidateId)).thenReturn(List.of(new UserSkill(), new UserSkill(), new UserSkill()));
            when(userJobPreferenceRepository.findByUserId(candidateId)).thenReturn(Optional.of(UserJobPreference.builder().workModes(Set.of("REMOTE")).build()));
            when(jobOfferRepository.findByCandidateId(candidateId)).thenReturn(Collections.emptyList());
            when(interviewRepository.findByApplicationUserIdAndStatusIn(eq(candidateId), any())).thenReturn(Collections.emptyList());

            List<CandidateCareerInsightDto> insights = candidateInsightsService.generateCareerInsights(candidateId);

            assertThat(insights).anyMatch(i -> "PROFILE_COMPLETENESS".equals(i.getInsightType()) && i.getExplanation().contains("headlines"));
        }

        @Test
        @DisplayName("Case 08: Skill inventory insight generated when candidate has fewer than 3 skills")
        void case08_skillInventoryInsight_generatedWhenLowSkills() {
            Long candidateId = 102L;
            UserProfile profile = UserProfile.builder().headline("Dev").aboutSummary("Bio").city("NY").currentPosition("SE").build();
            when(userProfileRepository.findByUserId(candidateId)).thenReturn(Optional.of(profile));
            when(userSkillRepository.findByUserId(candidateId)).thenReturn(List.of(new UserSkill())); // only 1 skill
            when(userJobPreferenceRepository.findByUserId(candidateId)).thenReturn(Optional.of(UserJobPreference.builder().workModes(Set.of("REMOTE")).build()));
            when(jobOfferRepository.findByCandidateId(candidateId)).thenReturn(Collections.emptyList());
            when(interviewRepository.findByApplicationUserIdAndStatusIn(eq(candidateId), any())).thenReturn(Collections.emptyList());

            List<CandidateCareerInsightDto> insights = candidateInsightsService.generateCareerInsights(candidateId);

            assertThat(insights).anyMatch(i -> "SKILL_INVENTORY".equals(i.getInsightType()) && i.getTitle().contains("Expand Your Skill Catalog"));
        }

        @Test
        @DisplayName("Case 09: Pending offer insight generated when formal offer extended")
        void case09_pendingOfferInsight_generatedWhenOfferExtended() {
            Long candidateId = 103L;
            JobOffer offer = JobOffer.builder()
                    .id(501L)
                    .candidateId(candidateId)
                    .baseSalary(BigDecimal.valueOf(140000))
                    .currency("USD")
                    .status(OfferStatus.EXTENDED)
                    .build();

            when(userProfileRepository.findByUserId(candidateId)).thenReturn(Optional.empty());
            when(userSkillRepository.findByUserId(candidateId)).thenReturn(Collections.emptyList());
            when(userJobPreferenceRepository.findByUserId(candidateId)).thenReturn(Optional.empty());
            when(jobOfferRepository.findByCandidateId(candidateId)).thenReturn(List.of(offer));
            when(interviewRepository.findByApplicationUserIdAndStatusIn(eq(candidateId), any())).thenReturn(Collections.emptyList());

            List<CandidateCareerInsightDto> insights = candidateInsightsService.generateCareerInsights(candidateId);

            assertThat(insights).anyMatch(i -> "PENDING_OFFER".equals(i.getInsightType()) && i.getExplanation().contains("140000"));
        }

        @Test
        @DisplayName("Case 10: Upcoming interview insight generated when interview scheduled in calendar")
        void case10_upcomingInterviewInsight_generatedWhenInterviewScheduled() {
            Long candidateId = 104L;
            Interview interview = Interview.builder()
                    .id(801L)
                    .status(InterviewStatus.SCHEDULED)
                    .scheduledAt(LocalDateTime.now().plusDays(2))
                    .build();

            when(userProfileRepository.findByUserId(candidateId)).thenReturn(Optional.empty());
            when(userSkillRepository.findByUserId(candidateId)).thenReturn(Collections.emptyList());
            when(userJobPreferenceRepository.findByUserId(candidateId)).thenReturn(Optional.empty());
            when(jobOfferRepository.findByCandidateId(candidateId)).thenReturn(Collections.emptyList());
            when(interviewRepository.findByApplicationUserIdAndStatusIn(eq(candidateId), any())).thenReturn(List.of(interview));

            List<CandidateCareerInsightDto> insights = candidateInsightsService.generateCareerInsights(candidateId);

            assertThat(insights).anyMatch(i -> "UPCOMING_INTERVIEW".equals(i.getInsightType()));
        }
    }

    // =========================================================================
    // 3. Next-Best-Action Rule Engine Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Next-Best-Action Rule Engine")
    class NextBestActionEngineTests {

        @Test
        @DisplayName("Case 11: Candidate next action prioritizes formal offer response as URGENT")
        void case11_offerResponsePrioritizedAsUrgent() {
            Long candidateId = 105L;
            UserPrincipal principal = UserPrincipal.builder().id(candidateId).role(Role.USER).build();

            JobOffer offer = JobOffer.builder()
                    .id(901L)
                    .candidateId(candidateId)
                    .baseSalary(BigDecimal.valueOf(120000))
                    .currency("EUR")
                    .status(OfferStatus.EXTENDED)
                    .expirationDate(LocalDateTime.now().plusDays(3))
                    .build();

            when(jobOfferRepository.findByCandidateId(candidateId)).thenReturn(List.of(offer));
            when(interviewRepository.findByApplicationUserIdAndStatusIn(eq(candidateId), any())).thenReturn(Collections.emptyList());
            when(userProfileRepository.findByUserId(candidateId)).thenReturn(Optional.of(UserProfile.builder().headline("Developer").build()));
            when(userSkillRepository.findByUserId(candidateId)).thenReturn(List.of(new UserSkill(), new UserSkill(), new UserSkill()));

            List<CandidateNextActionDto> actions = nextBestActionEngine.getCandidateNextActions(principal);

            assertThat(actions).isNotEmpty();
            CandidateNextActionDto topAction = actions.get(0);
            assertThat(topAction.getActionType()).isEqualTo(CandidateActionType.RESPOND_TO_OFFER);
            assertThat(topAction.getPriority()).isEqualTo(CandidateActionPriority.URGENT);
        }

        @Test
        @DisplayName("Case 12: Application next steps accurately reflect active stage")
        void case12_applicationNextSteps_reflectsCurrentWorkflowStage() {
            Long candidateId = 106L;
            JobApplication app = JobApplication.builder()
                    .id(401L)
                    .jobId(701L)
                    .jobTitle("Staff Engineer")
                    .companyName("TechCorp")
                    .status(ApplicationStatus.SCREENING)
                    .build();

            when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId)).thenReturn(List.of(app));
            when(jobOfferRepository.findByApplicationId(401L)).thenReturn(Optional.empty());
            when(interviewRepository.findByApplicationIdOrderByScheduledAtAsc(401L)).thenReturn(Collections.emptyList());

            List<ApplicationNextStepDto> steps = candidateInsightsService.getApplicationNextSteps(candidateId);

            assertThat(steps).hasSize(1);
            ApplicationNextStepDto step = steps.get(0);
            assertThat(step.getJobTitle()).isEqualTo("Staff Engineer");
            assertThat(step.getCurrentStageName()).isEqualTo("SCREENING");
            assertThat(step.getSuggestedAction()).contains("Awaiting recruiter review");
        }
    }

    // =========================================================================
    // 4. Subscription Entitlement & Policy Integration (Module 30 Handshake)
    // =========================================================================
    @Nested
    @DisplayName("4. Subscription Entitlement & Module 30 Policy Integration")
    class EntitlementPolicyIntegrationTests {

        @Test
        @DisplayName("Case 13: Recruiter next actions denied when subscription is inactive")
        void case13_recruiterNextActions_deniedWhenSubscriptionInactive() {
            Long recruiterId = 201L;
            Long companyId = 901L;
            UserPrincipal principal = UserPrincipal.builder().id(recruiterId).role(Role.RECRUITER).build();

            Company company = new Company();
            company.setId(companyId);
            CompanyMember member = CompanyMember.builder().company(company).status(CompanyMemberStatus.ACTIVE).build();
            when(companyMemberRepository.findByUserId(recruiterId)).thenReturn(List.of(member));

            PolicyEvaluationResult deniedResult = PolicyEvaluationResult.denied(
                    companyId, "HIRING_DECISION_WORKFLOW", PolicyCategory.RECOMMENDATION_ELIGIBILITY,
                    PolicyDecisionOutcome.DENIED_SUBSCRIPTION_INACTIVE, "SUBSCRIPTION_EXPIRED",
                    "Subscription expired on 2026-10-15", "STARTER", 1, "EXPIRED", "corr-1"
            );

            when(subscriptionAwarePolicyService.evaluateRecommendationEligibility(eq(companyId), eq("HIRING_DECISION_WORKFLOW"), eq(recruiterId), any()))
                    .thenReturn(deniedResult);

            assertThatThrownBy(() -> nextBestActionEngine.getRecruiterNextActions(principal, new HiringActionFilterRequest()))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("company subscription is inactive");
        }

        @Test
        @DisplayName("Case 14: Recruiter next actions denied when feature not entitled under plan")
        void case14_recruiterNextActions_deniedWhenFeatureNotEntitled() {
            Long recruiterId = 202L;
            Long companyId = 902L;
            UserPrincipal principal = UserPrincipal.builder().id(recruiterId).role(Role.RECRUITER).build();

            Company company = new Company();
            company.setId(companyId);
            CompanyMember member = CompanyMember.builder().company(company).status(CompanyMemberStatus.ACTIVE).build();
            when(companyMemberRepository.findByUserId(recruiterId)).thenReturn(List.of(member));

            PolicyEvaluationResult deniedResult = PolicyEvaluationResult.denied(
                    companyId, "HIRING_DECISION_WORKFLOW", PolicyCategory.RECOMMENDATION_ELIGIBILITY,
                    PolicyDecisionOutcome.DENIED_FEATURE_NOT_ENTITLED, "FEATURE_NOT_IN_PLAN",
                    "Feature HIRING_DECISION_WORKFLOW not included in FREE plan", "FREE", 1, "ACTIVE", "corr-2"
            );

            when(subscriptionAwarePolicyService.evaluateRecommendationEligibility(eq(companyId), eq("HIRING_DECISION_WORKFLOW"), eq(recruiterId), any()))
                    .thenReturn(deniedResult);

            assertThatThrownBy(() -> nextBestActionEngine.getRecruiterNextActions(principal, new HiringActionFilterRequest()))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("not entitled under company's current subscription plan");
        }

        @Test
        @DisplayName("Case 15: Recruiter next actions denied when disabled by company policy override")
        void case15_recruiterNextActions_deniedWhenDisabledByCompanyOverride() {
            Long recruiterId = 203L;
            Long companyId = 903L;
            UserPrincipal principal = UserPrincipal.builder().id(recruiterId).role(Role.RECRUITER).build();

            Company company = new Company();
            company.setId(companyId);
            CompanyMember member = CompanyMember.builder().company(company).status(CompanyMemberStatus.ACTIVE).build();
            when(companyMemberRepository.findByUserId(recruiterId)).thenReturn(List.of(member));

            PolicyEvaluationResult deniedResult = PolicyEvaluationResult.denied(
                    companyId, "HIRING_DECISION_WORKFLOW", PolicyCategory.RECOMMENDATION_ELIGIBILITY,
                    PolicyDecisionOutcome.DENIED_COMPANY_OVERRIDE, "DISABLED_BY_COMPANY_POLICY",
                    "Disabled by admin policy override", "ENTERPRISE", 2, "ACTIVE", "corr-3"
            );

            when(subscriptionAwarePolicyService.evaluateRecommendationEligibility(eq(companyId), eq("HIRING_DECISION_WORKFLOW"), eq(recruiterId), any()))
                    .thenReturn(deniedResult);

            assertThatThrownBy(() -> nextBestActionEngine.getRecruiterNextActions(principal, new HiringActionFilterRequest()))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("disabled by company administrative policy override");
        }

        @Test
        @DisplayName("Case 16: Recruiter next actions permitted when subscription and feature active")
        void case16_recruiterNextActions_permittedWhenEntitled() {
            Long recruiterId = 204L;
            Long companyId = 904L;
            UserPrincipal principal = UserPrincipal.builder().id(recruiterId).role(Role.RECRUITER).build();

            Company company = new Company();
            company.setId(companyId);
            CompanyMember member = CompanyMember.builder().company(company).status(CompanyMemberStatus.ACTIVE).build();
            when(companyMemberRepository.findByUserId(recruiterId)).thenReturn(List.of(member));

            PolicyEvaluationResult permittedResult = PolicyEvaluationResult.permitted(
                    companyId, "HIRING_DECISION_WORKFLOW", PolicyCategory.RECOMMENDATION_ELIGIBILITY,
                    "PRO", 2, "ACTIVE", "corr-4"
            );

            when(subscriptionAwarePolicyService.evaluateRecommendationEligibility(eq(companyId), eq("HIRING_DECISION_WORKFLOW"), eq(recruiterId), any()))
                    .thenReturn(permittedResult);

            PageResponse<HiringActionRecommendationDto> mockPage = PageResponse.empty();
            when(hiringActionService.getRecommendedHiringActions(eq(principal), any())).thenReturn(mockPage);

            PageResponse<HiringActionRecommendationDto> response = nextBestActionEngine.getRecruiterNextActions(principal, new HiringActionFilterRequest());
            assertThat(response).isNotNull();
            verify(hiringActionService).getRecommendedHiringActions(eq(principal), any());
        }

        @Test
        @DisplayName("Case 17: Recruiter without company membership cannot access hiring actions")
        void case17_recruiterWithoutCompany_accessDenied() {
            Long recruiterId = 205L;
            UserPrincipal principal = UserPrincipal.builder().id(recruiterId).role(Role.RECRUITER).build();
            when(companyMemberRepository.findByUserId(recruiterId)).thenReturn(Collections.emptyList());

            assertThatThrownBy(() -> nextBestActionEngine.getRecruiterNextActions(principal, new HiringActionFilterRequest()))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("must be an active member of a company");
        }

        @Test
        @DisplayName("Case 18: Administrative accounts (ADMIN / SUPER_ADMIN) excluded from candidate next-actions")
        void case18_adminAccounts_excludedFromCandidateFeeds() {
            UserPrincipal admin = UserPrincipal.builder().id(999L).role(Role.ADMIN).build();
            doThrow(new AccessDeniedException("Administrative accounts excluded")).when(securityValidator).assertUserNotAdmin(admin);

            assertThatThrownBy(() -> nextBestActionEngine.getCandidateNextActions(admin))
                    .isInstanceOf(AccessDeniedException.class);
        }
    }

    // =========================================================================
    // 5. Controller Contracts & Non-AI Compliance Verification
    // =========================================================================
    @Nested
    @DisplayName("5. Controller Contracts & Non-AI Compliance Verification")
    class ControllerAndComplianceTests {

        private com.hyrrapp.modules.recommendation.controller.CandidateNextActionController controller;

        @BeforeEach
        void initController() {
            controller = new com.hyrrapp.modules.recommendation.controller.CandidateNextActionController(
                    nextBestActionEngine,
                    candidateInsightsService,
                    scoringEngine,
                    securityValidator
            );
        }

        @Test
        @DisplayName("Case 19: CandidateNextActionController exposes next-actions API contract")
        void case19_controllerNextActionsEndpoint() {
            UserPrincipal candidate = UserPrincipal.builder().id(301L).role(Role.USER).build();
            when(jobOfferRepository.findByCandidateId(301L)).thenReturn(Collections.emptyList());
            when(interviewRepository.findByApplicationUserIdAndStatusIn(eq(301L), any())).thenReturn(Collections.emptyList());
            when(userProfileRepository.findByUserId(301L)).thenReturn(Optional.empty());
            when(userSkillRepository.findByUserId(301L)).thenReturn(Collections.emptyList());

            var response = controller.getCandidateNextActions(candidate);
            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData()).isNotEmpty();
        }

        @Test
        @DisplayName("Case 20: CandidateNextActionController exposes career insights API contract")
        void case20_controllerInsightsEndpoint() {
            UserPrincipal candidate = UserPrincipal.builder().id(302L).role(Role.USER).build();
            when(userProfileRepository.findByUserId(302L)).thenReturn(Optional.empty());
            when(userSkillRepository.findByUserId(302L)).thenReturn(Collections.emptyList());
            when(userJobPreferenceRepository.findByUserId(302L)).thenReturn(Optional.empty());
            when(jobOfferRepository.findByCandidateId(302L)).thenReturn(Collections.emptyList());
            when(interviewRepository.findByApplicationUserIdAndStatusIn(eq(302L), any())).thenReturn(Collections.emptyList());

            var response = controller.getCandidateCareerInsights(candidate);
            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData()).isNotEmpty();
        }

        @Test
        @DisplayName("Case 21: CandidateNextActionController exposes application next-steps API contract")
        void case21_controllerApplicationNextStepsEndpoint() {
            UserPrincipal candidate = UserPrincipal.builder().id(303L).role(Role.USER).build();
            when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(303L)).thenReturn(Collections.emptyList());

            var response = controller.getApplicationNextSteps(candidate);
            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData()).isEmpty();
        }

        @Test
        @DisplayName("Case 22: Non-AI compliance: 100 iterations of identical inputs produce 100 identical scores")
        void case22_nonAiCompliance_100IterationsIdentical() {
            List<String> candSkills = List.of("Java", "Spring Boot", "Docker", "PostgreSQL");
            List<String> reqSkills = List.of("Java", "Spring Boot");
            List<String> prefSkills = List.of("Docker", "PostgreSQL");

            DeterministicRelevanceScoreDto baseline = scoringEngine.calculateScore(
                    candSkills, 5.0, "Bangalore", "REMOTE", "FULL_TIME",
                    reqSkills, prefSkills, 3.0, "Bangalore", "REMOTE", "FULL_TIME"
            );

            for (int i = 0; i < 100; i++) {
                DeterministicRelevanceScoreDto testRun = scoringEngine.calculateScore(
                        candSkills, 5.0, "Bangalore", "REMOTE", "FULL_TIME",
                        reqSkills, prefSkills, 3.0, "Bangalore", "REMOTE", "FULL_TIME"
                );
                assertThat(testRun.getTotalScore()).isEqualTo(baseline.getTotalScore());
                assertThat(testRun.getRequiredSkillsScore()).isEqualTo(baseline.getRequiredSkillsScore());
                assertThat(testRun.getPreferredSkillsScore()).isEqualTo(baseline.getPreferredSkillsScore());
                assertThat(testRun.getScoringPolicyVersion()).isEqualTo("v1.0-deterministic");
            }
        }
    }
}

