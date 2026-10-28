package com.hyrrapp.modules.hiringmanager;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.hiringmanager.controller.HiringManagerController;
import com.hyrrapp.modules.hiringmanager.dto.RequisitionDashboardDto;
import com.hyrrapp.modules.hiringmanager.service.JobRequisitionService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Hiring Manager Controller Tests — Module 33 & Module 13")
class HiringManagerControllerTest {

    private MockMvc mockMvc;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private InterviewEvaluationRepository interviewEvaluationRepository;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private JobRequisitionService jobRequisitionService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @InjectMocks
    private HiringManagerController hiringManagerController;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal hiringManagerPrincipal;
    private User testUser;
    private Company testCompany;
    private CompanyMember testMember;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(hiringManagerController)
                .setCustomArgumentResolvers(new org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver())
                .build();

        hiringManagerPrincipal = UserPrincipal.builder()
                .id(50L)
                .email("hiring.manager@acme.com")
                .role(Role.HIRING_MANAGER)
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(hiringManagerPrincipal, null, hiringManagerPrincipal.getAuthorities())
        );

        testUser = new User();
        testUser.setId(50L);
        testUser.setEmail("hiring.manager@acme.com");
        testUser.setEnabled(true);
        testUser.setRole(Role.HIRING_MANAGER);

        testCompany = new Company();
        testCompany.setId(1L);
        testCompany.setName("Acme Corp");

        testMember = new CompanyMember();
        testMember.setId(10L);
        testMember.setUser(testUser);
        testMember.setCompany(testCompany);
        testMember.setRole(CompanyRole.HIRING_MANAGER);
        testMember.setStatus(CompanyMemberStatus.ACTIVE);

        when(userRepository.findByEmail("hiring.manager@acme.com")).thenReturn(Optional.of(testUser));
        when(companyMemberRepository.findByUserId(50L)).thenReturn(List.of(testMember));
    }

    @Test
    @DisplayName("GET /api/hiring-manager/dashboard — Returns genuine overview stats and pipeline breakdown")
    void getDashboard_ReturnsStatsAndPipeline() throws Exception {
        RequisitionDashboardDto mockDto = RequisitionDashboardDto.builder()
                .openPositions(8L)
                .pendingReviews(4L)
                .totalInterviews(18L)
                .totalCandidates(40L)
                .pipeline(Map.of(
                        "APPLIED", 15L,
                        "SCREENING", 4L,
                        "INTERVIEW", 12L,
                        "OFFER", 2L
                ))
                .build();

        when(jobRequisitionService.getDashboard(eq(1L), any(), any())).thenReturn(mockDto);

        mockMvc.perform(get("/api/hiring-manager/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.openPositions").value(8))
                .andExpect(jsonPath("$.data.pendingReviews").value(4))
                .andExpect(jsonPath("$.data.totalInterviews").value(18))
                .andExpect(jsonPath("$.data.totalCandidates").value(40))
                .andExpect(jsonPath("$.data.pipeline.APPLIED").value(15))
                .andExpect(jsonPath("$.data.pipeline.SCREENING").value(4))
                .andExpect(jsonPath("$.data.pipeline.INTERVIEW").value(12))
                .andExpect(jsonPath("$.data.pipeline.OFFER").value(2));
    }

    @Test
    @DisplayName("GET /api/hiring-manager/positions — Returns paginated active job requisitions")
    void getOpenPositions_ReturnsPagedJobs() throws Exception {
        JobPosting job = JobPosting.builder()
                .id(1L)
                .title("Staff Backend Engineer")
                .status("ACTIVE")
                .location("Hyderabad")
                .build();

        when(jobPostingRepository.searchCompanyJobs(eq(1L), isNull(), eq("ACTIVE"), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));

        mockMvc.perform(get("/api/hiring-manager/positions?page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("Staff Backend Engineer"));
    }

    @Test
    @DisplayName("GET /api/hiring-manager/applications — Returns applications and applies status filter")
    void getApplications_WithStatusFilter() throws Exception {
        JobApplication app = JobApplication.builder()
                .id(101L)
                .companyId(1L)
                .jobTitle("Staff Backend Engineer")
                .companyName("Acme Corp")
                .status(ApplicationStatus.SCREENING)
                .build();

        when(jobApplicationRepository.findByCompanyIdAndStatus(eq(1L), eq(ApplicationStatus.SCREENING), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(app)));

        mockMvc.perform(get("/api/hiring-manager/applications?page=0&size=10&status=SCREENING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(101))
                .andExpect(jsonPath("$.data.content[0].status").value("SCREENING"));
    }

    @Test
    @DisplayName("PUT /api/hiring-manager/applications/{id}/decision — Updates status and notes and invalidates cache")
    void makeHiringDecision_Success() throws Exception {
        JobApplication app = JobApplication.builder()
                .id(101L)
                .companyId(1L)
                .jobTitle("Staff Backend Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .notes("Initial notes")
                .build();

        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(app));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> invocation.getArgument(0));

        HiringManagerController.DecisionRequest request = new HiringManagerController.DecisionRequest();
        request.setStatus(ApplicationStatus.OFFER);
        request.setFeedback("Strong technical bar and culture fit.");

        mockMvc.perform(put("/api/hiring-manager/applications/101/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("OFFER"))
                .andExpect(jsonPath("$.data.notes").value(org.hamcrest.Matchers.containsString("Strong technical bar")));

        verify(cacheInvalidationService).invalidateInterviewPrep(null, null);
    }

    @Test
    @DisplayName("GET /api/hiring-manager/applications/{id}/evaluations — Returns evaluations for application")
    void getApplicationEvaluations_Success() throws Exception {
        JobApplication app = JobApplication.builder().id(101L).companyId(1L).build();
        Interview interview = Interview.builder().id(501L).application(app).build();
        InterviewEvaluation eval = InterviewEvaluation.builder()
                .id(1L)
                .interview(interview)
                .overallScore(new BigDecimal("4.5"))
                .feedback("Excellent problem solving")
                .build();

        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(app));
        when(interviewEvaluationRepository.findAll()).thenReturn(List.of(eval));

        mockMvc.perform(get("/api/hiring-manager/applications/101/evaluations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].overallScore").value(4.5));
    }
}
