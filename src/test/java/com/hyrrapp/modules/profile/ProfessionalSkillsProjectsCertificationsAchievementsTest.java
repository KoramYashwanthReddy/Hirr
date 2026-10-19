package com.hyrrapp.modules.profile;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.user.controller.ProfileController;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 07: Skills, Projects, Certifications, Achievements and Portfolio Management Tests")
public class ProfessionalSkillsProjectsCertificationsAchievementsTest {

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
    private NotificationService notificationService;
    @Mock
    private ProfileIdentityService profileIdentityService;

    private ProfileServiceImpl profileService;
    private ProfileController profileController;

    private User owner;
    private User otherUser;
    private UserPrincipal ownerPrincipal;
    private UserPrincipal attackerPrincipal;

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
                org.mockito.Mockito.mock(com.hyrrapp.modules.user.repository.UserDocumentRepository.class),
                org.mockito.Mockito.mock(com.hyrrapp.modules.user.repository.UserJobPreferenceRepository.class),
                org.mockito.Mockito.mock(com.hyrrapp.modules.user.repository.UserCareerGoalRepository.class),
                org.mockito.Mockito.mock(com.hyrrapp.modules.user.service.ProfileDocumentStorageService.class),
                notificationService,
                profileIdentityService
        );

        profileController = new ProfileController(profileService);

        owner = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .firstName("John")
                .lastName("Doe")
                .role(Role.USER)
                .build();

        otherUser = User.builder()
                .id(999L)
                .email("attacker@example.com")
                .firstName("Eve")
                .lastName("Hacker")
                .role(Role.USER)
                .build();

        ownerPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("candidate@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        attackerPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("attacker@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        lenient().when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(owner));
        lenient().when(userRepository.findByEmail("attacker@example.com")).thenReturn(Optional.of(otherUser));
    }

    // ==========================================
    // 1. SKILLS MANAGEMENT TESTS
    // ==========================================

    @Test
    @DisplayName("Should successfully add a new skill to user profile")
    void testSaveSkillSuccess() {
        Skill javaGlobal = Skill.builder().id(10L).name("Java").category("Technical").build();
        when(globalSkillRepository.findByNameIgnoreCase("Java")).thenReturn(Optional.of(javaGlobal));
        when(skillRepository.findByUserIdAndSkillId(101L, 10L)).thenReturn(Optional.empty());

        UserSkill savedSkill = UserSkill.builder()
                .id(501L)
                .user(owner)
                .skill(javaGlobal)
                .primary(true)
                .proficiencyLevel("ADVANCED")
                .yearsOfExperience(5.0)
                .verifiedStatus("DECLARED")
                .build();
        when(skillRepository.save(any(UserSkill.class))).thenReturn(savedSkill);

        FullProfileResponse.SkillDTO dto = FullProfileResponse.SkillDTO.builder()
                .skillName("Java")
                .category("Technical")
                .primary(true)
                .proficiencyLevel("ADVANCED")
                .yearsOfExperience(5.0)
                .verifiedStatus("DECLARED")
                .build();

        ResponseEntity<ApiResponse<FullProfileResponse.SkillDTO>> response = profileController.saveSkill(ownerPrincipal, dto);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("Java", response.getBody().getData().getSkillName());
        assertEquals("ADVANCED", response.getBody().getData().getProficiencyLevel());
        assertEquals(5.0, response.getBody().getData().getYearsOfExperience());
        verify(skillRepository, times(1)).save(any(UserSkill.class));
    }

    @Test
    @DisplayName("Should reject blank skill name")
    void testSaveSkillBlankName() {
        FullProfileResponse.SkillDTO dto = FullProfileResponse.SkillDTO.builder()
                .skillName("   ")
                .build();

        assertThrows(BadRequestException.class, () -> profileController.saveSkill(ownerPrincipal, dto));
    }

    @Test
    @DisplayName("Should prevent cross-user update on skills (IDOR)")
    void testCrossUserSkillUpdateIDOR() {
        UserSkill skill = UserSkill.builder()
                .id(501L)
                .user(owner)
                .skill(Skill.builder().id(1L).name("Java").build())
                .build();
        when(skillRepository.findById(501L)).thenReturn(Optional.of(skill));

        FullProfileResponse.SkillDTO updateDto = FullProfileResponse.SkillDTO.builder()
                .id(501L)
                .skillName("Java")
                .proficiencyLevel("EXPERT")
                .build();

        assertThrows(AccessDeniedException.class, () -> profileController.updateSkill(attackerPrincipal, 501L, updateDto));
    }

    @Test
    @DisplayName("Should prevent cross-user deletion on skills (IDOR)")
    void testCrossUserSkillDeleteIDOR() {
        UserSkill skill = UserSkill.builder()
                .id(501L)
                .user(owner)
                .skill(Skill.builder().id(1L).name("Java").build())
                .build();
        when(skillRepository.findById(501L)).thenReturn(Optional.of(skill));

        assertThrows(AccessDeniedException.class, () -> profileController.deleteSkill(attackerPrincipal, 501L));
        verify(skillRepository, never()).delete(any());
    }

    // ==========================================
    // 2. PROJECT MANAGEMENT TESTS
    // ==========================================

    @Test
    @DisplayName("Should successfully create a personal project")
    void testSaveProjectSuccess() {
        UserProject savedProject = UserProject.builder()
                .id(601L)
                .user(owner)
                .name("CareerTrack Backend")
                .startMonth("Jan")
                .startYear(2025)
                .endMonth("Dec")
                .endYear(2025)
                .projectUrl("https://github.com/hyrrapp/careertrack")
                .description("Scalable recruitment platform")
                .skills("Java, Spring Boot, PostgreSQL")
                .build();
        when(projectRepository.save(any(UserProject.class))).thenReturn(savedProject);

        FullProfileResponse.ProjectDTO dto = FullProfileResponse.ProjectDTO.builder()
                .name("CareerTrack Backend")
                .startMonth("Jan")
                .startYear(2025)
                .endMonth("Dec")
                .endYear(2025)
                .projectUrl("https://github.com/hyrrapp/careertrack")
                .description("Scalable recruitment platform")
                .skills("Java, Spring Boot, PostgreSQL")
                .build();

        ResponseEntity<ApiResponse<FullProfileResponse.ProjectDTO>> response = profileController.saveProject(ownerPrincipal, dto);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("CareerTrack Backend", response.getBody().getData().getName());
        assertEquals("https://github.com/hyrrapp/careertrack", response.getBody().getData().getProjectUrl());
    }

    @Test
    @DisplayName("Should reject project when start year is after end year")
    void testProjectInvalidDateRange() {
        FullProfileResponse.ProjectDTO dto = FullProfileResponse.ProjectDTO.builder()
                .name("Time Machine")
                .startYear(2026)
                .endYear(2024)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () -> profileController.saveProject(ownerPrincipal, dto));
        assertTrue(ex.getMessage().contains("start year cannot be after completion year"));
    }

    @Test
    @DisplayName("Should reject unsafe URL schemes in project URLs (XSS/SSRF prevention)")
    void testProjectUnsafeUrlRejection() {
        FullProfileResponse.ProjectDTO dto1 = FullProfileResponse.ProjectDTO.builder()
                .name("Malicious Project")
                .projectUrl("javascript:alert(document.cookie)")
                .build();

        BadRequestException ex1 = assertThrows(BadRequestException.class, () -> profileController.saveProject(ownerPrincipal, dto1));
        assertTrue(ex1.getMessage().contains("Invalid or unsafe URL scheme"));

        FullProfileResponse.ProjectDTO dto2 = FullProfileResponse.ProjectDTO.builder()
                .name("Data Exfiltration Project")
                .projectUrl("data:text/html,<script>evil()</script>")
                .build();

        BadRequestException ex2 = assertThrows(BadRequestException.class, () -> profileController.saveProject(ownerPrincipal, dto2));
        assertTrue(ex2.getMessage().contains("Invalid or unsafe URL scheme"));
    }

    @Test
    @DisplayName("Should prevent cross-user update on projects (IDOR)")
    void testCrossUserProjectUpdateIDOR() {
        UserProject project = UserProject.builder()
                .id(601L)
                .user(owner)
                .name("Owner Project")
                .build();
        when(projectRepository.findById(601L)).thenReturn(Optional.of(project));

        FullProfileResponse.ProjectDTO dto = FullProfileResponse.ProjectDTO.builder()
                .name("Hacked Project")
                .build();

        assertThrows(AccessDeniedException.class, () -> profileController.updateProject(attackerPrincipal, 601L, dto));
    }

    // ==========================================
    // 3. CERTIFICATION MANAGEMENT TESTS
    // ==========================================

    @Test
    @DisplayName("Should successfully create a professional certification")
    void testSaveCertificationSuccess() {
        UserCertification savedCert = UserCertification.builder()
                .id(701L)
                .user(owner)
                .name("AWS Certified Solutions Architect")
                .issuingOrganization("Amazon Web Services")
                .issueYear(2024)
                .expirationYear(2027)
                .credentialId("AWS-123456")
                .credentialUrl("https://aws.amazon.com/verify/123456")
                .build();
        when(certificationRepository.save(any(UserCertification.class))).thenReturn(savedCert);

        FullProfileResponse.CertificationDTO dto = FullProfileResponse.CertificationDTO.builder()
                .name("AWS Certified Solutions Architect")
                .issuingOrganization("Amazon Web Services")
                .issueYear(2024)
                .expirationYear(2027)
                .credentialId("AWS-123456")
                .credentialUrl("https://aws.amazon.com/verify/123456")
                .build();

        ResponseEntity<ApiResponse<FullProfileResponse.CertificationDTO>> response = profileController.saveCertification(ownerPrincipal, dto);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("AWS Certified Solutions Architect", response.getBody().getData().getName());
        assertEquals("https://aws.amazon.com/verify/123456", response.getBody().getData().getCredentialUrl());
    }

    @Test
    @DisplayName("Should reject certification when issue year is after expiration year")
    void testCertificationInvalidDateRange() {
        FullProfileResponse.CertificationDTO dto = FullProfileResponse.CertificationDTO.builder()
                .name("Expired Certification")
                .issuingOrganization("Test Authority")
                .issueYear(2028)
                .expirationYear(2025)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () -> profileController.saveCertification(ownerPrincipal, dto));
        assertTrue(ex.getMessage().contains("Issue year cannot be after expiration year"));
    }

    @Test
    @DisplayName("Should reject unsafe URL in certification credential URL")
    void testCertificationUnsafeUrl() {
        FullProfileResponse.CertificationDTO dto = FullProfileResponse.CertificationDTO.builder()
                .name("Certified Hacker")
                .issuingOrganization("Dark Web")
                .credentialUrl("file:///etc/passwd")
                .build();

        assertThrows(BadRequestException.class, () -> profileController.saveCertification(ownerPrincipal, dto));
    }

    @Test
    @DisplayName("Should prevent cross-user delete on certifications (IDOR)")
    void testCrossUserCertificationDeleteIDOR() {
        UserCertification cert = UserCertification.builder()
                .id(701L)
                .user(owner)
                .name("Owner Cert")
                .issuingOrganization("Org")
                .build();
        when(certificationRepository.findById(701L)).thenReturn(Optional.of(cert));

        assertThrows(AccessDeniedException.class, () -> profileController.deleteCertification(attackerPrincipal, 701L));
        verify(certificationRepository, never()).delete(any());
    }

    // ==========================================
    // 4. ACHIEVEMENTS & PUBLICATIONS TESTS
    // ==========================================

    @Test
    @DisplayName("Should successfully create a user publication with safe URL")
    void testSavePublicationSuccess() {
        UserPublication savedPub = UserPublication.builder()
                .id(801L)
                .user(owner)
                .title("Architecting Resilient Enterprise Microservices")
                .publisher("IEEE Software")
                .publicationUrl("https://ieeexplore.ieee.org/document/12345")
                .build();
        when(publicationRepository.save(any(UserPublication.class))).thenReturn(savedPub);

        FullProfileResponse.PublicationDTO dto = FullProfileResponse.PublicationDTO.builder()
                .title("Architecting Resilient Enterprise Microservices")
                .publisher("IEEE Software")
                .publicationUrl("https://ieeexplore.ieee.org/document/12345")
                .build();

        ResponseEntity<ApiResponse<FullProfileResponse.PublicationDTO>> response = profileController.savePublication(ownerPrincipal, dto);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("Architecting Resilient Enterprise Microservices", response.getBody().getData().getTitle());
        assertEquals("https://ieeexplore.ieee.org/document/12345", response.getBody().getData().getPublicationUrl());
    }

    @Test
    @DisplayName("Should prevent cross-user deletion on publications (IDOR)")
    void testCrossUserPublicationDeleteIDOR() {
        UserPublication pub = UserPublication.builder()
                .id(801L)
                .user(owner)
                .title("Owner Research")
                .build();
        when(publicationRepository.findById(801L)).thenReturn(Optional.of(pub));

        assertThrows(AccessDeniedException.class, () -> profileController.deletePublication(attackerPrincipal, 801L));
        verify(publicationRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Should successfully create a user honor and award")
    void testSaveHonorSuccess() {
        UserHonor savedHonor = UserHonor.builder()
                .id(901L)
                .user(owner)
                .title("Engineer of the Year")
                .issuer("Tech Summit 2025")
                .build();
        when(honorRepository.save(any(UserHonor.class))).thenReturn(savedHonor);

        FullProfileResponse.HonorDTO dto = FullProfileResponse.HonorDTO.builder()
                .title("Engineer of the Year")
                .issuer("Tech Summit 2025")
                .build();

        ResponseEntity<ApiResponse<FullProfileResponse.HonorDTO>> response = profileController.saveHonor(ownerPrincipal, dto);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("Engineer of the Year", response.getBody().getData().getTitle());
    }

    @Test
    @DisplayName("Should prevent cross-user update on honors (IDOR)")
    void testCrossUserHonorUpdateIDOR() {
        UserHonor honor = UserHonor.builder()
                .id(901L)
                .user(owner)
                .title("Owner Award")
                .build();
        when(honorRepository.findById(901L)).thenReturn(Optional.of(honor));

        FullProfileResponse.HonorDTO dto = FullProfileResponse.HonorDTO.builder()
                .title("Stolen Award")
                .build();

        assertThrows(AccessDeniedException.class, () -> profileController.updateHonor(attackerPrincipal, 901L, dto));
    }
}
