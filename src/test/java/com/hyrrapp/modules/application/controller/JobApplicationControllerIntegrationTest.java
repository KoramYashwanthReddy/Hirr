package com.hyrrapp.modules.application.controller;

import com.hyrrapp.modules.application.dto.JobApplicationCreateRequest;
import com.hyrrapp.modules.application.dto.JobApplicationUpdateRequest;
import com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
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

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class JobApplicationControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private com.hyrrapp.modules.application.repository.JobApplicationSubmissionLedgerRepository submissionLedgerRepository;

    @Autowired
    private com.hyrrapp.modules.superadmin.repository.JobPostingRepository jobPostingRepository;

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
        submissionLedgerRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        jobPostingRepository.deleteAll();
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
    @DisplayName("Should successfully create a job application with default status APPLIED")
    void testCreateJobApplicationSuccess() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplicationCreateRequest request = JobApplicationCreateRequest.builder()
                .companyName("Microsoft")
                .jobTitle("Software Engineer II")
                .jobUrl("https://careers.microsoft.com/jobs/123")
                .location("Seattle")
                .employmentType(EmploymentType.FULL_TIME)
                .salary(new BigDecimal("140000.00"))
                .appliedDate(LocalDate.now())
                .notes("Referred by a colleague")
                .build();

        mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyName").value("Microsoft"))
                .andExpect(jsonPath("$.data.jobTitle").value("Software Engineer II"))
                .andExpect(jsonPath("$.data.status").value("APPLIED"))
                .andExpect(jsonPath("$.data.salary").value(140000.00))
                .andExpect(jsonPath("$.data.id").isNumber());

        assertThat(jobApplicationRepository.count()).isEqualTo(1);
        JobApplication saved = jobApplicationRepository.findAll().get(0);
        assertThat(saved.getUser().getId()).isEqualTo(user.getId());
        assertThat(saved.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    @DisplayName("Job submission idempotency key replays the original result and count")
    void testJobSubmissionIdempotencyReplay() throws Exception {
        User user = createUser("Alice", "alice-counter@example.com", "Password123", Role.USER);
        String token = generateToken(user);
        com.hyrrapp.modules.superadmin.entity.JobPosting job = jobPostingRepository.save(
                com.hyrrapp.modules.superadmin.entity.JobPosting.builder()
                        .company("Acme")
                        .title("Backend Engineer")
                        .status("ACTIVE")
                        .requireResume(false)
                        .applicationsCount(0)
                        .build());
        String key = java.util.UUID.randomUUID().toString();
        JobApplicationSubmissionRequest submission = new JobApplicationSubmissionRequest();
        submission.setFormAnswers(java.util.Map.of(
                "full_name", "Alice Candidate",
                "candidate_email", user.getEmail(),
                "candidate_phone", "+1 555 0100",
                "resume_doc", "resume.pdf",
                "work_authorization", "Yes",
                "sponsorship_needed", "No"));
        String body = objectMapper.writeValueAsString(submission);

        String firstResponse = mockMvc.perform(post("/api/jobs/{id}/apply", job.getId())
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(post("/api/jobs/{id}/apply", job.getId())
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(
                        objectMapper.readTree(firstResponse).path("data").path("id").asLong()));

        assertThat(jobApplicationRepository.countByJobId(job.getId())).isEqualTo(1);
        assertThat(submissionLedgerRepository.findAll()).hasSize(1);
        assertThat(jobPostingRepository.findById(job.getId()).orElseThrow().getApplicationsCount()).isEqualTo(1);

        Long applicationId = objectMapper.readTree(firstResponse).path("data").path("id").asLong();
        jobApplicationRepository.deleteById(applicationId);
        jobApplicationRepository.flush();
        assertThat(jobApplicationRepository.existsById(applicationId)).isFalse();
        assertThat(submissionLedgerRepository.findAll()).hasSize(1);
        assertThat(jobPostingRepository.findById(job.getId()).orElseThrow().getApplicationsCount()).isEqualTo(1);

        mockMvc.perform(post("/api/jobs/{id}/apply", job.getId())
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(applicationId));
    }

    @Test
    @DisplayName("Should reject application creation with 401 when unauthenticated")
    void testCreateJobApplicationUnauthenticated() throws Exception {
        JobApplicationCreateRequest request = JobApplicationCreateRequest.builder()
                .companyName("Microsoft")
                .jobTitle("Software Engineer II")
                .appliedDate(LocalDate.now())
                .build();

        mockMvc.perform(post("/api/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should reject application creation on validation failures (400 Bad Request)")
    void testCreateJobApplicationValidationFailures() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplicationCreateRequest request = JobApplicationCreateRequest.builder()
                .companyName("") // blank
                .jobTitle("")    // blank
                .jobUrl("ftp://invalid-protocol.com") // invalid protocol
                .salary(new BigDecimal("-500.00")) // negative
                .appliedDate(LocalDate.now().plusDays(5)) // future date
                .build();

        mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.validationErrors.companyName").exists())
                .andExpect(jsonPath("$.validationErrors.jobTitle").exists())
                .andExpect(jsonPath("$.validationErrors.jobUrl").exists())
                .andExpect(jsonPath("$.validationErrors.salary").exists())
                .andExpect(jsonPath("$.validationErrors.appliedDate").exists());
    }

    @Test
    @DisplayName("Should retrieve paginated list of own applications")
    void testGetMyApplications() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app1 = JobApplication.builder()
                .user(user)
                .companyName("Amazon")
                .jobTitle("SDE 1")
                .appliedDate(LocalDate.now().minusDays(2))
                .status(ApplicationStatus.APPLIED)
                .build();

        JobApplication app2 = JobApplication.builder()
                .user(user)
                .companyName("Apple")
                .jobTitle("iOS Engineer")
                .appliedDate(LocalDate.now().minusDays(1))
                .status(ApplicationStatus.APPLIED)
                .build();

        jobApplicationRepository.save(app1);
        jobApplicationRepository.save(app2);

        mockMvc.perform(get("/api/applications?page=0&size=10")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.totalElements").value(2));
    }

    @Test
    @DisplayName("Should retrieve single application by ID")
    void testGetMyApplicationById() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app = JobApplication.builder()
                .user(user)
                .companyName("Meta")
                .jobTitle("Production Engineer")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build();
        app = jobApplicationRepository.save(app);

        mockMvc.perform(get("/api/applications/" + app.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.companyName").value("Meta"))
                .andExpect(jsonPath("$.data.jobTitle").value("Production Engineer"));
    }

    @Test
    @DisplayName("Should update own job application")
    void testUpdateMyApplication() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app = JobApplication.builder()
                .user(user)
                .companyName("Netflix")
                .jobTitle("Backend Engineer")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build();
        app = jobApplicationRepository.save(app);

        JobApplicationUpdateRequest updateRequest = JobApplicationUpdateRequest.builder()
                .companyName("Netflix Inc")
                .jobTitle("Senior Backend Engineer")
                .location("Los Gatos")
                .appliedDate(LocalDate.now())
                .notes("Updated notes")
                .build();

        mockMvc.perform(put("/api/applications/" + app.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.companyName").value("Netflix Inc"))
                .andExpect(jsonPath("$.data.jobTitle").value("Senior Backend Engineer"))
                .andExpect(jsonPath("$.data.location").value("Los Gatos"));

        JobApplication updated = jobApplicationRepository.findById(app.getId()).orElse(null);
        assertThat(updated).isNotNull();
        assertThat(updated.getCompanyName()).isEqualTo("Netflix Inc");
        assertThat(updated.getJobTitle()).isEqualTo("Senior Backend Engineer");
    }

    @Test
    @DisplayName("Should delete own job application")
    void testDeleteMyApplication() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app = JobApplication.builder()
                .user(user)
                .companyName("Stripe")
                .jobTitle("Infrastructure Engineer")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build();
        app = jobApplicationRepository.save(app);

        mockMvc.perform(delete("/api/applications/" + app.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        assertThat(jobApplicationRepository.findById(app.getId())).isEmpty();
    }

    @Test
    @DisplayName("Strict Isolation: User A cannot see, retrieve, update, or delete User B's applications")
    void testUserApplicationIsolation() throws Exception {
        User userA = createUser("User A", "userA@example.com", "Password123", Role.USER);
        User userB = createUser("User B", "userB@example.com", "Password123", Role.USER);

        String tokenA = generateToken(userA);
        String tokenB = generateToken(userB);

        JobApplication appA = jobApplicationRepository.save(JobApplication.builder()
                .user(userA)
                .companyName("Company A")
                .jobTitle("Role A")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build());

        JobApplication appB = jobApplicationRepository.save(JobApplication.builder()
                .user(userB)
                .companyName("Company B")
                .jobTitle("Role B")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build());

        // 1. User A list contains only App A
        mockMvc.perform(get("/api/applications")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].companyName").value("Company A"));

        // 2. User B list contains only App B
        mockMvc.perform(get("/api/applications")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].companyName").value("Company B"));

        // 3. User A GET App B -> 404 Not Found
        mockMvc.perform(get("/api/applications/" + appB.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // 4. User A PUT App B -> 404 Not Found
        JobApplicationUpdateRequest updateReq = JobApplicationUpdateRequest.builder()
                .companyName("Hacked Company")
                .jobTitle("Hacked Role")
                .appliedDate(LocalDate.now())
                .build();
        mockMvc.perform(put("/api/applications/" + appB.getId())
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isNotFound());

        // 5. User A DELETE App B -> 404 Not Found
        mockMvc.perform(delete("/api/applications/" + appB.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // Verify App B remains intact in database
        JobApplication verifyAppB = jobApplicationRepository.findById(appB.getId()).orElse(null);
        assertThat(verifyAppB).isNotNull();
        assertThat(verifyAppB.getCompanyName()).isEqualTo("Company B");
    }
}
