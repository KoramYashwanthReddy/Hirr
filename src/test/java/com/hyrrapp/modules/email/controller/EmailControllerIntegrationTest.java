package com.hyrrapp.modules.email.controller;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class EmailControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailMessageRepository emailMessageRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User userA;
    private User userB;
    private String tokenA;
    private String tokenB;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        emailMessageRepository.deleteAll();
        userRepository.deleteAll();

        userA = userRepository.save(User.builder()
                .name("Alice Smith")
                .firstName("Alice")
                .lastName("Smith")
                .email("alice@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        userB = userRepository.save(User.builder()
                .name("Bob Jones")
                .firstName("Bob")
                .lastName("Jones")
                .email("bob@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        tokenA = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(userA));
        tokenB = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(userB));
    }

    private EmailMessage createEmail(User user, EmailType type, EmailStatus status, String subject) {
        return emailMessageRepository.save(EmailMessage.builder()
                .user(user)
                .emailType(type)
                .recipientEmail(user.getEmail())
                .recipientName(user.getName())
                .subject(subject)
                .renderedBody("<html>Body</html>")
                .status(status)
                .attemptCount(status == EmailStatus.SENT || status == EmailStatus.FAILED ? 1 : 0)
                .sentAt(status == EmailStatus.SENT ? LocalDateTime.now() : null)
                .failedAt(status == EmailStatus.FAILED ? LocalDateTime.now() : null)
                .failureReason(status == EmailStatus.FAILED ? "Connection refused" : null)
                .build());
    }

    @Test
    @DisplayName("GET /api/emails: returns paginated emails for current authenticated user")
    void testGetEmails() throws Exception {
        createEmail(userA, EmailType.WELCOME, EmailStatus.SENT, "Welcome Alice");
        createEmail(userA, EmailType.APPLICATION_CREATED, EmailStatus.SENT, "App Created Alice");
        createEmail(userB, EmailType.WELCOME, EmailStatus.SENT, "Welcome Bob");

        mockMvc.perform(get("/api/emails")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].recipientEmail").value("alice@example.com"));
    }

    @Test
    @DisplayName("GET /api/emails/status/{status}: filters emails by status")
    void testGetEmailsByStatus() throws Exception {
        createEmail(userA, EmailType.WELCOME, EmailStatus.SENT, "Welcome Alice");
        createEmail(userA, EmailType.APPLICATION_STATUS_CHANGED, EmailStatus.FAILED, "Failed Update");

        mockMvc.perform(get("/api/emails/status/FAILED")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].status").value("FAILED"))
                .andExpect(jsonPath("$.data.content[0].subject").value("Failed Update"));
    }

    @Test
    @DisplayName("GET /api/emails/{id}: returns email details when owned by user")
    void testGetEmailByIdSuccess() throws Exception {
        EmailMessage email = createEmail(userA, EmailType.INTERVIEW_CREATED, EmailStatus.SENT, "Interview Scheduled");

        mockMvc.perform(get("/api/emails/" + email.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(email.getId()))
                .andExpect(jsonPath("$.data.subject").value("Interview Scheduled"));
    }

    @Test
    @DisplayName("GET /api/emails/{id}: returns 404 when requesting another user's email (IDOR protection)")
    void testGetEmailByIdIdor() throws Exception {
        EmailMessage emailB = createEmail(userB, EmailType.WELCOME, EmailStatus.SENT, "Welcome Bob");

        mockMvc.perform(get("/api/emails/" + emailB.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /api/emails/{id}/retry: retries failed email for current user")
    void testRetryEmailSuccess() throws Exception {
        EmailMessage failedEmail = createEmail(userA, EmailType.APPLICATION_CREATED, EmailStatus.FAILED, "App Created");

        mockMvc.perform(post("/api/emails/" + failedEmail.getId() + "/retry")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("QUEUED"));

        EmailMessage updated = emailMessageRepository.findById(failedEmail.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(EmailStatus.QUEUED);
        assertThat(updated.getAttemptCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("POST /api/emails/{id}/retry: returns 404 for another user's email")
    void testRetryEmailIdor() throws Exception {
        EmailMessage emailB = createEmail(userB, EmailType.WELCOME, EmailStatus.FAILED, "Bob Failed");

        mockMvc.perform(post("/api/emails/" + emailB.getId() + "/retry")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Unauthenticated request to /api/emails returns 401")
    void testUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/emails"))
                .andExpect(status().isUnauthorized());
    }
}
