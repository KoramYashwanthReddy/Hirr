package com.hyrrapp.modules.interview;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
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
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.hyrrapp.modules.recruiter.controller.RecruiterController.ScheduleInterviewRequest;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RecruiterInterviewWorkflowIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewStatusHistoryRepository interviewStatusHistoryRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private ObjectMapper objectMapper;

    private Company companyA;
    private Company companyB;
    private User recruiterA;
    private User interviewerA;
    private User recruiterB;
    private User candidateUser;
    private JobApplication applicationA;
    private String recruiterAToken;
    private String recruiterBToken;
    private String candidateToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        companyA = companyRepository.save(Company.builder()
                .name("Alpha Tech Inc")
                .domain("alphatech.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Solutions")
                .domain("betasolutions.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        recruiterA = userRepository.save(User.builder()
                .name("Alice Recruiter")
                .email("alice@alphatech.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        interviewerA = userRepository.save(User.builder()
                .name("Ian Interviewer")
                .email("ian.panel@alphatech.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(interviewerA)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        recruiterB = userRepository.save(User.builder()
                .name("Bob Recruiter")
                .email("bob@betasolutions.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(recruiterB)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        candidateUser = userRepository.save(User.builder()
                .name("Candidate Jane")
                .email("jane.candidate@example.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .enabled(true)
                .build());

        applicationA = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .assignedRecruiterId(recruiterA.getId())
                .companyId(companyA.getId())
                .companyName(companyA.getName())
                .jobTitle("Senior Java Engineer")
                .status(ApplicationStatus.SHORTLISTED)
                .build());

        recruiterAToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterA));
        recruiterBToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterB));
        candidateToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidateUser));
    }

    @Test
    @DisplayName("Recruiter can retrieve available interviewers for their company")
    void testGetAvailableInterviewers() throws Exception {
        mockMvc.perform(get("/api/recruiter/interviewers/available")
                        .header("Authorization", "Bearer " + recruiterAToken).header("X-Company-ID", companyA.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[?(@.email == 'ian.panel@alphatech.com')]").exists());
    }

    @Test
    @DisplayName("Recruiter can schedule interview successfully")
    void testScheduleInterviewSuccess() throws Exception {
        ScheduleInterviewRequest req = new ScheduleInterviewRequest();
        req.setApplicationId(applicationA.getId());
        req.setCandidate("Candidate Jane");
        req.setJob("Senior Java Engineer");
        req.setInterviewer("Ian Interviewer");
        req.setDate("2026-11-10");
        req.setTime("10:00");
        req.setType("Video Call");
        req.setLink("https://meet.google.com/test-meet-123");
        req.setMsg("Technical System Design round");

        mockMvc.perform(post("/api/recruiter/interviews/schedule")
                        .header("Authorization", "Bearer " + recruiterAToken).header("X-Company-ID", companyA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").exists())
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"));

        var interviews = interviewRepository.findAll();
        assertThat(interviews).isNotEmpty();
        var saved = interviews.stream()
                .filter(i -> i.getApplication() != null && i.getApplication().getId().equals(applicationA.getId()))
                .findFirst().orElse(null);
        assertThat(saved).isNotNull();
        assertThat(saved.getStatus()).isEqualTo(InterviewStatus.SCHEDULED);
    }

    @Test
    @DisplayName("Conflict detection rejects overlapping interview for the same interviewer")
    void testScheduleInterviewConflictRejection() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 10, 10, 0);

        interviewRepository.save(Interview.builder()
                .application(applicationA)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(start)
                .durationMinutes(60)
                .interviewer(interviewerA)
                .build());

        ScheduleInterviewRequest req = new ScheduleInterviewRequest();
        req.setApplicationId(applicationA.getId());
        req.setCandidate("Candidate Jane");
        req.setJob("Senior Java Engineer");
        req.setInterviewer("Ian Interviewer");
        req.setDate("2026-11-10");
        req.setTime("10:30");
        req.setType("Video Call");

        mockMvc.perform(post("/api/recruiter/interviews/schedule")
                        .header("Authorization", "Bearer " + recruiterAToken).header("X-Company-ID", companyA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SCHEDULE_CONFLICT"));
    }

    @Test
    @DisplayName("Recruiter can reschedule an existing interview")
    void testRescheduleInterviewLifecycle() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 12, 14, 0);

        Interview interview = interviewRepository.save(Interview.builder()
                .application(applicationA)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(start)
                .durationMinutes(60)
                .interviewer(interviewerA)
                .build());

        mockMvc.perform(post("/api/recruiter/interviews/" + interview.getId() + "/reschedule")
                        .header("Authorization", "Bearer " + recruiterAToken).header("X-Company-ID", companyA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "date", "2026-11-15",
                                "time", "16:00",
                                "reason", "Candidate requested time adjustment"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("RESCHEDULED"));

        Interview updated = interviewRepository.findById(interview.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(InterviewStatus.RESCHEDULED);
        assertThat(updated.getScheduledAt().toLocalDate().toString()).isEqualTo("2026-11-15");
    }

    @Test
    @DisplayName("Recruiter can cancel an existing interview with reason")
    void testCancelInterviewLifecycle() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 14, 10, 0);

        Interview interview = interviewRepository.save(Interview.builder()
                .application(applicationA)
                .round(InterviewRound.HR)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(start)
                .durationMinutes(60)
                .interviewer(recruiterA)
                .build());

        mockMvc.perform(post("/api/recruiter/interviews/" + interview.getId() + "/cancel")
                        .header("Authorization", "Bearer " + recruiterAToken).header("X-Company-ID", companyA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reason", "Position filled by another candidate"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        Interview updated = interviewRepository.findById(interview.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(InterviewStatus.CANCELLED);
    }

    @Test
    @DisplayName("Recruiter can complete an interview with evaluation notes")
    void testCompleteInterviewLifecycle() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 14, 10, 0);

        Interview interview = interviewRepository.save(Interview.builder()
                .application(applicationA)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(start)
                .durationMinutes(60)
                .interviewer(interviewerA)
                .build());

        mockMvc.perform(post("/api/recruiter/interviews/" + interview.getId() + "/complete")
                        .header("Authorization", "Bearer " + recruiterAToken).header("X-Company-ID", companyA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "notes", "Candidate showed deep understanding of Kafka and distributed caching."
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        Interview updated = interviewRepository.findById(interview.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(InterviewStatus.COMPLETED);
    }

    @Test
    @DisplayName("Tenant isolation: Recruiter from Company B cannot view Company A's interview details")
    void testTenantIsolationInterviewAccess() throws Exception {
        Interview interview = interviewRepository.save(Interview.builder()
                .application(applicationA)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(1))
                .durationMinutes(60)
                .interviewer(interviewerA)
                .build());

        mockMvc.perform(get("/api/recruiter/interviews/" + interview.getId())
                        .header("Authorization", "Bearer " + recruiterBToken).header("X-Company-ID", companyB.getId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Calendar ICS export generates valid standard iCalendar content")
    void testCalendarIcsExport() throws Exception {
        Interview interview = interviewRepository.save(Interview.builder()
                .application(applicationA)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.of(2026, 12, 1, 15, 0))
                .durationMinutes(60)
                .interviewer(interviewerA)
                .meetingLink("https://meet.google.com/test-cal-ics")
                .build());

        mockMvc.perform(get("/api/interviews/" + interview.getId() + "/calendar.ics")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/calendar;charset=UTF-8"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("BEGIN:VCALENDAR")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SUMMARY:Interview - Alpha Tech Inc - Senior Java Engineer (TECHNICAL)")));
    }
}

