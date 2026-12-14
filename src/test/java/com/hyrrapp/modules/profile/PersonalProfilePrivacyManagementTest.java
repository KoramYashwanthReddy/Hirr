package com.hyrrapp.modules.profile;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.*;
import com.hyrrapp.modules.search.repository.UserSearchHistoryRepository;
import com.hyrrapp.modules.search.service.impl.CandidateSearchServiceImpl;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.controller.ProfilePrivacyController;
import com.hyrrapp.modules.user.dto.privacy.ProfilePrivacyResponse;
import com.hyrrapp.modules.user.dto.privacy.UpdateProfilePrivacyRequest;
import com.hyrrapp.modules.user.dto.profile.*;
import com.hyrrapp.modules.user.entity.ProfileVisibilityMode;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserProfilePrivacy;
import com.hyrrapp.modules.user.repository.SkillRepository;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.repository.UserProfilePrivacyRepository;
import com.hyrrapp.modules.user.repository.UserProfileJsonStore;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import com.hyrrapp.modules.user.service.impl.ProfilePrivacyServiceImpl;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 15: Personal Profile Visibility, Section-Level Privacy and Contact Privacy Tests")
public class PersonalProfilePrivacyManagementTest {

    @Mock
    private UserProfilePrivacyRepository privacyRepository;
    @Mock
    private UserProfileJsonStore userProfileRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CacheInvalidationService cacheInvalidationService;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private ProfileDocumentStorageService documentStorageService;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private UserSearchHistoryRepository searchHistoryRepository;

    private ProfilePrivacyServiceImpl privacyService;
    private ProfilePrivacyController privacyController;

    private User owner;
    private User viewerUser;
    private User adminUser;
    private User recruiterUser;

    private UserPrincipal ownerPrincipal;
    private UserPrincipal viewerPrincipal;
    private UserPrincipal adminPrincipal;
    private UserPrincipal recruiterPrincipal;

    @BeforeEach
    void setUp() {
        privacyService = new ProfilePrivacyServiceImpl(
                privacyRepository,
                userProfileRepository,
                userRepository,
                cacheInvalidationService
        );

        privacyController = new ProfilePrivacyController(privacyService);

        owner = new User();
        owner.setId(101L);
        owner.setEmail("candidate@hirrapp.com");
        owner.setName("Yashwanth Reddy");
        owner.setRole(Role.USER);

        viewerUser = new User();
        viewerUser.setId(202L);
        viewerUser.setEmail("viewer@hirrapp.com");
        viewerUser.setName("Alice Viewer");
        viewerUser.setRole(Role.USER);

        adminUser = new User();
        adminUser.setId(303L);
        adminUser.setEmail("admin@hirrapp.com");
        adminUser.setName("System Admin");
        adminUser.setRole(Role.ADMIN);

        recruiterUser = new User();
        recruiterUser.setId(404L);
        recruiterUser.setEmail("recruiter@hirrapp.com");
        recruiterUser.setName("Tech Recruiter");
        recruiterUser.setRole(Role.RECRUITER);

        ownerPrincipal = UserPrincipal.builder()
                .id(owner.getId())
                .email(owner.getEmail())
                .role(Role.USER)
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        viewerPrincipal = UserPrincipal.builder()
                .id(viewerUser.getId())
                .email(viewerUser.getEmail())
                .role(Role.USER)
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(adminUser.getId())
                .email(adminUser.getEmail())
                .role(Role.ADMIN)
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(recruiterUser.getId())
                .email(recruiterUser.getEmail())
                .role(Role.RECRUITER)
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();
    }

    private FullProfileResponse createSampleFullProfile() {
        return FullProfileResponse.builder()
                .userId(101L)
                .email("candidate@hirrapp.com")
                .firstName("Yashwanth")
                .lastName("Reddy")
                .headline("Staff Software Engineer")
                .aboutSummary("Seasoned backend distributed systems architect.")
                .phone("+1-555-0199")
                .phoneType("Mobile")
                .city("San Francisco")
                .state("CA")
                .country("United States")
                .birthdayMonth("10")
                .birthdayDay("24")
                .instantMessaging("slack:@yashwanth")
                .websiteUrl("https://yashwanth.dev")
                .publicVisibility(true)
                .recruiterSignal(true)
                .shareUpdates(true)
                .experiences(List.of(
                        FullProfileResponse.ExperienceDTO.builder().id(1L).companyName("Tech Corp").title("Senior Engineer").build()
                ))
                .educations(List.of(
                        FullProfileResponse.EducationDTO.builder().id(1L).school("State University").degree("B.S. CS").build()
                ))
                .skills(List.of(
                        FullProfileResponse.SkillDTO.builder().id(1L).skillName("Java").build(),
                        FullProfileResponse.SkillDTO.builder().id(2L).skillName("Spring Boot").build()
                ))
                .projects(List.of(
                        FullProfileResponse.ProjectDTO.builder().id(1L).name("HirrApp Cloud").description("Microservices engine").build()
                ))
                .certifications(List.of(
                        FullProfileResponse.CertificationDTO.builder().id(1L).name("AWS Solutions Architect").build()
                ))
                .honors(List.of(
                        FullProfileResponse.HonorDTO.builder().id(1L).title("Innovator of the Year").build()
                ))
                .publications(List.of(
                        FullProfileResponse.PublicationDTO.builder().id(1L).title("High Throughput Java 21").build()
                ))
                .patents(List.of(
                        FullProfileResponse.PatentDTO.builder().id(1L).title("Distributed Cache Consensus").build()
                ))
                .courses(List.of(
                        FullProfileResponse.CourseDTO.builder().id(1L).courseName("Advanced Distributed Systems").build()
                ))
                .volunteers(List.of(
                        FullProfileResponse.VolunteerDTO.builder().id(1L).organization("Open Source Foundation").build()
                ))
                .testScores(List.of(
                        FullProfileResponse.TestScoreDTO.builder().id(1L).title("GRE").score("330").build()
                ))
                .organizations(List.of(
                        FullProfileResponse.OrganizationDTO.builder().id(1L).organizationName("ACM Professional Member").build()
                ))
                .causes(List.of("STEM Education", "Open Source"))
                .careerBreaks(List.of(
                        FullProfileResponse.CareerBreakDTO.builder().id(1L).breakType("Sabbatical").build()
                ))
                .documents(List.of(
                        FullProfileResponse.DocumentDTO.builder().id(10L).originalFilename("Resume_2026.pdf").primary(true).build()
                ))
                .jobPreferences(FullProfileResponse.JobPreferenceDTO.builder().desiredJobTitles(Set.of("Staff Engineer")).build())
                .careerGoals(List.of("Lead Platform Engineering"))
                .build();
    }

    private UserProfilePrivacy createPrivacySettings(ProfileVisibilityMode mode) {
        return UserProfilePrivacy.builder()
                .id(1L)
                .user(owner)
                .visibilityMode(mode)
                .showContactInfo(false)
                .showEmail(false)
                .showPhone(false)
                .showAddress(false)
                .showBirthday(false)
                .showInstantMessaging(false)
                .showHeadline(true)
                .showSummary(true)
                .showExperience(true)
                .showEducation(true)
                .showSkills(true)
                .showProjects(true)
                .showCertifications(true)
                .showHonors(true)
                .showPublications(true)
                .showPatents(true)
                .showCourses(true)
                .showVolunteer(true)
                .showTestScores(true)
                .showOrganizations(true)
                .showCauses(true)
                .showCareerBreaks(true)
                .showJobPreferences(false)
                .showResumes(false)
                .showNetwork(true)
                .recruiterSignal(true)
                .shareUpdates(true)
                .build();
    }

    @Test
    @DisplayName("Get Privacy Settings: creates default privacy row when none exists")
    void getPrivacySettings_createsDefault() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.empty());

        UserProfile profile = new UserProfile();
        profile.setUser(owner);
        profile.setPublicVisibility(true);
        when(userProfileRepository.findByUserId(owner.getId())).thenReturn(Optional.of(profile));

        when(privacyRepository.save(any(UserProfilePrivacy.class))).thenAnswer(i -> {
            UserProfilePrivacy p = i.getArgument(0);
            p.setId(99L);
            return p;
        });

        ProfilePrivacyResponse response = privacyService.getPrivacySettings(owner.getEmail());

        assertThat(response).isNotNull();
        assertThat(response.getVisibilityMode()).isEqualTo(ProfileVisibilityMode.PUBLIC);
        assertThat(response.getShowHeadline()).isTrue();
        assertThat(response.getShowExperience()).isTrue();
        assertThat(response.getShowContactInfo()).isFalse();
        assertThat(response.getShowEmail()).isFalse();
        verify(privacyRepository).save(any(UserProfilePrivacy.class));
    }

    @Test
    @DisplayName("Update Privacy Settings: saves updated visibility mode and toggles, invalidates cache")
    void updatePrivacySettings_success() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        UserProfilePrivacy existing = createPrivacySettings(ProfileVisibilityMode.PUBLIC);
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(existing));
        when(privacyRepository.save(any(UserProfilePrivacy.class))).thenAnswer(i -> i.getArgument(0));

        UserProfile profile = new UserProfile();
        profile.setUser(owner);
        when(userProfileRepository.findByUserId(owner.getId())).thenReturn(Optional.of(profile));

        UpdateProfilePrivacyRequest request = UpdateProfilePrivacyRequest.builder()
                .visibilityMode(ProfileVisibilityMode.AUTHENTICATED)
                .showContactInfo(true)
                .showEmail(true)
                .showPhone(false)
                .showExperience(false)
                .showResumes(true)
                .build();

        ProfilePrivacyResponse response = privacyService.updatePrivacySettings(owner.getEmail(), request);

        assertThat(response).isNotNull();
        assertThat(response.getVisibilityMode()).isEqualTo(ProfileVisibilityMode.AUTHENTICATED);
        assertThat(response.getShowContactInfo()).isTrue();
        assertThat(response.getShowEmail()).isTrue();
        assertThat(response.getShowPhone()).isFalse();
        assertThat(response.getShowExperience()).isFalse();
        assertThat(response.getShowResumes()).isTrue();

        verify(privacyRepository).save(existing);
        verify(cacheInvalidationService).invalidateUserDashboard(owner.getId());
    }

    @Test
    @DisplayName("canViewProfile: verifies visibility matrix across PUBLIC, AUTHENTICATED, and PRIVATE modes")
    void canViewProfile_matrix() {
        UserProfilePrivacy publicPrivacy = createPrivacySettings(ProfileVisibilityMode.PUBLIC);
        UserProfilePrivacy authPrivacy = createPrivacySettings(ProfileVisibilityMode.AUTHENTICATED);
        UserProfilePrivacy privatePrivacy = createPrivacySettings(ProfileVisibilityMode.PRIVATE);

        // 1. PUBLIC mode: anonymous and authenticated can view
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(publicPrivacy));
        assertThat(privacyService.canViewProfile(owner, null)).isTrue();
        assertThat(privacyService.canViewProfile(owner, viewerPrincipal)).isTrue();

        // 2. AUTHENTICATED mode: anonymous blocked, authenticated allowed
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(authPrivacy));
        assertThat(privacyService.canViewProfile(owner, null)).isFalse();
        assertThat(privacyService.canViewProfile(owner, viewerPrincipal)).isTrue();

        // 3. PRIVATE mode: anonymous and third-party blocked; owner and admin allowed
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(privatePrivacy));
        assertThat(privacyService.canViewProfile(owner, null)).isFalse();
        assertThat(privacyService.canViewProfile(owner, viewerPrincipal)).isFalse();
        assertThat(privacyService.canViewProfile(owner, ownerPrincipal)).isTrue();
        assertThat(privacyService.canViewProfile(owner, adminPrincipal)).isTrue();
    }

    @Test
    @DisplayName("filterProfileResponse: Owner viewing own profile receives complete, unrestricted data")
    void filterProfileResponse_ownerHasFullAccess() {
        FullProfileResponse original = createSampleFullProfile();

        FullProfileResponse filtered = privacyService.filterProfileResponse(original, owner, ownerPrincipal);

        assertThat(filtered.getEmail()).isEqualTo("candidate@hirrapp.com");
        assertThat(filtered.getPhone()).isEqualTo("+1-555-0199");
        assertThat(filtered.getCity()).isEqualTo("San Francisco");
        assertThat(filtered.getBirthdayMonth()).isEqualTo("10");
        assertThat(filtered.getInstantMessaging()).isEqualTo("slack:@yashwanth");
        assertThat(filtered.getExperiences()).hasSize(1);
        assertThat(filtered.getEducations()).hasSize(1);
        assertThat(filtered.getSkills()).hasSize(2);
        assertThat(filtered.getDocuments()).hasSize(1);
        assertThat(filtered.getJobPreferences()).isNotNull();
    }

    @Test
    @DisplayName("filterProfileResponse: Third-party viewing PRIVATE profile receives redacted placeholder")
    void filterProfileResponse_privateProfileRedacted() {
        FullProfileResponse original = createSampleFullProfile();
        UserProfilePrivacy privacy = createPrivacySettings(ProfileVisibilityMode.PRIVATE);
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(privacy));

        FullProfileResponse filtered = privacyService.filterProfileResponse(original, owner, viewerPrincipal);

        assertThat(filtered.getEmail()).isNull();
        assertThat(filtered.getPhone()).isNull();
        assertThat(filtered.getCity()).isNull();
        assertThat(filtered.getBirthdayMonth()).isNull();
        assertThat(filtered.getHeadline()).isEqualTo("Private Profile");
        assertThat(filtered.getAboutSummary()).isEqualTo("This user's profile is private.");
        assertThat(filtered.getExperiences()).isEmpty();
        assertThat(filtered.getEducations()).isEmpty();
        assertThat(filtered.getSkills()).isEmpty();
        assertThat(filtered.getProjects()).isEmpty();
        assertThat(filtered.getCertifications()).isEmpty();
        assertThat(filtered.getDocuments()).isEmpty();
        assertThat(filtered.getJobPreferences()).isNull();
    }

    @Test
    @DisplayName("filterProfileResponse: Anonymous viewing AUTHENTICATED profile receives sign-in placeholder")
    void filterProfileResponse_authenticatedModeAnonymousRedacted() {
        FullProfileResponse original = createSampleFullProfile();
        UserProfilePrivacy privacy = createPrivacySettings(ProfileVisibilityMode.AUTHENTICATED);
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(privacy));

        FullProfileResponse filtered = privacyService.filterProfileResponse(original, owner, null);

        assertThat(filtered.getEmail()).isNull();
        assertThat(filtered.getPhone()).isNull();
        assertThat(filtered.getHeadline()).isEqualTo("HirrApp Member");
        assertThat(filtered.getAboutSummary()).isEqualTo("Sign in to view this profile.");
        assertThat(filtered.getExperiences()).isEmpty();
        assertThat(filtered.getSkills()).isEmpty();
        assertThat(filtered.getDocuments()).isEmpty();
    }

    @Test
    @DisplayName("filterProfileResponse: Section-level visibility toggles hide individual sections for third parties")
    void filterProfileResponse_sectionTogglesRespected() {
        FullProfileResponse original = createSampleFullProfile();
        UserProfilePrivacy privacy = createPrivacySettings(ProfileVisibilityMode.PUBLIC);

        // Turn off experience, projects, certifications, summary, and headline
        privacy.setShowExperience(false);
        privacy.setShowProjects(false);
        privacy.setShowCertifications(false);
        privacy.setShowSummary(false);
        privacy.setShowHeadline(false);

        // Keep education and skills on
        privacy.setShowEducation(true);
        privacy.setShowSkills(true);

        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(privacy));

        FullProfileResponse filtered = privacyService.filterProfileResponse(original, owner, viewerPrincipal);

        assertThat(filtered.getHeadline()).isNull();
        assertThat(filtered.getAboutSummary()).isNull();
        assertThat(filtered.getExperiences()).isEmpty();
        assertThat(filtered.getProjects()).isEmpty();
        assertThat(filtered.getCertifications()).isEmpty();

        // Allowed sections remain visible
        assertThat(filtered.getEducations()).hasSize(1);
        assertThat(filtered.getSkills()).hasSize(2);
    }

    @Test
    @DisplayName("filterProfileResponse: Contact privacy sub-toggles mask individual contact attributes")
    void filterProfileResponse_contactPrivacyToggles() {
        FullProfileResponse original = createSampleFullProfile();
        UserProfilePrivacy privacy = createPrivacySettings(ProfileVisibilityMode.PUBLIC);

        privacy.setShowContactInfo(true);
        privacy.setShowEmail(true);
        privacy.setShowAddress(true);
        privacy.setShowPhone(false);
        privacy.setShowBirthday(false);
        privacy.setShowInstantMessaging(false);

        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(privacy));

        FullProfileResponse filtered = privacyService.filterProfileResponse(original, owner, viewerPrincipal);

        assertThat(filtered.getEmail()).isEqualTo("candidate@hirrapp.com");
        assertThat(filtered.getCity()).isEqualTo("San Francisco");
        assertThat(filtered.getState()).isEqualTo("CA");
        assertThat(filtered.getPhone()).isNull();
        assertThat(filtered.getBirthdayMonth()).isNull();
        assertThat(filtered.getInstantMessaging()).isNull();
    }

    @Test
    @DisplayName("filterProfileResponse: Document and resume privacy restricts access for non-recruiter viewers")
    void filterProfileResponse_documentAndCareerPreferencesPrivacy() {
        FullProfileResponse original = createSampleFullProfile();
        UserProfilePrivacy privacy = createPrivacySettings(ProfileVisibilityMode.PUBLIC);
        privacy.setShowResumes(false);
        privacy.setShowJobPreferences(false);

        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(privacy));

        // Regular user viewer cannot see resumes or job preferences
        FullProfileResponse filteredUser = privacyService.filterProfileResponse(original, owner, viewerPrincipal);
        assertThat(filteredUser.getDocuments()).isEmpty();
        assertThat(filteredUser.getJobPreferences()).isNull();

        // When showJobPreferences is enabled, recruiter can view preferences
        privacy.setShowJobPreferences(true);
        privacy.setRecruiterSignal(true);
        privacy.setShowResumes(true);

        FullProfileResponse originalRecruiter = createSampleFullProfile();
        FullProfileResponse filteredRecruiter = privacyService.filterProfileResponse(originalRecruiter, owner, recruiterPrincipal);
        assertThat(filteredRecruiter.getJobPreferences()).isNotNull();
        assertThat(filteredRecruiter.getDocuments()).hasSize(1);
    }

    @Test
    @DisplayName("ProfileServiceImpl downloadDocument: verifies IDOR and recruiter resume privacy enforcement")
    void downloadDocument_privacyEnforcement() {
        ProfileServiceImpl profileService = new ProfileServiceImpl(
                userRepository,
                userProfileRepository,
                mock(com.hyrrapp.modules.user.repository.UserEducationRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserExperienceRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserCertificationRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserProjectRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserSkillRepository.class),
                skillRepository,
                mock(com.hyrrapp.modules.user.repository.UserVolunteerRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserHonorRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserPublicationRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserPatentRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserTestScoreRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserCourseRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserOrganizationRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserCauseRepository.class),
                mock(com.hyrrapp.modules.user.repository.UserCareerBreakRepository.class),
                userDocumentRepository,
                mock(com.hyrrapp.modules.user.repository.UserJobPreferencesJsonStore.class),
                mock(com.hyrrapp.modules.user.repository.UserCareerGoalsJsonStore.class),
                documentStorageService,
                mock(com.hyrrapp.modules.notification.service.NotificationService.class),
                mock(com.hyrrapp.modules.follow.service.ProfileIdentityService.class)
        );

        ReflectionTestUtils.setField(profileService, "profilePrivacyService", privacyService);
        var applications = mock(com.hyrrapp.modules.application.repository.JobApplicationRepository.class);
        var recruitment = mock(com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization.class);
        lenient().doAnswer(invocation -> {
            if (!recruiterUser.getEmail().equals(invocation.getArgument(1))) {
                throw new AccessDeniedException("Recruitment membership required");
            }
            return null;
        }).when(recruitment).authorizeApplication(any(), any(), any());
        ReflectionTestUtils.setField(profileService, "documentAccessPolicy",
                new com.hyrrapp.modules.user.security.ProfileDocumentAccessPolicy(applications, recruitment, privacyService));

        UserProfilePrivacy noResumePrivacy = createPrivacySettings(ProfileVisibilityMode.PUBLIC);
        noResumePrivacy.setShowResumes(false);
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(noResumePrivacy));

        UserDocument doc = new UserDocument();
        doc.setId(10L);
        doc.setUser(owner);
        doc.setStorageReference("users/101/resume.pdf");
        doc.setOriginalFilename("resume.pdf");
        doc.setMimeType("application/pdf");
        doc.setCategory("RESUME");
        doc.setActive(true);

        var application = com.hyrrapp.modules.application.entity.JobApplication.builder()
                .id(12L).user(owner).companyId(50L).resumeDocumentId(10L).build();
        when(applications.findByUserIdAndResumeDocumentId(owner.getId(), 10L)).thenReturn(List.of(application));

        when(userDocumentRepository.findById(10L)).thenReturn(Optional.of(doc));
        when(documentStorageService.retrieveDocument("users/101/resume.pdf")).thenReturn(new byte[]{1, 2, 3});
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(userRepository.findByEmail(adminUser.getEmail())).thenReturn(Optional.of(adminUser));
        when(userRepository.findByEmail(viewerUser.getEmail())).thenReturn(Optional.of(viewerUser));
        when(userRepository.findByEmail(recruiterUser.getEmail())).thenReturn(Optional.of(recruiterUser));

        // 1. Owner can download own document
        byte[] ownerBytes = profileService.downloadDocument(owner.getEmail(), 10L);
        assertThat(ownerBytes).isNotEmpty();

        // 2. Admin can download
        byte[] adminBytes = profileService.downloadDocument(adminUser.getEmail(), 10L);
        assertThat(adminBytes).isNotEmpty();

        // 3. Regular third-party viewer is denied
        assertThrows(AccessDeniedException.class, () ->
                profileService.downloadDocument(viewerUser.getEmail(), 10L));

        // 4. Recruiter denied when showResumes=false
        assertThrows(AccessDeniedException.class, () ->
                profileService.downloadDocument(recruiterUser.getEmail(), 10L));

        // 5. Recruiter allowed when showResumes=true
        noResumePrivacy.setShowResumes(true);
        byte[] recruiterBytes = profileService.downloadDocument(recruiterUser.getEmail(), 10L);
        assertThat(recruiterBytes).isNotEmpty();
    }

    @Test
    @DisplayName("CandidateSearch: excludes candidates who set visibility to PRIVATE")
    void candidateSearch_excludesPrivateCandidates() {
        CandidateSearchServiceImpl searchService = new CandidateSearchServiceImpl(
                jobPostingRepository,
                companyRepository,
                userRepository,
                userProfileRepository,
                skillRepository,
                searchHistoryRepository
        );

        ReflectionTestUtils.setField(searchService, "userProfilePrivacyRepository", privacyRepository);

        User publicCandidate = new User();
        publicCandidate.setId(1L);
        publicCandidate.setName("Public User");
        publicCandidate.setEmail("public@hirrapp.com");

        User privateCandidate = new User();
        privateCandidate.setId(2L);
        privateCandidate.setName("Private User");
        privateCandidate.setEmail("private@hirrapp.com");

        when(userRepository.searchNonDeletedUsers(eq("engineer"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(publicCandidate, privateCandidate)));

        UserProfilePrivacy pubPriv = createPrivacySettings(ProfileVisibilityMode.PUBLIC);
        UserProfilePrivacy privPriv = createPrivacySettings(ProfileVisibilityMode.PRIVATE);
        pubPriv.setUser(publicCandidate);
        privPriv.setUser(privateCandidate);

        when(privacyRepository.findByUserIdIn(List.of(1L, 2L))).thenReturn(List.of(pubPriv, privPriv));

        UserProfile profile1 = new UserProfile();
        profile1.setUser(publicCandidate);
        profile1.setHeadline("Software Engineer");
        when(userProfileRepository.findByUserIdIn(List.of(1L, 2L))).thenReturn(List.of(profile1));

        CandidateSearchResponse searchResponse = searchService.search("engineer", "PEOPLE", 0, 10, null, null, null, null, null, null, null, null, null);

        assertThat(searchResponse).isNotNull();
        assertThat(searchResponse.getCategories()).containsKey("people");
        CategorySearchResult peopleCategory = searchResponse.getCategories().get("people");
        @SuppressWarnings("unchecked")
        List<PeopleSearchResultDto> results = (List<PeopleSearchResultDto>) peopleCategory.getItems();
        // The private candidate must be excluded from search results
        assertThat(results).hasSize(1);
        assertThat(results.get(0).getId()).isEqualTo(1L);
        assertThat(results.get(0).getName()).isEqualTo("Public User");
    }

    @Test
    @DisplayName("ProfilePrivacyController: REST endpoints return standardized ApiResponse payloads")
    void profilePrivacyController_endpoints() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        UserProfilePrivacy privacy = createPrivacySettings(ProfileVisibilityMode.PUBLIC);
        when(privacyRepository.findByUserId(owner.getId())).thenReturn(Optional.of(privacy));

        // GET /api/profile/privacy
        ResponseEntity<ApiResponse<ProfilePrivacyResponse>> getResp = privacyController.getMyPrivacySettings(ownerPrincipal);
        assertThat(getResp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(getResp.getBody()).isNotNull();
        assertThat(getResp.getBody().isSuccess()).isTrue();
        assertThat(getResp.getBody().getData().getVisibilityMode()).isEqualTo(ProfileVisibilityMode.PUBLIC);

        // PUT /api/profile/privacy
        UpdateProfilePrivacyRequest updateReq = UpdateProfilePrivacyRequest.builder()
                .visibilityMode(ProfileVisibilityMode.AUTHENTICATED)
                .build();
        when(privacyRepository.save(any(UserProfilePrivacy.class))).thenAnswer(i -> i.getArgument(0));
        when(userProfileRepository.findByUserId(owner.getId())).thenReturn(Optional.empty());

        ResponseEntity<ApiResponse<ProfilePrivacyResponse>> putResp = privacyController.updateMyPrivacySettings(ownerPrincipal, updateReq);
        assertThat(putResp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(putResp.getBody().getData().getVisibilityMode()).isEqualTo(ProfileVisibilityMode.AUTHENTICATED);

        // GET /api/profile/privacy/user/{userId} (admin inspection)
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        ResponseEntity<ApiResponse<ProfilePrivacyResponse>> adminResp = privacyController.getPrivacySettingsByUserId(owner.getId());
        assertThat(adminResp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(adminResp.getBody().getData()).isNotNull();
    }
}
