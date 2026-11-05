package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.dto.EmailStudioDraftRequest;
import com.hyrrapp.notification.dto.EmailStudioPublishRequest;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.EmailTemplateStudioService;
import com.hyrrapp.notification.workflow.AccountRecoveryAndVerificationWorkflowService;
import com.hyrrapp.notification.workflow.AccountRecoveryAndVerificationWorkflowService.IssuedSecurityTokenWorkflowResult;
import com.hyrrapp.notification.workflow.AccountRecoveryAndVerificationWorkflowService.PasswordResetAntiEnumerationResponse;
import com.hyrrapp.notification.workflow.AccountRecoveryAndVerificationWorkflowService.PasswordResetWorkflowRequest;
import com.hyrrapp.notification.workflow.EmailWorkflowExecutionResult;
import com.hyrrapp.notification.workflow.EmailWorkflowTriggerRequest;
import com.hyrrapp.notification.workflow.EmailWorkflowType;
import com.hyrrapp.notification.workflow.NotificationEmailWorkflowOrchestrator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 20: Comprehensive Automated Verification Suite for Authentication, Identity,
 * Account Recovery, Recruitment, and Administrative Email Workflows.
 */
@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
class Module20AuthenticationRecruitmentAdminEmailWorkflowsTest {

    private static final String INTERNAL_SERVICE_KEY = "internal-service-secret-key-min-32-chars-long";

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private NotificationEmailWorkflowOrchestrator workflowOrchestrator;

    @Autowired
    private AccountRecoveryAndVerificationWorkflowService accountRecoveryService;

    @Autowired
    private EmailTemplateStudioService templateStudioService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @AfterEach
    void tearDown() {
        deliveryRecordRepository.deleteAll();
        notificationRepository.deleteAll();
    }

    @Test
    @DisplayName("1. Registration Confirmation & Idempotency: triggers once and deduplicates replayed registration events")
    void registrationConfirmationAndIdempotency() {
        String eventId = "evt-reg-" + UUID.randomUUID();
        EmailWorkflowExecutionResult first = accountRecoveryService.triggerRegistrationConfirmed(
                2001L, "newuser2001@hirrapp.com", "Aarav Patel", "en", eventId, "corr-m20-1");

        assertThat(first.isIntentCreated()).isTrue();
        assertThat(first.isDeduplicated()).isFalse();
        assertThat(first.isRendered()).isTrue();
        assertThat(first.getWorkflowKey()).isEqualTo(EmailWorkflowType.WF_AUTH_REGISTRATION_CONFIRMED.name());
        assertThat(first.getWorkflowDeliveryStatus()).isEqualTo("SIMULATED_DELIVERY_DISABLED");
        assertThat(first.getContentSha256()).hasSize(64);

        // Replay the same registration event -> must be deduplicated without creating a second notification
        EmailWorkflowExecutionResult replay = accountRecoveryService.triggerRegistrationConfirmed(
                2001L, "newuser2001@hirrapp.com", "Aarav Patel", "en", eventId, "corr-m20-1");

        assertThat(replay.isIntentCreated()).isFalse();
        assertThat(replay.isDeduplicated()).isTrue();
        assertThat(replay.getWorkflowDeliveryStatus()).isEqualTo("DEDUPLICATED_ALREADY_PROCESSED");
        assertThat(replay.getNotificationId()).isEqualTo(first.getNotificationId());
    }

    @Test
    @DisplayName("2. Email Verification Workflow: SHA-256 hashed token storage, single-use replay rejection, and expiration")
    void emailVerificationTokenLifecycleAndReplayProtection() {
        String email = "verify-" + UUID.randomUUID() + "@hirrapp.com";
        IssuedSecurityTokenWorkflowResult issued = accountRecoveryService.issueEmailVerificationWorkflow(
                2002L, email, "Priya Nair", "en", "attacker-host.evil.com", "corr-m20-2", Duration.ofMinutes(15));

        String rawToken = issued.getRawTokenForAuthorizedVerificationOnly();
        assertThat(rawToken).isNotBlank();
        assertThat(issued.getTokenSha256()).isEqualTo(accountRecoveryService.computeSha256(rawToken));

        // Prove raw token is NEVER stored as a key in the token store
        assertThat(accountRecoveryService.isRawTokenPresentInStoreKeys(rawToken)).isFalse();
        assertThat(accountRecoveryService.findStoredRecordBySha256(issued.getTokenSha256())).isPresent();

        // Prove untrusted Host header was ignored and audit URL redacted the raw token
        assertThat(issued.getWorkflowExecutionResult().getConstructedActionUrl())
                .isEqualTo("https://app.hirrapp.com/auth/verify-email?token=[REDACTED]");

        // Prove persisted notification does not leak the raw token
        Notification persisted = notificationRepository.findById(
                issued.getWorkflowExecutionResult().getNotificationId()).orElseThrow();
        assertThat(persisted.getMessage()).doesNotContain(rawToken);

        // First verification succeeds and triggers WF_AUTH_EMAIL_VERIFIED
        EmailWorkflowExecutionResult verified = accountRecoveryService.verifyEmailTokenAndNotify(
                rawToken, 2002L, email, "en");
        assertThat(verified.getWorkflowKey()).isEqualTo(EmailWorkflowType.WF_AUTH_EMAIL_VERIFIED.name());
        assertThat(verified.isRendered()).isTrue();

        // Replay of the same token is rejected
        assertThatThrownBy(() -> accountRecoveryService.verifyEmailTokenAndNotify(rawToken, 2002L, email, "en"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("already been used");

        // Expired token is rejected
        String expiredEmail = "expired-" + UUID.randomUUID() + "@hirrapp.com";
        IssuedSecurityTokenWorkflowResult expiredIssued = accountRecoveryService.issueEmailVerificationWorkflow(
                2003L, expiredEmail, "Expired User", "en", null, "corr-m20-exp", Duration.ofMillis(-500));
        assertThatThrownBy(() -> accountRecoveryService.verifyEmailTokenAndNotify(
                expiredIssued.getRawTokenForAuthorizedVerificationOnly(), 2003L, expiredEmail, "en"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("expired");
    }

    @Test
    @DisplayName("3. Password Reset Anti-Enumeration, Cross-Account Protection, and Zero Password Leakage")
    void passwordResetAntiEnumerationAndSecurityInvariants() {
        String existingEmail = "existing-" + UUID.randomUUID() + "@hirrapp.com";
        String unknownEmail = "unknown-" + UUID.randomUUID() + "@hirrapp.com";

        PasswordResetAntiEnumerationResponse respExisting = accountRecoveryService.requestPasswordResetAntiEnumeration(
                PasswordResetWorkflowRequest.builder()
                        .email(existingEmail)
                        .accountExists(true)
                        .userId(2010L)
                        .recipientName("Existing Candidate")
                        .locale("en")
                        .untrustedHostHeader("phishing.evil.org")
                        .correlationId("corr-reset-1")
                        .build());

        PasswordResetAntiEnumerationResponse respUnknown = accountRecoveryService.requestPasswordResetAntiEnumeration(
                PasswordResetWorkflowRequest.builder()
                        .email(unknownEmail)
                        .accountExists(false)
                        .userId(null)
                        .locale("en")
                        .correlationId("corr-reset-2")
                        .build());

        // Anti-enumeration: external contract is identical for existing vs non-existent email
        assertThat(respExisting.isAccepted()).isTrue();
        assertThat(respUnknown.isAccepted()).isTrue();
        assertThat(respExisting.getPublicMessage()).isEqualTo(respUnknown.getPublicMessage());

        // Issue a reset token to verify cross-account protection, replay protection, and completion notification
        IssuedSecurityTokenWorkflowResult resetIssued = accountRecoveryService.issuePasswordResetForExistingAccount(
                PasswordResetWorkflowRequest.builder()
                        .email(existingEmail)
                        .accountExists(true)
                        .userId(2010L)
                        .recipientName("Existing Candidate")
                        .locale("en")
                        .untrustedHostHeader("phishing.evil.org")
                        .build());

        String resetToken = resetIssued.getRawTokenForAuthorizedVerificationOnly();

        // Untrusted Host header ignored
        assertThat(resetIssued.getWorkflowExecutionResult().getConstructedActionUrl())
                .startsWith("https://app.hirrapp.com/auth/reset-password");

        // Cross-account usage must be denied
        assertThatThrownBy(() -> accountRecoveryService.completePasswordResetAndNotify(
                resetToken, 9999L, "otheruser@hirrapp.com", "NewSuperSecretPass!123", "en"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cross-account");

        // Cross-purpose usage (using password reset token for email verification) must be rejected
        assertThatThrownBy(() -> accountRecoveryService.verifyEmailTokenAndNotify(
                resetToken, 2010L, existingEmail, "en"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("purpose mismatch");

        // Valid completion succeeds and NEVER leaks the new password or raw token
        String sensitiveNewPassword = "MyTopSecretNewPassword#2026!";
        EmailWorkflowExecutionResult completed = accountRecoveryService.completePasswordResetAndNotify(
                resetToken, 2010L, existingEmail, sensitiveNewPassword, "en");

        assertThat(completed.getWorkflowKey()).isEqualTo(EmailWorkflowType.WF_AUTH_PASSWORD_RESET_COMPLETED.name());
        assertThat(completed.isRendered()).isTrue();
        assertThat(completed.getRenderedSubject()).doesNotContain(sensitiveNewPassword).doesNotContain(resetToken);

        Notification completionNotif = notificationRepository.findById(completed.getNotificationId()).orElseThrow();
        assertThat(completionNotif.getMessage()).doesNotContain(sensitiveNewPassword).doesNotContain(resetToken);

        // Replaying the consumed reset token is rejected
        assertThatThrownBy(() -> accountRecoveryService.completePasswordResetAndNotify(
                resetToken, 2010L, existingEmail, sensitiveNewPassword, "en"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("already been used");
    }

    @Test
    @DisplayName("4. Rate Limiting: blocks rapid password-reset abuse exceeding 5 requests per window")
    void rateLimitingPreventsRecoveryAbuse() {
        String rateLimitedEmail = "ratelimit-" + UUID.randomUUID() + "@hirrapp.com";
        for (int i = 0; i < AccountRecoveryAndVerificationWorkflowService.MAX_REQUESTS_PER_WINDOW; i++) {
            PasswordResetAntiEnumerationResponse ok = accountRecoveryService.requestPasswordResetAntiEnumeration(
                    PasswordResetWorkflowRequest.builder()
                            .email(rateLimitedEmail)
                            .accountExists(false)
                            .build());
            assertThat(ok.isAccepted()).isTrue();
        }

        assertThatThrownBy(() -> accountRecoveryService.requestPasswordResetAntiEnumeration(
                PasswordResetWorkflowRequest.builder()
                        .email(rateLimitedEmail)
                        .accountExists(false)
                        .build()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Rate limit exceeded");
    }

    @Test
    @DisplayName("5. Recruitment Workflows: strips private recruiter/interviewer notes, suppresses no-op transitions and stale schedules")
    void recruitmentWorkflowsNoteStrippingAndStaleScheduleSuppression() {
        Map<String, String> appVars = new LinkedHashMap<>();
        appVars.put("jobTitle", "Principal Distributed Systems Engineer");
        appVars.put("companyName", "HirrApp Cloud Labs");
        appVars.put("internalNotes", "CONFIDENTIAL_RECRUITER_NOTE_SALARY_CAP_180K");
        appVars.put("recruiterNotes", "DO_NOT_SHARE_WITH_CANDIDATE");
        appVars.put("privateAssessment", "Strong system design, weak frontend");

        EmailWorkflowExecutionResult statusChanged = workflowOrchestrator.executeWorkflow(
                EmailWorkflowTriggerRequest.builder()
                        .workflowOrEventType("APPLICATION_STATUS_CHANGED")
                        .eventId("evt-app-status-" + UUID.randomUUID())
                        .tenantId(500L)
                        .recipientUserId(3001L)
                        .recipientEmail("candidate3001@hirrapp.com")
                        .recipientName("Rohan Verma")
                        .recipientRole("CANDIDATE")
                        .previousState("APPLIED")
                        .newState("SHORTLISTED")
                        .variables(appVars)
                        .build());

        assertThat(statusChanged.isIntentCreated()).isTrue();
        assertThat(statusChanged.isRendered()).isTrue();
        assertThat(statusChanged.getStrippedConfidentialFields())
                .containsExactlyInAnyOrder("internalNotes", "recruiterNotes", "privateAssessment");

        Notification savedNotif = notificationRepository.findById(statusChanged.getNotificationId()).orElseThrow();
        assertThat(savedNotif.getMessage())
                .doesNotContain("CONFIDENTIAL_RECRUITER_NOTE_SALARY_CAP_180K")
                .doesNotContain("DO_NOT_SHARE_WITH_CANDIDATE")
                .contains("SHORTLISTED");

        // No-op transition (SHORTLISTED -> SHORTLISTED) must be suppressed
        EmailWorkflowExecutionResult noOpResult = workflowOrchestrator.executeWorkflow(
                EmailWorkflowTriggerRequest.builder()
                        .workflowOrEventType("APPLICATION_STATUS_CHANGED")
                        .eventId("evt-app-noop-" + UUID.randomUUID())
                        .tenantId(500L)
                        .recipientUserId(3001L)
                        .recipientEmail("candidate3001@hirrapp.com")
                        .previousState("SHORTLISTED")
                        .newState("SHORTLISTED")
                        .variables(appVars)
                        .build());

        assertThat(noOpResult.isIntentCreated()).isFalse();
        assertThat(noOpResult.getWorkflowDeliveryStatus()).isEqualTo("SUPPRESSED_NO_OP_TRANSITION");

        // Interview Rescheduled: version 3 arrives first, then stale version 2 arrives out of order
        String interviewAggregateId = "interview-" + UUID.randomUUID();
        EmailWorkflowExecutionResult freshReschedule = workflowOrchestrator.executeWorkflow(
                EmailWorkflowTriggerRequest.builder()
                        .workflowOrEventType("INTERVIEW_RESCHEDULED")
                        .eventId("evt-int-v3-" + UUID.randomUUID())
                        .tenantId(500L)
                        .recipientUserId(3001L)
                        .recipientEmail("candidate3001@hirrapp.com")
                        .aggregateId(interviewAggregateId)
                        .aggregateVersion(3L)
                        .scheduledTimeIso("2026-11-15T14:00:00Z")
                        .timezone("Asia/Kolkata")
                        .variables(Map.of(
                                "jobTitle", "Principal Distributed Systems Engineer",
                                "companyName", "HirrApp Cloud Labs",
                                "interviewerNotes", "SECRET_PANEL_CALIBRATION_NOTE"
                        ))
                        .build());

        assertThat(freshReschedule.isIntentCreated()).isTrue();
        assertThat(freshReschedule.isRendered()).isTrue();
        assertThat(freshReschedule.getStrippedConfidentialFields()).contains("interviewerNotes");

        EmailWorkflowExecutionResult staleReschedule = workflowOrchestrator.executeWorkflow(
                EmailWorkflowTriggerRequest.builder()
                        .workflowOrEventType("INTERVIEW_RESCHEDULED")
                        .eventId("evt-int-v2-" + UUID.randomUUID())
                        .tenantId(500L)
                        .recipientUserId(3001L)
                        .recipientEmail("candidate3001@hirrapp.com")
                        .aggregateId(interviewAggregateId)
                        .aggregateVersion(2L)
                        .scheduledTimeIso("2026-11-14T10:00:00Z")
                        .timezone("Asia/Kolkata")
                        .build());

        assertThat(staleReschedule.isIntentCreated()).isFalse();
        assertThat(staleReschedule.getWorkflowDeliveryStatus()).isEqualTo("SUPPRESSED_STALE_EVENT");
    }

    @Test
    @DisplayName("6. Cross-Tenant Protection & Administrative Workflows: blocks mismatched tenant and executes admin workflows")
    void crossTenantProtectionAndAdminWorkflows() {
        assertThatThrownBy(() -> workflowOrchestrator.executeWorkflow(
                EmailWorkflowTriggerRequest.builder()
                        .workflowOrEventType("COMPANY_INVITATION")
                        .eventId("evt-cross-tenant-" + UUID.randomUUID())
                        .tenantId(100L)
                        .recipientUserId(4001L)
                        .recipientEmail("member@tenant200.com")
                        .variables(Map.of("recipientTenantId", "200", "companyName", "Tenant 100 Corp"))
                        .build()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cross-tenant workflow execution denied");

        EmailWorkflowExecutionResult suspended = workflowOrchestrator.executeWorkflow(
                EmailWorkflowTriggerRequest.builder()
                        .workflowOrEventType("COMPANY_SUSPENDED")
                        .eventId("evt-susp-" + UUID.randomUUID())
                        .tenantId(100L)
                        .recipientUserId(4002L)
                        .recipientEmail("admin@tenant100.com")
                        .variables(Map.of(
                                "companyName", "Acme Global Recruiting",
                                "publicSuspensionSummary", "Compliance verification overdue",
                                "internalModerationNote", "INTERNAL_RISK_SCORE_92"
                        ))
                        .build());

        assertThat(suspended.isIntentCreated()).isTrue();
        assertThat(suspended.isRendered()).isTrue();
        assertThat(suspended.getStrippedConfidentialFields()).contains("internalModerationNote");
    }

    @Test
    @DisplayName("7. Module 19 Published-Template Resolution: ignores unvalidated DRAFT and uses newly PUBLISHED version")
    void module19PublishedVersionResolutionIgnoresDrafts() {
        // Save a DRAFT v2 on tpl-company-invitation-v1 without publishing it
        templateStudioService.saveDraft(
                "tpl-company-invitation-v1",
                "en",
                EmailStudioDraftRequest.builder()
                        .locale("en")
                        .subjectTemplate("DRAFT V2 SUBJECT: Updated Workspace Invitation")
                        .titleTemplate("Draft Invitation Heading")
                        .preheaderTemplate("Draft preheader")
                        .bodyMessageTemplate("Updated draft body for workspace collaboration.")
                        .statusBadgeLabel("TEAM INVITE V2")
                        .statusBadgeTone("INFO")
                        .primaryCtaLabel("Accept Invitation")
                        .primaryCtaUrl("/app/invitations")
                        .changeReason("Drafting v2 before publish")
                        .build(),
                "superadmin@hirrapp.com",
                "SUPER_ADMIN",
                "corr-m20-draft"
        );

        // Trigger WF_ADMIN_COMPANY_INVITATION -> must use active PUBLISHED v1, ignoring DRAFT v2!
        EmailWorkflowExecutionResult whileDraft = workflowOrchestrator.executeWorkflow(
                EmailWorkflowTriggerRequest.builder()
                        .workflowOrEventType("COMPANY_INVITATION")
                        .eventId("evt-inv-draft-" + UUID.randomUUID())
                        .tenantId(300L)
                        .recipientUserId(5001L)
                        .recipientEmail("invitee1@hirrapp.com")
                        .variables(Map.of("companyName", "Vertex Talent", "invitedRole", "Lead Recruiter"))
                        .build());

        assertThat(whileDraft.getTemplateResolutionSource()).isEqualTo("MODULE_19_PUBLISHED_VERSION");
        assertThat(whileDraft.getPublishedTemplateVersion()).isEqualTo(1);
        assertThat(whileDraft.getRenderedSubject()).doesNotContain("DRAFT V2 SUBJECT");

        // Now publish v2 in Module 19 Studio
        templateStudioService.publishVersion(
                "tpl-company-invitation-v1",
                "en",
                EmailStudioPublishRequest.builder()
                        .targetVersionNumber(2)
                        .confirmed(true)
                        .changeReason("Publishing v2 for Module 20 verification")
                        .build(),
                "superadmin@hirrapp.com",
                "SUPER_ADMIN",
                "corr-m20-pub"
        );

        // Trigger WF_ADMIN_COMPANY_INVITATION again -> now resolves PUBLISHED v2!
        EmailWorkflowExecutionResult afterPublish = workflowOrchestrator.executeWorkflow(
                EmailWorkflowTriggerRequest.builder()
                        .workflowOrEventType("COMPANY_INVITATION")
                        .eventId("evt-inv-pub-" + UUID.randomUUID())
                        .tenantId(300L)
                        .recipientUserId(5002L)
                        .recipientEmail("invitee2@hirrapp.com")
                        .variables(Map.of("companyName", "Vertex Talent", "invitedRole", "Lead Recruiter"))
                        .build());

        assertThat(afterPublish.getPublishedTemplateVersion()).isEqualTo(2);
        assertThat(afterPublish.getRenderedSubject()).contains("DRAFT V2 SUBJECT: Updated Workspace Invitation");

        // Rollback to v1 so baseline content remains clean
        templateStudioService.rollbackToVersion(
                "tpl-company-invitation-v1",
                "en",
                1,
                EmailStudioPublishRequest.builder()
                        .targetVersionNumber(1)
                        .confirmed(true)
                        .changeReason("Restore baseline v1 after Module 20 test")
                        .build(),
                "superadmin@hirrapp.com",
                "SUPER_ADMIN",
                "corr-m20-rb"
        );
    }

    @Test
    @DisplayName("8. Internal Workflow API Endpoints: enforce X-Internal-Service-Key and execute workflows")
    void internalWorkflowEndpointsEnforceServiceAuth() throws Exception {
        // Unauthenticated call without X-Internal-Service-Key is rejected by InternalServiceSecurityFilter
        mockMvc.perform(get("/internal/v1/notifications/workflows/catalog"))
                .andExpect(status().isForbidden());

        // Authenticated internal service call returns the 16 canonical workflows
        mockMvc.perform(get("/internal/v1/notifications/workflows/catalog")
                        .header("X-Internal-Service-Key", INTERNAL_SERVICE_KEY)
                        .header("X-Internal-Service-Name", "hyrrapp-identity-service"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(16));

        // Trigger password-reset anti-enumeration endpoint via internal controller
        PasswordResetWorkflowRequest resetReq = PasswordResetWorkflowRequest.builder()
                .email("api-reset-" + UUID.randomUUID() + "@hirrapp.com")
                .accountExists(true)
                .userId(6001L)
                .recipientName("API User")
                .locale("en")
                .build();

        mockMvc.perform(post("/internal/v1/notifications/workflows/password-reset-request")
                        .header("X-Internal-Service-Key", INTERNAL_SERVICE_KEY)
                        .header("X-Internal-Service-Name", "hyrrapp-identity-service")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accepted").value(true))
                .andExpect(jsonPath("$.data.publicMessage").value(
                        AccountRecoveryAndVerificationWorkflowService.UNIFORM_PASSWORD_RESET_MESSAGE));
    }
}
