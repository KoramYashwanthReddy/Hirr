package com.hyrrapp.modules.interview.controller;

import com.hyrrapp.modules.application.dto.ApplicationStatusUpdateRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
import com.hyrrapp.modules.interview.dto.InterviewUpdateRequest;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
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
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class InterviewControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewStatusHistoryRepository interviewStatusHistoryRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private ApplicationStatusHistoryRepository applicationStatusHistoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private com.hyrrapp.modules.calendar.repository.CalendarReminderRepository calendarReminderRepository;

    @Autowired
    private com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private com.hyrrapp.modules.calendar.repository.CalendarEventRepository calendarEventRepository;

    @Autowired
    private com.hyrrapp.modules.calendar.repository.CalendarPermissionRepository calendarPermissionRepository;

    @Autowired
    private com.hyrrapp.modules.calendar.repository.CalendarRepository calendarRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        calendarReminderRepository.deleteAll();
        calendarParticipantRepository.deleteAll();
        calendarEventRepository.deleteAll();
        calendarPermissionRepository.deleteAll();
        calendarRepository.deleteAll();
        interviewStatusHistoryRepository.deleteAll();
        interviewRepository.deleteAll();
        applicationStatusHistoryRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createUser(String name, String email, String password, Role role) {
        User user = User.builder()
                .name(name)
                .email(email.trim().toLowerCase())
                .password(passwordEncoder.encode(password))
                .role(role)
                .active(true)
                .enabled(true)
                .build();
        return userRepository.save(user);
    }

    private String generateToken(User user) {
        UserPrincipal principal = UserPrincipal.create(user);
        return jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    private JobApplication createApplicationInInterviewStage(User user) {
        Company company = companyRepository.save(Company.builder()
                .name("Interview Fixture Company")
                .domain("interview-fixture-" + java.util.UUID.randomUUID() + ".example")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());
        return jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyId(company.getId())
                .companyName("Amazon")
                .jobTitle("SDE II")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.INTERVIEW)
                .build());
    }

    @Test
    @DisplayName("Complete Lifecycle: Schedule, View, Update, Reschedule, Complete, and View History")
    void testCompleteInterviewLifecycle() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.ADMIN);
        String token = generateToken(user);
        JobApplication application = createApplicationInInterviewStage(user);

        // 1. Schedule Interview (POST /api/applications/{id}/interviews)
        LocalDateTime scheduledTime = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0);
        InterviewCreateRequest createRequest = InterviewCreateRequest.builder()
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(scheduledTime)
                .durationMinutes(60)
                .meetingLink("https://meet.google.com/xyz-abcd-efg")
                .interviewerName("Senior Architect")
                .interviewerEmail("architect@amazon.com")
                .notes("System design and Spring Boot internals")
                .build();

        String createResponseJson = mockMvc.perform(post("/api/applications/" + application.getId() + "/interviews")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.round").value("TECHNICAL"))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.applicationId").value(application.getId()))
                .andReturn().getResponse().getContentAsString();

        Long interviewId = objectMapper.readTree(createResponseJson).get("data").get("id").asLong();

        // 2. View Single Interview (GET /api/interviews/{id})
        mockMvc.perform(get("/api/interviews/" + interviewId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(interviewId))
                .andExpect(jsonPath("$.data.interviewerName").value("Senior Architect"));

        // 3. List Interviews for Application (GET /api/applications/{id}/interviews)
        mockMvc.perform(get("/api/applications/" + application.getId() + "/interviews")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(1));

        // 4. Update Interview Details (PATCH /api/interviews/{id})
        InterviewUpdateRequest updateRequest = InterviewUpdateRequest.builder()
                .notes("Updated notes: emphasize cloud design")
                .build();
        mockMvc.perform(patch("/api/interviews/" + interviewId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notes").value("Updated notes: emphasize cloud design"));

        // 5. Reschedule Interview (POST /api/interviews/{id}/reschedule)
        LocalDateTime rescheduledTime = LocalDateTime.now().plusDays(3).withHour(14).withMinute(0);
        InterviewRescheduleRequest rescheduleRequest = InterviewRescheduleRequest.builder()
                .scheduledAt(rescheduledTime)
                .durationMinutes(45)
                .build();
        mockMvc.perform(post("/api/interviews/" + interviewId + "/reschedule")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rescheduleRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESCHEDULED"))
                .andExpect(jsonPath("$.data.durationMinutes").value(45));

        // 6. Complete Interview (POST /api/interviews/{id}/complete)
        mockMvc.perform(post("/api/interviews/" + interviewId + "/complete")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        // 7. View Status History (GET /api/interviews/{id}/status-history)
        mockMvc.perform(get("/api/interviews/" + interviewId + "/status-history")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].newStatus").value("SCHEDULED"))
                .andExpect(jsonPath("$.data[1].newStatus").value("RESCHEDULED"))
                .andExpect(jsonPath("$.data[2].newStatus").value("COMPLETED"));
    }

    @Test
    @DisplayName("Should reject scheduling when application is not in INTERVIEW status (400 Bad Request)")
    void testScheduleInterviewWhenNotInInterviewStage() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.ADMIN);
        String token = generateToken(user);

        JobApplication application = jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyId(companyRepository.save(Company.builder()
                        .name("Interview Stage Fixture")
                        .domain("interview-stage-" + java.util.UUID.randomUUID() + ".example")
                        .status("ACTIVE")
                        .verificationStatus("APPROVED")
                        .verification("VERIFIED")
                        .build()).getId())
                .companyName("Amazon")
                .jobTitle("SDE II")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.SCREENING) // NOT in INTERVIEW status!
                .build());

        InterviewCreateRequest createRequest = InterviewCreateRequest.builder()
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.PHONE)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(45)
                .build();

        mockMvc.perform(post("/api/applications/" + application.getId() + "/interviews")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Interview can only be scheduled for applications in INTERVIEW status. Current status: SCREENING"));
    }

    @Test
    @DisplayName("Should detect schedule overlap and reject with 409 Conflict")
    void testScheduleOverlapConflict() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.ADMIN);
        String token = generateToken(user);
        JobApplication application = createApplicationInInterviewStage(user);

        LocalDateTime baseTime = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0);

        // Schedule first interview: 10:00 - 11:00
        InterviewCreateRequest firstReq = InterviewCreateRequest.builder()
                .round(InterviewRound.HR)
                .interviewType(InterviewType.PHONE)
                .scheduledAt(baseTime)
                .durationMinutes(60)
                .build();

        mockMvc.perform(post("/api/applications/" + application.getId() + "/interviews")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstReq)))
                .andExpect(status().isCreated());

        // Attempt second interview: 10:30 - 11:30 (overlaps with first!)
        InterviewCreateRequest overlappingReq = InterviewCreateRequest.builder()
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.PHONE)
                .scheduledAt(baseTime.plusMinutes(30))
                .durationMinutes(60)
                .build();

        mockMvc.perform(post("/api/applications/" + application.getId() + "/interviews")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overlappingReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Strict User Isolation: User A cannot access or modify User B's interviews")
    void testUserIsolationOnInterviews() throws Exception {
        User userA = createUser("User A", "usera@example.com", "Password123", Role.USER);
        User userB = createUser("User B", "userb@example.com", "Password123", Role.USER);

        String tokenA = generateToken(userA);

        JobApplication appB = createApplicationInInterviewStage(userB);

        Interview interviewB = interviewRepository.save(Interview.builder()
                .application(appB)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.PHONE)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .build());

        // 1. User A cannot view Interview B (404 Not Found)
        mockMvc.perform(get("/api/interviews/" + interviewB.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // 2. User A cannot schedule interview for App B (404 Not Found)
        InterviewCreateRequest req = InterviewCreateRequest.builder()
                .round(InterviewRound.FINAL)
                .interviewType(InterviewType.PHONE)
                .scheduledAt(LocalDateTime.now().plusDays(3))
                .durationMinutes(30)
                .build();
        mockMvc.perform(post("/api/applications/" + appB.getId() + "/interviews")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());

        // 3. User A cannot cancel Interview B (404 Not Found)
        mockMvc.perform(post("/api/interviews/" + interviewB.getId() + "/cancel")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // 4. User A cannot view status history of Interview B (404 Not Found)
        mockMvc.perform(get("/api/interviews/" + interviewB.getId() + "/status-history")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Admin can inspect all interviews, normal user receives 403 Forbidden")
    void testAdminInterviewInspection() throws Exception {
        User admin = createUser("Admin", "admin@example.com", "AdminPass123", Role.ADMIN);
        User user = createUser("User", "user@example.com", "Pass12345", Role.USER);

        String adminToken = generateToken(admin);
        String userToken = generateToken(user);

        JobApplication app = createApplicationInInterviewStage(user);
        interviewRepository.save(Interview.builder()
                .application(app)
                .round(InterviewRound.HR)
                .interviewType(InterviewType.PHONE)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(1))
                .durationMinutes(30)
                .build());

        // ADMIN access -> 200 OK
        mockMvc.perform(get("/api/admin/interviews")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        // USER access -> 403 Forbidden
        mockMvc.perform(get("/api/admin/interviews")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }
}
