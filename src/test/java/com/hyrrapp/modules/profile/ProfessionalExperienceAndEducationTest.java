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
import com.hyrrapp.modules.user.entity.UserEducation;
import com.hyrrapp.modules.user.entity.UserExperience;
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
@DisplayName("Module 06: Professional Experience, Employment History and Education Management Tests")
public class ProfessionalExperienceAndEducationTest {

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

        lenient().when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(owner));
        lenient().when(userRepository.findByEmail("attacker@example.com")).thenReturn(Optional.of(otherUser));
    }

    // ==========================================
    // 1. PROFESSIONAL EXPERIENCE TESTS
    // ==========================================

    @Test
    @DisplayName("1.1 Create experience with valid fields succeeds and persists")
    void createExperience_Success() {
        FullProfileResponse.ExperienceDTO input = FullProfileResponse.ExperienceDTO.builder()
                .title("Senior Java Engineer")
                .companyName("Acme Corp")
                .employmentType("FULL_TIME")
                .location("Bengaluru, India")
                .locationType("HYBRID")
                .currentlyWorking(true)
                .startMonth("January")
                .startYear(2022)
                .description("Designing high-scale distributed backend systems")
                .skills("Java, Spring Boot, PostgreSQL")
                .build();

        when(experienceRepository.save(any(UserExperience.class))).thenAnswer(invocation -> {
            UserExperience saved = invocation.getArgument(0);
            saved.setId(501L);
            return saved;
        });

        FullProfileResponse.ExperienceDTO result = profileService.saveExperience(owner.getEmail(), input);

        assertNotNull(result);
        assertEquals(501L, result.getId());
        assertEquals("Senior Java Engineer", result.getTitle());
        assertEquals("Acme Corp", result.getCompanyName());
        assertTrue(result.getCurrentlyWorking());
        assertNull(result.getEndYear(), "Current position must clear end year");
        verify(experienceRepository).save(any(UserExperience.class));
    }

    @Test
    @DisplayName("1.2 Create experience fails if title or company name is missing")
    void createExperience_ValidationFailures() {
        FullProfileResponse.ExperienceDTO noTitle = FullProfileResponse.ExperienceDTO.builder()
                .title("   ")
                .companyName("Acme Corp")
                .build();

        assertThrows(BadRequestException.class, () -> profileService.saveExperience(owner.getEmail(), noTitle));

        FullProfileResponse.ExperienceDTO noCompany = FullProfileResponse.ExperienceDTO.builder()
                .title("Lead Architect")
                .companyName("")
                .build();

        assertThrows(BadRequestException.class, () -> profileService.saveExperience(owner.getEmail(), noCompany));
    }

    @Test
    @DisplayName("1.3 Experience date validation: start year cannot exceed end year")
    void createExperience_DateValidation_YearConflict() {
        FullProfileResponse.ExperienceDTO invalidYears = FullProfileResponse.ExperienceDTO.builder()
                .title("Software Engineer")
                .companyName("Tech Innovators")
                .currentlyWorking(false)
                .startYear(2024)
                .endYear(2022)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> profileService.saveExperience(owner.getEmail(), invalidYears));
        assertTrue(ex.getMessage().contains("Start year cannot be after end year"));
    }

    @Test
    @DisplayName("1.4 Experience date validation: start month cannot be after end month in the same year")
    void createExperience_DateValidation_MonthConflict() {
        FullProfileResponse.ExperienceDTO invalidMonths = FullProfileResponse.ExperienceDTO.builder()
                .title("Software Engineer")
                .companyName("Tech Innovators")
                .currentlyWorking(false)
                .startYear(2023)
                .startMonth("September")
                .endYear(2023)
                .endMonth("March")
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> profileService.saveExperience(owner.getEmail(), invalidMonths));
        assertTrue(ex.getMessage().contains("Start month cannot be after end month in the same year"));
    }

    @Test
    @DisplayName("1.5 IDOR Prevention: User cannot update another user's experience record")
    void updateExperience_IdorForbidden() {
        UserExperience otherExp = UserExperience.builder()
                .id(777L)
                .user(otherUser)
                .title("VP of Engineering")
                .companyName("SecureBank")
                .startYear(2020)
                .build();

        when(experienceRepository.findById(777L)).thenReturn(Optional.of(otherExp));

        FullProfileResponse.ExperienceDTO hijackAttempt = FullProfileResponse.ExperienceDTO.builder()
                .id(777L)
                .title("Hacked Title")
                .companyName("Hacked Corp")
                .build();

        assertThrows(AccessDeniedException.class,
                () -> profileService.saveExperience(owner.getEmail(), hijackAttempt));

        verify(experienceRepository, never()).save(any(UserExperience.class));
    }

    @Test
    @DisplayName("1.6 IDOR Prevention: User cannot delete another user's experience record")
    void deleteExperience_IdorForbidden() {
        UserExperience otherExp = UserExperience.builder()
                .id(777L)
                .user(otherUser)
                .title("VP of Engineering")
                .companyName("SecureBank")
                .build();

        when(experienceRepository.findById(777L)).thenReturn(Optional.of(otherExp));

        assertThrows(AccessDeniedException.class,
                () -> profileService.deleteExperience(owner.getEmail(), 777L));

        verify(experienceRepository, never()).delete(any(UserExperience.class));
    }

    @Test
    @DisplayName("1.7 Experience list returns records in deterministic order")
    void getExperiences_OrderedList() {
        UserExperience exp1 = UserExperience.builder().id(1L).user(owner).title("Lead").companyName("A").startYear(2023).build();
        UserExperience exp2 = UserExperience.builder().id(2L).user(owner).title("Junior").companyName("B").startYear(2019).build();

        when(experienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(List.of(exp1, exp2));

        List<FullProfileResponse.ExperienceDTO> list = profileService.getExperiences(owner.getEmail());

        assertThat(list).hasSize(2);
        assertThat(list.get(0).getStartYear()).isEqualTo(2023);
        assertThat(list.get(1).getStartYear()).isEqualTo(2019);
    }

    // ==========================================
    // 2. EDUCATION MANAGEMENT TESTS
    // ==========================================

    @Test
    @DisplayName("2.1 Create education with valid fields succeeds and persists")
    void createEducation_Success() {
        FullProfileResponse.EducationDTO input = FullProfileResponse.EducationDTO.builder()
                .school("Indian Institute of Science")
                .degree("Master of Technology")
                .fieldOfStudy("Computer Science")
                .startYear(2018)
                .endYear(2020)
                .grade("9.4 CGPA")
                .activities("AI Robotics Lab, IEEE Student Chair")
                .description("Specialized in distributed systems and consensus algorithms")
                .build();

        when(educationRepository.save(any(UserEducation.class))).thenAnswer(invocation -> {
            UserEducation saved = invocation.getArgument(0);
            saved.setId(601L);
            return saved;
        });

        FullProfileResponse.EducationDTO result = profileService.saveEducation(owner.getEmail(), input);

        assertNotNull(result);
        assertEquals(601L, result.getId());
        assertEquals("Indian Institute of Science", result.getSchool());
        assertEquals("Master of Technology", result.getDegree());
        assertEquals("Computer Science", result.getFieldOfStudy());
        assertEquals(2018, result.getStartYear());
        assertEquals(2020, result.getEndYear());
        verify(educationRepository).save(any(UserEducation.class));
    }

    @Test
    @DisplayName("2.2 Create education fails if school/institution name is missing")
    void createEducation_MissingSchool_ThrowsBadRequest() {
        FullProfileResponse.EducationDTO input = FullProfileResponse.EducationDTO.builder()
                .school("   ")
                .degree("Bachelor of Science")
                .build();

        assertThrows(BadRequestException.class, () -> profileService.saveEducation(owner.getEmail(), input));
    }

    @Test
    @DisplayName("2.3 Education date validation: start year cannot be after completion year")
    void createEducation_StartAfterEnd_ThrowsBadRequest() {
        FullProfileResponse.EducationDTO input = FullProfileResponse.EducationDTO.builder()
                .school("National University")
                .degree("B.Tech")
                .startYear(2025)
                .endYear(2021)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> profileService.saveEducation(owner.getEmail(), input));
        assertTrue(ex.getMessage().contains("Start year cannot be after completion year"));
    }

    @Test
    @DisplayName("2.4 IDOR Prevention: User cannot update another user's education record")
    void updateEducation_IdorForbidden() {
        UserEducation otherEdu = UserEducation.builder()
                .id(888L)
                .user(otherUser)
                .school("Oxford University")
                .degree("DPhil")
                .startYear(2015)
                .endYear(2019)
                .build();

        when(educationRepository.findById(888L)).thenReturn(Optional.of(otherEdu));

        FullProfileResponse.EducationDTO hijackAttempt = FullProfileResponse.EducationDTO.builder()
                .id(888L)
                .school("Fake University")
                .build();

        assertThrows(AccessDeniedException.class,
                () -> profileService.saveEducation(owner.getEmail(), hijackAttempt));

        verify(educationRepository, never()).save(any(UserEducation.class));
    }

    @Test
    @DisplayName("2.5 IDOR Prevention: User cannot delete another user's education record")
    void deleteEducation_IdorForbidden() {
        UserEducation otherEdu = UserEducation.builder()
                .id(888L)
                .user(otherUser)
                .school("Oxford University")
                .build();

        when(educationRepository.findById(888L)).thenReturn(Optional.of(otherEdu));

        assertThrows(AccessDeniedException.class,
                () -> profileService.deleteEducation(owner.getEmail(), 888L));

        verify(educationRepository, never()).delete(any(UserEducation.class));
    }

    // ==========================================
    // 3. CONTROLLER & SECURITY REST ENDPOINT TESTS
    // ==========================================

    @Test
    @DisplayName("3.1 Controller GET and POST endpoints resolve principal securely")
    void controllerEndpoints_ResolveCallerFromSecurityContext() {
        UserExperience exp = UserExperience.builder().id(11L).user(owner).title("Tech Lead").companyName("Global Tech").startYear(2021).build();
        when(experienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(List.of(exp));

        ResponseEntity<ApiResponse<List<FullProfileResponse.ExperienceDTO>>> expResponse =
                profileController.getExperiences(ownerPrincipal);

        assertNotNull(expResponse);
        assertEquals(200, expResponse.getStatusCode().value());
        assertEquals(1, expResponse.getBody().getData().size());
        assertEquals("Tech Lead", expResponse.getBody().getData().get(0).getTitle());

        UserEducation edu = UserEducation.builder().id(22L).user(owner).school("Delhi University").degree("B.Sc").startYear(2017).endYear(2020).build();
        when(educationRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(List.of(edu));

        ResponseEntity<ApiResponse<List<FullProfileResponse.EducationDTO>>> eduResponse =
                profileController.getEducations(ownerPrincipal);

        assertNotNull(eduResponse);
        assertEquals(200, eduResponse.getStatusCode().value());
        assertEquals(1, eduResponse.getBody().getData().size());
        assertEquals("Delhi University", eduResponse.getBody().getData().get(0).getSchool());
    }

    @Test
    @DisplayName("3.2 Controller DELETE returns 200 OK after successful owner deletion")
    void controllerDelete_Success() {
        UserExperience exp = UserExperience.builder().id(99L).user(owner).title("Intern").companyName("Startup").build();
        when(experienceRepository.findById(99L)).thenReturn(Optional.of(exp));

        ResponseEntity<ApiResponse<Void>> deleteResp = profileController.deleteExperience(ownerPrincipal, 99L);
        assertNotNull(deleteResp);
        assertEquals(200, deleteResp.getStatusCode().value());
        verify(experienceRepository).delete(exp);
    }
}
