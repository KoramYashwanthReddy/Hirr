package com.hyrrapp.modules.profile;

import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.UpdateCompanyOwnerProfileRequest;
import com.hyrrapp.modules.company.dto.UpdateCompanyProfileRequest;
import com.hyrrapp.modules.company.dto.UpdateMemberRoleRequest;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.impl.CompanyTeamServiceImpl;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.dto.profile.ProfileRequests;
import com.hyrrapp.modules.user.entity.UserExperience;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserStatus;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 03: Profile API Contracts, Validation, and Privacy Regression Tests")
class ProfileApiContractsAndValidationTest {

    private Validator validator;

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

    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private CompanyInvitationRepository companyInvitationRepository;

    private ProfileServiceImpl profileService;
    private CompanyTeamServiceImpl companyTeamService;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();

        profileService = new ProfileServiceImpl(
                userRepository, userProfileRepository, educationRepository,
                experienceRepository, certificationRepository, projectRepository,
                skillRepository, globalSkillRepository, volunteerRepository,
                honorRepository, publicationRepository, patentRepository,
                testScoreRepository, courseRepository, organizationRepository,
                causeRepository, careerBreakRepository,
                mock(com.hyrrapp.modules.user.repository.UserDocumentRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserJobPreferenceRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserCareerGoalRepository.class),
                mock(com.hyrrapp.modules.user.service.ProfileDocumentStorageService.class),
                notificationService,
                profileIdentityService
        );

        companyTeamService = new CompanyTeamServiceImpl(
                companyMemberRepository, companyInvitationRepository,
                mock(com.hyrrapp.modules.superadmin.repository.CompanyRepository.class),
                userRepository,
                mock(com.hyrrapp.modules.application.repository.JobApplicationRepository.class),
                mock(com.hyrrapp.modules.interview.repository.InterviewRepository.class),
                mock(com.hyrrapp.modules.superadmin.repository.JobPostingRepository.class),
                mock(org.springframework.security.crypto.password.PasswordEncoder.class),
                mock(com.hyrrapp.modules.company.service.CompanyActivityLogService.class),
                mock(com.hyrrapp.modules.email.service.EmailCommunicationService.class)
        );
    }

    // =========================================================================
    // 1. DTO & SERVER-SIDE BEAN VALIDATION TESTS
    // =========================================================================

    @Test
    @DisplayName("1.1 HeaderIntroRequest validates required names and length limits")
    void headerIntroRequestValidation() {
        // Valid payload
        ProfileRequests.HeaderIntroRequest validReq = ProfileRequests.HeaderIntroRequest.builder()
                .firstName("Sarah")
                .lastName("Connor")
                .headline("Lead Security Architect")
                .city("San Francisco")
                .state("California")
                .country("United States")
                .build();
        Set<ConstraintViolation<ProfileRequests.HeaderIntroRequest>> violations = validator.validate(validReq);
        assertTrue(violations.isEmpty(), "Valid request should produce zero violations");

        // Blank first and last names
        ProfileRequests.HeaderIntroRequest invalidNames = ProfileRequests.HeaderIntroRequest.builder()
                .firstName("   ")
                .lastName("")
                .build();
        violations = validator.validate(invalidNames);
        assertThat(violations).hasSize(2);
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("firstName"));
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("lastName"));

        // Exceeding character lengths (> 50 on firstName, > 255 on headline)
        ProfileRequests.HeaderIntroRequest exceedingLengths = ProfileRequests.HeaderIntroRequest.builder()
                .firstName("A".repeat(51))
                .lastName("B".repeat(51))
                .headline("H".repeat(256))
                .build();
        violations = validator.validate(exceedingLengths);
        assertThat(violations).hasSize(3);
    }

    @Test
    @DisplayName("1.2 CustomUrlRequest validates slug requirements and pattern")
    void customUrlRequestValidation() {
        // Valid vanity slug
        ProfileRequests.CustomUrlRequest validSlug = ProfileRequests.CustomUrlRequest.builder()
                .customUrl("alex_taylor-99")
                .build();
        assertTrue(validator.validate(validSlug).isEmpty());

        // Slug too short (< 3 chars)
        ProfileRequests.CustomUrlRequest tooShort = ProfileRequests.CustomUrlRequest.builder()
                .customUrl("ab")
                .build();
        Set<ConstraintViolation<ProfileRequests.CustomUrlRequest>> violations = validator.validate(tooShort);
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("customUrl"));

        // Slug with illegal characters (spaces, special symbols)
        ProfileRequests.CustomUrlRequest illegalChars = ProfileRequests.CustomUrlRequest.builder()
                .customUrl("alex taylor@hyrr!")
                .build();
        violations = validator.validate(illegalChars);
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("customUrl"));
    }

    @Test
    @DisplayName("1.3 UpdateCompanyProfileRequest validates email format, lengths, and year bounds")
    void updateCompanyProfileRequestValidation() {
        // Valid organization update
        UpdateCompanyProfileRequest valid = UpdateCompanyProfileRequest.builder()
                .name("Nexus Innovations")
                .tagline("Next Gen Cloud Architecture")
                .email("contact@nexusinnovations.com")
                .foundedYear(2021)
                .website("https://nexusinnovations.com")
                .build();
        assertTrue(validator.validate(valid).isEmpty());

        // Invalid email format and out-of-range year
        UpdateCompanyProfileRequest invalid = UpdateCompanyProfileRequest.builder()
                .email("not-an-email")
                .foundedYear(1750) // Below 1800
                .description("D".repeat(2001)) // Exceeds 2000
                .build();
        Set<ConstraintViolation<UpdateCompanyProfileRequest>> violations = validator.validate(invalid);
        assertThat(violations).hasSize(3);
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("email"));
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("foundedYear"));
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("description"));
    }

    @Test
    @DisplayName("1.4 UpdateMemberRoleRequest enforces required company role")
    void updateMemberRoleRequestValidation() {
        UpdateMemberRoleRequest invalid = UpdateMemberRoleRequest.builder()
                .role(null)
                .build();
        Set<ConstraintViolation<UpdateMemberRoleRequest>> violations = validator.validate(invalid);
        assertThat(violations).hasSize(1);
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("role"));

        UpdateMemberRoleRequest valid = UpdateMemberRoleRequest.builder()
                .role(CompanyRole.HIRING_MANAGER)
                .department("Engineering Operations")
                .title("Staff Manager")
                .build();
        assertTrue(validator.validate(valid).isEmpty());
    }

    // =========================================================================
    // 2. PRIVACY FILTERING & PII REDACTION REGRESSION TESTS
    // =========================================================================

    @Test
    @DisplayName("2.1 Owner viewing own profile receives complete private PII and career sections")
    void ownerViewingOwnProfileReceivesFullPII() {
        Long userId = 201L;
        User targetUser = User.builder()
                .id(userId)
                .email("owner.candidate@example.com")
                .name("Jordan Lee")
                .role(Role.USER)
                .build();

        UserProfile profile = UserProfile.builder()
                .id(301L)
                .user(targetUser)
                .firstName("Jordan")
                .lastName("Lee")
                .phone("+1-555-0199")
                .phoneType("Mobile")
                .birthdayMonth("October")
                .birthdayDay("19")
                .instantMessaging("jordan_im")
                .publicVisibility(false) // Even if private, owner should see their own data
                .headline("Principal Distributed Systems Engineer")
                .build();

        UserPrincipal selfPrincipal = UserPrincipal.builder()
                .id(userId)
                .email("owner.candidate@example.com")
                .password("pass")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        when(userRepository.findById(userId)).thenReturn(Optional.of(targetUser));
        when(userProfileRepository.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(experienceRepository.findByUserIdOrderByStartYearDesc(userId)).thenReturn(List.of(
                UserExperience.builder().id(1L).title("Principal Engineer").companyName("Cloud Inc").build()
        ));
        when(profileIdentityService.resolveViewerStatus(any(), eq(com.hyrrapp.modules.follow.domain.ProfileType.USER), eq(userId)))
                .thenReturn(FollowStatusResponse.builder().isFollowing(false).followerCount(12L).followingCount(5L).build());

        FullProfileResponse response = profileService.getFullProfileByUserId(userId, selfPrincipal);

        assertNotNull(response);
        assertEquals("owner.candidate@example.com", response.getEmail(), "Owner must receive their own email");
        assertEquals("+1-555-0199", response.getPhone(), "Owner must receive their own phone");
        assertEquals("October", response.getBirthdayMonth(), "Owner must receive their own birthday");
        assertEquals("jordan_im", response.getInstantMessaging(), "Owner must receive their own IM handle");
        assertEquals(1, response.getExperiences().size(), "Owner must receive their career history");
    }

    @Test
    @DisplayName("2.2 Third-party viewing public profile receives portfolio but PII is strictly redacted")
    void thirdPartyViewingPublicProfileHasPIIRedacted() {
        Long targetUserId = 202L;
        Long viewerUserId = 999L;

        User targetUser = User.builder()
                .id(targetUserId)
                .email("public.candidate@example.com")
                .name("Morgan Hayes")
                .role(Role.USER)
                .build();

        UserProfile profile = UserProfile.builder()
                .id(302L)
                .user(targetUser)
                .firstName("Morgan")
                .lastName("Hayes")
                .phone("+1-555-8888")
                .phoneType("Work")
                .birthdayMonth("July")
                .birthdayDay("4")
                .instantMessaging("morgan_chat")
                .headline("Staff Security Engineer")
                .publicVisibility(true) // Public profile
                .build();

        UserPrincipal viewerPrincipal = UserPrincipal.builder()
                .id(viewerUserId)
                .email("third.party@example.com")
                .password("pass")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(targetUser));
        when(userProfileRepository.findByUserId(targetUserId)).thenReturn(Optional.of(profile));
        when(experienceRepository.findByUserIdOrderByStartYearDesc(targetUserId)).thenReturn(List.of(
                UserExperience.builder().id(10L).title("Security Engineer").companyName("CyberSec Corp").build()
        ));
        when(profileIdentityService.resolveViewerStatus(any(), eq(com.hyrrapp.modules.follow.domain.ProfileType.USER), eq(targetUserId)))
                .thenReturn(FollowStatusResponse.builder().isFollowing(false).followerCount(50L).followingCount(20L).build());

        FullProfileResponse response = profileService.getFullProfileByUserId(targetUserId, viewerPrincipal);

        assertNotNull(response);
        // Direct contact PII MUST be null
        assertNull(response.getEmail(), "Third party must NEVER see candidate email in public profile");
        assertNull(response.getPhone(), "Third party must NEVER see candidate phone");
        assertNull(response.getPhoneType(), "Third party must NEVER see phone type");
        assertNull(response.getBirthdayMonth(), "Third party must NEVER see birthday month");
        assertNull(response.getBirthdayDay(), "Third party must NEVER see birthday day");
        assertNull(response.getInstantMessaging(), "Third party must NEVER see IM handle");

        // Professional portfolio remains discoverable
        assertEquals("Staff Security Engineer", response.getHeadline());
        assertEquals("Morgan Hayes", response.getFullName());
        assertEquals(1, response.getExperiences().size(), "Public career history remains viewable");
    }

    @Test
    @DisplayName("2.3 Third-party viewing private profile has both PII and section lists redacted")
    void thirdPartyViewingPrivateProfileHasEverythingRedacted() {
        Long targetUserId = 203L;
        Long viewerUserId = 999L;

        User targetUser = User.builder()
                .id(targetUserId)
                .email("private.candidate@example.com")
                .name("Private User")
                .role(Role.USER)
                .build();

        UserProfile profile = UserProfile.builder()
                .id(303L)
                .user(targetUser)
                .firstName("Private")
                .lastName("User")
                .phone("+1-555-7777")
                .aboutSummary("Secret work history")
                .publicVisibility(false) // PRIVATE PROFILE
                .build();

        UserPrincipal viewerPrincipal = UserPrincipal.builder()
                .id(viewerUserId)
                .email("third.party@example.com")
                .password("pass")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(targetUser));
        when(userProfileRepository.findByUserId(targetUserId)).thenReturn(Optional.of(profile));
        when(experienceRepository.findByUserIdOrderByStartYearDesc(targetUserId)).thenReturn(List.of(
                UserExperience.builder().id(11L).title("Hidden Job").companyName("Secret Org").build()
        ));
        when(profileIdentityService.resolveViewerStatus(any(), eq(com.hyrrapp.modules.follow.domain.ProfileType.USER), eq(targetUserId)))
                .thenReturn(FollowStatusResponse.builder().isFollowing(false).followerCount(0L).followingCount(0L).build());

        FullProfileResponse response = profileService.getFullProfileByUserId(targetUserId, viewerPrincipal);

        assertNotNull(response);
        // Contact PII is redacted
        assertNull(response.getEmail());
        assertNull(response.getPhone());

        // Private profile indicator
        assertEquals("This user's profile is private.", response.getAboutSummary());
        assertTrue(response.getExperiences().isEmpty(), "Career history must be empty for private profile");
        assertTrue(response.getEducations().isEmpty(), "Education history must be empty for private profile");
        assertTrue(response.getCertifications().isEmpty(), "Certifications must be empty for private profile");
        assertTrue(response.getProjects().isEmpty(), "Projects must be empty for private profile");
        assertTrue(response.getSkills().isEmpty(), "Skills must be empty for private profile");
    }

    @Test
    @DisplayName("2.4 Platform administrator viewing any profile retains administrative access")
    void administratorViewingProfileRetainsFullAccess() {
        Long targetUserId = 204L;
        Long adminUserId = 1L;

        User targetUser = User.builder()
                .id(targetUserId)
                .email("audited.candidate@example.com")
                .name("Audited User")
                .role(Role.USER)
                .build();

        UserProfile profile = UserProfile.builder()
                .id(304L)
                .user(targetUser)
                .firstName("Audited")
                .lastName("User")
                .phone("+1-555-1234")
                .publicVisibility(false) // Private to public, but visible to admin
                .build();

        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(adminUserId)
                .email("superadmin@hyrrapp.com")
                .password("pass")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(targetUser));
        when(userProfileRepository.findByUserId(targetUserId)).thenReturn(Optional.of(profile));
        when(profileIdentityService.resolveViewerStatus(any(), eq(com.hyrrapp.modules.follow.domain.ProfileType.USER), eq(targetUserId)))
                .thenReturn(FollowStatusResponse.builder().isFollowing(false).followerCount(2L).followingCount(1L).build());

        FullProfileResponse response = profileService.getFullProfileByUserId(targetUserId, adminPrincipal);

        assertNotNull(response);
        assertEquals("audited.candidate@example.com", response.getEmail(), "Admin should retain email audit visibility");
        assertEquals("+1-555-1234", response.getPhone(), "Admin should retain phone audit visibility");
    }

    // =========================================================================
    // 3. COMPANY WORK PROFILE SCOPING & UNIQUE FIELD CONSTRAINTS
    // =========================================================================

    @Test
    @DisplayName("3.1 Updating owner profile email prevents taking another user's email")
    void updateOwnerProfilePreventsDuplicateEmailHijacking() {
        Long currentUserId = 100L;
        User currentUser = User.builder()
                .id(currentUserId)
                .email("current.owner@company.com")
                .name("Current Owner")
                .build();

        when(userRepository.findById(currentUserId)).thenReturn(Optional.of(currentUser));
        when(userRepository.existsByEmailAndIdNot("taken.email@company.com", currentUserId)).thenReturn(true);

        UpdateCompanyOwnerProfileRequest request = UpdateCompanyOwnerProfileRequest.builder()
                .email("taken.email@company.com")
                .build();

        assertThrows(DuplicateResourceException.class, () -> {
            companyTeamService.updateOwnerProfile(currentUser, request);
        }, "Should throw DuplicateResourceException when trying to set email already registered to another user");
    }
}
