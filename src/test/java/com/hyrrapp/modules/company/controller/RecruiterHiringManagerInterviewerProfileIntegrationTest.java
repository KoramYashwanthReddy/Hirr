package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.UpdateMyCompanyWorkProfileRequest;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.Department;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.DepartmentRepository;
import com.hyrrapp.modules.company.service.CompanyActivityLogService;
import com.hyrrapp.modules.company.service.impl.CompanyWorkProfileServiceImpl;
import com.hyrrapp.modules.preference.entity.UserPreference;
import com.hyrrapp.modules.preference.repository.UserPreferenceRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RecruiterHiringManagerInterviewerProfileIntegrationTest {

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private CompanyActivityLogService activityLogService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserPreferenceRepository userPreferenceRepository;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private User recruiterUser;
    private UserPrincipal recruiterPrincipal;

    private User interviewerUser;
    private UserPrincipal interviewerPrincipal;

    private User hiringManagerUser;
    private UserPrincipal hiringManagerPrincipal;

    private Company companyA;
    private Company companyB;

    private CompanyMember recruiterMember;
    private CompanyMember interviewerMember;
    private CompanyMember hmMember;

    private UserPrincipal activePrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        CompanyWorkProfileServiceImpl service = new CompanyWorkProfileServiceImpl(
                companyMemberRepository,
                departmentRepository,
                userProfileRepository,
                activityLogService
        );
        service.setUserPreferenceRepository(userPreferenceRepository);

        CompanyWorkProfileController controller = new CompanyWorkProfileController(service, userRepository);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter,
                                                  ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest,
                                                  WebDataBinderFactory binderFactory) {
                        return activePrincipal;
                    }
                })
                .build();

        // Setup Companies
        companyA = Company.builder()
                .id(100L)
                .name("Acme Enterprise")
                .logoUrl("https://static.acme.com/logo.png")
                .build();

        companyB = Company.builder()
                .id(200L)
                .name("Globex Corp")
                .logoUrl("https://static.globex.com/logo.png")
                .build();

        // Setup Recruiter
        recruiterUser = User.builder()
                .id(10L)
                .email("recruiter@acme.com")
                .name("Alice Recruiter")
                .role(Role.USER)
                .build();
        recruiterPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("recruiter@acme.com")
                .role(Role.USER)
                .build();

        recruiterMember = CompanyMember.builder()
                .id(101L)
                .user(recruiterUser)
                .company(companyA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Senior Technical Recruiter")
                .department("Talent Acquisition")
                .workEmail("alice.recruiting@acme.com")
                .phone("+1-555-0101")
                .location("San Francisco, CA")
                .timeZone("America/Los_Angeles")
                .skills("Technical Sourcing, Full-Cycle Recruiting, Executive Search")
                .about("Passionate about scaling high-performing distributed engineering teams.")
                .employmentType("FULL_TIME")
                .joinedAt(LocalDateTime.now().minusMonths(6))
                .lastActive(LocalDateTime.now())
                .build();

        // Setup Interviewer
        interviewerUser = User.builder()
                .id(20L)
                .email("interviewer@acme.com")
                .name("Bob Interviewer")
                .role(Role.USER)
                .build();
        interviewerPrincipal = UserPrincipal.builder()
                .id(20L)
                .email("interviewer@acme.com")
                .role(Role.USER)
                .build();

        interviewerMember = CompanyMember.builder()
                .id(201L)
                .user(interviewerUser)
                .company(companyA)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Staff Systems Architect")
                .department("Core Infrastructure")
                .workEmail("bob.eval@acme.com")
                .phone("+1-555-0202")
                .location("Seattle, WA")
                .timeZone("America/Los_Angeles")
                .skills("Java 21, Spring Boot, Microservices, System Architecture, Distributed Systems")
                .about("Bar raiser for backend architecture and concurrency assessment.")
                .employmentType("FULL_TIME")
                .joinedAt(LocalDateTime.now().minusYears(1))
                .lastActive(LocalDateTime.now())
                .build();

        // Setup Hiring Manager
        hiringManagerUser = User.builder()
                .id(30L)
                .email("hiringmanager@acme.com")
                .name("Carol Manager")
                .role(Role.USER)
                .build();
        hiringManagerPrincipal = UserPrincipal.builder()
                .id(30L)
                .email("hiringmanager@acme.com")
                .role(Role.USER)
                .build();

        hmMember = CompanyMember.builder()
                .id(301L)
                .user(hiringManagerUser)
                .company(companyA)
                .role(CompanyRole.HIRING_MANAGER)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Director of Engineering")
                .department("Cloud Services")
                .workEmail("carol.lead@acme.com")
                .phone("+1-555-0303")
                .location("Austin, TX")
                .timeZone("America/Chicago")
                .experience("12+ years building enterprise SaaS and leading global teams")
                .skills("Strategic Leadership, Cloud Architecture, Talent Development")
                .linkedinUrl("https://linkedin.com/in/carol-manager")
                .githubUrl("https://github.com/carol-mgr")
                .websiteUrl("https://carolmanager.dev")
                .about("Fostering engineering excellence and continuous learning.")
                .employmentType("FULL_TIME")
                .joinedAt(LocalDateTime.now().minusYears(2))
                .lastActive(LocalDateTime.now())
                .build();
    }

    // ==========================================
    // RECRUITER TESTS
    // ==========================================

    @Test
    @DisplayName("Recruiter: GET /api/recruiter/profile loads authentic personal and company work profile")
    void recruiter_getProfile_success() throws Exception {
        activePrincipal = recruiterPrincipal;
        when(userRepository.findById(10L)).thenReturn(Optional.of(recruiterUser));
        when(companyMemberRepository.findByUserId(10L)).thenReturn(List.of(recruiterMember));

        UserProfile recruiterProfile = UserProfile.builder()
                .firstName("Alice")
                .lastName("Recruiter")
                .profilePhotoUrl("https://static.acme.com/alice.jpg")
                .build();
        when(userProfileRepository.findByUserId(10L)).thenReturn(Optional.of(recruiterProfile));

        mockMvc.perform(get("/api/recruiter/profile")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.personalName", is("Alice Recruiter")))
                .andExpect(jsonPath("$.data.personalEmail", is("recruiter@acme.com")))
                .andExpect(jsonPath("$.data.personalAvatarUrl", is("https://static.acme.com/alice.jpg")))
                .andExpect(jsonPath("$.data.role", is("RECRUITER")))
                .andExpect(jsonPath("$.data.title", is("Senior Technical Recruiter")))
                .andExpect(jsonPath("$.data.department", is("Talent Acquisition")))
                .andExpect(jsonPath("$.data.workEmail", is("alice.recruiting@acme.com")))
                .andExpect(jsonPath("$.data.workPhone", is("+1-555-0101")))
                .andExpect(jsonPath("$.data.location", is("San Francisco, CA")))
                .andExpect(jsonPath("$.data.timeZone", is("America/Los_Angeles")))
                .andExpect(jsonPath("$.data.skills", hasItems("Technical Sourcing", "Full-Cycle Recruiting", "Executive Search")))
                .andExpect(jsonPath("$.data.companyName", is("Acme Enterprise")));
    }

    @Test
    @DisplayName("Recruiter: PUT /api/recruiter/profile updates authorized fields and does not overwrite personal email")
    void recruiter_updateProfile_persistsAuthorizedFields() throws Exception {
        activePrincipal = recruiterPrincipal;
        when(userRepository.findById(10L)).thenReturn(Optional.of(recruiterUser));
        when(companyMemberRepository.findByUserId(10L)).thenReturn(List.of(recruiterMember));
        when(companyMemberRepository.findByUserIdAndCompanyId(10L, 100L)).thenReturn(Optional.of(recruiterMember));
        when(companyMemberRepository.save(any(CompanyMember.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateMyCompanyWorkProfileRequest request = UpdateMyCompanyWorkProfileRequest.builder()
                .title("Lead Talent Partner")
                .department("Global Talent Acquisition")
                .workEmail("alice.lead@acme.com")
                .workPhone("+1-555-9999")
                .location("Remote - US")
                .timeZone("America/New_York")
                .skills(List.of("Executive Search", "Compensation Advisory", "DEI Strategy"))
                .about("Updated recruiting philosophy and executive talent partner focus.")
                .build();

        mockMvc.perform(put("/api/recruiter/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.title", is("Lead Talent Partner")))
                .andExpect(jsonPath("$.data.department", is("Global Talent Acquisition")))
                .andExpect(jsonPath("$.data.workEmail", is("alice.lead@acme.com")))
                .andExpect(jsonPath("$.data.workPhone", is("+1-555-9999")))
                .andExpect(jsonPath("$.data.location", is("Remote - US")))
                .andExpect(jsonPath("$.data.skills", hasItems("Executive Search", "Compensation Advisory", "DEI Strategy")))
                // Primary personal email remains unchanged
                .andExpect(jsonPath("$.data.personalEmail", is("recruiter@acme.com")));

        verify(companyMemberRepository).save(argThat(m ->
                m.getTitle().equals("Lead Talent Partner") &&
                m.getWorkEmail().equals("alice.lead@acme.com") &&
                m.getPhone().equals("+1-555-9999")
        ));
        verify(activityLogService).logActivity(eq(100L), eq(recruiterUser), eq("WORK_PROFILE_UPDATED"), anyString(), anyString(), anyString(), anyString());
    }

    // ==========================================
    // INTERVIEWER TESTS
    // ==========================================

    @Test
    @DisplayName("Interviewer: GET /api/interviewer/profile retrieves interviewer work profile and evaluation skills")
    void interviewer_getProfile_success() throws Exception {
        activePrincipal = interviewerPrincipal;
        when(userRepository.findById(20L)).thenReturn(Optional.of(interviewerUser));
        when(companyMemberRepository.findByUserId(20L)).thenReturn(List.of(interviewerMember));

        mockMvc.perform(get("/api/interviewer/profile")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.personalName", is("Bob Interviewer")))
                .andExpect(jsonPath("$.data.role", is("INTERVIEWER")))
                .andExpect(jsonPath("$.data.title", is("Staff Systems Architect")))
                .andExpect(jsonPath("$.data.skills", hasItems("Java 21", "Spring Boot", "Microservices", "System Architecture")))
                .andExpect(jsonPath("$.data.about", containsString("Bar raiser for backend architecture")));
    }

    @Test
    @DisplayName("Interviewer: PUT /api/interviewer/profile persists updated evaluation domains and contact")
    void interviewer_updateProfile_persistsSuccessfully() throws Exception {
        activePrincipal = interviewerPrincipal;
        when(userRepository.findById(20L)).thenReturn(Optional.of(interviewerUser));
        when(companyMemberRepository.findByUserId(20L)).thenReturn(List.of(interviewerMember));
        when(companyMemberRepository.findByUserIdAndCompanyId(20L, 100L)).thenReturn(Optional.of(interviewerMember));
        when(companyMemberRepository.save(any(CompanyMember.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateMyCompanyWorkProfileRequest request = UpdateMyCompanyWorkProfileRequest.builder()
                .title("Principal Evaluator & Architect")
                .location("Seattle, WA (Hybrid)")
                .skills(List.of("Distributed Systems", "Kubernetes", "High-Throughput Architecture"))
                .about("Lead panelist for senior backend and infrastructure engineering candidates.")
                .build();

        mockMvc.perform(put("/api/interviewer/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.title", is("Principal Evaluator & Architect")))
                .andExpect(jsonPath("$.data.location", is("Seattle, WA (Hybrid)")))
                .andExpect(jsonPath("$.data.skills", hasItems("Distributed Systems", "Kubernetes", "High-Throughput Architecture")))
                .andExpect(jsonPath("$.data.about", containsString("Lead panelist for senior backend")));

        verify(companyMemberRepository).save(argThat(m ->
                m.getTitle().equals("Principal Evaluator & Architect") &&
                m.getSkills().contains("Distributed Systems")
        ));
    }

    // ==========================================
    // HIRING MANAGER TESTS
    // ==========================================

    @Test
    @DisplayName("Hiring Manager: GET /api/hiring-manager/profile retrieves leadership background and work social links")
    void hiringManager_getProfile_success() throws Exception {
        activePrincipal = hiringManagerPrincipal;
        when(userRepository.findById(30L)).thenReturn(Optional.of(hiringManagerUser));
        when(companyMemberRepository.findByUserId(30L)).thenReturn(List.of(hmMember));

        mockMvc.perform(get("/api/hiring-manager/profile")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.personalName", is("Carol Manager")))
                .andExpect(jsonPath("$.data.role", is("HIRING_MANAGER")))
                .andExpect(jsonPath("$.data.experience", is("12+ years building enterprise SaaS and leading global teams")))
                .andExpect(jsonPath("$.data.linkedinUrl", is("https://linkedin.com/in/carol-manager")))
                .andExpect(jsonPath("$.data.githubUrl", is("https://github.com/carol-mgr")))
                .andExpect(jsonPath("$.data.websiteUrl", is("https://carolmanager.dev")));
    }

    @Test
    @DisplayName("Hiring Manager: PUT /api/hiring-manager/profile persists leadership updates and social URLs")
    void hiringManager_updateProfile_persistsLeadershipAndSocials() throws Exception {
        activePrincipal = hiringManagerPrincipal;
        when(userRepository.findById(30L)).thenReturn(Optional.of(hiringManagerUser));
        when(companyMemberRepository.findByUserId(30L)).thenReturn(List.of(hmMember));
        when(companyMemberRepository.findByUserIdAndCompanyId(30L, 100L)).thenReturn(Optional.of(hmMember));
        when(companyMemberRepository.save(any(CompanyMember.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateMyCompanyWorkProfileRequest request = UpdateMyCompanyWorkProfileRequest.builder()
                .title("VP of Engineering")
                .department("Cloud & Core Infrastructure")
                .experience("15+ years scaling tier-1 engineering organizations globally")
                .skills(List.of("Organizational Scaling", "Engineering Leadership", "Cloud Infrastructure"))
                .linkedinUrl("https://linkedin.com/in/carol-vp")
                .websiteUrl("https://carolvp.io")
                .about("Committed to building inclusive, high-autonomy engineering teams.")
                .build();

        mockMvc.perform(put("/api/hiring-manager/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.title", is("VP of Engineering")))
                .andExpect(jsonPath("$.data.department", is("Cloud & Core Infrastructure")))
                .andExpect(jsonPath("$.data.experience", is("15+ years scaling tier-1 engineering organizations globally")))
                .andExpect(jsonPath("$.data.linkedinUrl", is("https://linkedin.com/in/carol-vp")))
                .andExpect(jsonPath("$.data.websiteUrl", is("https://carolvp.io")));

        verify(companyMemberRepository).save(argThat(m ->
                m.getTitle().equals("VP of Engineering") &&
                m.getExperience().contains("15+ years") &&
                m.getLinkedinUrl().equals("https://linkedin.com/in/carol-vp")
        ));
    }

    // ==========================================
    // MULTI-COMPANY CONTEXT & IDOR ISOLATION TESTS
    // ==========================================

    @Test
    @DisplayName("Context: User with multiple memberships resolves to activeCompany context when set in preferences")
    void multiCompanyUser_resolvesActiveCompanyContextPreference() throws Exception {
        activePrincipal = interviewerPrincipal;
        when(userRepository.findById(20L)).thenReturn(Optional.of(interviewerUser));

        CompanyMember memberInCompanyB = CompanyMember.builder()
                .id(202L)
                .user(interviewerUser)
                .company(companyB)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Advisory Interviewer")
                .department("Globex Architecture")
                .build();

        // User belongs to both Company A and Company B
        when(companyMemberRepository.findByUserId(20L)).thenReturn(List.of(interviewerMember, memberInCompanyB));

        // User has activeCompanyId set to Company B (200L)
        UserPreference pref = UserPreference.builder()
                .user(interviewerUser)
                .activeCompanyId(200L)
                .build();
        when(userPreferenceRepository.findByUserId(20L)).thenReturn(Optional.of(pref));

        mockMvc.perform(get("/api/interviewer/profile")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.companyId", is(200)))
                .andExpect(jsonPath("$.data.companyName", is("Globex Corp")))
                .andExpect(jsonPath("$.data.title", is("Advisory Interviewer")));
    }

    @Test
    @DisplayName("Isolation: User with no active company memberships calling profile endpoint returns 404")
    void profile_noMemberships_returnsNotFound() throws Exception {
        activePrincipal = recruiterPrincipal;
        when(userRepository.findById(10L)).thenReturn(Optional.of(recruiterUser));
        when(companyMemberRepository.findByUserId(10L)).thenReturn(List.of());

        mockMvc.perform(get("/api/recruiter/profile")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.message", containsString("No active company memberships found")));
    }

    @Test
    @DisplayName("Security: Suspended membership cannot update work profile (403 Forbidden)")
    void profile_inactiveMembershipUpdate_denied() throws Exception {
        activePrincipal = recruiterPrincipal;
        when(userRepository.findById(10L)).thenReturn(Optional.of(recruiterUser));

        CompanyMember suspendedMember = CompanyMember.builder()
                .id(101L)
                .user(recruiterUser)
                .company(companyA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.SUSPENDED)
                .build();

        when(companyMemberRepository.findByUserIdAndCompanyId(10L, 100L)).thenReturn(Optional.of(suspendedMember));

        UpdateMyCompanyWorkProfileRequest request = UpdateMyCompanyWorkProfileRequest.builder()
                .title("Should Fail")
                .build();

        mockMvc.perform(put("/api/company/100/work-profile/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.message", containsString("Access denied")));

        verify(companyMemberRepository, never()).save(any());
    }

    @Test
    @DisplayName("Validation: Invalid work email format rejected with 400 Bad Request")
    void profile_invalidEmailFormat_rejected() throws Exception {
        activePrincipal = recruiterPrincipal;

        UpdateMyCompanyWorkProfileRequest invalidRequest = UpdateMyCompanyWorkProfileRequest.builder()
                .workEmail("not-a-valid-email-format")
                .build();

        mockMvc.perform(put("/api/recruiter/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }
}
