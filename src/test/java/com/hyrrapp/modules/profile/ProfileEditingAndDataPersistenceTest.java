package com.hyrrapp.modules.profile;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyProfileResponse;
import com.hyrrapp.modules.company.dto.CompanyWorkProfileResponse;
import com.hyrrapp.modules.company.dto.UpdateCompanyProfileRequest;
import com.hyrrapp.modules.company.dto.UpdateMyCompanyWorkProfileRequest;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.DepartmentRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.company.service.CompanyActivityLogService;
import com.hyrrapp.modules.company.service.impl.CompanyProfileServiceImpl;
import com.hyrrapp.modules.company.service.impl.CompanyWorkProfileServiceImpl;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.controller.ProfileController;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.dto.profile.ProfileRequests;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileCompletionService;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 25: Complete Profile Editing Forms, Field Validation, Save Operations and Data Persistence")
public class ProfileEditingAndDataPersistenceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserEducationRepository educationRepository;
    @Mock
    private UserExperienceRepository experienceRepository;
    @Mock
    private UserCertificationRepository certificationRepository;
    @Mock
    private UserProjectRepository projectRepository;
    @Mock
    private UserSkillRepository skillRepository;
    @Mock
    private SkillRepository globalSkillRepository;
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
    private com.hyrrapp.modules.user.service.ProfileDocumentStorageService documentStorageService;
    @Mock
    private com.hyrrapp.modules.notification.service.NotificationService notificationService;
    @Mock
    private com.hyrrapp.modules.follow.service.ProfileIdentityService profileIdentityService;
    @Mock
    private ProfileCompletionService profileCompletionService;

    // Company mocks
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private CompanyAccessPolicyService accessPolicyService;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private DepartmentRepository departmentRepository;
    @Mock
    private CompanyActivityLogService activityLogService;

    @InjectMocks
    private ProfileServiceImpl profileService;

    @InjectMocks
    private ProfileController profileController;

    @InjectMocks
    private CompanyProfileServiceImpl companyProfileService;

    @InjectMocks
    private CompanyWorkProfileServiceImpl companyWorkProfileService;

    private User candidateUser;
    private User otherUser;
    private User companyMemberUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal otherPrincipal;
    private UserPrincipal companyMemberPrincipal;
    private UserProfile candidateProfile;
    private Company testCompany;
    private CompanyMember companyMember;

    @BeforeEach
    void setUp() {
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@hyrrapp.com")
                .firstName("Alex")
                .lastName("Morgan")
                .name("Alex Morgan")
                .role(Role.USER)
                .active(true)
                .build();

        otherUser = User.builder()
                .id(102L)
                .email("other@hyrrapp.com")
                .firstName("Jane")
                .lastName("Doe")
                .name("Jane Doe")
                .role(Role.USER)
                .active(true)
                .build();

        companyMemberUser = User.builder()
                .id(103L)
                .email("recruiter@enterprise.com")
                .firstName("Robert")
                .lastName("Miller")
                .name("Robert Miller")
                .role(Role.RECRUITER)
                .active(true)
                .build();

        candidatePrincipal = UserPrincipal.create(candidateUser);
        otherPrincipal = UserPrincipal.create(otherUser);
        companyMemberPrincipal = UserPrincipal.create(companyMemberUser);

        candidateProfile = UserProfile.builder()
                .id(1L)
                .user(candidateUser)
                .firstName("Alex")
                .lastName("Morgan")
                .headline("Senior Full Stack Engineer")
                .aboutSummary("Passionate about scalable distributed architecture")
                .city("San Francisco")
                .state("CA")
                .country("USA")
                .phone("+1-415-555-0199")
                .phoneType("Mobile")
                .websiteUrl("https://alexmorgan.dev")
                .build();

        testCompany = Company.builder()
                .id(50L)
                .name("Enterprise Labs Inc.")
                .industry("Technology")
                .companySize("100-500")
                .verificationStatus("VERIFIED")
                .deleted(false)
                .build();

        companyMember = CompanyMember.builder()
                .id(300L)
                .company(testCompany)
                .user(companyMemberUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .workEmail("robert.m@enterpriselabs.com")
                .phone("+1-415-555-7890")
                .title("Lead Technical Recruiter")
                .department("Talent Acquisition")
                .build();

        // Wire service into controller
        ReflectionTestUtils.setField(profileController, "profileService", profileService);

        // Standard user repository stubbing
        when(userRepository.findByEmail("candidate@hyrrapp.com")).thenReturn(Optional.of(candidateUser));
        when(userRepository.findByEmail("other@hyrrapp.com")).thenReturn(Optional.of(otherUser));
        when(userRepository.findByEmail("recruiter@enterprise.com")).thenReturn(Optional.of(companyMemberUser));

        when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(candidateProfile));
        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        when(companyRepository.findById(50L)).thenReturn(Optional.of(testCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));
        when(companyMemberRepository.findByUserIdAndCompanyId(103L, 50L)).thenReturn(Optional.of(companyMember));
        when(companyMemberRepository.save(any(CompanyMember.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("1. Header intro update persists all fields and syncs with User account identity")
    void testHeaderIntroUpdate_persistsAllFieldsAndSyncsWithUser() {
        ProfileRequests.HeaderIntroRequest request = new ProfileRequests.HeaderIntroRequest();
        request.setFirstName("Alexander");
        request.setLastName("Morgan-Smith");
        request.setHeadline("Principal Distributed Systems Architect");
        request.setPronouns("he/him");
        request.setCity("Seattle");
        request.setState("WA");
        request.setCountry("USA");

        ResponseEntity<ApiResponse<FullProfileResponse>> response =
                profileController.updateHeaderIntro(candidatePrincipal, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        FullProfileResponse data = response.getBody().getData();

        // Assert response values
        assertThat(data.getFirstName()).isEqualTo("Alexander");
        assertThat(data.getLastName()).isEqualTo("Morgan-Smith");
        assertThat(data.getHeadline()).isEqualTo("Principal Distributed Systems Architect");
        assertThat(data.getPronouns()).isEqualTo("he/him");
        assertThat(data.getCity()).isEqualTo("Seattle");
        assertThat(data.getState()).isEqualTo("WA");

        // Assert entity persistence
        verify(userProfileRepository).save(candidateProfile);
        assertThat(candidateProfile.getFirstName()).isEqualTo("Alexander");
        assertThat(candidateProfile.getLastName()).isEqualTo("Morgan-Smith");
        assertThat(candidateProfile.getHeadline()).isEqualTo("Principal Distributed Systems Architect");

        verify(userRepository).save(candidateUser);
        assertThat(candidateUser.getFirstName()).isEqualTo("Alexander");
        assertThat(candidateUser.getLastName()).isEqualTo("Morgan-Smith");
        assertThat(candidateUser.getName()).isEqualTo("Alexander Morgan-Smith");
    }

    @Test
    @DisplayName("2. Partial update of aboutSummary preserves other fields without accidental erasure")
    void testPartialUpdate_aboutSummaryPreservesOtherFields() {
        ProfileRequests.AboutRequest request = new ProfileRequests.AboutRequest();
        request.setAboutSummary("Updated engineering summary with 12+ years experience in high throughput systems.");

        ResponseEntity<ApiResponse<FullProfileResponse>> response =
                profileController.updateAbout(candidatePrincipal, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getAboutSummary())
                .isEqualTo("Updated engineering summary with 12+ years experience in high throughput systems.");

        // Assert existing headline, city, and phone were NOT erased or set to null
        assertThat(candidateProfile.getHeadline()).isEqualTo("Senior Full Stack Engineer");
        assertThat(candidateProfile.getCity()).isEqualTo("San Francisco");
        assertThat(candidateProfile.getPhone()).isEqualTo("+1-415-555-0199");
        assertThat(candidateProfile.getAboutSummary())
                .isEqualTo("Updated engineering summary with 12+ years experience in high throughput systems.");
    }

    @Test
    @DisplayName("3. Contact info update persists phone & website but preserves authentication email")
    void testContactInfoUpdate_persistsPhoneAndWebsite_preservesAuthEmail() {
        ProfileRequests.ContactInfoRequest request = new ProfileRequests.ContactInfoRequest();
        request.setPhone("+1-206-555-0144");
        request.setPhoneType("Work");
        request.setAddress("456 Innovation Way, Suite 800");
        request.setWebsiteUrl("https://alex-engineer.tech");
        request.setWebsiteType("Portfolio");

        ResponseEntity<ApiResponse<FullProfileResponse>> response =
                profileController.updateContactInfo(candidatePrincipal, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        FullProfileResponse data = response.getBody().getData();
        assertThat(data.getPhone()).isEqualTo("+1-206-555-0144");
        assertThat(data.getWebsiteUrl()).isEqualTo("https://alex-engineer.tech");

        // Protected field: Candidate authentication email MUST NOT change
        assertThat(candidateUser.getEmail()).isEqualTo("candidate@hyrrapp.com");
        assertThat(candidateProfile.getPhone()).isEqualTo("+1-206-555-0144");
        assertThat(candidateProfile.getAddress()).isEqualTo("456 Innovation Way, Suite 800");
    }

    @Test
    @DisplayName("4. Experience CRUD persists correctly and enforces record ownership")
    void testExperienceCrudLifecycle_persistsAndEnforcesOwnership() {
        FullProfileResponse.ExperienceDTO newExp = new FullProfileResponse.ExperienceDTO();
        newExp.setTitle("Staff Software Engineer");
        newExp.setCompanyName("Cloud Native Systems");
        newExp.setEmploymentType("Full-time");
        newExp.setLocation("San Francisco, CA");
        newExp.setCurrentlyWorking(true);
        newExp.setStartMonth("January");
        newExp.setStartYear(2022);
        newExp.setDescription("Leading Kubernetes multi-cluster routing infrastructure.");

        when(experienceRepository.save(any(UserExperience.class))).thenAnswer(inv -> {
            UserExperience exp = inv.getArgument(0);
            if (exp.getId() == null) exp.setId(501L);
            return exp;
        });

        // 1. Create Experience
        ResponseEntity<ApiResponse<FullProfileResponse.ExperienceDTO>> createRes =
                profileController.saveExperience(candidatePrincipal, newExp);

        assertThat(createRes.getBody()).isNotNull();
        assertThat(createRes.getBody().isSuccess()).isTrue();
        assertThat(createRes.getBody().getData().getId()).isEqualTo(501L);
        assertThat(createRes.getBody().getData().getTitle()).isEqualTo("Staff Software Engineer");

        // Setup mock entity for ownership checks
        UserExperience existingExp = UserExperience.builder()
                .id(501L)
                .user(candidateUser)
                .title("Staff Software Engineer")
                .companyName("Cloud Native Systems")
                .build();
        when(experienceRepository.findById(501L)).thenReturn(Optional.of(existingExp));

        // 2. Update Experience by owner
        FullProfileResponse.ExperienceDTO updateExp = new FullProfileResponse.ExperienceDTO();
        updateExp.setTitle("Principal Architect");
        updateExp.setCompanyName("Cloud Native Systems");
        updateExp.setCurrentlyWorking(true);
        updateExp.setStartMonth("January");
        updateExp.setStartYear(2022);

        ResponseEntity<ApiResponse<FullProfileResponse.ExperienceDTO>> updateRes =
                profileController.updateExperience(candidatePrincipal, 501L, updateExp);
        assertThat(updateRes.getBody().getData().getTitle()).isEqualTo("Principal Architect");

        // 3. IDOR Prevention: Other user attempting to delete candidate's record
        assertThrows(AccessDeniedException.class, () ->
                profileController.deleteExperience(otherPrincipal, 501L));

        // 4. Authorized Delete by candidate
        ResponseEntity<ApiResponse<Void>> deleteRes =
                profileController.deleteExperience(candidatePrincipal, 501L);
        assertThat(deleteRes.getBody().isSuccess()).isTrue();
        verify(experienceRepository).delete(existingExp);
    }

    @Test
    @DisplayName("5. Education CRUD persists and prevents unauthorized modification")
    void testEducationCrudLifecycle_persistsAndEnforcesOwnership() {
        FullProfileResponse.EducationDTO eduDto = new FullProfileResponse.EducationDTO();
        eduDto.setSchool("Stanford University");
        eduDto.setDegree("Master of Science");
        eduDto.setFieldOfStudy("Computer Science");
        eduDto.setStartYear(2018);
        eduDto.setEndYear(2020);
        eduDto.setGrade("3.95 GPA");

        when(educationRepository.save(any(UserEducation.class))).thenAnswer(inv -> {
            UserEducation edu = inv.getArgument(0);
            if (edu.getId() == null) edu.setId(601L);
            return edu;
        });

        // 1. Create Education
        ResponseEntity<ApiResponse<FullProfileResponse.EducationDTO>> createRes =
                profileController.saveEducation(candidatePrincipal, eduDto);
        assertThat(createRes.getBody().isSuccess()).isTrue();
        assertThat(createRes.getBody().getData().getSchool()).isEqualTo("Stanford University");

        UserEducation savedEdu = UserEducation.builder()
                .id(601L)
                .user(candidateUser)
                .school("Stanford University")
                .degree("Master of Science")
                .build();
        when(educationRepository.findById(601L)).thenReturn(Optional.of(savedEdu));

        // 2. IDOR Prevention: Other user cannot delete
        assertThrows(AccessDeniedException.class, () ->
                profileController.deleteEducation(otherPrincipal, 601L));

        // 3. Authorized Delete
        profileController.deleteEducation(candidatePrincipal, 601L);
        verify(educationRepository).delete(savedEdu);
    }

    @Test
    @DisplayName("6. Certification and Project persistence with field validation")
    void testCertificationAndProjectPersistence() {
        // Certification
        FullProfileResponse.CertificationDTO certDto = new FullProfileResponse.CertificationDTO();
        certDto.setName("AWS Certified Solutions Architect - Professional");
        certDto.setIssuingOrganization("Amazon Web Services");
        certDto.setIssueYear(2023);
        certDto.setExpirationYear(2026);
        certDto.setCredentialUrl("https://aws.amazon.com/verify/12345");

        when(certificationRepository.save(any(UserCertification.class))).thenAnswer(inv -> {
            UserCertification cert = inv.getArgument(0);
            if (cert.getId() == null) cert.setId(701L);
            return cert;
        });

        ResponseEntity<ApiResponse<FullProfileResponse.CertificationDTO>> certRes =
                profileController.saveCertification(candidatePrincipal, certDto);
        assertThat(certRes.getBody().isSuccess()).isTrue();
        assertThat(certRes.getBody().getData().getName())
                .isEqualTo("AWS Certified Solutions Architect - Professional");

        // Project
        FullProfileResponse.ProjectDTO projDto = new FullProfileResponse.ProjectDTO();
        projDto.setName("Distributed Event Mesh");
        projDto.setCurrentlyWorking(true);
        projDto.setStartYear(2023);
        projDto.setProjectUrl("https://github.com/alexmorgan/event-mesh");
        projDto.setDescription("High throughput Kafka-compatible pub/sub engine");

        when(projectRepository.save(any(UserProject.class))).thenAnswer(inv -> {
            UserProject proj = inv.getArgument(0);
            if (proj.getId() == null) proj.setId(801L);
            return proj;
        });

        ResponseEntity<ApiResponse<FullProfileResponse.ProjectDTO>> projRes =
                profileController.saveProject(candidatePrincipal, projDto);
        assertThat(projRes.getBody().isSuccess()).isTrue();
        assertThat(projRes.getBody().getData().getName()).isEqualTo("Distributed Event Mesh");
    }

    @Test
    @DisplayName("7. Skills CRUD persists technical competencies and supports deletion")
    void testSkillsCrudLifecycle_persistsAndDeletes() {
        FullProfileResponse.SkillDTO skillDto = new FullProfileResponse.SkillDTO();
        skillDto.setSkillName("Spring Cloud");
        skillDto.setCategory("Technical");
        skillDto.setProficiency(5);

        Skill globalSkill = Skill.builder().id(10L).name("Spring Cloud").build();
        when(globalSkillRepository.findByNameIgnoreCase("Spring Cloud")).thenReturn(Optional.of(globalSkill));

        when(skillRepository.save(any(UserSkill.class))).thenAnswer(inv -> {
            UserSkill sk = inv.getArgument(0);
            if (sk.getId() == null) sk.setId(901L);
            return sk;
        });

        ResponseEntity<ApiResponse<FullProfileResponse.SkillDTO>> saveRes =
                profileController.saveSkill(candidatePrincipal, skillDto);
        assertThat(saveRes.getBody().isSuccess()).isTrue();
        assertThat(saveRes.getBody().getData().getSkillName()).isEqualTo("Spring Cloud");

        UserSkill savedSkill = UserSkill.builder()
                .id(901L)
                .user(candidateUser)
                .skill(globalSkill)
                .build();
        when(skillRepository.findById(901L)).thenReturn(Optional.of(savedSkill));

        profileController.deleteSkill(candidatePrincipal, 901L);
        verify(skillRepository).delete(savedSkill);
    }

    @Test
    @DisplayName("8. Backend validation rejects invalid date ranges")
    void testValidation_rejectsInvalidDateRanges() {
        // Experience with startYear > endYear when not currently working
        FullProfileResponse.ExperienceDTO invalidExp = new FullProfileResponse.ExperienceDTO();
        invalidExp.setTitle("Software Engineer");
        invalidExp.setCompanyName("Old Corp");
        invalidExp.setCurrentlyWorking(false);
        invalidExp.setStartYear(2023);
        invalidExp.setEndYear(2021);

        assertThrows(BadRequestException.class, () ->
                profileController.saveExperience(candidatePrincipal, invalidExp));

        // Certification with issueYear > expirationYear
        FullProfileResponse.CertificationDTO invalidCert = new FullProfileResponse.CertificationDTO();
        invalidCert.setName("GCP Architect");
        invalidCert.setIssuingOrganization("Google Cloud");
        invalidCert.setIssueYear(2025);
        invalidCert.setExpirationYear(2022);

        assertThrows(BadRequestException.class, () ->
                profileController.saveCertification(candidatePrincipal, invalidCert));
    }

    @Test
    @DisplayName("9. Backend validation rejects missing required fields")
    void testValidation_rejectsMissingRequiredFields() {
        // Experience missing title
        FullProfileResponse.ExperienceDTO expNoTitle = new FullProfileResponse.ExperienceDTO();
        expNoTitle.setTitle("  ");
        expNoTitle.setCompanyName("Acme Inc");
        assertThrows(BadRequestException.class, () ->
                profileController.saveExperience(candidatePrincipal, expNoTitle));

        // Experience missing companyName
        FullProfileResponse.ExperienceDTO expNoCompany = new FullProfileResponse.ExperienceDTO();
        expNoCompany.setTitle("Architect");
        expNoCompany.setCompanyName("");
        assertThrows(BadRequestException.class, () ->
                profileController.saveExperience(candidatePrincipal, expNoCompany));

        // Education missing school
        FullProfileResponse.EducationDTO eduNoSchool = new FullProfileResponse.EducationDTO();
        eduNoSchool.setSchool("   ");
        assertThrows(BadRequestException.class, () ->
                profileController.saveEducation(candidatePrincipal, eduNoSchool));

        // Certification missing name
        FullProfileResponse.CertificationDTO certNoName = new FullProfileResponse.CertificationDTO();
        certNoName.setName("");
        certNoName.setIssuingOrganization("Linux Foundation");
        assertThrows(BadRequestException.class, () ->
                profileController.saveCertification(candidatePrincipal, certNoName));
    }

    @Test
    @DisplayName("10. Security: rejects unsafe URL schemes (javascript:, data:, etc.)")
    void testSecurity_rejectsUnsafeUrlSchemes() {
        FullProfileResponse.ProjectDTO xssProject = new FullProfileResponse.ProjectDTO();
        xssProject.setName("Security Tool");
        xssProject.setProjectUrl("javascript:alert(document.cookie)");

        assertThrows(BadRequestException.class, () ->
                profileController.saveProject(candidatePrincipal, xssProject));

        FullProfileResponse.CertificationDTO xssCert = new FullProfileResponse.CertificationDTO();
        xssCert.setName("Security Cert");
        xssCert.setIssuingOrganization("CertOrg");
        xssCert.setCredentialUrl("data:text/html,<script>alert(1)</script>");

        assertThrows(BadRequestException.class, () ->
                profileController.saveCertification(candidatePrincipal, xssCert));
    }

    @Test
    @DisplayName("11. Supporting profile sections persist to database via backend controllers")
    void testSupportingSections_persistToDatabase() {
        // 1. Volunteer
        FullProfileResponse.VolunteerDTO vol = new FullProfileResponse.VolunteerDTO();
        vol.setOrganization("Code for Good");
        vol.setRole("Open Source Mentor");
        vol.setDescription("Mentoring aspiring engineers in cloud-native paradigms.");
        when(volunteerRepository.save(any(UserVolunteer.class))).thenAnswer(inv -> {
            UserVolunteer v = inv.getArgument(0);
            v.setId(1101L);
            return v;
        });
        ResponseEntity<ApiResponse<FullProfileResponse.VolunteerDTO>> volRes =
                profileController.saveVolunteer(candidatePrincipal, vol);
        assertThat(volRes.getBody().isSuccess()).isTrue();
        assertThat(volRes.getBody().getData().getOrganization()).isEqualTo("Code for Good");

        // 2. Course
        FullProfileResponse.CourseDTO course = new FullProfileResponse.CourseDTO();
        course.setCourseName("Advanced Distributed Algorithms");
        course.setCourseNumber("CS-840");
        when(courseRepository.save(any(UserCourse.class))).thenAnswer(inv -> {
            UserCourse c = inv.getArgument(0);
            c.setId(1201L);
            return c;
        });
        ResponseEntity<ApiResponse<FullProfileResponse.CourseDTO>> courseRes =
                profileController.saveCourse(candidatePrincipal, course);
        assertThat(courseRes.getBody().isSuccess()).isTrue();
        assertThat(courseRes.getBody().getData().getCourseName()).isEqualTo("Advanced Distributed Algorithms");

        // 3. Honor
        FullProfileResponse.HonorDTO honor = new FullProfileResponse.HonorDTO();
        honor.setTitle("Innovator of the Year");
        honor.setIssuer("Tech Excellence Awards");
        when(honorRepository.save(any(UserHonor.class))).thenAnswer(inv -> {
            UserHonor h = inv.getArgument(0);
            h.setId(1301L);
            return h;
        });
        ResponseEntity<ApiResponse<FullProfileResponse.HonorDTO>> honorRes =
                profileController.saveHonor(candidatePrincipal, honor);
        assertThat(honorRes.getBody().isSuccess()).isTrue();
        assertThat(honorRes.getBody().getData().getTitle()).isEqualTo("Innovator of the Year");

        // 4. Publication
        FullProfileResponse.PublicationDTO pub = new FullProfileResponse.PublicationDTO();
        pub.setTitle("Scaling Raft Consensus in Low Latency Networks");
        pub.setPublisher("ACM Queue");
        when(publicationRepository.save(any(UserPublication.class))).thenAnswer(inv -> {
            UserPublication p = inv.getArgument(0);
            p.setId(1401L);
            return p;
        });
        ResponseEntity<ApiResponse<FullProfileResponse.PublicationDTO>> pubRes =
                profileController.savePublication(candidatePrincipal, pub);
        assertThat(pubRes.getBody().isSuccess()).isTrue();
        assertThat(pubRes.getBody().getData().getTitle()).isEqualTo("Scaling Raft Consensus in Low Latency Networks");

        // 5. Patent
        FullProfileResponse.PatentDTO pat = new FullProfileResponse.PatentDTO();
        pat.setTitle("Zero-Copy Memory Transport Protocol");
        pat.setPatentNumber("US-9876543-B2");
        when(patentRepository.save(any(UserPatent.class))).thenAnswer(inv -> {
            UserPatent p = inv.getArgument(0);
            p.setId(1501L);
            return p;
        });
        ResponseEntity<ApiResponse<FullProfileResponse.PatentDTO>> patRes =
                profileController.savePatent(candidatePrincipal, pat);
        assertThat(patRes.getBody().isSuccess()).isTrue();
        assertThat(patRes.getBody().getData().getTitle()).isEqualTo("Zero-Copy Memory Transport Protocol");

        // 6. Test Score
        FullProfileResponse.TestScoreDTO ts = new FullProfileResponse.TestScoreDTO();
        ts.setTitle("GRE General");
        ts.setScore("338/340");
        when(testScoreRepository.save(any(UserTestScore.class))).thenAnswer(inv -> {
            UserTestScore t = inv.getArgument(0);
            t.setId(1601L);
            return t;
        });
        ResponseEntity<ApiResponse<FullProfileResponse.TestScoreDTO>> tsRes =
                profileController.saveTestScore(candidatePrincipal, ts);
        assertThat(tsRes.getBody().isSuccess()).isTrue();
        assertThat(tsRes.getBody().getData().getScore()).isEqualTo("338/340");

        // 7. Organization
        FullProfileResponse.OrganizationDTO org = new FullProfileResponse.OrganizationDTO();
        org.setOrganizationName("IEEE Computer Society");
        org.setPositionHeld("Senior Member");
        when(organizationRepository.save(any(UserOrganization.class))).thenAnswer(inv -> {
            UserOrganization o = inv.getArgument(0);
            o.setId(1701L);
            return o;
        });
        ResponseEntity<ApiResponse<FullProfileResponse.OrganizationDTO>> orgRes =
                profileController.saveOrganization(candidatePrincipal, org);
        assertThat(orgRes.getBody().isSuccess()).isTrue();
        assertThat(orgRes.getBody().getData().getOrganizationName()).isEqualTo("IEEE Computer Society");

        // 8. Career Break
        FullProfileResponse.CareerBreakDTO cb = new FullProfileResponse.CareerBreakDTO();
        cb.setBreakType("Full-time research");
        cb.setLocation("Cambridge, MA");
        cb.setStartDate("2021");
        when(careerBreakRepository.save(any(UserCareerBreak.class))).thenAnswer(inv -> {
            UserCareerBreak b = inv.getArgument(0);
            b.setId(1801L);
            return b;
        });
        ResponseEntity<ApiResponse<FullProfileResponse.CareerBreakDTO>> cbRes =
                profileController.saveCareerBreak(candidatePrincipal, cb);
        assertThat(cbRes.getBody().isSuccess()).isTrue();
        assertThat(cbRes.getBody().getData().getBreakType()).isEqualTo("Full-time research");
    }

    @Test
    @DisplayName("12. Career and Job Preferences partial updates preserve omitted preference sets")
    void testCareerAndJobPreferences_partialUpdatePreservesOmittedPreferences() {
        UserJobPreference existingPrefs = UserJobPreference.builder()
                .id(201L)
                .user(candidateUser)
                .preferredLocations(new HashSet<>(List.of("San Francisco", "New York")))
                .desiredJobTitles(new HashSet<>(List.of("Principal Architect")))
                .salaryMin(new BigDecimal("220000.00"))
                .salaryMax(new BigDecimal("280000.00"))
                .salaryCurrency("USD")
                .jobCategory("Engineering")
                .noticePeriod("Immediate")
                .recruiterAvailability("OPEN")
                .build();
        when(jobPreferenceRepository.findByUserId(101L)).thenReturn(Optional.of(existingPrefs));
        when(jobPreferenceRepository.save(any(UserJobPreference.class))).thenAnswer(inv -> inv.getArgument(0));

        // Update ONLY availability preferences
        ProfileRequests.AvailabilityPreferencesRequest availReq = new ProfileRequests.AvailabilityPreferencesRequest();
        availReq.setJobSearchStatus("Actively looking");
        availReq.setNoticePeriod("1 month");

        ResponseEntity<ApiResponse<FullProfileResponse.JobPreferenceDTO>> res =
                profileController.updateAvailabilityPreferences(candidatePrincipal, availReq);

        assertThat(res.getBody().isSuccess()).isTrue();
        assertThat(existingPrefs.getNoticePeriod()).isEqualTo("1 month");

        // Omitted salary & location preferences MUST NOT be erased
        assertThat(existingPrefs.getSalaryMin()).isEqualTo(new BigDecimal("220000.00"));
        assertThat(existingPrefs.getSalaryMax()).isEqualTo(new BigDecimal("280000.00"));
        assertThat(existingPrefs.getPreferredLocations()).contains("San Francisco", "New York");
    }

    @Test
    @DisplayName("13. Company profile update persists allowed fields while protected fields remain untampered")
    void testCompanyProfilePersistence_protectedFieldsUntampered() {
        UpdateCompanyProfileRequest updateReq = new UpdateCompanyProfileRequest();
        updateReq.setDescription("Premier enterprise cloud computing and distributed systems engineering.");
        updateReq.setWebsite("https://enterpriselabs.com");
        updateReq.setPhone("+1-415-555-9999");
        updateReq.setCity("San Francisco");
        updateReq.setState("CA");
        updateReq.setCountry("USA");
        doNothing().when(accessPolicyService).enforceCompanyMembership(anyLong(), any());

        CompanyProfileResponse response = companyProfileService.updateCompanyProfile(50L, updateReq, companyMemberPrincipal);

        assertThat(response).isNotNull();
        assertThat(response.getDescription()).contains("Premier enterprise cloud computing");
        assertThat(response.getWebsite()).isEqualTo("https://enterpriselabs.com");

        // Assert entity state
        verify(companyRepository).save(testCompany);
        assertThat(testCompany.getDescription()).contains("Premier enterprise cloud computing");
        assertThat(testCompany.getWebsite()).isEqualTo("https://enterpriselabs.com");

        // Protected fields verificationStatus and deleted MUST remain unaltered
        assertThat(testCompany.getVerificationStatus()).isEqualTo("VERIFIED");
        assertThat(testCompany.getDeleted()).isFalse();
    }

    @Test
    @DisplayName("14. Company-scoped work profile update preserves user account authentication credentials")
    void testCompanyScopedWorkProfile_preservesUserAuthCredentials() {
        UpdateMyCompanyWorkProfileRequest workReq = new UpdateMyCompanyWorkProfileRequest();
        workReq.setTitle("Director of Global Talent Acquisition");
        workReq.setDepartment("People Operations");
        workReq.setWorkEmail("robert.miller.work@enterpriselabs.com");
        workReq.setWorkPhone("+1-415-555-4321");

        CompanyWorkProfileResponse response =
                companyWorkProfileService.updateMyWorkProfile(50L, workReq, companyMemberUser);

        assertThat(response).isNotNull();
        assertThat(response.getTitle()).isEqualTo("Director of Global Talent Acquisition");
        assertThat(response.getWorkEmail()).isEqualTo("robert.miller.work@enterpriselabs.com");

        // Assert company member updated
        verify(companyMemberRepository).save(companyMember);
        assertThat(companyMember.getTitle()).isEqualTo("Director of Global Talent Acquisition");
        assertThat(companyMember.getWorkEmail()).isEqualTo("robert.miller.work@enterpriselabs.com");

        // Critical Security: User login email and role MUST NOT be modified
        assertThat(companyMemberUser.getEmail()).isEqualTo("recruiter@enterprise.com");
        assertThat(companyMemberUser.getRole()).isEqualTo(Role.RECRUITER);
    }
}
