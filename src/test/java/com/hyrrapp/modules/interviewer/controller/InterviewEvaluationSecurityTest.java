package com.hyrrapp.modules.interviewer.controller;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InterviewEvaluationSecurityTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewEvaluationRepository interviewEvaluationRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private User candidateUser;
    private User assignedInterviewer;
    private User unassignedInterviewer;
    private Interview testInterview;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        interviewEvaluationRepository.deleteAll();
        interviewRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        userRepository.deleteAll();

        candidateUser = userRepository.save(User.builder()
                .firstName("John").lastName("Doe").email("john.doe@example.com")
                .password("password").role(Role.USER).active(true).build());

        assignedInterviewer = userRepository.save(User.builder()
                .firstName("Jane").lastName("Smith").email("jane.interviewer@techstax.com")
                .password("password").role(Role.INTERVIEWER).active(true).build());

        unassignedInterviewer = userRepository.save(User.builder()
                .firstName("Bob").lastName("Jones").email("bob.interviewer@techstax.com")
                .password("password").role(Role.INTERVIEWER).active(true).build());

        Company company = companyRepository.save(Company.builder()
                .name("TechStax").domain("techstax.com").status("ACTIVE").build());
        companyMemberRepository.save(CompanyMember.builder()
                .company(company).user(assignedInterviewer).role(CompanyRole.INTERVIEWER).status(CompanyMemberStatus.ACTIVE).build());
        companyMemberRepository.save(CompanyMember.builder()
                .company(company).user(unassignedInterviewer).role(CompanyRole.INTERVIEWER).status(CompanyMemberStatus.ACTIVE).build());

        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser).companyName("TechStax").jobTitle("Senior Java Engineer")
                .appliedDate(LocalDate.now()).status(ApplicationStatus.INTERVIEW).build());

        testInterview = interviewRepository.save(Interview.builder()
                .application(app).interviewer(assignedInterviewer)
                .round(InterviewRound.TECHNICAL).interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED).scheduledAt(LocalDateTime.now().plusDays(1))
                .durationMinutes(60).build());
    }

    @Test
    @DisplayName("Assigned interviewer can submit evaluation scorecard")
    void testAssignedInterviewerCanSubmitEvaluation() throws Exception {
        String token = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(assignedInterviewer));

        String body = """
            {
                "technicalScore": 5,
                "communicationScore": 4,
                "problemSolvingScore": 5,
                "recommendation": "STRONG_HIRE",
                "feedback": "Excellent technical competence"
            }
            """;

        mockMvc.perform(post("/api/interviewer/interviews/" + testInterview.getId() + "/evaluation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.overallScore").value(4.5));
    }

    @Test
    @DisplayName("Unassigned interviewer cannot submit evaluation for another interviewer's interview")
    void testUnassignedInterviewerDenied() throws Exception {
        String token = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(unassignedInterviewer));

        String body = """
            {
                "technicalScore": 4,
                "communicationScore": 3,
                "problemSolvingScore": 4,
                "recommendation": "HIRE",
                "feedback": "Unauthorized evaluation attempt"
            }
            """;

        mockMvc.perform(post("/api/interviewer/interviews/" + testInterview.getId() + "/evaluation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
