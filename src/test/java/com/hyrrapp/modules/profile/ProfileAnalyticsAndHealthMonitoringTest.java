package com.hyrrapp.modules.profile;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.security.CompanySecurityEvaluator;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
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

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class ProfileAnalyticsAndHealthMonitoringTest {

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
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanySecurityEvaluator companySecurityEvaluator;

    @Mock
    private ProfileCompletionService profileCompletionService;

    @InjectMocks
    private ProfileAnalyticsServiceImpl profileAnalyticsService;

    private ProfileAnalyticsController profileAnalyticsController;

    private User candidateUser;
    private User recruiterUser;
    private User companyOwnerUser;
    private User adminUser;
    private User foreignCandidateUser;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal companyOwnerPrincipal;
    private UserPrincipal adminPrincipal;

    private Company testCompany;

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

        foreignCandidateUser = User.builder()
                .id(102L)
                .email("foreign@hyrrapp.com")
                .firstName("Jane")
                .lastName("Smith")
                .role(Role.USER)
                .enabled(true)
                .active(true)
                .build();

        recruiterUser = User.builder()
                .id(201L)
                .email("recruiter@company.com")
                .firstName("Alice")
                .lastName("Recruiter")
                .role(Role.RECRUITER)
                .enabled(true)
                .active(true)
                .build();

        companyOwnerUser = User.builder()
                .id(301L)
                .email("owner@company.com")
                .firstName("Bob")
                .lastName("Owner")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .active(true)
                .build();

        adminUser = User.builder()
                .id(401L)
                .email("admin@hyrrapp.com")
                .firstName("Platform")
                .lastName("Admin")
                .role(Role.ADMIN)
                .enabled(true)
                .active(true)
                .build();

        candidatePrincipal = UserPrincipal.create(candidateUser);
        recruiterPrincipal = UserPrincipal.create(recruiterUser);
        companyOwnerPrincipal = UserPrincipal.create(companyOwnerUser);
        adminPrincipal = UserPrincipal.create(adminUser);

        testCompany = Company.builder()
                .id(10L)
                .name("Acme Corporation")
                .domain("acme.com")
                .description("Leading innovative software solutions enterprise.")
                .industry("Technology")
                .companySize("50-200")
                .foundedYear(2018)
                .city("San Francisco")
                .country("USA")
                .logoUrl("https://storage.hyrrapp.com/logos/acme.png")
                .bannerUrl("https://storage.hyrrapp.com/banners/acme.png")
                .socialLinkedin("https://linkedin.com/company/acme")
                .verification("VERIFIED")
                .status("ACTIVE")
                .deleted(false)
                .build();

        when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
        when(userRepository.findById(102L)).thenReturn(Optional.of(foreignCandidateUser));
        when(userRepository.findById(201L)).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findById(301L)).thenReturn(Optional.of(companyOwnerUser));
        when(userRepository.findById(401L)).thenReturn(Optional.of(adminUser));
        when(companyRepository.findById(10L)).thenReturn(Optional.of(testCompany));
    }

    @Nested
    @DisplayName("Candidate Profile Health Analytics Tests")
    class CandidateHealthTests {

        @Test
        @DisplayName("1. Self-access to candidate profile health returns complete health metrics")
        void testCandidateProfileHealth_SelfAccess_Success() {
            ProfileCompletionResponse comp = ProfileCompletionResponse.builder()
                    .totalPercentage(85)
                    .sections(List.of(
                            ProfileCompletionResponse.SectionScore.builder()
                                    .key("BASIC_PROFILE")
                                    .name("Basic Profile")
                                    .weight(20)
                                    .earnedScore(20)
                                    .completed(true)
                                    .description("Name and headline")
                                    .build(),
                            ProfileCompletionResponse.SectionScore.builder()
                                    .key("EXPERIENCE")
                                    .name("Experience")
                                    .weight(30)
                                    .earnedScore(30)
                                    .completed(true)
                                    .description("Work history")
                                    .build()
                    ))
                    .missingSections(Collections.emptyList())
                    .build();

            when(profileCompletionService.calculateProfileCompletion(101L)).thenReturn(comp);
            when(userProfilePrivacyRepository.findByUserId(101L)).thenReturn(Optional.of(
                    UserProfilePrivacy.builder()
                            .user(candidateUser)
                            .visibilityMode(ProfileVisibilityMode.PUBLIC)
                            .recruiterSignal(true)
                            .showEmail(true)
                            .showPhone(false)
                            .build()
            ));
            when(userDocumentRepository.existsByUserIdAndPrimaryTrue(101L)).thenReturn(true);

            ResponseEntity<ApiResponse<CandidateProfileHealthDto>> response =
                    profileAnalyticsController.getCandidateProfileHealth(null, candidatePrincipal);

            assertNotNull(response);
            assertEquals(200, response.getStatusCode().value());
            CandidateProfileHealthDto dto = response.getBody().getData();
            assertNotNull(dto);
            assertEquals(101L, dto.getUserId());
            assertEquals(85, dto.getOverallHealthScore());
            assertEquals("EXCELLENT", dto.getHealthRating());
            assertEquals("OPTIMAL", dto.getDiscoverabilityStatus());
            assertTrue(dto.isDiscoverable());
            assertTrue(dto.isHasResume());
            assertTrue(dto.isContactSharingEnabled());
            assertEquals(2, dto.getSectionHealth().size());
            assertEquals("COMPLETE", dto.getSectionHealth().get(0).getStatus());
        }

        @Test
        @DisplayName("2. Non-admin candidate attempting to access another candidate's health is rejected (IDOR defense)")
        void testCandidateProfileHealth_CrossUserAccess_Forbidden() {
            assertThrows(AccessDeniedException.class, () ->
                    profileAnalyticsController.getCandidateProfileHealth(102L, candidatePrincipal));
        }

        @Test
        @DisplayName("3. Platform Admin can inspect any candidate's profile health")
        void testCandidateProfileHealth_AdminAccess_Allowed() {
            ProfileCompletionResponse comp = ProfileCompletionResponse.builder()
                    .totalPercentage(75)
                    .sections(Collections.emptyList())
                    .missingSections(Collections.emptyList())
                    .build();
            when(profileCompletionService.calculateProfileCompletion(102L)).thenReturn(comp);

            ResponseEntity<ApiResponse<CandidateProfileHealthDto>> response =
                    profileAnalyticsController.getCandidateProfileHealth(102L, adminPrincipal);

            assertNotNull(response);
            assertEquals(200, response.getStatusCode().value());
            assertEquals(102L, response.getBody().getData().getUserId());
            assertEquals("GOOD", response.getBody().getData().getHealthRating());
        }

        @Test
        @DisplayName("4. Unauthenticated request to candidate profile health is rejected")
        void testCandidateProfileHealth_Unauthenticated_Rejected() {
            assertThrows(UnauthorizedException.class, () ->
                    profileAnalyticsController.getCandidateProfileHealth(null, null));
        }
    }

    @Nested
    @DisplayName("Recruiter Discovery Analytics Tests")
    class RecruiterDiscoveryTests {

        @Test
        @DisplayName("5. Recruiter within company context retrieves aggregate discovery insights")
        void testRecruiterDiscoveryAnalytics_AuthorizedCompany_Success() {
            UserProfile p1 = UserProfile.builder().id(1L).user(candidateUser).headline("Senior Java Architect").city("San Francisco").publicVisibility(true).build();
            UserProfile p2 = UserProfile.builder().id(2L).user(foreignCandidateUser).headline("React Frontend Lead").city("New York").publicVisibility(true).build();

            when(userProfileRepository.findAll()).thenReturn(List.of(p1, p2));
            when(userProfilePrivacyRepository.findByUserIdIn(anyCollection())).thenReturn(List.of(
                    UserProfilePrivacy.builder().user(candidateUser).visibilityMode(ProfileVisibilityMode.PUBLIC).recruiterSignal(true).build(),
                    UserProfilePrivacy.builder().user(foreignCandidateUser).visibilityMode(ProfileVisibilityMode.PUBLIC).recruiterSignal(true).build()
            ));

            ResponseEntity<ApiResponse<RecruiterDiscoveryAnalyticsDto>> response =
                    profileAnalyticsController.getRecruiterDiscoveryAnalytics(10L, 10L, null, null, null, recruiterPrincipal);

            assertNotNull(response);
            assertEquals(200, response.getStatusCode().value());
            RecruiterDiscoveryAnalyticsDto dto = response.getBody().getData();
            assertNotNull(dto);
            assertEquals(2L, dto.getTotalDiscoverableCandidates());
            assertEquals(2L, dto.getTotalPublicProfiles());
            assertTrue(dto.isAnonymityThresholdApplied(), "Small cohort applies k-anonymity threshold");
            assertNotNull(dto.getExperienceBrackets());
            assertNotNull(dto.getCompletionDistribution());
        }

        @Test
        @DisplayName("6. Private profiles and opt-outs are strictly excluded from recruiter discovery pool")
        void testRecruiterDiscoveryAnalytics_PrivateProfileExcluded() {
            UserProfile p1 = UserProfile.builder().id(1L).user(candidateUser).headline("Public Engineer").publicVisibility(true).build();
            UserProfile p2 = UserProfile.builder().id(2L).user(foreignCandidateUser).headline("Private Candidate").publicVisibility(false).build();

            when(userProfileRepository.findAll()).thenReturn(List.of(p1, p2));
            when(userProfilePrivacyRepository.findByUserIdIn(anyCollection())).thenReturn(List.of(
                    UserProfilePrivacy.builder().user(candidateUser).visibilityMode(ProfileVisibilityMode.PUBLIC).recruiterSignal(true).build(),
                    UserProfilePrivacy.builder().user(foreignCandidateUser).visibilityMode(ProfileVisibilityMode.PRIVATE).recruiterSignal(false).build()
            ));

            ResponseEntity<ApiResponse<RecruiterDiscoveryAnalyticsDto>> response =
                    profileAnalyticsController.getRecruiterDiscoveryAnalytics(10L, 10L, null, null, null, recruiterPrincipal);

            assertEquals(1L, response.getBody().getData().getTotalDiscoverableCandidates(),
                    "Private profile must be excluded from discovery analytics count");
        }

        @Test
        @DisplayName("7. Unauthorized company role is rejected when accessing recruiter discovery analytics")
        void testRecruiterDiscoveryAnalytics_UnauthorizedRole_Rejected() {
            doThrow(new AccessDeniedException("Access denied: Recruiter role required"))
                    .when(companySecurityEvaluator).enforceCompanyRole(eq(10L), any(), any(), any(), any());

            assertThrows(AccessDeniedException.class, () ->
                    profileAnalyticsController.getRecruiterDiscoveryAnalytics(10L, 10L, null, null, null, candidatePrincipal));
        }
    }

    @Nested
    @DisplayName("Company Profile Health Analytics Tests")
    class CompanyHealthTests {

        @Test
        @DisplayName("8. Company Owner retrieves complete organization profile health and checklists")
        void testCompanyProfileHealth_CompanyOwner_Success() {
            CompanyMember member = CompanyMember.builder()
                    .id(1L)
                    .company(testCompany)
                    .user(companyOwnerUser)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .title("Chief Technology Officer")
                    .department("Executive")
                    .build();

            when(companyMemberRepository.findByCompanyId(10L)).thenReturn(List.of(member));
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "ACTIVE")).thenReturn(3L);

            ResponseEntity<ApiResponse<CompanyProfileHealthDto>> response =
                    profileAnalyticsController.getCompanyProfileHealth(10L, companyOwnerPrincipal);

            assertNotNull(response);
            assertEquals(200, response.getStatusCode().value());
            CompanyProfileHealthDto dto = response.getBody().getData();
            assertNotNull(dto);
            assertEquals(10L, dto.getCompanyId());
            assertEquals("Acme Corporation", dto.getCompanyName());
            assertEquals(100, dto.getTeamWorkProfileCompletionRate());
            assertEquals(100, dto.getBrandingCompletenessPercentage());
            assertEquals("VERIFIED", dto.getVerificationStatus());
            assertTrue(dto.isPublicCareersPageReady());
            assertTrue(dto.getOverallHealthScore() >= 85);
            assertEquals("EXCELLENT", dto.getHealthStatus());
        }

        @Test
        @DisplayName("9. Non-member user is forbidden from inspecting company profile health")
        void testCompanyProfileHealth_NonMember_Forbidden() {
            doThrow(new AccessDeniedException("Access denied: You are not an authorized member of company ID 10"))
                    .when(companySecurityEvaluator).enforceCompanyRole(eq(10L), any(), any());

            assertThrows(AccessDeniedException.class, () ->
                    profileAnalyticsController.getCompanyProfileHealth(10L, candidatePrincipal));
        }
    }

    @Nested
    @DisplayName("Platform Administrative Profile Health Analytics Tests")
    class AdminProfileHealthTests {

        @Test
        @DisplayName("10. Platform Admin retrieves system-wide aggregate profile health distributions")
        void testAdminProfileHealthAnalytics_Admin_Success() {
            UserProfile p1 = UserProfile.builder().id(1L).user(candidateUser).firstName("John").lastName("Doe").build();
            UserProfile p2 = UserProfile.builder().id(2L).user(foreignCandidateUser).firstName("Jane").lastName("Smith").build();

            when(userProfileRepository.findAll()).thenReturn(List.of(p1, p2));
            when(profileCompletionService.calculateProfileCompletion(101L))
                    .thenReturn(ProfileCompletionResponse.builder().totalPercentage(90).build());
            when(profileCompletionService.calculateProfileCompletion(102L))
                    .thenReturn(ProfileCompletionResponse.builder().totalPercentage(70).build());

            when(userDocumentRepository.count()).thenReturn(2L);
            when(userSkillRepository.count()).thenReturn(10L);
            when(companyRepository.countByDeletedFalse()).thenReturn(5L);
            when(companyRepository.countByVerificationAndDeletedFalse("VERIFIED")).thenReturn(3L);

            ResponseEntity<ApiResponse<AdminProfileHealthAnalyticsDto>> response =
                    profileAnalyticsController.getAdminProfileHealth(adminPrincipal);

            assertNotNull(response);
            assertEquals(200, response.getStatusCode().value());
            AdminProfileHealthAnalyticsDto dto = response.getBody().getData();
            assertNotNull(dto);
            assertEquals(2L, dto.getTotalProfiles());
            assertEquals(1L, dto.getCompleteProfilesCount());
            assertEquals(1L, dto.getIncompleteProfilesCount());
            assertEquals(80.0, dto.getAverageCompletionPercentage());
            assertEquals(100.0, dto.getResumeAttachmentRate());
            assertEquals(5.0, dto.getAverageSkillsPerProfile());
            assertEquals(5L, dto.getTotalCompanies());
            assertEquals(3L, dto.getVerifiedCompaniesCount());
            assertEquals("OPTIMAL", dto.getDataIntegrityStatus());
        }

        @Test
        @DisplayName("11. Non-admin role attempting platform aggregate analytics is rejected")
        void testAdminProfileHealthAnalytics_NonAdmin_Forbidden() {
            assertThrows(AccessDeniedException.class, () ->
                    profileAnalyticsController.getAdminProfileHealth(candidatePrincipal));
        }

        @Test
        @DisplayName("12. Zero profiles calculates safely without arithmetic exceptions (division by zero resilience)")
        void testEmptyDataset_SafeCalculation_NoException() {
            when(userProfileRepository.findAll()).thenReturn(Collections.emptyList());
            when(userDocumentRepository.count()).thenReturn(0L);
            when(userSkillRepository.count()).thenReturn(0L);
            when(companyRepository.countByDeletedFalse()).thenReturn(0L);
            when(companyRepository.countByVerificationAndDeletedFalse("VERIFIED")).thenReturn(0L);

            ResponseEntity<ApiResponse<AdminProfileHealthAnalyticsDto>> response =
                    profileAnalyticsController.getAdminProfileHealth(adminPrincipal);

            assertNotNull(response);
            assertEquals(200, response.getStatusCode().value());
            AdminProfileHealthAnalyticsDto dto = response.getBody().getData();
            assertNotNull(dto);
            assertEquals(0L, dto.getTotalProfiles());
            assertEquals(0.0, dto.getAverageCompletionPercentage());
            assertEquals(0.0, dto.getResumeAttachmentRate());
        }
    }
}
