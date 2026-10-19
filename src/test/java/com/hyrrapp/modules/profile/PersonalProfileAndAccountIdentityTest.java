package com.hyrrapp.modules.profile;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.user.controller.ProfileController;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.dto.profile.ProfileRequests;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserStatus;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 05: Core Personal Profile and Account Identity Management Tests")
public class PersonalProfileAndAccountIdentityTest {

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
    @Mock private NotificationService notificationService;
    @Mock private ProfileIdentityService profileIdentityService;

    private ProfileServiceImpl profileService;
    private ProfileController profileController;

    @BeforeEach
    void setUp() {
        profileService = new ProfileServiceImpl(
                userRepository, userProfileRepository, educationRepository,
                experienceRepository, certificationRepository, projectRepository,
                skillRepository, globalSkillRepository, volunteerRepository,
                honorRepository, publicationRepository, patentRepository,
                testScoreRepository, courseRepository, organizationRepository,
                causeRepository, careerBreakRepository,
                org.mockito.Mockito.mock(com.hyrrapp.modules.user.repository.UserDocumentRepository.class),
                org.mockito.Mockito.mock(com.hyrrapp.modules.user.repository.UserJobPreferenceRepository.class),
                org.mockito.Mockito.mock(com.hyrrapp.modules.user.repository.UserCareerGoalRepository.class),
                org.mockito.Mockito.mock(com.hyrrapp.modules.user.service.ProfileDocumentStorageService.class),
                notificationService,
                profileIdentityService
        );

        profileController = new ProfileController(profileService);
    }

    // =========================================================================
    // 1. CANONICAL PROFILE RETRIEVAL & INITIALIZATION TESTS
    // =========================================================================

    @Test
    @DisplayName("1.1 Retrieving existing profile returns full candidate response")
    void retrieveExistingProfile() {
        String email = "candidate@example.com";
        User user = User.builder()
                .id(101L)
                .email(email)
                .firstName("Elena")
                .lastName("Rostova")
                .name("Elena Rostova")
                .role(Role.USER)
                .build();

        UserProfile profile = UserProfile.builder()
                .id(201L)
                .user(user)
                .firstName("Elena")
                .lastName("Rostova")
                .headline("Staff Reliability Engineer")
                .city("Bengaluru")
                .state("Karnataka")
                .country("India")
                .currentStatus(UserStatus.LOOKING_FOR_JOB)
                .publicVisibility(true)
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(profile));

        FullProfileResponse response = profileService.getFullProfile(email);

        assertNotNull(response);
        assertEquals(101L, response.getUserId());
        assertEquals("Elena", response.getFirstName());
        assertEquals("Rostova", response.getLastName());
        assertEquals("Elena Rostova", response.getFullName());
        assertEquals("Staff Reliability Engineer", response.getHeadline());
        assertEquals("Bengaluru", response.getCity());
        assertTrue(response.getPublicVisibility());
    }

    @Test
    @DisplayName("1.2 Missing profile is automatically and safely initialized with canonical defaults")
    void missingProfileInitializesCanonicalDefaults() {
        String email = "newuser@example.com";
        User user = User.builder()
                .id(102L)
                .email(email)
                .firstName("Devin")
                .lastName("Vance")
                .name("Devin Vance")
                .role(Role.USER)
                .build();

        UserProfile savedProfile = UserProfile.builder()
                .id(202L)
                .user(user)
                .firstName("Devin")
                .lastName("Vance")
                .country("India")
                .state("Karnataka")
                .city("Bengaluru")
                .currentStatus(UserStatus.LOOKING_FOR_JOB)
                .headline("")
                .publicVisibility(true)
                .shareUpdates(true)
                .recruiterSignal(true)
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        // First lookup returns empty, triggering createDefaultProfile
        when(userProfileRepository.findByUserId(102L)).thenReturn(Optional.empty());
        when(userProfileRepository.save(any(UserProfile.class))).thenReturn(savedProfile);

        FullProfileResponse response = profileService.getFullProfile(email);

        assertNotNull(response);
        assertEquals(102L, response.getUserId());
        assertEquals("Devin", response.getFirstName());
        assertEquals("Vance", response.getLastName());
        assertEquals("India", response.getCountry());
        assertEquals("Bengaluru", response.getCity());
        verify(userProfileRepository, times(1)).save(any(UserProfile.class));
    }

    @Test
    @DisplayName("1.3 Concurrency race condition handling: DataIntegrityViolationException falls back to existing record")
    void concurrentProfileCreationFallback() {
        String email = "race@example.com";
        User user = User.builder()
                .id(103L)
                .email(email)
                .firstName("Alex")
                .lastName("Chen")
                .build();

        UserProfile existingProfile = UserProfile.builder()
                .id(203L)
                .user(user)
                .firstName("Alex")
                .lastName("Chen")
                .country("India")
                .state("Karnataka")
                .city("Bengaluru")
                .currentStatus(UserStatus.LOOKING_FOR_JOB)
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        // First lookup empty, save throws duplicate constraint exception, second lookup returns existing profile
        when(userProfileRepository.findByUserId(103L))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(existingProfile));
        when(userProfileRepository.save(any(UserProfile.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint idx_user_profiles_user_id"));

        FullProfileResponse response = profileService.getFullProfile(email);

        assertNotNull(response);
        assertEquals(103L, response.getUserId());
        assertEquals("Alex", response.getFirstName());
    }

    // =========================================================================
    // 2. BI-DIRECTIONAL IDENTITY SYNCHRONIZATION TESTS
    // =========================================================================

    @Test
    @DisplayName("2.1 updateHeaderIntro synchronizes UserProfile and User identity fields (firstName, lastName, name, title, city)")
    void updateHeaderIntroSynchronizesUserAndProfile() {
        String email = "sync@example.com";
        User user = User.builder()
                .id(104L)
                .email(email)
                .firstName("OldFirst")
                .lastName("OldLast")
                .name("OldFirst OldLast")
                .build();

        UserProfile profile = UserProfile.builder()
                .id(204L)
                .user(user)
                .firstName("OldFirst")
                .lastName("OldLast")
                .headline("Old Headline")
                .city("Old City")
                .country("India")
                .state("Karnataka")
                .currentStatus(UserStatus.LOOKING_FOR_JOB)
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(104L)).thenReturn(Optional.of(profile));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProfileRequests.HeaderIntroRequest request = ProfileRequests.HeaderIntroRequest.builder()
                .firstName("Samantha")
                .lastName("Ray")
                .headline("Director of Platform Engineering")
                .city("Hyderabad")
                .state("Telangana")
                .country("India")
                .build();

        FullProfileResponse response = profileService.updateHeaderIntro(email, request);

        // Verify UserProfile was updated
        assertEquals("Samantha", profile.getFirstName());
        assertEquals("Ray", profile.getLastName());
        assertEquals("Director of Platform Engineering", profile.getHeadline());
        assertEquals("Hyderabad", profile.getCity());

        // Verify User was synchronized
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();
        assertEquals("Samantha", savedUser.getFirstName());
        assertEquals("Ray", savedUser.getLastName());
        assertEquals("Samantha Ray", savedUser.getName());
        assertEquals("Director of Platform Engineering", savedUser.getTitle());
        assertEquals("Hyderabad", savedUser.getWorkLocation());
    }

    @Test
    @DisplayName("2.2 updateAbout synchronizes UserProfile.aboutSummary and User.bio")
    void updateAboutSynchronizesBio() {
        String email = "bio@example.com";
        User user = User.builder().id(105L).email(email).build();
        UserProfile profile = UserProfile.builder().id(205L).user(user).country("India").state("Karnataka").city("Bengaluru").currentStatus(UserStatus.LOOKING_FOR_JOB).build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(105L)).thenReturn(Optional.of(profile));

        ProfileRequests.AboutRequest request = ProfileRequests.AboutRequest.builder()
                .aboutSummary("Seasoned cloud architect specializing in high-throughput streaming systems.")
                .build();

        profileService.updateAbout(email, request);

        assertEquals("Seasoned cloud architect specializing in high-throughput streaming systems.", profile.getAboutSummary());
        assertEquals("Seasoned cloud architect specializing in high-throughput streaming systems.", user.getBio());
        verify(userRepository).save(user);
        verify(userProfileRepository).save(profile);
    }

    @Test
    @DisplayName("2.3 updateContactInfo synchronizes UserProfile.phone and User.phone")
    void updateContactInfoSynchronizesPhone() {
        String email = "phone@example.com";
        User user = User.builder().id(106L).email(email).build();
        UserProfile profile = UserProfile.builder().id(206L).user(user).country("India").state("Karnataka").city("Bengaluru").currentStatus(UserStatus.LOOKING_FOR_JOB).build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(106L)).thenReturn(Optional.of(profile));

        ProfileRequests.ContactInfoRequest request = ProfileRequests.ContactInfoRequest.builder()
                .phone("+91-9876543210")
                .phoneType("Mobile")
                .websiteUrl("https://samantharaye.dev")
                .websiteType("Personal")
                .birthdayMonth("August")
                .birthdayDay("15")
                .instantMessaging("samantha_im")
                .build();

        profileService.updateContactInfo(email, request);

        assertEquals("+91-9876543210", profile.getPhone());
        assertEquals("+91-9876543210", user.getPhone());
        assertEquals("Mobile", profile.getPhoneType());
        assertEquals("https://samantharaye.dev", profile.getWebsiteUrl());
        verify(userRepository).save(user);
        verify(userProfileRepository).save(profile);
    }

    // =========================================================================
    // 3. OWNERSHIP & IDOR PROTECTION VIA CONTROLLER
    // =========================================================================

    @Test
    @DisplayName("3.1 ProfileController resolves identity strictly via authenticated UserPrincipal")
    void controllerResolvesAuthenticatedPrincipal() {
        UserPrincipal principal = UserPrincipal.builder()
                .id(107L)
                .email("auth.caller@example.com")
                .password("secret")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        User user = User.builder().id(107L).email("auth.caller@example.com").firstName("Auth").lastName("User").build();
        UserProfile profile = UserProfile.builder().id(207L).user(user).firstName("Auth").lastName("User").country("India").state("Karnataka").city("Bengaluru").currentStatus(UserStatus.LOOKING_FOR_JOB).build();

        when(userRepository.findByEmail("auth.caller@example.com")).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(107L)).thenReturn(Optional.of(profile));

        ResponseEntity<?> response = profileController.getFullProfile(principal);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        verify(userRepository).findByEmail("auth.caller@example.com");
    }

    @Test
    @DisplayName("3.2 Protected account fields (id, password, role) cannot be modified via profile update payloads")
    void protectedFieldsImmunity() {
        // Assert that ProfileRequests DTOs do not declare dangerous fields
        List<String> dangerousFields = List.of("id", "userId", "password", "role", "active", "deleted");
        for (String field : dangerousFields) {
            org.junit.jupiter.api.Assertions.assertFalse(
                Arrays.stream(ProfileRequests.HeaderIntroRequest.class.getDeclaredFields()).anyMatch(f -> f.getName().equals(field)),
                "HeaderIntroRequest must not declare field " + field);
            org.junit.jupiter.api.Assertions.assertFalse(
                Arrays.stream(ProfileRequests.AboutRequest.class.getDeclaredFields()).anyMatch(f -> f.getName().equals(field)),
                "AboutRequest must not declare field " + field);
            org.junit.jupiter.api.Assertions.assertFalse(
                Arrays.stream(ProfileRequests.ContactInfoRequest.class.getDeclaredFields()).anyMatch(f -> f.getName().equals(field)),
                "ContactInfoRequest must not declare field " + field);
            org.junit.jupiter.api.Assertions.assertFalse(
                Arrays.stream(ProfileRequests.PreferencesRequest.class.getDeclaredFields()).anyMatch(f -> f.getName().equals(field)),
                "PreferencesRequest must not declare field " + field);
        }
    }
}
