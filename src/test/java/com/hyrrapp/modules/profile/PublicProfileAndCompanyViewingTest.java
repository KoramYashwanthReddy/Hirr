package com.hyrrapp.modules.profile;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.controller.CompanyViewController;
import com.hyrrapp.modules.company.dto.CompanyProfileResponse;
import com.hyrrapp.modules.company.dto.PublicCompanyCareersResponse;
import com.hyrrapp.modules.company.dto.PublicJobPageResponse;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.controller.ProfileController;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.entity.ProfileVisibilityMode;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserProfilePrivacy;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import com.hyrrapp.modules.user.service.impl.ProfilePrivacyServiceImpl;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 24: Public Personal Profile and Public Company Profile Viewing Tests")
public class PublicProfileAndCompanyViewingTest {

    // Personal Profile Mocks
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserExperienceRepository experienceRepository;
    @Mock
    private UserEducationRepository educationRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private UserProjectRepository projectRepository;
    @Mock
    private UserCertificationRepository certificationRepository;
    @Mock
    private UserVolunteerRepository volunteerRepository;
    @Mock
    private UserHonorRepository honorRepository;
    @Mock
    private UserPublicationRepository publicationRepository;
    @Mock
    private UserPatentRepository patentRepository;
    @Mock
    private UserTestScoreRepository testScoreRepository;
    @Mock
    private UserCourseRepository courseRepository;
    @Mock
    private UserOrganizationRepository organizationRepository;
    @Mock
    private UserCauseRepository causeRepository;
    @Mock
    private UserCareerBreakRepository careerBreakRepository;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;
    @Mock
    private UserCareerGoalRepository careerGoalRepository;
    @Mock
    private ProfileDocumentStorageService documentStorageService;
    @Mock
    private UserProfilePrivacyRepository privacyRepository;

    // Company Profile Mocks
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private ProfileIdentityService profileIdentityService;

    private ProfileServiceImpl profileService;
    private ProfilePrivacyServiceImpl profilePrivacyService;
    private ProfileController profileController;
    private CompanyViewController companyViewController;

    private User candidateUser;
    private UserProfile candidateProfile;
    private UserProfilePrivacy publicPrivacy;
    private UserProfilePrivacy privatePrivacy;
    private UserProfilePrivacy authenticatedOnlyPrivacy;

    private Company testCompany;

    @BeforeEach
    void setUp() {
        // Setup Profile Privacy Service
        profilePrivacyService = new ProfilePrivacyServiceImpl(
                privacyRepository,
                userProfileRepository,
                userRepository,
                null  // cacheInvalidationService
        );

        // Setup Profile Service
        profileService = new ProfileServiceImpl(
                userRepository,
                userProfileRepository,
                educationRepository,
                experienceRepository,
                certificationRepository,
                projectRepository,
                userSkillRepository,
                skillRepository,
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
                mock(com.hyrrapp.modules.notification.service.NotificationService.class),
                mock(com.hyrrapp.modules.follow.service.ProfileIdentityService.class)
        );
        profileService.setProfilePrivacyService(profilePrivacyService);

        // Setup Controllers
        profileController = new ProfileController(profileService);
        companyViewController = new CompanyViewController(companyRepository, jobPostingRepository, profileIdentityService);

        // Test Candidate User
        candidateUser = new User();
        candidateUser.setId(100L);
        candidateUser.setEmail("candidate@example.com");
        candidateUser.setName("Jane Doe");
        candidateUser.setFirstName("Jane");
        candidateUser.setLastName("Doe");
        candidateUser.setRole(Role.USER);
        candidateUser.setPhone("+1-555-0199");

        candidateProfile = UserProfile.builder()
                .id(10L)
                .user(candidateUser)
                .firstName("Jane")
                .lastName("Doe")
                .headline("Senior Full-Stack Engineer")
                .aboutSummary("Experienced engineer specializing in Spring Boot and cloud platforms.")
                .phone("+1-555-0199")
                .city("San Francisco")
                .state("CA")
                .country("USA")
                .publicVisibility(true)
                .recruiterSignal(true)
                .build();

        // Privacy Configurations
        publicPrivacy = UserProfilePrivacy.builder()
                .user(candidateUser)
                .visibilityMode(ProfileVisibilityMode.PUBLIC)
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

        privatePrivacy = UserProfilePrivacy.builder()
                .user(candidateUser)
                .visibilityMode(ProfileVisibilityMode.PRIVATE)
                .showContactInfo(false)
                .showEmail(false)
                .showPhone(false)
                .showAddress(false)
                .showBirthday(false)
                .showHeadline(false)
                .showSummary(false)
                .showExperience(false)
                .showEducation(false)
                .showSkills(false)
                .showProjects(false)
                .showCertifications(false)
                .showJobPreferences(false)
                .showResumes(false)
                .build();

        authenticatedOnlyPrivacy = UserProfilePrivacy.builder()
                .user(candidateUser)
                .visibilityMode(ProfileVisibilityMode.AUTHENTICATED)
                .showContactInfo(false)
                .showEmail(false)
                .showPhone(false)
                .showAddress(false)
                .showHeadline(true)
                .showSummary(true)
                .showExperience(true)
                .showEducation(true)
                .showSkills(true)
                .showProjects(true)
                .showCertifications(true)
                .showJobPreferences(false)
                .showResumes(false)
                .build();

        // Test Company
        testCompany = Company.builder()
                .id(200L)
                .name("Acme Corporation")
                .domain("acme.com")
                .companyType("Technology")
                .industry("Software & Cloud")
                .companySize("50-200")
                .website("https://acme.com")
                .email("careers@acme.com")
                .phone("+1-800-555-ACME")
                .address("100 Innovation Way")
                .city("Austin")
                .state("TX")
                .country("USA")
                .postalCode("78701")
                .businessRegistrationNo("BRN-998877")
                .taxIdEin("EIN-12-3456789")
                .verificationStatus("VERIFIED")
                .description("Acme Corp builds enterprise software solutions.")
                .logoUrl("https://assets.acme.com/logo.png")
                .bannerUrl("https://assets.acme.com/banner.png")
                .primaryBrandColor("#2563EB")
                .secondaryBrandColor("#0F172A")
                .status("ACTIVE")
                .deleted(false)
                .build();
    }

    // =========================================================================
    // SECTION 1: PUBLIC PERSONAL PROFILE TESTS
    // =========================================================================

    @Test
    @DisplayName("Profile document listing uses application authorization for each visible resume")
    void profileDocumentListingRequiresApplicationAccess() {
        publicPrivacy.setShowResumes(true);
        User viewer = User.builder().id(201L).email("recruiter@example.com")
                .role(Role.RECRUITER).active(true).build();
        UserPrincipal viewerPrincipal = UserPrincipal.create(viewer);
        UserDocument resume = UserDocument.builder().id(301L).user(candidateUser)
                .category("RESUME").active(true).originalFilename("resume.pdf").build();
        UserDocument certificate = UserDocument.builder().id(302L).user(candidateUser)
                .category("CERTIFICATE").active(true).originalFilename("certificate.pdf").build();
        var applications = mock(com.hyrrapp.modules.application.repository.JobApplicationRepository.class);
        var recruitment = mock(com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization.class);
        org.springframework.test.util.ReflectionTestUtils.setField(profileService, "documentAccessPolicy",
                new com.hyrrapp.modules.user.security.ProfileDocumentAccessPolicy(applications, recruitment, profilePrivacyService));
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userRepository.findById(201L)).thenReturn(Optional.of(viewer));
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(candidateProfile));
        when(privacyRepository.findByUserId(100L)).thenReturn(Optional.of(publicPrivacy));
        when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(100L)).thenReturn(List.of(resume, certificate));

        assertThat(profileService.getFullProfileByUserId(100L, viewerPrincipal).getDocuments()).isEmpty();

        var application = com.hyrrapp.modules.application.entity.JobApplication.builder()
                .id(401L).user(candidateUser).companyId(501L).resumeDocumentId(301L).build();
        when(applications.findByUserIdAndResumeDocumentId(100L, 301L)).thenReturn(List.of(application));
        assertThat(profileService.getFullProfileByUserId(100L, viewerPrincipal).getDocuments())
                .extracting(FullProfileResponse.DocumentDTO::getId).containsExactly(301L);
    }

    @Test
    @DisplayName("Public Profile: Anonymous visitor viewing public profile gets public sections and PII redacted")
    void testAnonymousVisitorViewingPublicProfile_GetsPublicSectionsAndPiiRedacted() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(candidateProfile));
        when(privacyRepository.findByUserId(100L)).thenReturn(Optional.of(publicPrivacy));

        // When anonymous visitor (viewerPrincipal == null) requests public profile
        ResponseEntity<ApiResponse<FullProfileResponse>> responseEntity = profileController.getProfileByUserId(100L, null);

        assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
        FullProfileResponse profile = responseEntity.getBody().getData();
        assertThat(profile).isNotNull();

        // 1. Authorized public fields present
        assertThat(profile.getFullName()).isEqualTo("Jane Doe");
        assertThat(profile.getHeadline()).isEqualTo("Senior Full-Stack Engineer");
        assertThat(profile.getAboutSummary()).isEqualTo("Experienced engineer specializing in Spring Boot and cloud platforms.");

        // 2. Private PII strictly redacted by backend
        assertThat(profile.getEmail()).isNull();
        assertThat(profile.getPhone()).isNull();
        assertThat(profile.getBirthdayMonth()).isNull();
        assertThat(profile.getBirthdayDay()).isNull();
        assertThat(profile.getInstantMessaging()).isNull();
        assertThat(profile.getCity()).isNull();
        assertThat(profile.getState()).isNull();

        // 3. Resumes and private career preferences excluded
        assertThat(profile.getDocuments()).isEmpty();
        assertThat(profile.getJobPreferences()).isNull();
    }

    @Test
    @DisplayName("Public Profile: Anonymous visitor viewing PRIVATE profile gets restricted placeholder response")
    void testAnonymousVisitorViewingPrivateProfile_GetsRestrictedPlaceholder() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(candidateProfile));
        when(privacyRepository.findByUserId(100L)).thenReturn(Optional.of(privatePrivacy));

        ResponseEntity<ApiResponse<FullProfileResponse>> responseEntity = profileController.getProfileByUserId(100L, null);

        assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
        FullProfileResponse profile = responseEntity.getBody().getData();
        assertThat(profile).isNotNull();

        // Safe private placeholders
        assertThat(profile.getHeadline()).isEqualTo("Private Profile");
        assertThat(profile.getAboutSummary()).isEqualTo("This user's profile is private.");

        // All career and portfolio sections empty
        assertThat(profile.getExperiences()).isEmpty();
        assertThat(profile.getEducations()).isEmpty();
        assertThat(profile.getSkills()).isEmpty();
        assertThat(profile.getProjects()).isEmpty();
        assertThat(profile.getCertifications()).isEmpty();
        assertThat(profile.getDocuments()).isEmpty();

        // PII strictly null
        assertThat(profile.getEmail()).isNull();
        assertThat(profile.getPhone()).isNull();
        assertThat(profile.getCity()).isNull();
    }

    @Test
    @DisplayName("Public Profile: Anonymous visitor viewing AUTHENTICATED-only profile gets sign-in placeholder")
    void testAnonymousVisitorViewingAuthenticatedOnlyProfile_GetsSignInPlaceholder() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(candidateProfile));
        when(privacyRepository.findByUserId(100L)).thenReturn(Optional.of(authenticatedOnlyPrivacy));

        ResponseEntity<ApiResponse<FullProfileResponse>> responseEntity = profileController.getProfileByUserId(100L, null);

        assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
        FullProfileResponse profile = responseEntity.getBody().getData();
        assertThat(profile).isNotNull();

        // Sign-in requirement placeholder
        assertThat(profile.getHeadline()).isEqualTo("HirrApp Member");
        assertThat(profile.getAboutSummary()).isEqualTo("Sign in to view this profile.");

        // All career sections empty for anonymous visitor
        assertThat(profile.getExperiences()).isEmpty();
        assertThat(profile.getEducations()).isEmpty();
        assertThat(profile.getSkills()).isEmpty();
        assertThat(profile.getProjects()).isEmpty();
        assertThat(profile.getDocuments()).isEmpty();
    }

    @Test
    @DisplayName("Public Profile: Section-level privacy flags (e.g. showSkills=false, showExperience=false) are strictly enforced")
    void testSectionLevelPrivacy_EnforcesDisabledSections() {
        UserProfilePrivacy customPrivacy = UserProfilePrivacy.builder()
                .user(candidateUser)
                .visibilityMode(ProfileVisibilityMode.PUBLIC)
                .showContactInfo(false)
                .showHeadline(true)
                .showSummary(true)
                .showExperience(false) // Hidden section
                .showEducation(true)
                .showSkills(false)     // Hidden section
                .showProjects(false)   // Hidden section
                .showCertifications(true)
                .showResumes(false)
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(candidateProfile));
        when(privacyRepository.findByUserId(100L)).thenReturn(Optional.of(customPrivacy));

        ResponseEntity<ApiResponse<FullProfileResponse>> responseEntity = profileController.getProfileByUserId(100L, null);

        FullProfileResponse profile = responseEntity.getBody().getData();
        assertThat(profile).isNotNull();

        // Allowed sections present
        assertThat(profile.getHeadline()).isEqualTo("Senior Full-Stack Engineer");
        assertThat(profile.getAboutSummary()).isEqualTo("Experienced engineer specializing in Spring Boot and cloud platforms.");

        // Disabled sections must be empty in backend response
        assertThat(profile.getExperiences()).isEmpty();
        assertThat(profile.getSkills()).isEmpty();
        assertThat(profile.getProjects()).isEmpty();
    }

    @Test
    @DisplayName("Public Profile: Profile owner viewing own profile retains full unrestricted access")
    void testProfileOwnerViewingOwnProfile_RetainsFullAccess() {
        UserPrincipal ownerPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("candidate@example.com")
                .role(Role.USER)
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(candidateProfile));

        ResponseEntity<ApiResponse<FullProfileResponse>> responseEntity = profileController.getProfileByUserId(100L, ownerPrincipal);

        FullProfileResponse profile = responseEntity.getBody().getData();
        assertThat(profile).isNotNull();

        // Profile owner sees own email and contact info
        assertThat(profile.getEmail()).isEqualTo("candidate@example.com");
        assertThat(profile.getPhone()).isEqualTo("+1-555-0199");
    }

    @Test
    @DisplayName("Public Profile: Non-existent profile ID throws ResourceNotFoundException")
    void testGetProfileByUserId_NotFoundThrowsException() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                profileController.getProfileByUserId(999L, null)
        );
    }

    // =========================================================================
    // SECTION 2: PUBLIC COMPANY PROFILE TESTS
    // =========================================================================

    @Test
    @DisplayName("Public Company: Canonical company data returned by ID with tax/registration numbers redacted")
    void testGetCompanyById_ReturnsCanonicalDataWithTaxNumbersRedacted() {
        when(companyRepository.findById(200L)).thenReturn(Optional.of(testCompany));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(200L, "ACTIVE")).thenReturn(5L);

        ResponseEntity<ApiResponse<CompanyProfileResponse>> responseEntity = companyViewController.getCompanyById(200L, null);

        assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
        CompanyProfileResponse company = responseEntity.getBody().getData();
        assertThat(company).isNotNull();

        // 1. Authoritative fields
        assertThat(company.getName()).isEqualTo("Acme Corporation");
        assertThat(company.getDomain()).isEqualTo("acme.com");
        assertThat(company.getIndustry()).isEqualTo("Software & Cloud");
        assertThat(company.getCompanySize()).isEqualTo("50-200");
        assertThat(company.getWebsite()).isEqualTo("https://acme.com");
        assertThat(company.getDescription()).isEqualTo("Acme Corp builds enterprise software solutions.");
        assertThat(company.getCity()).isEqualTo("Austin");
        assertThat(company.getState()).isEqualTo("TX");
        assertThat(company.getCountry()).isEqualTo("USA");

        // 2. Sensitive persistence fields strictly excluded/redacted
        assertThat(company.getBusinessRegistrationNo()).isNull();
        assertThat(company.getTaxIdEin()).isNull();

        // 3. Verification status authoritative
        assertThat(company.getVerificationStatus()).isEqualTo("VERIFIED");
        assertThat(company.getActiveJobsCount()).isEqualTo(5);
    }

    @Test
    @DisplayName("Public Company: getCompanyByName resolves correctly")
    void testGetCompanyByName_ResolvesCorrectly() {
        when(companyRepository.findAll()).thenReturn(List.of(testCompany));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(200L, "ACTIVE")).thenReturn(3L);

        ResponseEntity<ApiResponse<CompanyProfileResponse>> responseEntity = companyViewController.getCompanyByName("Acme Corporation", null);

        assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(responseEntity.getBody().getData().getName()).isEqualTo("Acme Corporation");
    }

    @Test
    @DisplayName("Public Company: getCompanyByDomain resolves correctly")
    void testGetCompanyByDomain_ResolvesCorrectly() {
        when(companyRepository.findByDomain("acme.com")).thenReturn(Optional.of(testCompany));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(200L, "ACTIVE")).thenReturn(3L);

        ResponseEntity<ApiResponse<CompanyProfileResponse>> responseEntity = companyViewController.getCompanyByDomain("acme.com", null);

        assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(responseEntity.getBody().getData().getDomain()).isEqualTo("acme.com");
    }

    @Test
    @DisplayName("Public Company: Non-existent or deleted company throws ResourceNotFoundException (no fake fallback)")
    void testGetCompanyById_NotFoundThrowsException() {
        when(companyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                companyViewController.getCompanyById(999L, null)
        );
    }

    @Test
    @DisplayName("Public Company: Suspended or deleted company is treated as unavailable")
    void testGetCompanyById_SuspendedCompanyThrowsException() {
        Company suspended = Company.builder()
                .id(300L)
                .name("Suspended Inc")
                .status("SUSPENDED")
                .deleted(false)
                .build();

        when(companyRepository.findById(300L)).thenReturn(Optional.of(suspended));

        assertThrows(ResourceNotFoundException.class, () ->
                companyViewController.getCompanyById(300L, null)
        );
    }

    // =========================================================================
    // SECTION 3: PUBLIC JOB LISTINGS & CAREERS INTEGRATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Public Jobs: Retrieves published active jobs for company from canonical job repository")
    void testGetCompanyJobs_ReturnsActiveJobsFromCanonicalRepository() {
        when(companyRepository.findById(200L)).thenReturn(Optional.of(testCompany));

        JobPosting job1 = JobPosting.builder()
                .id(501L)
                .companyId(200L)
                .company("Acme Corporation")
                .title("Senior Java Engineer")
                .department("Engineering")
                .location("Austin, TX (Hybrid)")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .salaryRange("$140,000 - $170,000")
                .status("ACTIVE")
                .build();

        JobPosting job2 = JobPosting.builder()
                .id(502L)
                .companyId(200L)
                .company("Acme Corporation")
                .title("Product Manager")
                .department("Product")
                .location("Remote")
                .employmentType("FULL_TIME")
                .experienceLevel("MID")
                .salaryRange("$120,000 - $150,000")
                .status("ACTIVE")
                .build();

        Page<JobPosting> page = new PageImpl<>(List.of(job1, job2), PageRequest.of(0, 10), 2);
        when(jobPostingRepository.findPublicCompanyJobs(eq(200L), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        ResponseEntity<ApiResponse<PublicJobPageResponse>> responseEntity = companyViewController.getCompanyJobs(
                200L, null, null, null, null, 0, 10
        );

        assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
        PublicJobPageResponse body = responseEntity.getBody().getData();
        assertThat(body).isNotNull();
        assertThat(body.getTotalElements()).isEqualTo(2);
        assertThat(body.getContent()).hasSize(2);
        assertThat(body.getContent().get(0).getTitle()).isEqualTo("Senior Java Engineer");
        assertThat(body.getContent().get(0).getApplyUrl()).isEqualTo("/app/user/job-detail/job-detail.html?id=501");
        assertThat(body.getContent().get(1).getTitle()).isEqualTo("Product Manager");
    }

    @Test
    @DisplayName("Public Jobs: Empty jobs returns clean empty response without fabricating jobs")
    void testGetCompanyJobs_EmptyReturnsZeroElements() {
        when(companyRepository.findById(200L)).thenReturn(Optional.of(testCompany));

        Page<JobPosting> emptyPage = new PageImpl<>(Collections.emptyList(), PageRequest.of(0, 10), 0);
        when(jobPostingRepository.findPublicCompanyJobs(eq(200L), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(emptyPage);

        ResponseEntity<ApiResponse<PublicJobPageResponse>> responseEntity = companyViewController.getCompanyJobs(
                200L, null, null, null, null, 0, 10
        );

        assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
        PublicJobPageResponse body = responseEntity.getBody().getData();
        assertThat(body.getTotalElements()).isEqualTo(0);
        assertThat(body.getContent()).isEmpty();
    }

    @Test
    @DisplayName("Public Careers: getCompanyCareers returns company profile and latest active job spotlight")
    void testGetCompanyCareers_ReturnsProfileAndLatestJobs() {
        when(companyRepository.findById(200L)).thenReturn(Optional.of(testCompany));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(200L, "ACTIVE")).thenReturn(1L);

        JobPosting job = JobPosting.builder()
                .id(501L)
                .companyId(200L)
                .company("Acme Corporation")
                .title("Cloud Infrastructure Architect")
                .department("Engineering")
                .status("ACTIVE")
                .build();

        Page<JobPosting> latestPage = new PageImpl<>(List.of(job), PageRequest.of(0, 1), 1);
        when(jobPostingRepository.findPublicCompanyJobs(eq(200L), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(latestPage);

        ResponseEntity<ApiResponse<PublicCompanyCareersResponse>> responseEntity = companyViewController.getCompanyCareers(200L, null);

        assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
        PublicCompanyCareersResponse careers = responseEntity.getBody().getData();
        assertThat(careers).isNotNull();
        assertThat(careers.getCompany().getName()).isEqualTo("Acme Corporation");
        assertThat(careers.getFeaturedJob()).isNotNull();
        assertThat(careers.getFeaturedJob().getTitle()).isEqualTo("Cloud Infrastructure Architect");
    }
}
