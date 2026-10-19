package com.hyrrapp.modules.profile;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.user.controller.ProfileController;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.dto.profile.ProfileRequests;
import com.hyrrapp.modules.user.entity.UserCareerGoal;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 09: Candidate Career Preferences, Job Preferences, and Recruiter Availability Tests")
public class CandidateCareerAndJobPreferencesTest {

    @Mock private UserRepository userRepository;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private UserEducationRepository educationRepository;
    @Mock private UserExperienceRepository experienceRepository;
    @Mock private UserCertificationRepository certificationRepository;
    @Mock private UserProjectRepository projectRepository;
    @Mock private UserSkillRepository skillRepository;
    @Mock private SkillRepository globalSkillRepository;
    @Mock private UserVolunteerRepository volunteerRepository;
    @Mock private UserHonorRepository honorRepository;
    @Mock private UserPublicationRepository publicationRepository;
    @Mock private UserPatentRepository patentRepository;
    @Mock private UserTestScoreRepository testScoreRepository;
    @Mock private UserCourseRepository courseRepository;
    @Mock private UserOrganizationRepository organizationRepository;
    @Mock private UserCauseRepository causeRepository;
    @Mock private UserCareerBreakRepository careerBreakRepository;
    @Mock private UserDocumentRepository userDocumentRepository;
    @Mock private UserJobPreferenceRepository jobPreferenceRepository;
    @Mock private UserCareerGoalRepository careerGoalRepository;
    @Mock private ProfileDocumentStorageService documentStorageService;
    @Mock private NotificationService notificationService;
    @Mock private ProfileIdentityService profileIdentityService;

    private ProfileServiceImpl profileService;
    private ProfileController profileController;

    private User candidateUser;
    private User otherUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal otherPrincipal;
    private UserPrincipal adminPrincipal;
    private UserProfile candidateProfile;
    private UserJobPreference defaultJobPref;

    @BeforeEach
    void setUp() {
        profileService = new ProfileServiceImpl(
                userRepository,
                userProfileRepository,
                educationRepository,
                experienceRepository,
                certificationRepository,
                projectRepository,
                skillRepository,
                globalSkillRepository,
                volunteerRepository,
                honorRepository,
                publicationRepository,
                patentRepository,
                testScoreRepository,
                courseRepository,
                organizationRepository,
                causeRepository,
                careerBreakRepository,
                userDocumentRepository,
                jobPreferenceRepository,
                careerGoalRepository,
                documentStorageService,
                notificationService,
                profileIdentityService
        );

        profileController = new ProfileController(profileService);

        candidateUser = User.builder()
                .id(201L)
                .email("candidate@hirrapp.com")
                .name("Alex Mercer")
                .firstName("Alex")
                .lastName("Mercer")
                .role(Role.USER)
                .build();

        otherUser = User.builder()
                .id(202L)
                .email("other@hirrapp.com")
                .name("Jordan Lee")
                .firstName("Jordan")
                .lastName("Lee")
                .role(Role.USER)
                .build();

        candidatePrincipal = UserPrincipal.builder()
                .id(201L)
                .email("candidate@hirrapp.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        otherPrincipal = UserPrincipal.builder()
                .id(202L)
                .email("other@hirrapp.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("admin@hirrapp.com")
                .role(Role.ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        candidateProfile = UserProfile.builder()
                .id(301L)
                .user(candidateUser)
                .firstName("Alex")
                .lastName("Mercer")
                .headline("Senior Cloud Architect")
                .publicVisibility(true)
                .shareUpdates(true)
                .recruiterSignal(true)
                .build();

        defaultJobPref = UserJobPreference.builder()
                .id(401L)
                .user(candidateUser)
                .jobCategory("Software Engineering")
                .desiredJobTitles(new HashSet<>(Set.of("Principal Architect", "Engineering Director")))
                .workModes(new HashSet<>(Set.of("REMOTE", "HYBRID")))
                .preferredLocations(new HashSet<>(Set.of("Bengaluru", "San Francisco", "Remote")))
                .employmentTypes(new HashSet<>(Set.of("FULL_TIME", "CONTRACT")))
                .careerObjective("Lead planetary-scale cloud and AI infrastructure platforms.")
                .targetIndustry("Cloud Infrastructure & Enterprise AI")
                .preferredSeniority("LEAD_EXECUTIVE")
                .willingToRelocate(true)
                .workAuthorization("Authorized to work in US and India")
                .salaryMin(new BigDecimal("120000.00"))
                .salaryMax(new BigDecimal("180000.00"))
                .salaryCurrency("USD")
                .compensationPeriod("ANNUAL")
                .expectedSalary("$150,000 / yr")
                .preferNotToSpecifySalary(false)
                .noticePeriod("30 Days (Negotiable)")
                .startDate("Immediately")
                .visibility("OPEN_TO_WORK")
                .recruiterAvailability("OPEN")
                .preferredContactMethod("EMAIL")
                .availableTimeWindow("09:00 - 18:00 IST")
                .timeZone("Asia/Kolkata")
                .contactPhone("+91-9876543210")
                .availabilityNotes("Available for video discussions on weekdays.")
                .build();
    }

    @Nested
    @DisplayName("1. Career Goals and Target Roles Management")
    class CareerGoalsAndTargetRolesTests {

        @Test
        @DisplayName("Should successfully retrieve existing career goals for authenticated candidate")
        void shouldRetrieveCareerGoals() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(careerGoalRepository.findByUserId(201L)).thenReturn(List.of(
                    UserCareerGoal.builder().id(1L).user(candidateUser).goal("Cloud Native Systems Architect").build(),
                    UserCareerGoal.builder().id(2L).user(candidateUser).goal("Scale Distributed Storage Systems").build()
            ));

            List<String> goals = profileService.getCareerGoals("candidate@hirrapp.com");

            assertThat(goals).hasSize(2)
                    .containsExactly("Cloud Native Systems Architect", "Scale Distributed Storage Systems");
            verify(careerGoalRepository).findByUserId(201L);
        }

        @Test
        @DisplayName("Should update career goals with distinct, trimmed values and replace previous goals")
        void shouldUpdateCareerGoals() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));

            List<String> newGoals = List.of("  Principal Platform Architect  ", "AI Infrastructure Lead", "Principal Platform Architect");
            List<String> result = profileService.updateCareerGoals("candidate@hirrapp.com", newGoals);

            verify(careerGoalRepository).deleteByUserId(201L);
            @SuppressWarnings("unchecked")
            ArgumentCaptor<List<UserCareerGoal>> captor = ArgumentCaptor.forClass(List.class);
            verify(careerGoalRepository).saveAll(captor.capture());

            List<UserCareerGoal> savedEntities = captor.getValue();
            assertThat(savedEntities).hasSize(2);
            assertThat(savedEntities.stream().map(UserCareerGoal::getGoal).toList())
                    .containsExactly("Principal Platform Architect", "AI Infrastructure Lead");
            assertThat(result).hasSize(2);
        }

        @Test
        @DisplayName("Should update career preferences including career objective and target titles")
        void shouldUpdateCareerPreferences() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(jobPreferenceRepository.save(any(UserJobPreference.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ProfileRequests.CareerPreferencesRequest request = ProfileRequests.CareerPreferencesRequest.builder()
                    .careerObjective("Drive large language model serving platform.")
                    .jobCategory("AI Platform Engineering")
                    .targetJobTitles(Set.of("Staff ML Engineer", "Principal AI Architect"))
                    .targetIndustry("Artificial Intelligence")
                    .preferredSeniority("STAFF_PRINCIPAL")
                    .build();

            FullProfileResponse.JobPreferenceDTO updated = profileService.updateCareerPreferences("candidate@hirrapp.com", request);

            assertThat(updated.getCareerObjective()).isEqualTo("Drive large language model serving platform.");
            assertThat(updated.getJobCategory()).isEqualTo("AI Platform Engineering");
            assertThat(updated.getDesiredJobTitles()).containsExactlyInAnyOrder("Staff ML Engineer", "Principal AI Architect");
            assertThat(updated.getTargetIndustry()).isEqualTo("Artificial Intelligence");
            assertThat(updated.getPreferredSeniority()).isEqualTo("STAFF_PRINCIPAL");
        }
    }

    @Nested
    @DisplayName("2. Job Preferences & Characteristics Management")
    class JobCharacteristicsTests {

        @Test
        @DisplayName("Should update job characteristics: employment types, work modes, locations, relocation, and authorization")
        void shouldUpdateJobCharacteristics() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(jobPreferenceRepository.save(any(UserJobPreference.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ProfileRequests.JobCharacteristicsRequest request = ProfileRequests.JobCharacteristicsRequest.builder()
                    .employmentTypes(Set.of("FULL_TIME", "INTERNSHIP"))
                    .workModes(Set.of("REMOTE", "ONSITE"))
                    .preferredLocations(Set.of("Singapore", "London", "Tokyo"))
                    .willingToRelocate(true)
                    .workAuthorization("Global Talent Visa (UK)")
                    .build();

            FullProfileResponse.JobPreferenceDTO result = profileService.updateJobCharacteristics("candidate@hirrapp.com", request);

            assertThat(result.getEmploymentTypes()).containsExactlyInAnyOrder("FULL_TIME", "INTERNSHIP");
            assertThat(result.getWorkModes()).containsExactlyInAnyOrder("REMOTE", "ONSITE");
            assertThat(result.getPreferredLocations()).containsExactlyInAnyOrder("Singapore", "London", "Tokyo");
            assertThat(result.getWillingToRelocate()).isTrue();
            assertThat(result.getWorkAuthorization()).isEqualTo("Global Talent Visa (UK)");
        }
    }

    @Nested
    @DisplayName("3. Compensation Expectations & Range Validation")
    class CompensationValidationTests {

        @Test
        @DisplayName("Should reject negative minimum compensation")
        void shouldRejectNegativeMinimumCompensation() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));

            ProfileRequests.CompensationPreferencesRequest request = ProfileRequests.CompensationPreferencesRequest.builder()
                    .salaryMin(new BigDecimal("-1000"))
                    .salaryMax(new BigDecimal("50000"))
                    .build();

            BadRequestException ex = assertThrows(BadRequestException.class, () ->
                    profileService.updateCompensationPreferences("candidate@hirrapp.com", request));
            assertThat(ex.getMessage()).contains("Minimum compensation must not be negative");
        }

        @Test
        @DisplayName("Should reject negative maximum compensation")
        void shouldRejectNegativeMaximumCompensation() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));

            ProfileRequests.CompensationPreferencesRequest request = ProfileRequests.CompensationPreferencesRequest.builder()
                    .salaryMin(new BigDecimal("10000"))
                    .salaryMax(new BigDecimal("-500"))
                    .build();

            BadRequestException ex = assertThrows(BadRequestException.class, () ->
                    profileService.updateCompensationPreferences("candidate@hirrapp.com", request));
            assertThat(ex.getMessage()).contains("Maximum compensation must not be negative");
        }

        @Test
        @DisplayName("Should reject minimum compensation exceeding maximum compensation")
        void shouldRejectMinGreaterThanMax() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));

            ProfileRequests.CompensationPreferencesRequest request = ProfileRequests.CompensationPreferencesRequest.builder()
                    .salaryMin(new BigDecimal("150000.00"))
                    .salaryMax(new BigDecimal("120000.00"))
                    .build();

            BadRequestException ex = assertThrows(BadRequestException.class, () ->
                    profileService.updateCompensationPreferences("candidate@hirrapp.com", request));
            assertThat(ex.getMessage()).contains("Minimum compensation cannot exceed maximum compensation");
        }

        @Test
        @DisplayName("Should successfully update valid compensation ranges and currencies")
        void shouldUpdateValidCompensation() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(jobPreferenceRepository.save(any(UserJobPreference.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ProfileRequests.CompensationPreferencesRequest request = ProfileRequests.CompensationPreferencesRequest.builder()
                    .salaryMin(new BigDecimal("80000.00"))
                    .salaryMax(new BigDecimal("110000.00"))
                    .salaryCurrency("EUR")
                    .compensationPeriod("ANNUAL")
                    .expectedSalary("€95,000 / yr")
                    .preferNotToSpecifySalary(false)
                    .build();

            FullProfileResponse.JobPreferenceDTO result = profileService.updateCompensationPreferences("candidate@hirrapp.com", request);

            assertThat(result.getSalaryMin()).isEqualByComparingTo("80000.00");
            assertThat(result.getSalaryMax()).isEqualByComparingTo("110000.00");
            assertThat(result.getSalaryCurrency()).isEqualTo("EUR");
            assertThat(result.getCompensationPeriod()).isEqualTo("ANNUAL");
            assertThat(result.getExpectedSalary()).isEqualTo("€95,000 / yr");
            assertThat(result.getPreferNotToSpecifySalary()).isFalse();
        }
    }

    @Nested
    @DisplayName("4. Job-Search Status, Availability, and Time Zone Validation")
    class JobSearchAndAvailabilityTests {

        @Test
        @DisplayName("Should successfully update job search status and notice period")
        void shouldUpdateJobSearchStatusAndNotice() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(jobPreferenceRepository.save(any(UserJobPreference.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ProfileRequests.AvailabilityPreferencesRequest request = ProfileRequests.AvailabilityPreferencesRequest.builder()
                    .jobSearchStatus("ACTIVELY_LOOKING")
                    .noticePeriod("15 Days")
                    .startDate("2026-11-01")
                    .recruiterAvailability("OPEN")
                    .availabilityNotes("Serving notice period, available for immediate joining if buyout offered.")
                    .build();

            FullProfileResponse.JobPreferenceDTO result = profileService.updateAvailabilityPreferences("candidate@hirrapp.com", request);

            assertThat(result.getJobSearchStatus()).isEqualTo("ACTIVELY_LOOKING");
            assertThat(result.getNoticePeriod()).isEqualTo("15 Days");
            assertThat(result.getStartDate()).isEqualTo("2026-11-01");
            assertThat(result.getRecruiterAvailability()).isEqualTo("OPEN");
            assertThat(result.getAvailabilityNotes()).contains("Serving notice period");
        }

        @Test
        @DisplayName("Should reject invalid IANA time zone identifier")
        void shouldRejectInvalidTimeZone() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));

            ProfileRequests.RecruiterContactPreferencesRequest request = ProfileRequests.RecruiterContactPreferencesRequest.builder()
                    .timeZone("Mars/Olympus_Mons")
                    .build();

            BadRequestException ex = assertThrows(BadRequestException.class, () ->
                    profileService.updateRecruiterContactPreferences("candidate@hirrapp.com", request));
            assertThat(ex.getMessage()).contains("Invalid time zone identifier");
        }

        @Test
        @DisplayName("Should accept valid IANA time zone identifier and update recruiter contact preferences")
        void shouldAcceptValidTimeZoneAndRecruiterPreferences() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(jobPreferenceRepository.save(any(UserJobPreference.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ProfileRequests.RecruiterContactPreferencesRequest request = ProfileRequests.RecruiterContactPreferencesRequest.builder()
                    .recruiterSignal(true)
                    .recruiterAvailability("OPEN")
                    .preferredContactMethod("PHONE")
                    .availableTimeWindow("14:00 - 17:00 UTC")
                    .timeZone("Europe/London")
                    .contactPhone("+44-7700-900077")
                    .build();

            FullProfileResponse.JobPreferenceDTO result = profileService.updateRecruiterContactPreferences("candidate@hirrapp.com", request);

            assertThat(result.getRecruiterAvailability()).isEqualTo("OPEN");
            assertThat(result.getPreferredContactMethod()).isEqualTo("PHONE");
            assertThat(result.getAvailableTimeWindow()).isEqualTo("14:00 - 17:00 UTC");
            assertThat(result.getTimeZone()).isEqualTo("Europe/London");
            assertThat(result.getContactPhone()).isEqualTo("+44-7700-900077");
        }
    }

    @Nested
    @DisplayName("5. Privacy, Redaction, and Recruiter Access Safeguards")
    class PrivacyAndAuthorizationTests {

        @Test
        @DisplayName("Profile owner should see full unredacted compensation and sensitive availability notes")
        void ownerShouldSeeFullPreferences() {
            when(userRepository.findById(201L)).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(careerGoalRepository.findByUserId(201L)).thenReturn(Collections.emptyList());
            when(profileIdentityService.isProfileEligible(any(), anyLong())).thenReturn(true);
            when(profileIdentityService.resolveViewerStatus(any(), any(), anyLong())).thenReturn(
                    com.hyrrapp.modules.follow.dto.FollowStatusResponse.builder().isFollowing(false).followerCount(50L).followingCount(20L).build()
            );

            FullProfileResponse response = profileService.getFullProfileByUserId(201L, candidatePrincipal);

            assertThat(response.getJobPreferences()).isNotNull();
            assertThat(response.getJobPreferences().getSalaryMin()).isEqualByComparingTo("120000.00");
            assertThat(response.getJobPreferences().getSalaryMax()).isEqualByComparingTo("180000.00");
            assertThat(response.getJobPreferences().getExpectedSalary()).isEqualTo("$150,000 / yr");
            assertThat(response.getJobPreferences().getNoticePeriod()).isEqualTo("30 Days (Negotiable)");
            assertThat(response.getJobPreferences().getContactPhone()).isEqualTo("+91-9876543210");
            assertThat(response.getJobPreferences().getAvailabilityNotes()).isEqualTo("Available for video discussions on weekdays.");
        }

        @Test
        @DisplayName("Public/unprivileged viewer should have compensation, notice period, contact phone, and notes redacted")
        void publicViewerShouldHaveSensitivePreferencesRedacted() {
            when(userRepository.findById(201L)).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(careerGoalRepository.findByUserId(201L)).thenReturn(Collections.emptyList());
            when(profileIdentityService.isProfileEligible(any(), anyLong())).thenReturn(true);
            when(profileIdentityService.resolveViewerStatus(any(), any(), anyLong())).thenReturn(
                    com.hyrrapp.modules.follow.dto.FollowStatusResponse.builder().isFollowing(false).followerCount(50L).followingCount(20L).build()
            );

            FullProfileResponse response = profileService.getFullProfileByUserId(201L, otherPrincipal);

            assertThat(response.getJobPreferences()).isNotNull();
            // Sensitive fields redacted
            assertThat(response.getJobPreferences().getSalaryMin()).isNull();
            assertThat(response.getJobPreferences().getSalaryMax()).isNull();
            assertThat(response.getJobPreferences().getExpectedSalary()).isNull();
            assertThat(response.getJobPreferences().getNoticePeriod()).isNull();
            assertThat(response.getJobPreferences().getContactPhone()).isNull();
            assertThat(response.getJobPreferences().getAvailabilityNotes()).isNull();

            // Non-sensitive preferences remain visible
            assertThat(response.getJobPreferences().getJobCategory()).isEqualTo("Software Engineering");
            assertThat(response.getJobPreferences().getDesiredJobTitles()).contains("Principal Architect");
            assertThat(response.getJobPreferences().getWorkModes()).contains("REMOTE");
            assertThat(response.getJobPreferences().getPreferredLocations()).contains("Bengaluru");
        }

        @Test
        @DisplayName("Private profile should redact job preferences entirely and clear career goals for non-owner")
        void privateProfileShouldHidePreferencesEntirely() {
            UserProfile privateProfile = UserProfile.builder()
                    .id(301L)
                    .user(candidateUser)
                    .firstName("Alex")
                    .lastName("Mercer")
                    .publicVisibility(false) // Private profile
                    .build();

            when(userRepository.findById(201L)).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(privateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(careerGoalRepository.findByUserId(201L)).thenReturn(List.of(
                    UserCareerGoal.builder().id(1L).user(candidateUser).goal("Secret Goal").build()
            ));
            when(profileIdentityService.isProfileEligible(any(), anyLong())).thenReturn(true);
            when(profileIdentityService.resolveViewerStatus(any(), any(), anyLong())).thenReturn(
                    com.hyrrapp.modules.follow.dto.FollowStatusResponse.builder().isFollowing(false).followerCount(50L).followingCount(20L).build()
            );

            FullProfileResponse response = profileService.getFullProfileByUserId(201L, otherPrincipal);

            assertThat(response.getJobPreferences()).isNull();
            assertThat(response.getCareerGoals()).isEmpty();
            assertThat(response.getAboutSummary()).isEqualTo("This user's profile is private.");
        }

        @Test
        @DisplayName("Admin viewer should see full unredacted preferences and sensitive fields")
        void adminShouldSeeFullPreferences() {
            when(userRepository.findById(201L)).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(careerGoalRepository.findByUserId(201L)).thenReturn(Collections.emptyList());
            when(profileIdentityService.isProfileEligible(any(), anyLong())).thenReturn(true);
            when(profileIdentityService.resolveViewerStatus(any(), any(), anyLong())).thenReturn(
                    com.hyrrapp.modules.follow.dto.FollowStatusResponse.builder().isFollowing(false).followerCount(50L).followingCount(20L).build()
            );

            FullProfileResponse response = profileService.getFullProfileByUserId(201L, adminPrincipal);

            assertThat(response.getJobPreferences()).isNotNull();
            assertThat(response.getJobPreferences().getSalaryMin()).isEqualByComparingTo("120000.00");
            assertThat(response.getJobPreferences().getExpectedSalary()).isEqualTo("$150,000 / yr");
            assertThat(response.getJobPreferences().getNoticePeriod()).isEqualTo("30 Days (Negotiable)");
            assertThat(response.getJobPreferences().getContactPhone()).isEqualTo("+91-9876543210");
        }
    }

    @Nested
    @DisplayName("6. REST Controller API Contract Verification")
    class ControllerContractTests {

        @Test
        @DisplayName("GET /api/profile/preferences should return candidate preferences")
        void shouldReturnPreferencesViaController() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(careerGoalRepository.findByUserId(201L)).thenReturn(Collections.emptyList());

            ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> res =
                    profileController.getPreferences(candidatePrincipal);

            assertThat(res.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(res.getBody()).isNotNull();
            assertThat(res.getBody().getData().getJobCategory()).isEqualTo("Software Engineering");
        }

        @Test
        @DisplayName("PUT /api/profile/preferences/jobs should update job characteristics via controller")
        void shouldUpdateJobsViaController() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(jobPreferenceRepository.save(any(UserJobPreference.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ProfileRequests.JobCharacteristicsRequest req = ProfileRequests.JobCharacteristicsRequest.builder()
                    .workModes(Set.of("REMOTE"))
                    .preferredLocations(Set.of("Hyderabad"))
                    .willingToRelocate(false)
                    .build();

            ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> res =
                    profileController.updateJobCharacteristics(candidatePrincipal, req);

            assertThat(res.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(res.getBody().getData().getWorkModes()).containsExactly("REMOTE");
            assertThat(res.getBody().getData().getPreferredLocations()).containsExactly("Hyderabad");
        }

        @Test
        @DisplayName("PUT /api/profile/preferences/compensation should update compensation expectations via controller")
        void shouldUpdateCompensationViaController() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(userProfileRepository.findByUserId(201L)).thenReturn(Optional.of(candidateProfile));
            when(jobPreferenceRepository.findByUserId(201L)).thenReturn(Optional.of(defaultJobPref));
            when(jobPreferenceRepository.save(any(UserJobPreference.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ProfileRequests.CompensationPreferencesRequest req = ProfileRequests.CompensationPreferencesRequest.builder()
                    .salaryMin(new BigDecimal("50000.00"))
                    .salaryMax(new BigDecimal("70000.00"))
                    .salaryCurrency("USD")
                    .compensationPeriod("ANNUAL")
                    .build();

            ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> res =
                    profileController.updateCompensationPreferences(candidatePrincipal, req);

            assertThat(res.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(res.getBody().getData().getSalaryMin()).isEqualByComparingTo("50000.00");
            assertThat(res.getBody().getData().getSalaryMax()).isEqualByComparingTo("70000.00");
        }

        @Test
        @DisplayName("GET and PUT /api/profile/preferences/goals should retrieve and update career goals")
        void shouldHandleGoalsViaController() {
            when(userRepository.findByEmail("candidate@hirrapp.com")).thenReturn(Optional.of(candidateUser));
            when(careerGoalRepository.findByUserId(201L)).thenReturn(List.of(
                    UserCareerGoal.builder().id(1L).user(candidateUser).goal("Become VP Engineering").build()
            ));

            ResponseEntity<ApiResponse<List<String>>> getRes = profileController.getCareerGoals(candidatePrincipal);
            assertThat(getRes.getBody().getData()).containsExactly("Become VP Engineering");

            List<String> updatedGoals = List.of("Become CTO", "Publish High-Performance Systems Book");
            ResponseEntity<ApiResponse<List<String>>> putRes = profileController.updateCareerGoals(candidatePrincipal, updatedGoals);
            assertThat(putRes.getStatusCode().is2xxSuccessful()).isTrue();
            verify(careerGoalRepository).deleteByUserId(201L);
        }
    }
}
