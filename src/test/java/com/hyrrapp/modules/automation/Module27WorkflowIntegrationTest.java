package com.hyrrapp.modules.automation;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.dto.WorkflowRequest;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
public class Module27WorkflowIntegrationTest {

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
    private AutomationRuleRepository automationRuleRepository;

    @Autowired
    private AutomationExecutionRepository automationExecutionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User recruiterUser;
    private String recruiterToken;

    private User anotherUser;
    private String anotherToken;

    private Company company;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        company = companyRepository.save(Company.builder()
                .name("Workflow Tech " + suffix)
                .domain(suffix + ".workflowtech.com")
                .email("contact@" + suffix + ".workflowtech.com")
                .industry("Technology")
                .build());

        recruiterUser = userRepository.save(User.builder()
                .firstName("Alice")
                .lastName("Recruiter")
                .email("recruiter_" + suffix + "@workflow.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .active(true)
                .build());

        CompanyMember recruiterMember = companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterUser)
                .company(company)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        UserPrincipal recruiterPrincipal = UserPrincipal.create(recruiterUser, List.of(recruiterMember));
        UsernamePasswordAuthenticationToken recruiterAuth =
                new UsernamePasswordAuthenticationToken(recruiterPrincipal, null, recruiterPrincipal.getAuthorities());
        recruiterToken = jwtTokenProvider.generateToken(recruiterAuth);

        anotherUser = userRepository.save(User.builder()
                .firstName("Bob")
                .lastName("Unauthorized")
                .email("unauthorized_" + suffix + "@workflow.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        UserPrincipal anotherPrincipal = UserPrincipal.create(anotherUser);
        UsernamePasswordAuthenticationToken anotherAuth =
                new UsernamePasswordAuthenticationToken(anotherPrincipal, null, anotherPrincipal.getAuthorities());
        anotherToken = jwtTokenProvider.generateToken(anotherAuth);
    }

    @Test
    @DisplayName("Workflow Lifecycle: Should create draft workflow successfully")
    void testCreateWorkflowDraft_Success() throws Exception {
        WorkflowRequest request = new WorkflowRequest();
        request.setName("Send Confirmation on Application Submitted");
        request.setDescription("Notifies candidate upon receiving initial application");
        request.setEventType(EventType.APPLICATION_SUBMITTED);
        request.setActionType(ActionType.SEND_EMAIL);
        request.setConditions("[{\"field\":\"status\",\"operator\":\"EQUALS\",\"value\":\"APPLIED\"}]");
        request.setActionConfig("{\"template\":\"APPLICATION_CONFIRMATION\"}");
        request.setPriority(10);

        mockMvc.perform(post("/api/v1/workflows")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Send Confirmation on Application Submitted"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.version").value(1));
    }

    @Test
    @DisplayName("Workflow Validation: Should validate definition correctly and detect malformed conditions")
    void testValidateWorkflowDefinition_DetectsErrors() throws Exception {
        WorkflowRequest invalidRequest = new WorkflowRequest();
        invalidRequest.setName("Invalid Workflow");
        invalidRequest.setEventType(EventType.APPLICATION_CREATED);
        invalidRequest.setActionType(ActionType.CREATE_NOTIFICATION);
        invalidRequest.setConditions("[{\"field\":\"unwhitelistedField\",\"operator\":\"INVALID_OP\",\"value\":\"val\"}]");

        mockMvc.perform(post("/api/v1/workflows/validate")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(false))
                .andExpect(jsonPath("$.data.errors", not(empty())));
    }

    @Test
    @DisplayName("Workflow Lifecycle: Should activate and pause workflow with immutable active state protection")
    void testActivatePauseAndImmutableState() throws Exception {
        WorkflowRequest request = new WorkflowRequest();
        request.setName("Stage Advance Alert");
        request.setEventType(EventType.STAGE_CHANGED);
        request.setActionType(ActionType.CREATE_NOTIFICATION);
        request.setConditions("[]");
        request.setPriority(20);

        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Stage Advance Alert")
                .ownerUserId(recruiterUser.getId())
                .createdBy(recruiterUser.getEmail())
                .eventType(EventType.STAGE_CHANGED)
                .actionType(ActionType.CREATE_NOTIFICATION)
                .status("DRAFT")
                .enabled(false)
                .workflowVersion(1)
                .build());

        // 1. Activate
        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/activate")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // 2. Active workflow is immutable - direct update must fail
        WorkflowRequest editRequest = new WorkflowRequest();
        editRequest.setName("Modified Stage Advance Alert");
        editRequest.setEventType(EventType.STAGE_CHANGED);
        editRequest.setActionType(ActionType.CREATE_NOTIFICATION);

        mockMvc.perform(put("/api/v1/workflows/" + rule.getId())
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(editRequest)))
                .andExpect(status().isBadRequest());

        // 3. Pause
        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/pause")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAUSED"));

        // 4. Update allowed when paused
        mockMvc.perform(put("/api/v1/workflows/" + rule.getId())
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(editRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(2));
    }

    @Test
    @DisplayName("Security & Tenant Isolation: Another user cannot access or modify unauthorized workflow")
    void testTenantIsolation_AccessDenied() throws Exception {
        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Recruiter Private Workflow")
                .ownerUserId(recruiterUser.getId())
                .companyId(company.getId())
                .eventType(EventType.INTERVIEW_CREATED)
                .actionType(ActionType.SEND_CALENDAR_REMINDER)
                .status("ACTIVE")
                .enabled(true)
                .workflowVersion(1)
                .build());

        // Unauthorized user attempts to fetch
        mockMvc.perform(get("/api/v1/workflows/" + rule.getId())
                        .header("Authorization", "Bearer " + anotherToken))
                .andExpect(status().isForbidden());

        // Unauthorized user attempts to pause
        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/pause")
                        .header("Authorization", "Bearer " + anotherToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Execution Recovery: Cancel pending execution and retry failed execution")
    void testCancelAndRetryExecution_Success() throws Exception {
        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Interview Cancellation Notice")
                .ownerUserId(recruiterUser.getId())
                .eventType(EventType.INTERVIEW_CANCELLED)
                .actionType(ActionType.SEND_EMAIL)
                .status("ACTIVE")
                .enabled(true)
                .workflowVersion(1)
                .build());

        // 1. Create a PENDING execution and cancel it
        AutomationExecution pendingExec = automationExecutionRepository.save(AutomationExecution.builder()
                .eventId("evt-test-101")
                .ruleId(rule.getId())
                .actionType(ActionType.SEND_EMAIL)
                .userId(recruiterUser.getId())
                .status(ExecutionStatus.PENDING)
                .attemptCount(0)
                .build());

        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/executions/" + pendingExec.getId() + "/cancel")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        // 2. Create a FAILED execution and retry it
        AutomationExecution failedExec = automationExecutionRepository.save(AutomationExecution.builder()
                .eventId("evt-test-102")
                .ruleId(rule.getId())
                .actionType(ActionType.SEND_EMAIL)
                .userId(recruiterUser.getId())
                .status(ExecutionStatus.FAILED)
                .failureReason("SMTP connection timeout")
                .attemptCount(3)
                .build());

        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/executions/" + failedExec.getId() + "/retry")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RETRYING"));
    }

    @Test
    @DisplayName("Catalog: Supported recruitment triggers and actions catalog returned")
    void testGetWorkflowCatalog_Success() throws Exception {
        mockMvc.perform(get("/api/v1/workflows/catalog")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.triggers", hasItem("STAGE_CHANGED")))
                .andExpect(jsonPath("$.data.triggers", hasItem("APPLICATION_SUBMITTED")))
                .andExpect(jsonPath("$.data.actions", hasItem("UPDATE_APPLICATION_STATUS")));
    }
}
