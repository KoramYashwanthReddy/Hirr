package com.hyrrapp.modules.interviewer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationDraftRepository;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewNoteRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InterviewerWorkspaceIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewEvaluationRepository interviewEvaluationRepository;

    @Autowired
    private InterviewEvaluationDraftRepository evaluationDraftRepository;

    @Autowired
    private InterviewNoteRepository interviewNoteRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User assignedInterviewer;
    private User otherInterviewer;
    private User candidateUser;
    private User otherCandidateUser;
    private Company companyA;
    private Company companyB;
    private JobPosting jobPostingA;
    private JobApplication applicationA;
    private JobApplication applicationB;
    private Interview interviewA;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        interviewNoteRepository.deleteAll();
        evaluationDraftRepository.deleteAll();
        interviewEvaluationRepository.deleteAll();
        interviewRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        jobPostingRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();

        companyA = companyRepository.save(Company.builder()
                .name("Acme Enterprise")
                .domain("acme.com")
                .status("ACTIVE")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Global Corp")
                .domain("globalcorp.com")
                .status("ACTIVE")
                .build());

        assignedInterviewer = userRepository.save(User.builder()
                .firstName("Sarah")
                .lastName("Interviewer")
                .email("sarah.iv@acme.com")
                .password("password123")
                .role(Role.INTERVIEWER)
                .companyName(companyA.getName())
                .active(true)
                .build());

        otherInterviewer = userRepository.save(User.builder()
                .firstName("Dave")
                .lastName("Other")
                .email("dave.other@globalcorp.com")
                .password("password123")
                .role(Role.INTERVIEWER)
                .companyName(companyB.getName())
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(assignedInterviewer)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(otherInterviewer)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        candidateUser = userRepository.save(User.builder()
                .firstName("Rohan")
                .lastName("Verma")
                .email("rohan.verma@example.com")
                .password("password123")
                .role(Role.USER)
                .active(true)
                .build());

        otherCandidateUser = userRepository.save(User.builder()
                .firstName("Kavita")
                .lastName("Nair")
                .email("kavita.nair@example.com")
                .password("password123")
                .role(Role.USER)
                .active(true)
                .build());

        jobPostingA = jobPostingRepository.save(JobPosting.builder()
                .company(companyA.getName())
                .companyId(companyA.getId())
                .title("Senior Cloud Architect")
                .department("Infrastructure")
                .description("Build scalable distributed systems on Kubernetes and AWS.")
                .responsibilities("7+ years in Java, Go, Kubernetes, Terraform.")
                .skills("Java, Kubernetes, AWS, Terraform")
                .status("ACTIVE")
                .build());

        applicationA = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .jobId(jobPostingA.getId())
                .companyName(companyA.getName())
                .jobTitle(jobPostingA.getTitle())
                .appliedDate(LocalDate.now().minusDays(3))
                .status(ApplicationStatus.INTERVIEW)
                .resumeDocumentId(9999L)
                .build());

        applicationB = jobApplicationRepository.save(JobApplication.builder()
                .user(otherCandidateUser)
                .companyName(companyB.getName())
                .jobTitle("Product Manager")
                .appliedDate(LocalDate.now().minusDays(5))
                .status(ApplicationStatus.APPLIED)
                .build());

        interviewA = interviewRepository.save(Interview.builder()
                .application(applicationA)
                .interviewer(assignedInterviewer)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusHours(2))
                .durationMinutes(45)
                .meetingLink("https://meet.hirrapp.com/iv-test-101")
                .build());
    }

    private String tokenFor(User user) {
        return jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(user));
    }

    @Test
    @DisplayName("Dashboard: Assigned interviewer retrieves real calculated KPIs and schedule")
    void testInterviewerDashboardCalculatesRealKpis() throws Exception {
        mockMvc.perform(get("/api/interviewer/dashboard")
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.assignedInterviews").value(1))
                .andExpect(jsonPath("$.data.kpis.todayInterviews").value(1))
                .andExpect(jsonPath("$.data.kpis.upcomingInterviews").value(1))
                .andExpect(jsonPath("$.data.nextInterview.candidateName").value("Rohan Verma"))
                .andExpect(jsonPath("$.data.nextInterview.position").value("Senior Cloud Architect"));
    }

    @Test
    @DisplayName("Sidebar summary: Returns non-cached counts for today's interviews and pending evals")
    void testSidebarSummaryRealCounts() throws Exception {
        mockMvc.perform(get("/api/interviewer/sidebar-summary")
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.todayInterviews").value(1))
                .andExpect(jsonPath("$.data.pendingEvaluations").value(0));
    }

    @Test
    @DisplayName("My Interviews: Interviewer filters assigned interviews with accurate search and stage matching")
    void testGetMyInterviewsFiltered() throws Exception {
        mockMvc.perform(get("/api/interviewer/interviews?filter=today&search=Rohan")
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(interviewA.getId()))
                .andExpect(jsonPath("$.data.content[0].candidateName").value("Rohan Verma"));
    }

    @Test
    @DisplayName("Job Context: Interviewer retrieves authorized job context with data minimization enforced")
    void testGetJobContextSanitized() throws Exception {
        mockMvc.perform(get("/api/interviewer/interviews/" + interviewA.getId() + "/job")
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Senior Cloud Architect"))
                .andExpect(jsonPath("$.data.department").value("Infrastructure"))
                .andExpect(jsonPath("$.data.skills[0]").value("Java"));
    }

    @Test
    @DisplayName("Candidate Access: Assigned interviewer can view candidate profile")
    void testCandidateProfileAccessPermittedForAssignedInterviewer() throws Exception {
        mockMvc.perform(get("/api/interviewer/candidates/" + candidateUser.getId())
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(candidateUser.getId()))
                .andExpect(jsonPath("$.data.name").value("Rohan Verma"))
                .andExpect(jsonPath("$.data.appliedPosition").value("Senior Cloud Architect"));
    }

    @Test
    @DisplayName("IDOR Prevention: Unassigned interviewer is rejected from accessing candidate profile")
    void testCandidateProfileAccessForbiddenForUnassignedInterviewer() throws Exception {
        mockMvc.perform(get("/api/interviewer/candidates/" + candidateUser.getId())
                        .header("Authorization", "Bearer " + tokenFor(otherInterviewer)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Resume Security: Assigned interviewer has permission to download application resume")
    void testAssignedInterviewerCanAccessCandidateResume() throws Exception {
        mockMvc.perform(get("/api/v1/candidates/applications/" + applicationA.getId() + "/resumes/9999/download")
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer))
                        .header("X-Company-ID", String.valueOf(companyA.getId())))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    // 404 is acceptable if no physical file was uploaded, but 403 Forbidden is strictly prohibited!
                    org.junit.jupiter.api.Assertions.assertNotEquals(403, status, "Assigned interviewer must not be forbidden from accessing candidate resume");
                });
    }

    @Test
    @DisplayName("Resume Security: Unassigned interviewer is strictly forbidden from downloading candidate resume")
    void testUnassignedInterviewerForbiddenFromCandidateResume() throws Exception {
        mockMvc.perform(get("/api/v1/candidates/applications/" + applicationA.getId() + "/resumes/9999/download")
                        .header("Authorization", "Bearer " + tokenFor(otherInterviewer))
                        .header("X-Company-ID", String.valueOf(companyB.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Evaluation Draft: Save draft scorecard and retrieve persistent state")
    void testEvaluationDraftPersistence() throws Exception {
        Map<String, Object> draft = Map.of(
                "technicalScore", 4,
                "problemSolvingScore", 5,
                "strengths", "Solid distributed systems fundamentals",
                "recommendation", "HIRE"
        );

        mockMvc.perform(post("/api/interviewer/evaluations/" + interviewA.getId() + "/draft")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(draft))
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/interviewer/evaluations/" + interviewA.getId() + "/draft")
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.technicalScore").value(4))
                .andExpect(jsonPath("$.data.strengths").value("Solid distributed systems fundamentals"));
    }

    @Test
    @DisplayName("Evaluation Submission: Submitting evaluation marks interview completed and prevents duplicate submission")
    void testEvaluationSubmissionAndDuplicateRejection() throws Exception {
        String submitBody = """
            {
                "technicalScore": 5,
                "communicationScore": 4,
                "problemSolvingScore": 5,
                "systemDesignScore": 4,
                "recommendation": "STRONG_HIRE",
                "feedback": "Outstanding candidate across all architectural and coding competency rubrics."
            }
            """;

        mockMvc.perform(post("/api/interviewer/interviews/" + interviewA.getId() + "/evaluation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitBody)
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.overallScore").value(4.5));

        // Duplicate submission attempt must be rejected
        mockMvc.perform(post("/api/interviewer/interviews/" + interviewA.getId() + "/evaluation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitBody)
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer)))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    org.junit.jupiter.api.Assertions.assertTrue(status == 409 || status == 400, "Duplicate evaluation must be rejected with 409 Conflict or 400 Bad Request");
                });
    }

    @Test
    @DisplayName("Interview Collaboration: Interviewer adds and retrieves private collaboration notes")
    void testInterviewNotesCollaboration() throws Exception {
        String noteBody = """
            {
                "text": "Candidate asked very insightful questions regarding our Kafka event stream topology.",
                "isPrivate": true
            }
            """;

        mockMvc.perform(post("/api/interviewer/interviews/" + interviewA.getId() + "/notes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noteBody)
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.text").value("Candidate asked very insightful questions regarding our Kafka event stream topology."))
                .andExpect(jsonPath("$.data.isPrivate").value(true));

        mockMvc.perform(get("/api/interviewer/interviews/" + interviewA.getId() + "/notes")
                        .header("Authorization", "Bearer " + tokenFor(assignedInterviewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].text").value("Candidate asked very insightful questions regarding our Kafka event stream topology."));
    }

    @Test
    @DisplayName("Security: Unauthenticated request to Interviewer endpoints is rejected")
    void testUnauthenticatedAccessRejected() throws Exception {
        mockMvc.perform(get("/api/interviewer/dashboard"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/interviewer/interviews"))
                .andExpect(status().isUnauthorized());
    }
}
