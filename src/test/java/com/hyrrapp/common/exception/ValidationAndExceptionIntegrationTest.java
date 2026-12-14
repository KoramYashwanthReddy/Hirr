package com.hyrrapp.common.exception;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.EmailVerificationProofService;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class ValidationAndExceptionIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private ApplicationStatusHistoryRepository applicationStatusHistoryRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewStatusHistoryRepository interviewStatusHistoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private EmailVerificationProofService emailVerificationProofService;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        interviewStatusHistoryRepository.deleteAll();
        interviewRepository.deleteAll();
        applicationStatusHistoryRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createUser(String name, String email, String password, Role role) {
        User user = User.builder()
                .name(name)
                .firstName(name)
                .lastName("Doe")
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

    @Test
    @DisplayName("Bean Validation error should return 400 Bad Request with VALIDATION_ERROR code and fieldErrors")
    void testBeanValidationError() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        // Missing required companyName and jobTitle
        String invalidPayload = """
                {
                    "companyName": "",
                    "jobTitle": "",
                    "appliedDate": null
                }
                """;

        mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.companyName").exists())
                .andExpect(jsonPath("$.fieldErrors.jobTitle").exists())
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @DisplayName("Malformed JSON request body should return 400 Bad Request with MALFORMED_JSON code")
    void testMalformedJsonError() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        String malformedJson = """
                {
                    "companyName": "Google",
                    "jobTitle":
                """;

        mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(malformedJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("MALFORMED_JSON"))
                .andExpect(jsonPath("$.message").value("Malformed JSON request body"));
    }

    @Test
    @DisplayName("Invalid enum value in JSON should return 400 Bad Request with INVALID_ENUM code")
    void testInvalidEnumJsonError() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        String invalidEnumJson = """
                {
                    "companyName": "Google",
                    "jobTitle": "Engineer",
                    "appliedDate": "2026-08-01",
                    "employmentType": "NON_EXISTENT_TYPE"
                }
                """;

        mockMvc.perform(post("/api/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidEnumJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("INVALID_ENUM"));
    }

    @Test
    @DisplayName("Type mismatch on path variable should return 400 Bad Request with INVALID_PARAMETER code")
    void testTypeMismatchError() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        mockMvc.perform(get("/api/applications/not-a-number")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    @DisplayName("Missing resource should return 404 Not Found with RESOURCE_NOT_FOUND code")
    void testResourceNotFoundError() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        mockMvc.perform(get("/api/applications/999999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("Duplicate resource registration should return 409 Conflict with DUPLICATE_RESOURCE code")
    void testDuplicateResourceError() throws Exception {
        createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String verificationProof = emailVerificationProofService.issue("alice@example.com");

        String duplicatePayload = """
                {
                    "firstName": "Alice",
                    "lastName": "Duplicate",
                    "email": "alice@example.com",
                    "password": "LongStrongPassword#2026",
                    "emailVerificationToken": "%s"
                }
                """.formatted(verificationProof);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicatePayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.code").value("DUPLICATE_RESOURCE"));
    }

    @Test
    @DisplayName("Unauthenticated request should return 401 Unauthorized with UNAUTHORIZED code")
    void testUnauthenticatedError() throws Exception {
        mockMvc.perform(get("/api/applications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("Access Denied (USER accessing ADMIN endpoint) should return 403 Forbidden with ACCESS_DENIED code")
    void testAccessDeniedError() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("Unsupported HTTP method should return 405 Method Not Allowed with METHOD_NOT_ALLOWED code")
    void testMethodNotAllowedError() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        mockMvc.perform(delete("/api/applications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    @DisplayName("Rejected applications cannot be withdrawn by the candidate")
    void testInvalidStatusTransitionError() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Amazon")
                .jobTitle("Engineer")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.REJECTED)
                .build());

        // Withdrawal is candidate-authorized, but a rejected application is terminal.
        mockMvc.perform(post("/api/applications/" + app.getId() + "/withdraw")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    @DisplayName("Security & Leakage Check: Errors must NOT contain stack traces, SQL, or class names")
    void testNoSensitiveDetailsLeakage() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        mockMvc.perform(get("/api/applications/999999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", not(containsString("Exception"))))
                .andExpect(jsonPath("$.message", not(containsString("org.springframework"))))
                .andExpect(jsonPath("$.message", not(containsString("SELECT"))));
    }
}
