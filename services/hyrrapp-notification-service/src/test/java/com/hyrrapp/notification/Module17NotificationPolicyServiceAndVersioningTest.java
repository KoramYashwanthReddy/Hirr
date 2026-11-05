package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.NotificationPolicyRequest;
import com.hyrrapp.notification.dto.NotificationResponse;
import com.hyrrapp.notification.dto.PolicyDecisionResponse;
import com.hyrrapp.notification.dto.PolicyEvaluationRequest;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.PolicyDecisionOutcome;
import com.hyrrapp.notification.entity.PolicyReasonCode;
import com.hyrrapp.notification.entity.PolicyScopeType;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationPolicyRepository;
import com.hyrrapp.notification.repository.NotificationPolicyVersionRepository;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import com.hyrrapp.notification.service.NotificationPolicyService;
import com.hyrrapp.notification.service.NotificationService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 17: Notification Policy Service, Recipient Rules, Priority Management & Versioned Configuration Suite")
class Module17NotificationPolicyServiceAndVersioningTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private NotificationPolicyService policyService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationPolicyRepository policyRepository;

    @Autowired
    private NotificationPolicyVersionRepository versionRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository preferenceRepository;

    @Autowired
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";
    private static final String INTERNAL_KEY = "internal-service-secret-key-min-32-chars-long";

    private String superAdminToken;
    private String companyAdminTenant10Token;
    private String companyAdminTenant20Token;
    private String standardCandidateToken;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        notificationRepository.deleteAll();
        preferenceRepository.deleteAll();
        deliveryRecordRepository.deleteAll();
        versionRepository.deleteAll();
        policyRepository.deleteAll();
        policyService.invalidatePolicyCache();
        policyService.ensureDefaultPoliciesSeeded();

        superAdminToken = generateJwt(1L, "superadmin@hyrrapp.com", "SUPERADMIN", null);
        companyAdminTenant10Token = generateJwt(201L, "admin10@company.com", "COMPANY_ADMIN", 10L);
        companyAdminTenant20Token = generateJwt(202L, "admin20@company.com", "COMPANY_ADMIN", 20L);
        standardCandidateToken = generateJwt(301L, "candidate@hyrrapp.com", "USER", null);
    }

    private String generateJwt(Long userId, String email, String role, Long companyId) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        var builder = Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600_000));
        if (companyId != null) {
            builder.claim("companyId", companyId);
        }
        return builder.signWith(key).compact();
    }

    @Test
    @DisplayName("1. Specificity Precedence: TENANT_SCOPED > NOTIFICATION_TYPE > COMMUNICATION_PURPOSE > GLOBAL_DEFAULT")
    void testPolicyPrecedenceHierarchyAndPriorityClamping() {
        Long userId = 1001L;
        Long tenantId = 10L;

        // Baseline: APPLICATION_CREATED matches PURPOSE_RECRUITMENT_TRANSACTIONAL_POLICY (priority NORMAL)
        PolicyDecisionResponse baseline = policyService.evaluate(PolicyEvaluationRequest.builder()
                .userId(userId)
                .tenantId(tenantId)
                .notificationType(NotificationType.APPLICATION_CREATED)
                .build());
        assertThat(baseline.getOutcome()).isEqualTo(PolicyDecisionOutcome.ALLOW);
        assertThat(baseline.getMatchedPolicyKey()).isEqualTo("PURPOSE_RECRUITMENT_TRANSACTIONAL_POLICY");
        assertThat(baseline.getEffectivePriority()).isEqualTo(NotificationPriority.NORMAL);

        // Add NOTIFICATION_TYPE policy for APPLICATION_CREATED restricting channels to IN_APP only and priority HIGH
        policyService.createDraftPolicy(NotificationPolicyRequest.builder()
                .policyKey("TYPE_APP_CREATED_POLICY")
                .name("Application Created Type Policy")
                .scopeType(PolicyScopeType.NOTIFICATION_TYPE)
                .targetNotificationType(NotificationType.APPLICATION_CREATED)
                .precedence(200)
                .actionOutcome(PolicyDecisionOutcome.ALLOW)
                .assignedPriority(NotificationPriority.HIGH)
                .minPriority(NotificationPriority.NORMAL)
                .maxPriority(NotificationPriority.HIGH)
                .allowedChannels(List.of("IN_APP"))
                .build(), "1", "SUPERADMIN", null, "corr-1");
        policyService.activatePolicy("TYPE_APP_CREATED_POLICY", null, "Activate type policy", "1", "SUPERADMIN", null, "corr-1");

        PolicyDecisionResponse typeMatch = policyService.evaluate(PolicyEvaluationRequest.builder()
                .userId(userId)
                .tenantId(tenantId)
                .notificationType(NotificationType.APPLICATION_CREATED)
                .requestedPriority(NotificationPriority.CRITICAL) // Should be clamped to maxPriority HIGH
                .build());
        assertThat(typeMatch.getMatchedPolicyKey()).isEqualTo("TYPE_APP_CREATED_POLICY");
        assertThat(typeMatch.getEffectivePriority()).isEqualTo(NotificationPriority.HIGH);
        assertThat(typeMatch.getReasonCodes()).contains(PolicyReasonCode.PRIORITY_CLAMPED_BY_POLICY, PolicyReasonCode.CHANNEL_RESTRICTED_BY_POLICY);
        assertThat(typeMatch.getPermittedChannels()).containsExactly(NotificationChannel.IN_APP);

        // Add TENANT_SCOPED policy for tenant 10 overriding APPLICATION_CREATED to DEFER
        policyService.createDraftPolicy(NotificationPolicyRequest.builder()
                .policyKey("TENANT_10_APP_DEFER_POLICY")
                .name("Tenant 10 Deferred Application Policy")
                .scopeType(PolicyScopeType.TENANT_SCOPED)
                .tenantId(tenantId)
                .targetNotificationType(NotificationType.APPLICATION_CREATED)
                .precedence(50) // Even with lower numeric precedence, TENANT_SCOPED specificity tier (400) wins over NOTIFICATION_TYPE (300)
                .actionOutcome(PolicyDecisionOutcome.DEFER)
                .assignedPriority(NotificationPriority.LOW)
                .allowedChannels(List.of("IN_APP"))
                .build(), "201", "COMPANY_ADMIN", tenantId, "corr-2");
        policyService.activatePolicy("TENANT_10_APP_DEFER_POLICY", null, "Activate tenant defer policy", "201", "COMPANY_ADMIN", tenantId, "corr-2");

        PolicyDecisionResponse tenantMatch = policyService.evaluate(PolicyEvaluationRequest.builder()
                .userId(userId)
                .tenantId(tenantId)
                .callerTenantId(tenantId)
                .notificationType(NotificationType.APPLICATION_CREATED)
                .build());
        assertThat(tenantMatch.getOutcome()).isEqualTo(PolicyDecisionOutcome.DEFER);
        assertThat(tenantMatch.getMatchedPolicyKey()).isEqualTo("TENANT_10_APP_DEFER_POLICY");
        assertThat(tenantMatch.getReasonCodes()).contains(PolicyReasonCode.EXPLICIT_POLICY_DEFER);
    }

    @Test
    @DisplayName("2. Equal-Precedence Conflict Resolution: Deterministic most-restrictive outcome and channel intersection")
    void testEqualPrecedenceConflictResolution() {
        policyService.createDraftPolicy(NotificationPolicyRequest.builder()
                .policyKey("CONFLICT_POLICY_A_ALLOW")
                .name("Conflict Policy A Allow")
                .scopeType(PolicyScopeType.NOTIFICATION_TYPE)
                .targetNotificationType(NotificationType.NETWORK_NEW_FOLLOWER)
                .precedence(500)
                .actionOutcome(PolicyDecisionOutcome.ALLOW)
                .assignedPriority(NotificationPriority.LOW)
                .allowedChannels(List.of("IN_APP", "EMAIL"))
                .build(), "1", "SUPERADMIN", null, "corr-c1");
        policyService.activatePolicy("CONFLICT_POLICY_A_ALLOW", null, "Activate A", "1", "SUPERADMIN", null, "corr-c1");

        policyService.createDraftPolicy(NotificationPolicyRequest.builder()
                .policyKey("CONFLICT_POLICY_B_SUPPRESS")
                .name("Conflict Policy B Suppress")
                .scopeType(PolicyScopeType.NOTIFICATION_TYPE)
                .targetNotificationType(NotificationType.NETWORK_NEW_FOLLOWER)
                .precedence(500)
                .actionOutcome(PolicyDecisionOutcome.SUPPRESS)
                .assignedPriority(NotificationPriority.LOW)
                .allowedChannels(List.of("IN_APP"))
                .build(), "1", "SUPERADMIN", null, "corr-c2");
        policyService.activatePolicy("CONFLICT_POLICY_B_SUPPRESS", null, "Activate B", "1", "SUPERADMIN", null, "corr-c2");

        PolicyDecisionResponse decision = policyService.evaluate(PolicyEvaluationRequest.builder()
                .userId(1002L)
                .notificationType(NotificationType.NETWORK_NEW_FOLLOWER)
                .build());

        assertThat(decision.getOutcome()).isEqualTo(PolicyDecisionOutcome.SUPPRESS);
        assertThat(decision.getReasonCodes()).contains(
                PolicyReasonCode.POLICY_MATCHED,
                PolicyReasonCode.POLICY_CONFLICT_RESOLVED_RESTRICTIVE,
                PolicyReasonCode.EXPLICIT_POLICY_SUPPRESSION
        );
    }

    @Test
    @DisplayName("3. Recipient Eligibility, Account Status, Consent Precedence & Mandatory Security Protection")
    void testRecipientEligibilityConsentAndMandatorySecurityRules() throws Exception {
        // 1. Ineligible role: CANDIDATE cannot receive VERIFICATION_REVIEWER_ACTION_REQUIRED
        PolicyDecisionResponse ineligibleRole = policyService.evaluate(PolicyEvaluationRequest.builder()
                .userId(2001L)
                .notificationType(NotificationType.VERIFICATION_REVIEWER_ACTION_REQUIRED)
                .recipientRole("CANDIDATE")
                .build());
        assertThat(ineligibleRole.getOutcome()).isEqualTo(PolicyDecisionOutcome.REJECT);
        assertThat(ineligibleRole.getReasonCodes()).contains(PolicyReasonCode.RECIPIENT_NOT_ELIGIBLE);

        // 2. Inactive recipient account -> REJECT with RECIPIENT_ACCOUNT_RESTRICTED
        PolicyDecisionResponse restrictedAccount = policyService.evaluate(PolicyEvaluationRequest.builder()
                .userId(2002L)
                .notificationType(NotificationType.APPLICATION_CREATED)
                .recipientAccountActive(false)
                .build());
        assertThat(restrictedAccount.getOutcome()).isEqualTo(PolicyDecisionOutcome.REJECT);
        assertThat(restrictedAccount.getReasonCodes()).contains(PolicyReasonCode.RECIPIENT_ACCOUNT_RESTRICTED);

        // 3. Cross-tenant violation -> REJECT with CROSS_TENANT_VIOLATION
        PolicyDecisionResponse crossTenant = policyService.evaluate(PolicyEvaluationRequest.builder()
                .userId(2003L)
                .tenantId(20L)
                .callerTenantId(10L)
                .notificationType(NotificationType.APPLICATION_CREATED)
                .build());
        assertThat(crossTenant.getOutcome()).isEqualTo(PolicyDecisionOutcome.REJECT);
        assertThat(crossTenant.getReasonCodes()).contains(PolicyReasonCode.CROSS_TENANT_VIOLATION);

        // 4. Consent withdrawal takes precedence over an ALLOW policy for optional/transactional notifications
        preferenceRepository.save(NotificationPreference.builder()
                .userId(2004L)
                .enabled(false)
                .build());
        PolicyDecisionResponse consentDenied = policyService.evaluate(PolicyEvaluationRequest.builder()
                .userId(2004L)
                .notificationType(NotificationType.INTERVIEW_CREATED)
                .build());
        assertThat(consentDenied.getOutcome()).isEqualTo(PolicyDecisionOutcome.SUPPRESS);
        assertThat(consentDenied.getReasonCodes()).contains(PolicyReasonCode.PREFERENCE_DISABLED);

        // 5. Mandatory security notification (COMPANY_SUSPENDED) cannot be suppressed by user opt-out OR by policy validation
        PolicyDecisionResponse mandatorySecurity = policyService.evaluate(PolicyEvaluationRequest.builder()
                .userId(2004L)
                .notificationType(NotificationType.COMPANY_SUSPENDED)
                .recipientRole("COMPANY_ADMIN")
                .build());
        assertThat(mandatorySecurity.getOutcome()).isEqualTo(PolicyDecisionOutcome.ALLOW);
        assertThat(mandatorySecurity.getEffectivePriority()).isEqualTo(NotificationPriority.CRITICAL);

        // Attempting to validate a policy that suppresses ESSENTIAL_SECURITY_AND_COMPLIANCE returns 400 Bad Request
        NotificationPolicyRequest invalidSecuritySuppress = NotificationPolicyRequest.builder()
                .policyKey("ILLEGAL_SECURITY_SUPPRESS")
                .name("Illegal Security Suppression Policy")
                .scopeType(PolicyScopeType.COMMUNICATION_PURPOSE)
                .targetPurpose(CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE)
                .precedence(999)
                .actionOutcome(PolicyDecisionOutcome.SUPPRESS)
                .assignedPriority(NotificationPriority.CRITICAL)
                .build();

        mockMvc.perform(post("/api/v1/admin/notification-policies/validate")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidSecuritySuppress)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Attempting to validate a policy with PLANNED channel SMS returns 400 Bad Request
        NotificationPolicyRequest unsupportedChannelReq = NotificationPolicyRequest.builder()
                .policyKey("UNSUPPORTED_SMS_POLICY")
                .name("Unsupported SMS Channel Policy")
                .scopeType(PolicyScopeType.NOTIFICATION_TYPE)
                .targetNotificationType(NotificationType.INTERVIEW_REMINDER)
                .precedence(200)
                .actionOutcome(PolicyDecisionOutcome.ALLOW)
                .assignedPriority(NotificationPriority.HIGH)
                .allowedChannels(List.of("IN_APP", "SMS"))
                .build();

        mockMvc.perform(post("/api/v1/admin/notification-policies/validate")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unsupportedChannelReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("4. Versioning, Optimistic Locking (409 Conflict), Atomic Activation, History Preservation & Rollback")
    void testPolicyVersioningConcurrencyActivationAndRollback() throws Exception {
        // 1. Create Draft v1
        NotificationPolicyRequest v1Request = NotificationPolicyRequest.builder()
                .policyKey("INTERVIEW_RESCHEDULE_POLICY")
                .name("Interview Reschedule Policy v1")
                .description("Initial v1 draft allowing IN_APP and EMAIL")
                .scopeType(PolicyScopeType.NOTIFICATION_TYPE)
                .targetNotificationType(NotificationType.INTERVIEW_RESCHEDULED)
                .precedence(450)
                .actionOutcome(PolicyDecisionOutcome.ALLOW)
                .assignedPriority(NotificationPriority.HIGH)
                .allowedChannels(List.of("IN_APP", "EMAIL"))
                .changeReason("Initial draft v1")
                .build();

        MvcResult createRes = mockMvc.perform(post("/api/v1/admin/notification-policies")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(v1Request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.policyKey").value("INTERVIEW_RESCHEDULE_POLICY"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.latestVersionNumber").value(1))
                .andReturn();

        JsonNode createdNode = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data");
        long initialLockVersion = createdNode.path("lockVersion").asLong();

        // 2. Activate v1
        mockMvc.perform(post("/api/v1/admin/notification-policies/INTERVIEW_RESCHEDULE_POLICY/activate")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("expectedLockVersion", String.valueOf(initialLockVersion))
                        .param("reason", "Promote v1 to production"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.activeVersionNumber").value(1));

        // 3. Stale lockVersion update attempt must fail with 409 Conflict
        NotificationPolicyRequest staleUpdate = NotificationPolicyRequest.builder()
                .policyKey("INTERVIEW_RESCHEDULE_POLICY")
                .name("Stale Update")
                .scopeType(PolicyScopeType.NOTIFICATION_TYPE)
                .targetNotificationType(NotificationType.INTERVIEW_RESCHEDULED)
                .precedence(450)
                .actionOutcome(PolicyDecisionOutcome.ALLOW)
                .assignedPriority(NotificationPriority.NORMAL)
                .allowedChannels(List.of("IN_APP"))
                .expectedLockVersion(initialLockVersion) // Stale because activation incremented lockVersion!
                .build();

        mockMvc.perform(put("/api/v1/admin/notification-policies/INTERVIEW_RESCHEDULE_POLICY")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(staleUpdate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        // 4. Valid update to v2 (restricting channel to IN_APP only) and activate v2
        NotificationPolicyRequest v2Update = NotificationPolicyRequest.builder()
                .policyKey("INTERVIEW_RESCHEDULE_POLICY")
                .name("Interview Reschedule Policy v2 (In-App Only)")
                .scopeType(PolicyScopeType.NOTIFICATION_TYPE)
                .targetNotificationType(NotificationType.INTERVIEW_RESCHEDULED)
                .precedence(460)
                .actionOutcome(PolicyDecisionOutcome.ALLOW)
                .assignedPriority(NotificationPriority.NORMAL)
                .allowedChannels(List.of("IN_APP"))
                .changeReason("Restrict to IN_APP in v2")
                .build();

        mockMvc.perform(put("/api/v1/admin/notification-policies/INTERVIEW_RESCHEDULE_POLICY")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(v2Update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.latestVersionNumber").value(2));

        mockMvc.perform(post("/api/v1/admin/notification-policies/INTERVIEW_RESCHEDULE_POLICY/activate")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("reason", "Activate v2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeVersionNumber").value(2));

        // 5. Rollback to v1 -> creates traceable v3 with restoredFromVersion = 1 and restores EMAIL channel + HIGH priority
        mockMvc.perform(post("/api/v1/admin/notification-policies/INTERVIEW_RESCHEDULE_POLICY/rollback/1")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("reason", "Restore EMAIL channel from v1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.activeVersionNumber").value(3))
                .andExpect(jsonPath("$.data.latestVersionNumber").value(3))
                .andExpect(jsonPath("$.data.assignedPriority").value("HIGH"))
                .andExpect(jsonPath("$.data.allowedChannels", hasItem("EMAIL")));

        // 6. Verify immutable version history contains v3 (ACTIVE, restoredFromVersion=1), v2 (ROLLED_BACK), and v1 (SUPERSEDED)
        mockMvc.perform(get("/api/v1/admin/notification-policies/INTERVIEW_RESCHEDULE_POLICY/history")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].versionNumber").value(3))
                .andExpect(jsonPath("$.data[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.data[0].restoredFromVersion").value(1))
                .andExpect(jsonPath("$.data[1].versionNumber").value(2))
                .andExpect(jsonPath("$.data[1].status").value("ROLLED_BACK"))
                .andExpect(jsonPath("$.data[2].versionNumber").value(1))
                .andExpect(jsonPath("$.data[2].status").value("SUPERSEDED"));
    }

    @Test
    @DisplayName("5. Dry-Run Preview, Internal Service Policy Evaluation & NotificationService Lifecycle Integration")
    void testDryRunPreviewInternalEndpointAndLifecycleIntegration() throws Exception {
        long countBeforePreview = notificationRepository.count();

        // 1. Dry-run preview with a transient proposedPolicy that suppresses CALENDAR_EVENT_UPDATED
        PolicyEvaluationRequest previewRequest = PolicyEvaluationRequest.builder()
                .userId(3001L)
                .tenantId(10L)
                .notificationType(NotificationType.CALENDAR_EVENT_UPDATED)
                .proposedPolicy(NotificationPolicyRequest.builder()
                        .policyKey("TRANSIENT_PREVIEW_POLICY")
                        .name("Transient Preview Suppression")
                        .scopeType(PolicyScopeType.NOTIFICATION_TYPE)
                        .targetNotificationType(NotificationType.CALENDAR_EVENT_UPDATED)
                        .precedence(800)
                        .actionOutcome(PolicyDecisionOutcome.SUPPRESS)
                        .assignedPriority(NotificationPriority.LOW)
                        .allowedChannels(List.of("IN_APP"))
                        .build())
                .build();

        mockMvc.perform(post("/api/v1/admin/notification-policies/preview")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(previewRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dryRun").value(true))
                .andExpect(jsonPath("$.data.outcome").value("SUPPRESS"))
                .andExpect(jsonPath("$.data.matchedPolicyKey").value("TRANSIENT_PREVIEW_POLICY"));

        // Confirm zero notifications or policies were persisted by preview
        assertThat(notificationRepository.count()).isEqualTo(countBeforePreview);
        assertThat(policyRepository.existsByPolicyKey("TRANSIENT_PREVIEW_POLICY")).isFalse();

        // 2. Internal service evaluation endpoint (/internal/v1/notifications/policy-evaluate)
        mockMvc.perform(post("/internal/v1/notifications/policy-evaluate")
                        .header("X-Internal-Service-Key", INTERNAL_KEY)
                        .header("X-Service-Name", "hyrrapp-application-service")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(PolicyEvaluationRequest.builder()
                                .userId(3002L)
                                .tenantId(10L)
                                .notificationType(NotificationType.APPLICATION_STATUS_CHANGED)
                                .build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("ALLOW"))
                .andExpect(jsonPath("$.data.matchedPolicyKey").value("PURPOSE_RECRUITMENT_TRANSACTIONAL_POLICY"));

        // 3. End-to-end NotificationService.createNotification records policyKey, policyVersion, and effectivePriority
        NotificationResponse created = notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(3003L)
                .tenantId(10L)
                .type(NotificationType.VERIFICATION_STAGE_APPROVED)
                .title("Verification Stage Approved")
                .message("Your company verification stage was approved.")
                .build());

        assertThat(created).isNotNull();
        assertThat(created.getPriority()).isEqualTo(NotificationPriority.HIGH);
        assertThat(created.getPolicyKey()).isEqualTo("PURPOSE_VERIFICATION_WORKFLOW_POLICY");
        assertThat(created.getPolicyVersion()).isEqualTo(1);
        assertThat(created.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.COMPLETED);
    }

    @Test
    @DisplayName("6. Administrative RBAC & Tenant Scope Isolation: COMPANY_ADMIN restricted to own TENANT_SCOPED policies")
    void testAdminRbacAndCompanyAdminTenantScopeIsolation() throws Exception {
        // 1. Unauthenticated -> 401
        mockMvc.perform(get("/api/v1/admin/notification-policies"))
                .andExpect(status().isUnauthorized());

        // 2. Standard USER -> 403 Forbidden
        mockMvc.perform(get("/api/v1/admin/notification-policies")
                        .header("Authorization", "Bearer " + standardCandidateToken))
                .andExpect(status().isForbidden());

        // 3. COMPANY_ADMIN (tenant 10) attempting to create a GLOBAL_DEFAULT policy -> 403 Forbidden
        NotificationPolicyRequest globalAttempt = NotificationPolicyRequest.builder()
                .policyKey("ILLEGAL_GLOBAL_BY_COMPANY_ADMIN")
                .name("Illegal Global Policy")
                .scopeType(PolicyScopeType.GLOBAL_DEFAULT)
                .precedence(500)
                .actionOutcome(PolicyDecisionOutcome.ALLOW)
                .assignedPriority(NotificationPriority.NORMAL)
                .build();

        mockMvc.perform(post("/api/v1/admin/notification-policies")
                        .header("Authorization", "Bearer " + companyAdminTenant10Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(globalAttempt)))
                .andExpect(status().isForbidden());

        // 4. COMPANY_ADMIN (tenant 10) attempting to create a TENANT_SCOPED policy for tenant 20 -> 403 Forbidden
        NotificationPolicyRequest crossTenantAttempt = NotificationPolicyRequest.builder()
                .policyKey("TENANT_20_CROSS_ATTEMPT")
                .name("Cross Tenant Policy")
                .scopeType(PolicyScopeType.TENANT_SCOPED)
                .tenantId(20L)
                .targetNotificationType(NotificationType.INTERVIEW_CREATED)
                .precedence(300)
                .actionOutcome(PolicyDecisionOutcome.ALLOW)
                .assignedPriority(NotificationPriority.HIGH)
                .build();

        mockMvc.perform(post("/api/v1/admin/notification-policies")
                        .header("Authorization", "Bearer " + companyAdminTenant10Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossTenantAttempt)))
                .andExpect(status().isForbidden());

        // 5. COMPANY_ADMIN (tenant 10) creating a TENANT_SCOPED policy for their own tenant 10 -> 201 Created
        NotificationPolicyRequest validTenant10Policy = NotificationPolicyRequest.builder()
                .policyKey("TENANT_10_OWN_POLICY")
                .name("Tenant 10 Interview Policy")
                .scopeType(PolicyScopeType.TENANT_SCOPED)
                .tenantId(10L)
                .targetNotificationType(NotificationType.INTERVIEW_CREATED)
                .precedence(300)
                .actionOutcome(PolicyDecisionOutcome.ALLOW)
                .assignedPriority(NotificationPriority.HIGH)
                .allowedChannels(List.of("IN_APP", "EMAIL"))
                .build();

        mockMvc.perform(post("/api/v1/admin/notification-policies")
                        .header("Authorization", "Bearer " + companyAdminTenant10Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validTenant10Policy)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.tenantId").value(10));

        // 6. COMPANY_ADMIN (tenant 20) attempting to read or activate tenant 10's policy -> 403 Forbidden
        mockMvc.perform(get("/api/v1/admin/notification-policies/TENANT_10_OWN_POLICY")
                        .header("Authorization", "Bearer " + companyAdminTenant20Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/admin/notification-policies/TENANT_10_OWN_POLICY/activate")
                        .header("Authorization", "Bearer " + companyAdminTenant20Token))
                .andExpect(status().isForbidden());
    }
}

