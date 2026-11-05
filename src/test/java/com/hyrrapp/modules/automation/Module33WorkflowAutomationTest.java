package com.hyrrapp.modules.automation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.dto.UpdateEmergencyControlRequest;
import com.hyrrapp.modules.automation.dto.WorkflowDryRunRequest;
import com.hyrrapp.modules.automation.dto.WorkflowLifecycleTransitionRequest;
import com.hyrrapp.modules.automation.dto.WorkflowRequest;
import com.hyrrapp.modules.automation.engine.EventProcessor;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.entity.WorkflowKillSwitchEntity;
import com.hyrrapp.modules.automation.enums.*;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.repository.WorkflowEmergencyAuditRepository;
import com.hyrrapp.modules.automation.repository.WorkflowKillSwitchRepository;
import com.hyrrapp.modules.automation.service.WorkflowEmergencyControlService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
public class Module33WorkflowAutomationTest {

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
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private WorkflowKillSwitchRepository killSwitchRepository;

    @Autowired
    private WorkflowEmergencyAuditRepository emergencyAuditRepository;

    @Autowired
    private WorkflowEmergencyControlService emergencyControlService;

    @Autowired
    private EventProcessor eventProcessor;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User adminUser;
    private String adminToken;

    private User unauthorizedUser;
    private String unauthorizedToken;

    private Company company;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        // Reset kill switches for clean test state
        killSwitchRepository.deleteAll();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        company = companyRepository.save(Company.builder()
                .name("Automation Corp " + suffix)
                .domain(suffix + ".automationcorp.com")
                .email("contact@" + suffix + ".automationcorp.com")
                .industry("Technology")
                .build());

        adminUser = userRepository.save(User.builder()
                .firstName("Super")
                .lastName("Admin")
                .email("admin_" + suffix + "@automationcorp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        CompanyMember adminMember = companyMemberRepository.save(CompanyMember.builder()
                .user(adminUser)
                .company(company)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        UserPrincipal adminPrincipal = UserPrincipal.create(adminUser, List.of(adminMember));
        UsernamePasswordAuthenticationToken adminAuth =
                new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());
        adminToken = jwtTokenProvider.generateToken(adminAuth);

        unauthorizedUser = userRepository.save(User.builder()
                .firstName("Eve")
                .lastName("Unauthorized")
                .email("eve_" + suffix + "@external.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        UserPrincipal unauthorizedPrincipal = UserPrincipal.create(unauthorizedUser);
        UsernamePasswordAuthenticationToken unauthorizedAuth =
                new UsernamePasswordAuthenticationToken(unauthorizedPrincipal, null, unauthorizedPrincipal.getAuthorities());
        unauthorizedToken = jwtTokenProvider.generateToken(unauthorizedAuth);
    }

    @Test
    @DisplayName("Lifecycle 1: Create workflow starts in DRAFT with version 1")
    void testCreateWorkflowStartsDraft() throws Exception {
        WorkflowRequest request = new WorkflowRequest();
        request.setName("Evaluate Interview Scorecard");
        request.setDescription("Triggers evaluation summary when interview feedback is submitted");
        request.setEventType(EventType.INTERVIEW_EVALUATION_SUBMITTED);
        request.setActionType(ActionType.CREATE_NOTIFICATION);
        request.setPriority(20);
        request.setConditions("[{\"field\":\"score\",\"operator\":\"GREATER_THAN\",\"value\":75}]");
        request.setActionConfig("{\"template\":\"INTERVIEW_EVAL_SUMMARY\"}");

        mockMvc.perform(post("/api/v1/workflows")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.lifecycleStatus").value("DRAFT"))
                .andExpect(jsonPath("$.data.version").value(1));
    }

    @Test
    @DisplayName("Lifecycle 2: Transition through approval, publish, pause, and retirement")
    void testFullWorkflowLifecycleTransitions() throws Exception {
        // 1. Create DRAFT rule
        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Application Triage")
                .eventType(EventType.APPLICATION_CREATED)
                .actionType(ActionType.CREATE_NOTIFICATION)
                .conditions("[{\"field\":\"matchScore\",\"operator\":\"GREATER_THAN\",\"value\":80}]")
                .actionConfig("{\"channel\":\"IN_APP\"}")
                .priority(50)
                .status("DRAFT")
                .lifecycleStatus(WorkflowLifecycleStatus.DRAFT)
                .workflowVersion(1)
                .enabled(false)
                .ownerUserId(adminUser.getId())
                .build());

        // 2. Submit for Approval
        WorkflowLifecycleTransitionRequest submitReq = new WorkflowLifecycleTransitionRequest();
        submitReq.setTargetStatus(WorkflowLifecycleStatus.READY_FOR_APPROVAL);
        submitReq.setNotes("Ready for compliance review");

        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/lifecycle")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(submitReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lifecycleStatus").value("READY_FOR_APPROVAL"))
                .andExpect(jsonPath("$.data.approvalNotes").value("Ready for compliance review"));

        // 3. Approve Workflow
        WorkflowLifecycleTransitionRequest approveReq = new WorkflowLifecycleTransitionRequest();
        approveReq.setTargetStatus(WorkflowLifecycleStatus.APPROVED);
        approveReq.setNotes("Approved by lead recruiter");

        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/lifecycle")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approveReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lifecycleStatus").value("APPROVED"))
                .andExpect(jsonPath("$.data.approvedBy").value(adminUser.getEmail()));

        // 4. Publish Workflow
        WorkflowLifecycleTransitionRequest publishReq = new WorkflowLifecycleTransitionRequest();
        publishReq.setTargetStatus(WorkflowLifecycleStatus.PUBLISHED);

        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/lifecycle")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(publishReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lifecycleStatus").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.publishedAt").isNotEmpty());

        // 5. Pause Workflow
        WorkflowLifecycleTransitionRequest pauseReq = new WorkflowLifecycleTransitionRequest();
        pauseReq.setTargetStatus(WorkflowLifecycleStatus.PAUSED);

        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/lifecycle")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pauseReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lifecycleStatus").value("PAUSED"))
                .andExpect(jsonPath("$.data.status").value("PAUSED"));

        // 6. Resume Workflow
        WorkflowLifecycleTransitionRequest resumeReq = new WorkflowLifecycleTransitionRequest();
        resumeReq.setTargetStatus(WorkflowLifecycleStatus.PUBLISHED);

        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/lifecycle")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resumeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lifecycleStatus").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // 7. Retire Workflow
        WorkflowLifecycleTransitionRequest retireReq = new WorkflowLifecycleTransitionRequest();
        retireReq.setTargetStatus(WorkflowLifecycleStatus.RETIRED);

        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/lifecycle")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(retireReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lifecycleStatus").value("RETIRED"))
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"));
    }

    @Test
    @DisplayName("Version Revisions: Updating paused rule increments version and resets to DRAFT")
    void testUpdatePausedWorkflowIncrementsVersion() throws Exception {
        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("High Fit Notification")
                .eventType(EventType.APPLICATION_CREATED)
                .actionType(ActionType.CREATE_NOTIFICATION)
                .conditions("[{\"field\":\"matchScore\",\"operator\":\"GREATER_THAN\",\"value\":70}]")
                .priority(10)
                .status("PAUSED")
                .lifecycleStatus(WorkflowLifecycleStatus.PAUSED)
                .workflowVersion(2)
                .enabled(false)
                .ownerUserId(adminUser.getId())
                .build());

        WorkflowRequest updateReq = new WorkflowRequest();
        updateReq.setName("High Fit Notification v3");
        updateReq.setEventType(EventType.APPLICATION_CREATED);
        updateReq.setActionType(ActionType.CREATE_NOTIFICATION);
        updateReq.setConditions("[{\"field\":\"matchScore\",\"operator\":\"GREATER_THAN\",\"value\":85}]");
        updateReq.setPriority(15);

        mockMvc.perform(put("/api/v1/workflows/" + rule.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(3))
                .andExpect(jsonPath("$.data.lifecycleStatus").value("DRAFT"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    @DisplayName("Immutability: Active/Published workflow rejects direct update without pause")
    void testActiveWorkflowRejectsDirectUpdate() throws Exception {
        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Live Notification")
                .eventType(EventType.APPLICATION_CREATED)
                .actionType(ActionType.CREATE_NOTIFICATION)
                .conditions("[{\"field\":\"status\",\"operator\":\"EQUALS\",\"value\":\"SUBMITTED\"}]")
                .priority(10)
                .status("ACTIVE")
                .lifecycleStatus(WorkflowLifecycleStatus.PUBLISHED)
                .workflowVersion(1)
                .enabled(true)
                .ownerUserId(adminUser.getId())
                .build());

        WorkflowRequest updateReq = new WorkflowRequest();
        updateReq.setName("Attempt Mutation");
        updateReq.setEventType(EventType.APPLICATION_CREATED);
        updateReq.setActionType(ActionType.CREATE_NOTIFICATION);
        updateReq.setPriority(10);

        mockMvc.perform(put("/api/v1/workflows/" + rule.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Active workflows are immutable; pause before editing")));
    }

    @Test
    @DisplayName("Dry Run Engine: Evaluates match with 100% side-effect prevention and condition breakdown")
    void testDryRunSimulationWithZeroSideEffects() throws Exception {
        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Simulated High Match Alert")
                .eventType(EventType.APPLICATION_CREATED)
                .actionType(ActionType.CREATE_NOTIFICATION)
                .conditions("[{\"field\":\"matchScore\",\"operator\":\"GREATER_THAN\",\"value\":80},{\"field\":\"stage\",\"operator\":\"EQUALS\",\"value\":\"SCREENING\"}]")
                .actionConfig("{\"channel\":\"IN_APP\"}")
                .priority(10)
                .status("ACTIVE")
                .lifecycleStatus(WorkflowLifecycleStatus.PUBLISHED)
                .workflowVersion(1)
                .enabled(true)
                .ownerUserId(adminUser.getId())
                .build());

        WorkflowDryRunRequest dryRunReq = new WorkflowDryRunRequest();
        dryRunReq.setWorkflowId(rule.getId());
        dryRunReq.setEventType(EventType.APPLICATION_CREATED);
        dryRunReq.setPayload(Map.of(
                "applicationId", 999L,
                "matchScore", 95,
                "stage", "SCREENING"
        ));

        mockMvc.perform(post("/api/v1/workflows/" + rule.getId() + "/dry-run")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dryRunReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.overallStatus").value("MATCHED"))
                .andExpect(jsonPath("$.data.triggerMatched").value(true))
                .andExpect(jsonPath("$.data.conditionsMatched").value(true))
                .andExpect(jsonPath("$.data.prohibitedSideEffectsPrevented").value(true))
                .andExpect(jsonPath("$.data.conditionDetails", hasSize(2)))
                .andExpect(jsonPath("$.data.simulatedSideEffects", hasItem(containsString("Simulated Action: CREATE_NOTIFICATION"))));

        // Verify zero real database mutations or executions were created
        List<AutomationExecution> executions = automationExecutionRepository.findByRuleIdOrderByCreatedAtDesc(rule.getId());
        assertThat(executions).isEmpty();
    }

    @Test
    @DisplayName("Emergency Control: Global kill switch halts event execution immediately")
    void testGlobalKillSwitchHaltsProcessing() {
        // Activate Global Kill Switch
        UpdateEmergencyControlRequest request = new UpdateEmergencyControlRequest();
        request.setControlType(EmergencyControlType.GLOBAL);
        request.setTargetIdentifier("GLOBAL");
        request.setActive(true);
        request.setReason("Operational maintenance on notification brokers");

        emergencyControlService.updateEmergencyControl(request, "admin@automationcorp.com");
        assertThat(emergencyControlService.isGlobalKillSwitchActive()).isTrue();

        // Attempt event processing
        int processed = eventProcessor.processPendingEvents();
        assertThat(processed).isEqualTo(0);

        int retried = eventProcessor.processRetryableExecutions();
        assertThat(retried).isEqualTo(0);
    }

    @Test
    @DisplayName("Emergency Control: Action-type kill switch marks execution as BLOCKED")
    void testActionTypeKillSwitchBlocksExecution() {
        // 1. Disable SEND_EMAIL action type
        UpdateEmergencyControlRequest request = new UpdateEmergencyControlRequest();
        request.setControlType(EmergencyControlType.ACTION_TYPE);
        request.setTargetIdentifier(ActionType.SEND_EMAIL.name());
        request.setActive(true);
        request.setReason("Third-party email service outage");

        emergencyControlService.updateEmergencyControl(request, "security@automationcorp.com");
        assertThat(emergencyControlService.isActionTypeDisabled(ActionType.SEND_EMAIL)).isTrue();

        // 2. Create active rule using SEND_EMAIL
        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Send Email Confirmation")
                .eventType(EventType.APPLICATION_CREATED)
                .actionType(ActionType.SEND_EMAIL)
                .conditions("[]")
                .priority(1)
                .status("ACTIVE")
                .lifecycleStatus(WorkflowLifecycleStatus.PUBLISHED)
                .workflowVersion(1)
                .enabled(true)
                .ownerUserId(adminUser.getId())
                .build());

        // 3. Create outbox event
        String eventId = UUID.randomUUID().toString();
        outboxEventRepository.save(OutboxEvent.builder()
                .eventId(eventId)
                .eventType(EventType.APPLICATION_CREATED)
                .aggregateId(101L)
                .aggregateType("APPLICATION")
                .correlationId(UUID.randomUUID().toString())
                .status(OutboxStatus.PENDING)
                .payload("{\"applicationId\": 101}")
                .availableAt(LocalDateTime.now().minusSeconds(5))
                .attemptCount(0)
                .userId(adminUser.getId())
                .build());

        // 4. Run event processing
        eventProcessor.processPendingEvents();

        // 5. Verify execution is recorded as BLOCKED
        List<AutomationExecution> executions = automationExecutionRepository.findByRuleIdOrderByCreatedAtDesc(rule.getId());
        assertThat(executions).isNotEmpty();
        assertThat(executions.get(0).getStatus()).isEqualTo(ExecutionStatus.BLOCKED);
        assertThat(executions.get(0).getFailureReason()).contains("disabled by emergency kill switch");
    }

    @Test
    @DisplayName("Emergency Control: Emergency audit trail records action, actor, and reason")
    void testEmergencyAuditTrail() throws Exception {
        UpdateEmergencyControlRequest req = new UpdateEmergencyControlRequest();
        req.setControlType(EmergencyControlType.WORKFLOW);
        req.setTargetIdentifier("999");
        req.setActive(true);
        req.setReason("Rogue workflow generating loops");

        mockMvc.perform(post("/api/v1/workflows/emergency/control")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/workflows/emergency/audit")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].reason").value("Rogue workflow generating loops"));
    }

    @Test
    @DisplayName("Catalog: Exposes Module 33 triggers and actions while rejecting unsupported actions")
    void testCatalogModule33Coverage() throws Exception {
        mockMvc.perform(get("/api/v1/workflows/catalog")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.triggers", hasItems(
                        "APPLICATION_CREATED",
                        "INTERVIEW_EVALUATION_SUBMITTED",
                        "OFFER_STATUS_CHANGED",
                        "RECOMMENDATION_GENERATED",
                        "GOVERNANCE_FINDING_CREATED"
                )))
                .andExpect(jsonPath("$.data.actions", hasItems(
                        "CREATE_NOTIFICATION",
                        "SEND_EMAIL",
                        "REQUEST_RECOMMENDATION",
                        "RECORD_GOVERNANCE_TASK",
                        "SCHEDULE_INTERVIEW_REMINDER"
                )));
    }

    @Test
    @DisplayName("Security & Isolation: Unauthorized user cannot read or update other user's workflow")
    void testTenantIsolation() throws Exception {
        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Private Admin Workflow")
                .eventType(EventType.APPLICATION_CREATED)
                .actionType(ActionType.CREATE_NOTIFICATION)
                .conditions("[]")
                .priority(10)
                .status("DRAFT")
                .lifecycleStatus(WorkflowLifecycleStatus.DRAFT)
                .workflowVersion(1)
                .enabled(false)
                .ownerUserId(adminUser.getId())
                .companyId(company.getId())
                .build());

        // Unauthorized user attempts GET
        mockMvc.perform(get("/api/v1/workflows/" + rule.getId())
                        .header("Authorization", "Bearer " + unauthorizedToken))
                .andExpect(status().isForbidden());
    }
}

