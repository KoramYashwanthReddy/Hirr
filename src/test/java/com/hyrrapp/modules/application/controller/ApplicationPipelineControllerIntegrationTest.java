package com.hyrrapp.modules.application.controller;

import com.hyrrapp.modules.application.dto.ApplicationStatusUpdateRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class ApplicationPipelineControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    @Autowired
    private UserRepository userRepository;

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
        statusHistoryRepository.deleteAll();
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
                .build();
        return userRepository.save(user);
    }

    private String generateToken(User user) {
        UserPrincipal principal = UserPrincipal.create(user);
        return jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    @Test
    @DisplayName("Candidate can use the status endpoint to withdraw their own application")
    void testPatchStatusSuccess() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Amazon")
                .jobTitle("SDE I")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build());

        ApplicationStatusUpdateRequest request = ApplicationStatusUpdateRequest.builder()
                .status(ApplicationStatus.WITHDRAWN)
                .build();

        mockMvc.perform(patch("/api/applications/" + app.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("WITHDRAWN"));

        JobApplication updated = jobApplicationRepository.findById(app.getId()).orElse(null);
        assertThat(updated).isNotNull();
        assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
        assertThat(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(app.getId())).hasSize(1);
    }

    @Test
    @DisplayName("Candidate cannot promote their own application to HIRED")
    void candidateCannotPromoteOwnApplicationToHired() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(user).companyName("Amazon").jobTitle("SDE I")
                .appliedDate(LocalDate.now()).status(ApplicationStatus.OFFER).build());

        mockMvc.perform(patch("/api/applications/" + app.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApplicationStatusUpdateRequest(ApplicationStatus.HIRED))))
                .andExpect(status().isForbidden());

        assertThat(jobApplicationRepository.findById(app.getId()).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.OFFER);
        assertThat(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(app.getId())).isEmpty();
    }

    @Test
    @DisplayName("Candidate cannot move their own application to a recruiter pipeline stage")
    void candidateCannotPromoteOwnApplicationToShortlisted() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(user).companyName("Amazon").jobTitle("SDE I")
                .appliedDate(LocalDate.now()).status(ApplicationStatus.APPLIED).build());

        mockMvc.perform(patch("/api/applications/" + app.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApplicationStatusUpdateRequest(ApplicationStatus.SHORTLISTED))))
                .andExpect(status().isForbidden());

        assertThat(jobApplicationRepository.findById(app.getId()).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    @DisplayName("Unauthenticated callers cannot update application status")
    void unauthenticatedCallerCannotUpdateStatus() throws Exception {
        mockMvc.perform(patch("/api/applications/100/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApplicationStatusUpdateRequest(ApplicationStatus.WITHDRAWN))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Candidate receives authorization denial for an OFFER transition")
    void testInvalidStatusJumpRejected() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Amazon")
                .jobTitle("SDE I")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build());

        ApplicationStatusUpdateRequest request = ApplicationStatusUpdateRequest.builder()
                .status(ApplicationStatus.OFFER)
                .build();

        mockMvc.perform(patch("/api/applications/" + app.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        JobApplication checkApp = jobApplicationRepository.findById(app.getId()).orElse(null);
        assertThat(checkApp).isNotNull();
        assertThat(checkApp.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    @DisplayName("Should withdraw active application")
    void testWithdrawApplicationSuccess() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Meta")
                .jobTitle("Engineer")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.INTERVIEW)
                .build());

        mockMvc.perform(post("/api/applications/" + app.getId() + "/withdraw")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("WITHDRAWN"));

        JobApplication updated = jobApplicationRepository.findById(app.getId()).orElse(null);
        assertThat(updated).isNotNull();
        assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
    }

    @Test
    @DisplayName("Should reopen REJECTED application back to APPLIED")
    void testReopenRejectedApplicationSuccess() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Apple")
                .jobTitle("iOS Engineer")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.REJECTED)
                .build());

        mockMvc.perform(post("/api/applications/" + app.getId() + "/reopen")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("APPLIED"));

        JobApplication updated = jobApplicationRepository.findById(app.getId()).orElse(null);
        assertThat(updated).isNotNull();
        assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    @DisplayName("Should retrieve full status history for an application")
    void testGetStatusHistory() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Netflix")
                .jobTitle("Engineer")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build());

        // Candidate status mutation is limited to withdrawal.
        mockMvc.perform(patch("/api/applications/" + app.getId() + "/status")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ApplicationStatusUpdateRequest(ApplicationStatus.WITHDRAWN))))
                .andExpect(status().isOk());

        // 3. Query history
        mockMvc.perform(get("/api/applications/" + app.getId() + "/status-history")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].previousStatus").value("APPLIED"))
                .andExpect(jsonPath("$.data[0].newStatus").value("WITHDRAWN"));
    }

    @Test
    @DisplayName("Should retrieve pipeline grouped response and summary counts")
    void testGetPipelineAndSummary() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        jobApplicationRepository.save(JobApplication.builder().user(user).companyName("C1").jobTitle("T1").appliedDate(LocalDate.now()).status(ApplicationStatus.APPLIED).build());
        jobApplicationRepository.save(JobApplication.builder().user(user).companyName("C2").jobTitle("T2").appliedDate(LocalDate.now()).status(ApplicationStatus.SCREENING).build());
        jobApplicationRepository.save(JobApplication.builder().user(user).companyName("C3").jobTitle("T3").appliedDate(LocalDate.now()).status(ApplicationStatus.OFFER).build());

        // Test GET /api/applications/pipeline
        mockMvc.perform(get("/api/applications/pipeline")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applied.length()").value(1))
                .andExpect(jsonPath("$.data.screening.length()").value(1))
                .andExpect(jsonPath("$.data.offer.length()").value(1))
                .andExpect(jsonPath("$.data.interview.length()").value(0));

        // Test GET /api/applications/pipeline/summary
        mockMvc.perform(get("/api/applications/pipeline/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applied").value(1))
                .andExpect(jsonPath("$.data.screening").value(1))
                .andExpect(jsonPath("$.data.offer").value(1))
                .andExpect(jsonPath("$.data.total").value(3));
    }

    @Test
    @DisplayName("Strict User Isolation: User A cannot change status, withdraw, reopen, or view history of User B's application")
    void testUserIsolationOnPipelineOperations() throws Exception {
        User userA = createUser("User A", "usera@example.com", "Password123", Role.USER);
        User userB = createUser("User B", "userb@example.com", "Password123", Role.USER);

        String tokenA = generateToken(userA);

        JobApplication appB = jobApplicationRepository.save(JobApplication.builder()
                .user(userB)
                .companyName("Company B")
                .jobTitle("Role B")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build());

        // 1. User A cannot patch status of App B (404 Not Found)
        mockMvc.perform(patch("/api/applications/" + appB.getId() + "/status")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApplicationStatusUpdateRequest(ApplicationStatus.SCREENING))))
                .andExpect(status().isNotFound());

        // 2. User A cannot withdraw App B (404 Not Found)
        mockMvc.perform(post("/api/applications/" + appB.getId() + "/withdraw")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // 3. User A cannot view history of App B (404 Not Found)
        mockMvc.perform(get("/api/applications/" + appB.getId() + "/status-history")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // 4. User A's pipeline does NOT include App B
        mockMvc.perform(get("/api/applications/pipeline")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applied.length()").value(0));
    }

    @Test
    @DisplayName("Admin can view pipeline and normal user receives 403 Forbidden")
    void testAdminPipelineAccess() throws Exception {
        User admin = createUser("Admin", "admin@example.com", "AdminPass123", Role.ADMIN);
        User user = createUser("User", "user@example.com", "Pass12345", Role.USER);

        String adminToken = generateToken(admin);
        String userToken = generateToken(user);

        jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("User Company")
                .jobTitle("User Role")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.INTERVIEW)
                .build());

        // ADMIN access -> 200 OK
        mockMvc.perform(get("/api/admin/applications/pipeline")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interview.length()").value(1));

        // Normal USER access -> 403 Forbidden
        mockMvc.perform(get("/api/admin/applications/pipeline")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }
}
