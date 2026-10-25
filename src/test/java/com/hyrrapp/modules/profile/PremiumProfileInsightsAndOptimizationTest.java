package com.hyrrapp.modules.profile;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.user.controller.ProfileAnalyticsController;
import com.hyrrapp.modules.user.dto.analytics.*;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileCompletionService;
import com.hyrrapp.modules.user.service.impl.ProfileAnalyticsServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 33: Premium Profile Insights & Optimization Comprehensive Tests")
public class PremiumProfileInsightsAndOptimizationTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserProfilePrivacyRepository userProfilePrivacyRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private UserExperienceRepository userExperienceRepository;

    @Mock
    private UserEducationRepository userEducationRepository;

    @Mock
    private UserProjectRepository userProjectRepository;

    @Mock
    private UserCertificationRepository userCertificationRepository;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserJobPreferenceRepository userJobPreferenceRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private ProfileCompletionService profileCompletionService;

    @Mock
    private UserProfileViewRepository userProfileViewRepository;

    @Mock
    private UserProfileRecommendationStateRepository userProfileRecommendationStateRepository;

    @Mock
    private UserProfileMetricSnapshotRepository userProfileMetricSnapshotRepository;

    @Mock
    private FeatureEntitlementMatrixService featureEntitlementMatrixService;

    @InjectMocks
    private ProfileAnalyticsServiceImpl profileAnalyticsService;

    private ProfileAnalyticsController profileAnalyticsController;

    private User candidateUser;
    private UserPrincipal candidatePrincipal;
    private User otherCandidateUser;
    private UserPrincipal otherCandidatePrincipal;
    private UserPrincipal adminPrincipal;
    private UserPrincipal recruiterPrincipal;

    @BeforeEach
    void setUp() {
        profileAnalyticsController = new ProfileAnalyticsController(profileAnalyticsService);

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@hyrrapp.com")
                .firstName("John")
                .lastName("Doe")
                .role(Role.USER)
                .enabled(true)
                .active(true)
                .build();
        candidatePrincipal = UserPrincipal.create(candidateUser);

        otherCandidateUser = User.builder()
                .id(999L)
                .email("other@hyrrapp.com")
                .firstName("Jane")
                .lastName("Smith")
                .role(Role.USER)
                .enabled(true)
                .active(true)
                .build();
        otherCandidatePrincipal = UserPrincipal.create(otherCandidateUser);

        User adminUser = User.builder()
                .id(201L)
                .email("admin@hyrrapp.com")
                .firstName("Platform")
                .lastName("Admin")
                .role(Role.ADMIN)
                .enabled(true)
                .active(true)
                .build();
        adminPrincipal = UserPrincipal.create(adminUser);

        User recruiterUser = User.builder()
                .id(301L)
                .email("recruiter@company.com")
                .firstName("Alice")
                .lastName("Recruiter")
                .role(Role.RECRUITER)
                .enabled(true)
                .active(true)
                .build();
        recruiterPrincipal = UserPrincipal.create(recruiterUser);

        when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
        when(userRepository.findById(999L)).thenReturn(Optional.of(otherCandidateUser));
    }

    @Nested
    @DisplayName("1. Profile Completeness Insights Tests")
    class CompletenessInsightsTests {

        @Test
        @DisplayName("Candidate completeness insights returns detailed weighted sections and strength tier")
        void testCandidateCompletenessCalculation() {
            ProfileCompletionResponse mockCompletion = ProfileCompletionResponse.builder()
                    .totalPercentage(85)
                    .foundationCompleted(true)
                    .sections(List.of(
                            ProfileCompletionResponse.SectionScore.builder().key("headline").name("Headline").weight(10).earnedScore(10).completed(true).build(),
                            ProfileCompletionResponse.SectionScore.builder().key("summary").name("Summary").weight(15).earnedScore(15).completed(true).build(),
                            ProfileCompletionResponse.SectionScore.builder().key("experience").name("Experience").weight(25).earnedScore(25).completed(true).build(),
                            ProfileCompletionResponse.SectionScore.builder().key("skills").name("Skills").weight(20).earnedScore(15).completed(false).build()
                    ))
                    .missingSections(List.of(
                            ProfileCompletionResponse.MissingSection.builder().key("skills").title("Add 2 more skills").priority("MEDIUM").potentialPoints(5).build()
                    ))
                    .build();

            when(profileCompletionService.calculateProfileCompletion(101L)).thenReturn(mockCompletion);
            when(userProfilePrivacyRepository.findByUserId(101L)).thenReturn(Optional.of(
                    UserProfilePrivacy.builder().visibilityMode(ProfileVisibilityMode.PUBLIC).recruiterSignal(true).build()
            ));

            ResponseEntity<ApiResponse<CandidateCompletenessInsightsDto>> response =
                    profileAnalyticsController.getCandidateCompleteness(null, candidatePrincipal);

            assertNotNull(response);
            assertTrue(response.getBody().isSuccess());
            CandidateCompletenessInsightsDto dto = response.getBody().getData();
            assertEquals(101L, dto.getUserId());
            assertEquals(85, dto.getCompletionPercentage());
            assertEquals("EXCELLENT", dto.getHealthRating());
            assertEquals("ALL_STAR", dto.getStrengthTier());
            assertEquals("OPTIMAL", dto.getDiscoverabilityStatus());
            assertTrue(dto.isDiscoverable());
            assertEquals(3, dto.getCompletedSectionsCount());
            assertEquals(4, dto.getTotalSectionsCount());
            assertEquals(1, dto.getPrioritizedImprovements().size());
        }
    }

    @Nested
    @DisplayName("2. Rule-Based Profile Optimization Recommendations Tests")
    class OptimizationRecommendationsTests {

        @Test
        @DisplayName("Generates deterministic recommendations for missing headline, short summary, and empty experience description")
        void testDeterministicOptimizationRecommendations() {
            UserProfile profile = UserProfile.builder()
                    .currentPosition("") // Missing headline
                    .aboutSummary("Short summary") // Short summary (<40 words)
                    .build();

            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(profile));

            UserExperience exp = UserExperience.builder()
                    .title("Backend Engineer")
                    .companyName("Acme Corp")
                    .description("") // Empty description
                    .build();
            when(userExperienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(List.of(exp));
            when(userSkillRepository.findByUserId(101L)).thenReturn(Collections.emptyList()); // Low skills
            when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(Collections.emptyList()); // Missing resume

            // Free tier mock
            when(featureEntitlementMatrixService.evaluateAccess(any(), eq("PROFILE_ANALYTICS_ADVANCED"), any(), eq(101L), anyLong()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(false).build());
            when(featureEntitlementMatrixService.evaluateAccess(any(), eq("AI_RESUME_INSIGHTS"), any(), eq(101L), anyLong()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(false).build());

            ResponseEntity<ApiResponse<ProfileOptimizationReportDto>> response =
                    profileAnalyticsController.getProfileOptimizationRecommendations(null, candidatePrincipal);

            assertNotNull(response);
            ProfileOptimizationReportDto dto = response.getBody().getData();
            assertEquals("FREE", dto.getEntitlementTier());
            assertNotNull(dto.getUpgradePrompt()); // Explains Premium features

            List<ProfileOptimizationReportDto.OptimizationRecommendationDto> recs = dto.getRecommendations();
            assertTrue(recs.stream().anyMatch(r -> "REC_HEADLINE_MISSING".equals(r.getCode())));
            assertTrue(recs.stream().anyMatch(r -> "REC_SUMMARY_EXPAND".equals(r.getCode())));
            assertTrue(recs.stream().anyMatch(r -> "REC_EXP_DESC_EMPTY".equals(r.getCode())));
            assertTrue(recs.stream().anyMatch(r -> "REC_SKILLS_LOW_COUNT".equals(r.getCode())));
            assertTrue(recs.stream().anyMatch(r -> "REC_RESUME_MISSING".equals(r.getCode())));

            // Advanced benchmark tips are flagged as gated on Free plan
            Optional<ProfileOptimizationReportDto.OptimizationRecommendationDto> benchmarkRec =
                    recs.stream().filter(r -> "REC_BENCHMARK_TOP_TIER".equals(r.getCode())).findFirst();
            assertTrue(benchmarkRec.isPresent());
            assertTrue(benchmarkRec.get().isGated());
        }

        @Test
        @DisplayName("Premium plan un-gates advanced competitive benchmark recommendations")
        void testPremiumOptimizationRecommendationsUngated() {
            UserProfile profile = UserProfile.builder().currentPosition("Senior Lead Architect").build();
            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(profile));

            // Premium tier mock
            when(featureEntitlementMatrixService.evaluateAccess(any(), eq("PROFILE_ANALYTICS_ADVANCED"), any(), eq(101L), anyLong()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());

            ResponseEntity<ApiResponse<ProfileOptimizationReportDto>> response =
                    profileAnalyticsController.getProfileOptimizationRecommendations(null, candidatePrincipal);

            assertNotNull(response);
            ProfileOptimizationReportDto dto = response.getBody().getData();
            assertEquals("PREMIUM", dto.getEntitlementTier());
            assertNull(dto.getUpgradePrompt()); // No upgrade prompt for Premium

            Optional<ProfileOptimizationReportDto.OptimizationRecommendationDto> benchmarkRec =
                    dto.getRecommendations().stream().filter(r -> "REC_BENCHMARK_TOP_TIER".equals(r.getCode())).findFirst();
            assertTrue(benchmarkRec.isPresent());
            assertFalse(benchmarkRec.get().isGated()); // Unlocked!
        }

        @Test
        @DisplayName("Candidate can mark recommendation as addressed or dismissed")
        void testUpdateRecommendationStatus() {
            when(userProfileRecommendationStateRepository.findByUserIdAndRecommendationCode(101L, "REC_RESUME_MISSING"))
                    .thenReturn(Optional.empty());

            UpdateRecommendationStatusRequest request = new UpdateRecommendationStatusRequest("ADDRESSED");
            ResponseEntity<ApiResponse<Void>> response = profileAnalyticsController.updateRecommendationStatus(
                    "REC_RESUME_MISSING", null, request, candidatePrincipal);

            assertNotNull(response);
            assertTrue(response.getBody().isSuccess());
            verify(userProfileRecommendationStateRepository, times(1)).save(argThat(s ->
                    "REC_RESUME_MISSING".equals(s.getRecommendationCode()) &&
                            "ADDRESSED".equals(s.getStatus()) &&
                            s.getAddressedAt() != null
            ));
        }
    }

    @Nested
    @DisplayName("3. Resume and Profile Consistency Analysis Tests")
    class ResumeConsistencyTests {

        @Test
        @DisplayName("Free tier receives metadata summary with upgrade prompt for AI consistency analysis")
        void testFreeTierResumeConsistencyGating() {
            UserDocument resume = UserDocument.builder()
                    .id(1L)
                    .originalFilename("resume_2026.pdf")
                    .category("RESUME")
                    .fileSize(102400L)
                    .primary(true)
                    .createdAt(LocalDateTime.now().minusDays(10))
                    .build();

            when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(resume));
            when(featureEntitlementMatrixService.evaluateAccess(any(), eq("AI_RESUME_INSIGHTS"), any(), eq(101L), anyLong()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(false).build());

            ResponseEntity<ApiResponse<ResumeProfileConsistencyDto>> response =
                    profileAnalyticsController.getResumeConsistencyAnalysis(null, candidatePrincipal);

            assertNotNull(response);
            ResumeProfileConsistencyDto dto = response.getBody().getData();
            assertFalse(dto.isEntitlementGranted());
            assertTrue(dto.isHasResumeDocument());
            assertEquals("resume_2026.pdf", dto.getPrimaryResumeFilename());
            assertNotNull(dto.getUpgradePrompt());
            assertTrue(dto.getFindings().isEmpty());
        }

        @Test
        @DisplayName("Pro/Premium tier detects date staleness when resume is older than 180 days")
        void testProTierResumeConsistencyStalenessDetection() {
            UserDocument staleResume = UserDocument.builder()
                    .id(1L)
                    .originalFilename("old_resume.pdf")
                    .category("RESUME")
                    .primary(true)
                    .createdAt(LocalDateTime.now().minusDays(200)) // 200 days old
                    .build();

            UserProfile profile = UserProfile.builder()
                    .currentPosition("Senior Engineer")
                    .updatedAt(LocalDateTime.now().minusDays(5)) // Profile updated 5 days ago
                    .build();

            when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(staleResume));
            when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(profile));

            when(featureEntitlementMatrixService.evaluateAccess(any(), eq("AI_RESUME_INSIGHTS"), any(), eq(101L), anyLong()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());

            ResponseEntity<ApiResponse<ResumeProfileConsistencyDto>> response =
                    profileAnalyticsController.getResumeConsistencyAnalysis(null, candidatePrincipal);

            assertNotNull(response);
            ResumeProfileConsistencyDto dto = response.getBody().getData();
            assertTrue(dto.isEntitlementGranted());
            assertNull(dto.getUpgradePrompt());
            assertTrue(dto.getFindings().stream().anyMatch(f -> "DATE_STALENESS".equals(f.getType())));
        }
    }

    @Nested
    @DisplayName("4. Authentic Profile View Tracking & Analytics Tests")
    class ProfileViewAnalyticsTests {

        @Test
        @DisplayName("Free tier sees total view counts and masked company names for 7-day window")
        void testFreeTierProfileViewsMasked() {
            when(userProfileViewRepository.countByViewedUserId(101L)).thenReturn(42L);
            when(userProfileViewRepository.countByViewedUserIdAndViewedAtAfter(eq(101L), any())).thenReturn(12L);
            when(userProfileViewRepository.countDistinctViewersByViewedUserId(101L)).thenReturn(8L);

            List<Object[]> topCompanies = List.of(
                    new Object[]{"Google Cloud", 10L},
                    new Object[]{"Goldman Sachs", 5L}
            );
            when(userProfileViewRepository.findTopViewerCompaniesByViewedUserId(101L)).thenReturn(topCompanies);

            when(featureEntitlementMatrixService.evaluateAccess(any(), eq("PROFILE_ANALYTICS_ADVANCED"), any(), eq(101L), anyLong()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(false).build());
            when(featureEntitlementMatrixService.evaluateAccess(any(), eq("PROFILE_VIEW_INSIGHTS"), any(), eq(101L), anyLong()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(false).build());

            ResponseEntity<ApiResponse<ProfileViewsAnalyticsDto>> response =
                    profileAnalyticsController.getProfileViewAnalytics(null, candidatePrincipal);

            assertNotNull(response);
            ProfileViewsAnalyticsDto dto = response.getBody().getData();
            assertEquals("FREE", dto.getEntitlementTier());
            assertEquals(7, dto.getTimeframeDays());
            assertEquals(42L, dto.getTotalViewsAllTime());
            assertTrue(dto.isCompanyIdentitiesMasked());
            assertNotNull(dto.getUpgradePrompt());

            // Check that company names are masked
            assertTrue(dto.getTopViewerCompanies().stream().allMatch(c -> c.getCompanyName().startsWith("Recruiter in")));
        }

        @Test
        @DisplayName("Premium tier unlocks 90-day window with unmasked real hiring company identities")
        void testPremiumTierProfileViewsUnmasked() {
            when(userProfileViewRepository.countByViewedUserId(101L)).thenReturn(150L);
            List<Object[]> topCompanies = List.of(
                    new Object[]{"Google Cloud", 15L},
                    new Object[]{"Microsoft", 10L}
            );
            when(userProfileViewRepository.findTopViewerCompaniesByViewedUserId(101L)).thenReturn(topCompanies);

            when(featureEntitlementMatrixService.evaluateAccess(any(), eq("PROFILE_ANALYTICS_ADVANCED"), any(), eq(101L), anyLong()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());

            ResponseEntity<ApiResponse<ProfileViewsAnalyticsDto>> response =
                    profileAnalyticsController.getProfileViewAnalytics(null, candidatePrincipal);

            assertNotNull(response);
            ProfileViewsAnalyticsDto dto = response.getBody().getData();
            assertEquals("PREMIUM", dto.getEntitlementTier());
            assertEquals(90, dto.getTimeframeDays());
            assertFalse(dto.isCompanyIdentitiesMasked());
            assertNull(dto.getUpgradePrompt());

            // Check unmasked company names
            assertEquals("Google Cloud", dto.getTopViewerCompanies().get(0).getCompanyName());
            assertEquals("Microsoft", dto.getTopViewerCompanies().get(1).getCompanyName());
        }

        @Test
        @DisplayName("Authentic profile view recording deduplicates within 2 hours and skips self views")
        void testProfileViewRecordingDeduplication() {
            // 1. Self view should be skipped
            profileAnalyticsService.recordProfileView(101L, candidatePrincipal, "DIRECT_PROFILE");
            verify(userProfileViewRepository, never()).save(any());

            // 2. Different viewer: recent view exists within 2 hours -> deduplicated
            when(userProfileViewRepository.findFirstByViewedUserIdAndViewerUserIdAndViewedAtAfter(eq(101L), eq(301L), any()))
                    .thenReturn(Optional.of(new UserProfileView()));

            profileAnalyticsService.recordProfileView(101L, recruiterPrincipal, "DIRECT_PROFILE");
            verify(userProfileViewRepository, never()).save(any());

            // 3. Different viewer: no recent view -> authentic view persisted
            when(userProfileViewRepository.findFirstByViewedUserIdAndViewerUserIdAndViewedAtAfter(eq(101L), eq(301L), any()))
                    .thenReturn(Optional.empty());
            when(userRepository.findById(301L)).thenReturn(Optional.of(User.builder().id(301L).build()));

            profileAnalyticsService.recordProfileView(101L, recruiterPrincipal, "DIRECT_PROFILE");
            verify(userProfileViewRepository, times(1)).save(argThat(v ->
                    Long.valueOf(101L).equals(v.getViewedUser().getId()) &&
                            Long.valueOf(301L).equals(v.getViewerUser().getId()) &&
                            "RECRUITER".equals(v.getViewerRole())
            ));
        }
    }

    @Nested
    @DisplayName("5. Resource Ownership & Authorization Defenses Tests")
    class SecurityAndAuthorizationTests {

        @Test
        @DisplayName("Candidate cannot inspect another user's private insights (ownership defense)")
        void testCandidateCannotViewAnotherUsersPrivateInsights() {
            // User 101 attempting to request targetUserId 999
            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    profileAnalyticsController.getCandidateCompleteness(999L, candidatePrincipal)
            );
            assertTrue(ex.getMessage().contains("not authorized to view another user's private profile insights"));
        }

        @Test
        @DisplayName("Platform administrator can access candidate profile insights for governance")
        void testAdminCanInspectCandidateInsights() {
            when(profileCompletionService.calculateProfileCompletion(101L)).thenReturn(ProfileCompletionResponse.builder().totalPercentage(70).build());

            ResponseEntity<ApiResponse<CandidateCompletenessInsightsDto>> response =
                    profileAnalyticsController.getCandidateCompleteness(101L, adminPrincipal);

            assertNotNull(response);
            assertTrue(response.getBody().isSuccess());
            assertEquals(101L, response.getBody().getData().getUserId());
        }

        @Test
        @DisplayName("Recruiter cannot invoke private candidate completeness endpoint")
        void testRecruiterCannotInvokeCandidateCompleteness() {
            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    profileAnalyticsController.getCandidateCompleteness(101L, recruiterPrincipal)
            );
            assertTrue(ex.getMessage().contains("not authorized to view another user's private profile insights"));
        }

        @Test
        @DisplayName("Unauthenticated request is rejected with UnauthorizedException")
        void testUnauthenticatedAccessRejected() {
            assertThrows(UnauthorizedException.class, () ->
                    profileAnalyticsController.getCandidateCompleteness(101L, null)
            );
        }
    }
}
