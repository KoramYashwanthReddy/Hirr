package com.hyrrapp.modules.automation.controller;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.automation.dto.AutomationRuleRequest;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminAutomationControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AutomationRuleRepository automationRuleRepository;

    @Autowired
    private AutomationExecutionRepository automationExecutionRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private String adminToken;
    private String userToken;
    private AutomationRule testRule;
    private AutomationExecution testExecution;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        User admin = userRepository.findByEmail("admin.auto@example.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("Admin Automation")
                        .email("admin.auto@example.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .firstName("Admin")
                        .lastName("Automation")
                        .role(Role.ADMIN)
                        .active(true)
                        .enabled(true)
                        .build())
        );
        adminToken = jwtTokenProvider.generateTokenFromUserDetails(com.hyrrapp.modules.auth.security.UserPrincipal.create(admin));

        User user = userRepository.findByEmail("user.auto@example.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .name("User Automation")
                        .email("user.auto@example.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .firstName("User")
                        .lastName("Automation")
                        .role(Role.USER)
                        .active(true)
                        .enabled(true)
                        .build())
        );
        userToken = jwtTokenProvider.generateTokenFromUserDetails(com.hyrrapp.modules.auth.security.UserPrincipal.create(user));

        testRule = automationRuleRepository.save(AutomationRule.builder()
                .name("Test Interview Rule")
                .eventType(EventType.INTERVIEW_CREATED)
                .actionType(ActionType.CREATE_NOTIFICATION)
                .enabled(true)
                .priority(10)
                .build());

        testExecution = automationExecutionRepository.save(AutomationExecution.builder()
                .eventId("event-test-123")
                .ruleId(testRule.getId())
                .actionType(ActionType.CREATE_NOTIFICATION)
                .userId(user.getId())
                .status(ExecutionStatus.FAILED)
                .attemptCount(1)
                .createdAt(LocalDateTime.now())
                .build());
    }

    @Test
    @DisplayName("Admin should successfully list all automation rules")
    void testGetAllRulesAsAdmin() throws Exception {
        mockMvc.perform(get("/api/admin/automations")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.length()", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("Normal user should be forbidden (403) from accessing admin automation APIs")
    void testAccessDeniedForNormalUser() throws Exception {
        mockMvc.perform(get("/api/admin/automations")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin should create a new automation rule")
    void testCreateRule() throws Exception {
        AutomationRuleRequest request = AutomationRuleRequest.builder()
                .name("Status Change Emailer")
                .eventType(EventType.APPLICATION_STATUS_CHANGED)
                .actionType(ActionType.SEND_EMAIL)
                .enabled(true)
                .priority(5)
                .build();

        mockMvc.perform(post("/api/admin/automations")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.name", is("Status Change Emailer")));
    }

    @Test
    @DisplayName("Admin should enable and disable a rule")
    void testEnableAndDisableRule() throws Exception {
        mockMvc.perform(post("/api/admin/automations/{id}/disable", testRule.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled", is(false)));

        mockMvc.perform(post("/api/admin/automations/{id}/enable", testRule.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled", is(true)));
    }

    @Test
    @DisplayName("Admin should view paginated automation executions")
    void testGetExecutions() throws Exception {
        mockMvc.perform(get("/api/admin/automations/executions")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.content.length()", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("Admin should retry a failed execution")
    void testRetryExecution() throws Exception {
        mockMvc.perform(post("/api/admin/automations/executions/{id}/retry", testExecution.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("RETRYING")));
    }
}
