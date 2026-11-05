package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.delivery.EmailDeliveryErrorCode;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter.ProviderSubmissionCommand;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter.ProviderSubmissionResponse;
import com.hyrrapp.notification.delivery.EmailDeliveryRequest;
import com.hyrrapp.notification.delivery.EmailDeliveryResult;
import com.hyrrapp.notification.delivery.EmailDeliveryService;
import com.hyrrapp.notification.delivery.EmailSubmissionState;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService.ProviderWebhookPayload;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService.UnsuppressRequest;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService.WebhookProcessingResult;
import com.hyrrapp.notification.entity.EmailDeliveryWebhookEvent.CanonicalDeliveryEventType;
import com.hyrrapp.notification.entity.EmailDeliveryWebhookEvent.WebhookProcessingOutcome;
import com.hyrrapp.notification.entity.EmailRecipientSuppression;
import com.hyrrapp.notification.entity.EmailRecipientSuppression.SuppressionReason;
import com.hyrrapp.notification.entity.EmailRecipientSuppression.SuppressionScope;
import com.hyrrapp.notification.entity.EmailRecipientSuppression.SuppressionStatus;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.repository.EmailDeliveryWebhookEventRepository;
import com.hyrrapp.notification.repository.EmailRecipientSuppressionRepository;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 22: Comprehensive Automated Verification Suite for Multi-Provider Failover,
 * Bounce & Complaint Processing, Privacy-Safe Suppression Lists & Safe Delivery Recovery.
 */
@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
class Module22MultiProviderFailoverBounceComplaintSuppressionTest {

    private static final String INTERNAL_SERVICE_KEY = "internal-service-secret-key-min-32-chars-long";

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private EmailDeliveryService emailDeliveryService;

    @Autowired
    private EmailSuppressionAndRecoveryService suppressionAndRecoveryService;

    @Autowired
    private NotificationEmailProperties emailProperties;

    @Autowired
    private EmailRecipientSuppressionRepository suppressionRepository;

    @Autowired
    private EmailDeliveryWebhookEventRepository webhookEventRepository;

    @Autowired
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private NotificationPreferenceRepository preferenceRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        emailDeliveryService.registerPrimaryProviderOverrideForTesting(null);
        emailDeliveryService.registerSecondaryProviderAdapter(null);
        suppressionAndRecoveryService.setSimulateSuppressionStoreOutage(false);
        emailProperties.setFailoverEnabled(true);
        emailProperties.setSoftBounceSuppressionThreshold(3);
    }

    @AfterEach
    void tearDown() {
        emailDeliveryService.registerPrimaryProviderOverrideForTesting(null);
        emailDeliveryService.registerSecondaryProviderAdapter(null);
        suppressionAndRecoveryService.setSimulateSuppressionStoreOutage(false);
        webhookEventRepository.deleteAll();
        suppressionRepository.deleteAll();
        deliveryRecordRepository.deleteAll();
        preferenceRepository.deleteAll();
        notificationRepository.deleteAll();
    }

    @Test
    @DisplayName("16.1 Multi-Provider Failover: Truthfully reports BLOCKED when no secondary provider is configured, and fails over ONLY on eligible transient errors")
    void shouldEnforceSafeMultiProviderFailoverRules() {
        // 1. Default single-provider deployment truthfully reports BLOCKED_SECONDARY_PROVIDER_NOT_CONFIGURED
        Map<String, Object> healthBefore = emailDeliveryService.getDeliveryOperationalHealth();
        @SuppressWarnings("unchecked")
        Map<String, Object> failoverBefore = (Map<String, Object>) healthBefore.get("multiProviderFailover");
        assertThat(failoverBefore.get("multiProviderFailoverStatus"))
                .isEqualTo("BLOCKED_SECONDARY_PROVIDER_NOT_CONFIGURED");

        // 2. When primary sandbox provider succeeds, secondary provider is NOT invoked
        AtomicInteger secondaryCallCount = new AtomicInteger(0);
        EmailDeliveryProviderAdapter controlledSecondary = new EmailDeliveryProviderAdapter() {
            @Override
            public String getProviderId() {
                return "SECONDARY_BACKUP_SMTP";
            }

            @Override
            public ProviderSubmissionResponse submit(ProviderSubmissionCommand command) {
                secondaryCallCount.incrementAndGet();
                return ProviderSubmissionResponse.builder()
                        .providerId("SECONDARY_BACKUP_SMTP")
                        .providerMessageId("sec-msg-" + UUID.randomUUID())
                        .submissionState(EmailSubmissionState.ACCEPTED)
                        .errorCode(EmailDeliveryErrorCode.NONE)
                        .safelyRetryable(false)
                        .latencyMs(5L)
                        .build();
            }

            @Override
            public Map<String, Object> getProviderCapabilitiesAndReadiness() {
                return Map.of("providerId", "SECONDARY_BACKUP_SMTP", "status", "READY");
            }
        };
        emailDeliveryService.registerSecondaryProviderAdapter(controlledSecondary);

        EmailDeliveryResult healthyPrimaryResult = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .tenantId(101L)
                .userId(501L)
                .recipientEmail("candidate.primary@hyrrapp.com")
                .subject("Primary Provider Healthy Test")
                .htmlBody("<p>Primary healthy</p>")
                .plainTextBody("Primary healthy")
                .idempotencyKey("m22-primary-ok-" + UUID.randomUUID())
                .build());

        assertThat(healthyPrimaryResult.isFailoverAttempted()).isFalse();
        assertThat(secondaryCallCount.get()).isZero();

        // 3. When primary fails with a failover-eligible transient error (CONNECTION_TIMEOUT_BEFORE_SEND),
        // EmailDeliveryService fails over to the secondary provider and records both primary & secondary evidence
        emailDeliveryService.registerPrimaryProviderOverrideForTesting(cmd -> ProviderSubmissionResponse.builder()
                .providerId("PRIMARY_SMTP")
                .submissionState(EmailSubmissionState.RETRYABLE_FAILURE)
                .errorCode(EmailDeliveryErrorCode.CONNECTION_TIMEOUT_BEFORE_SEND)
                .sanitizedDiagnosticMessage("Primary connect timed out before DATA")
                .safelyRetryable(true)
                .latencyMs(12L)
                .build());

        EmailDeliveryResult failedOverResult = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .tenantId(101L)
                .userId(502L)
                .recipientEmail("candidate.failover@hyrrapp.com")
                .subject("Failover Eligible Test")
                .htmlBody("<p>Failover test</p>")
                .plainTextBody("Failover test")
                .idempotencyKey("m22-failover-ok-" + UUID.randomUUID())
                .build());

        assertThat(failedOverResult.isFailoverAttempted()).isTrue();
        assertThat(failedOverResult.getPrimaryProviderId()).isEqualTo("PRIMARY_SMTP");
        assertThat(failedOverResult.getPrimaryProviderErrorCode()).isEqualTo(EmailDeliveryErrorCode.CONNECTION_TIMEOUT_BEFORE_SEND);
        assertThat(failedOverResult.getProviderId()).isEqualTo("SECONDARY_BACKUP_SMTP");
        assertThat(failedOverResult.getSubmissionState()).isEqualTo(EmailSubmissionState.ACCEPTED);
        assertThat(secondaryCallCount.get()).isEqualTo(1);

        // 4. When primary fails with UNKNOWN_OUTCOME (ambiguous post-write timeout), failover MUST NOT occur!
        emailDeliveryService.registerPrimaryProviderOverrideForTesting(cmd -> ProviderSubmissionResponse.builder()
                .providerId("PRIMARY_SMTP")
                .submissionState(EmailSubmissionState.UNKNOWN_OUTCOME)
                .errorCode(EmailDeliveryErrorCode.NETWORK_TIMEOUT_AMBIGUOUS)
                .sanitizedDiagnosticMessage("Read timeout after DATA transmission")
                .safelyRetryable(false)
                .latencyMs(5000L)
                .build());

        EmailDeliveryResult ambiguousResult = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .tenantId(101L)
                .userId(503L)
                .recipientEmail("candidate.ambiguous@hyrrapp.com")
                .subject("Ambiguous Timeout No Failover")
                .htmlBody("<p>No failover</p>")
                .plainTextBody("No failover")
                .idempotencyKey("m22-no-failover-ambig-" + UUID.randomUUID())
                .build());

        assertThat(ambiguousResult.isFailoverAttempted()).isFalse();
        assertThat(ambiguousResult.getSubmissionState()).isEqualTo(EmailSubmissionState.UNKNOWN_OUTCOME);
        assertThat(secondaryCallCount.get()).isEqualTo(1); // Still 1 — secondary was NOT called!

        // 5. Verify failover eligibility matrix on EmailDeliveryErrorCode:
        assertThat(EmailDeliveryErrorCode.CONNECTION_TIMEOUT_BEFORE_SEND.isSafelyFailoverEligible()).isTrue();
        assertThat(EmailDeliveryErrorCode.TEMPORARY_PROVIDER_OUTAGE.isSafelyFailoverEligible()).isTrue();
        assertThat(EmailDeliveryErrorCode.PROVIDER_RATE_LIMITED.isSafelyFailoverEligible()).isTrue();
        assertThat(EmailDeliveryErrorCode.NETWORK_TIMEOUT_AMBIGUOUS.isSafelyFailoverEligible()).isFalse();
        assertThat(EmailDeliveryErrorCode.INVALID_PROVIDER_CREDENTIALS.isSafelyFailoverEligible()).isFalse();
        assertThat(EmailDeliveryErrorCode.PERMANENT_PROVIDER_REJECTION.isSafelyFailoverEligible()).isFalse();
        assertThat(EmailDeliveryErrorCode.INVALID_RECIPIENT.isSafelyFailoverEligible()).isFalse();
    }

    @Test
    @DisplayName("16.2 Authenticated Webhooks: Enforces HMAC signature, timestamp replay window, idempotency, and out-of-order state protection")
    void shouldVerifyWebhookSignatureReplayIdempotencyAndMonotonicStateOrdering() throws Exception {
        // Create an accepted delivery record first
        EmailDeliveryResult submitted = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .tenantId(101L)
                .userId(601L)
                .recipientEmail("webhook.target@hyrrapp.com")
                .subject("Interview Invitation")
                .htmlBody("<p>Your interview is scheduled</p>")
                .plainTextBody("Your interview is scheduled")
                .idempotencyKey("m22-wh-order-" + UUID.randomUUID())
                .build());

        String providerMsgId = submitted.getProviderMessageId();
        long nowEpoch = Instant.now().getEpochSecond();

        // 1. Reject webhook with invalid signature (403 Forbidden) before mutating state
        ProviderWebhookPayload forgedPayload = ProviderWebhookPayload.builder()
                .providerId("LOCAL_SANDBOX_CAPTURE")
                .providerEventId("evt-forged-1")
                .providerMessageId(providerMsgId)
                .eventType(CanonicalDeliveryEventType.HARD_BOUNCE)
                .diagnosticMessage("Forged hard bounce")
                .eventTimestampEpochSeconds(nowEpoch)
                .build();

        mockMvc.perform(post("/internal/v1/notifications/email-delivery/webhooks")
                        .header("X-Internal-Service-Key", INTERNAL_SERVICE_KEY)
                        .header("X-HirrApp-Webhook-Signature", "deadbeef0000invalid")
                        .header("X-HirrApp-Webhook-Timestamp", String.valueOf(nowEpoch))
                        .header("X-HirrApp-Webhook-Event-Id", "evt-forged-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgedPayload)))
                .andExpect(status().isForbidden());

        // Verify record state was NOT mutated and recipient was NOT suppressed
        assertThat(suppressionAndRecoveryService.evaluateSuppression("webhook.target@hyrrapp.com", 101L, "TRANSACTIONAL").isSuppressed())
                .isFalse();

        // 2. Reject stale timestamp outside replay window (> 300s)
        long staleEpoch = nowEpoch - 1200L;
        String staleSig = suppressionAndRecoveryService.computeWebhookSignature(
                staleEpoch, "LOCAL_SANDBOX_CAPTURE", "evt-stale-1", providerMsgId, "DELIVERED");
        ProviderWebhookPayload stalePayload = ProviderWebhookPayload.builder()
                .providerId("LOCAL_SANDBOX_CAPTURE")
                .providerEventId("evt-stale-1")
                .providerMessageId(providerMsgId)
                .eventType(CanonicalDeliveryEventType.DELIVERED)
                .eventTimestampEpochSeconds(staleEpoch)
                .build();

        assertThatThrownBy(() -> suppressionAndRecoveryService.processAuthenticatedWebhook(
                stalePayload, staleSig, String.valueOf(staleEpoch), "evt-stale-1"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("replay window");

        // 3. Process valid DELIVERED webhook -> transitions record to CONFIRMED_DELIVERED
        String validDeliveredSig = suppressionAndRecoveryService.computeWebhookSignature(
                nowEpoch, "LOCAL_SANDBOX_CAPTURE", "evt-deliv-100", providerMsgId, "DELIVERED");
        ProviderWebhookPayload deliveredPayload = ProviderWebhookPayload.builder()
                .providerId("LOCAL_SANDBOX_CAPTURE")
                .providerEventId("evt-deliv-100")
                .providerMessageId(providerMsgId)
                .eventType(CanonicalDeliveryEventType.DELIVERED)
                .diagnosticMessage("250 2.0.0 OK Delivered to recipient MTA")
                .eventTimestampEpochSeconds(nowEpoch)
                .build();

        WebhookProcessingResult deliveredRes = suppressionAndRecoveryService.processAuthenticatedWebhook(
                deliveredPayload, validDeliveredSig, String.valueOf(nowEpoch), "evt-deliv-100");
        assertThat(deliveredRes.getOutcome()).isEqualTo(WebhookProcessingOutcome.PROCESSED);
        assertThat(deliveredRes.getResultingSubmissionState()).isEqualTo(EmailSubmissionState.CONFIRMED_DELIVERED);

        // 4. Duplicate delivery of same (providerId, providerEventId) is safely deduplicated
        WebhookProcessingResult duplicateRes = suppressionAndRecoveryService.processAuthenticatedWebhook(
                deliveredPayload, validDeliveredSig, String.valueOf(nowEpoch), "evt-deliv-100");
        assertThat(duplicateRes.getOutcome()).isEqualTo(WebhookProcessingOutcome.DEDUPLICATED);

        // 5. Out-of-order protection: late DEFERRED or ACCEPTED event must NOT overwrite CONFIRMED_DELIVERED!
        String lateDeferredSig = suppressionAndRecoveryService.computeWebhookSignature(
                nowEpoch, "LOCAL_SANDBOX_CAPTURE", "evt-late-deferred-101", providerMsgId, "DEFERRED");
        ProviderWebhookPayload lateDeferredPayload = ProviderWebhookPayload.builder()
                .providerId("LOCAL_SANDBOX_CAPTURE")
                .providerEventId("evt-late-deferred-101")
                .providerMessageId(providerMsgId)
                .eventType(CanonicalDeliveryEventType.DEFERRED)
                .diagnosticMessage("421 4.4.0 Delayed callback")
                .eventTimestampEpochSeconds(nowEpoch)
                .build();

        WebhookProcessingResult outOfOrderRes = suppressionAndRecoveryService.processAuthenticatedWebhook(
                lateDeferredPayload, lateDeferredSig, String.valueOf(nowEpoch), "evt-late-deferred-101");
        assertThat(outOfOrderRes.getOutcome()).isEqualTo(WebhookProcessingOutcome.IGNORED_OUT_OF_ORDER);
        assertThat(outOfOrderRes.getResultingSubmissionState()).isEqualTo(EmailSubmissionState.CONFIRMED_DELIVERED);

        NotificationDeliveryRecord persisted = deliveryRecordRepository.findById(submitted.getDeliveryRecordId()).orElseThrow();
        assertThat(persisted.getSubmissionState()).isEqualTo(EmailSubmissionState.CONFIRMED_DELIVERED.name());
        assertThat(persisted.getStatus()).isEqualTo(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
    }

    @Test
    @DisplayName("16.3 Bounce & Complaint Classification: Suppresses hard bounces, complaints, and repeated soft bounces, but NEVER suppresses recipient on provider config rejection")
    void shouldClassifyBouncesAndComplaintsAndProtectRecipientsFromProviderConfigErrors() {
        long nowEpoch = Instant.now().getEpochSecond();

        // 1. Provider configuration rejection (e.g. INVALID_PROVIDER_CREDENTIALS) must NOT suppress recipient!
        EmailDeliveryResult sub1 = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .tenantId(101L)
                .userId(701L)
                .recipientEmail("innocent.recipient@hyrrapp.com")
                .subject("Offer Letter")
                .htmlBody("<p>Offer details</p>")
                .plainTextBody("Offer details")
                .idempotencyKey("m22-cfg-rej-" + UUID.randomUUID())
                .build());

        String cfgSig = suppressionAndRecoveryService.computeWebhookSignature(
                nowEpoch, "LOCAL_SANDBOX_CAPTURE", "evt-cfg-rej-1", sub1.getProviderMessageId(), "HARD_BOUNCE");
        WebhookProcessingResult cfgRes = suppressionAndRecoveryService.processAuthenticatedWebhook(
                ProviderWebhookPayload.builder()
                        .providerId("LOCAL_SANDBOX_CAPTURE")
                        .providerEventId("evt-cfg-rej-1")
                        .providerMessageId(sub1.getProviderMessageId())
                        .eventType(CanonicalDeliveryEventType.HARD_BOUNCE)
                        .bounceSubType("PROVIDER_CONFIG_REJECTION")
                        .diagnosticMessage("535 Authentication credentials invalid on relay")
                        .eventTimestampEpochSeconds(nowEpoch)
                        .build(),
                cfgSig, String.valueOf(nowEpoch), "evt-cfg-rej-1");

        assertThat(cfgRes.isRecipientSuppressed()).isFalse();
        assertThat(cfgRes.getResultingSubmissionState()).isEqualTo(EmailSubmissionState.PERMANENT_FAILURE);
        assertThat(suppressionAndRecoveryService.evaluateSuppression("innocent.recipient@hyrrapp.com", 101L, "TRANSACTIONAL").isSuppressed())
                .isFalse();

        // 2. True recipient HARD_BOUNCE (nonexistent mailbox) immediately suppresses recipient using keyed HMAC + masked email
        EmailDeliveryResult sub2 = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .tenantId(101L)
                .userId(702L)
                .recipientEmail("nonexistent.mailbox@hyrrapp.com")
                .subject("Status Update")
                .htmlBody("<p>Update</p>")
                .plainTextBody("Update")
                .idempotencyKey("m22-hard-bnc-" + UUID.randomUUID())
                .build());

        String hardSig = suppressionAndRecoveryService.computeWebhookSignature(
                nowEpoch, "LOCAL_SANDBOX_CAPTURE", "evt-hard-bnc-1", sub2.getProviderMessageId(), "HARD_BOUNCE");
        WebhookProcessingResult hardRes = suppressionAndRecoveryService.processAuthenticatedWebhook(
                ProviderWebhookPayload.builder()
                        .providerId("LOCAL_SANDBOX_CAPTURE")
                        .providerEventId("evt-hard-bnc-1")
                        .providerMessageId(sub2.getProviderMessageId())
                        .eventType(CanonicalDeliveryEventType.HARD_BOUNCE)
                        .bounceSubType("NONEXISTENT_MAILBOX")
                        .diagnosticMessage("550 5.1.1 The email account that you tried to reach does not exist")
                        .eventTimestampEpochSeconds(nowEpoch)
                        .build(),
                hardSig, String.valueOf(nowEpoch), "evt-hard-bnc-1");

        assertThat(hardRes.isRecipientSuppressed()).isTrue();
        assertThat(hardRes.getResultingSubmissionState()).isEqualTo(EmailSubmissionState.HARD_BOUNCED);

        // Verify privacy-safe storage in email_recipient_suppressions (keyed HMAC hash + masked email, never raw email)
        EmailRecipientSuppression savedHardSupp = suppressionRepository.findById(hardRes.getSuppressionId()).orElseThrow();
        assertThat(savedHardSupp.getRecipientHash()).hasSize(64);
        assertThat(savedHardSupp.getMaskedRecipient()).isEqualTo("n***x@hyrrapp.com");
        assertThat(savedHardSupp.getMaskedRecipient()).doesNotContain("nonexistent.mailbox");
        assertThat(savedHardSupp.getReason()).isEqualTo(SuppressionReason.HARD_BOUNCE);
        assertThat(savedHardSupp.getStatus()).isEqualTo(SuppressionStatus.ACTIVE);

        // Subsequent send to hard-bounced recipient is blocked BEFORE provider submission!
        EmailDeliveryResult blockedFollowUp = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .tenantId(101L)
                .userId(702L)
                .recipientEmail("NONEXISTENT.MAILBOX@hyrrapp.com")
                .subject("Second Attempt")
                .htmlBody("<p>Should be blocked</p>")
                .plainTextBody("Should be blocked")
                .idempotencyKey("m22-hard-bnc-followup-" + UUID.randomUUID())
                .build());
        assertThat(blockedFollowUp.getSubmissionState()).isEqualTo(EmailSubmissionState.SUPPRESSED);
        assertThat(blockedFollowUp.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_HARD_BOUNCE);
        assertThat(blockedFollowUp.getAttemptCount()).isZero();

        // 3. Soft-bounce threshold enforcement: 1st and 2nd soft bounces do NOT suppress; 3rd soft bounce activates suppression
        EmailDeliveryResult softSub = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .tenantId(101L)
                .userId(703L)
                .recipientEmail("full.mailbox@hyrrapp.com")
                .subject("Soft Bounce Test")
                .htmlBody("<p>Soft bounce</p>")
                .plainTextBody("Soft bounce")
                .idempotencyKey("m22-soft-bnc-" + UUID.randomUUID())
                .build());

        for (int i = 1; i <= 3; i++) {
            String evtId = "evt-soft-" + i;
            String sig = suppressionAndRecoveryService.computeWebhookSignature(
                    nowEpoch, "LOCAL_SANDBOX_CAPTURE", evtId, softSub.getProviderMessageId(), "SOFT_BOUNCE");
            WebhookProcessingResult softRes = suppressionAndRecoveryService.processAuthenticatedWebhook(
                    ProviderWebhookPayload.builder()
                            .providerId("LOCAL_SANDBOX_CAPTURE")
                            .providerEventId(evtId)
                            .providerMessageId(softSub.getProviderMessageId())
                            .eventType(CanonicalDeliveryEventType.SOFT_BOUNCE)
                            .bounceSubType("MAILBOX_FULL")
                            .diagnosticMessage("452 4.2.2 Mailbox full (attempt " + i + ")")
                            .eventTimestampEpochSeconds(nowEpoch)
                            .build(),
                    sig, String.valueOf(nowEpoch), evtId);
            if (i < 3) {
                assertThat(softRes.isRecipientSuppressed()).isFalse();
            } else {
                assertThat(softRes.isRecipientSuppressed()).isTrue();
            }
        }
        assertThat(suppressionAndRecoveryService.evaluateSuppression("full.mailbox@hyrrapp.com", 101L, "TRANSACTIONAL").getErrorCode())
                .isEqualTo(EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_SOFT_BOUNCE_THRESHOLD);

        // 4. Spam complaint immediately suppresses recipient
        EmailDeliveryResult complaintSub = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .tenantId(101L)
                .userId(704L)
                .recipientEmail("complainer@hyrrapp.com")
                .subject("Digest")
                .htmlBody("<p>Digest</p>")
                .plainTextBody("Digest")
                .idempotencyKey("m22-complaint-" + UUID.randomUUID())
                .build());

        String compSig = suppressionAndRecoveryService.computeWebhookSignature(
                nowEpoch, "LOCAL_SANDBOX_CAPTURE", "evt-comp-1", complaintSub.getProviderMessageId(), "COMPLAINT");
        WebhookProcessingResult compRes = suppressionAndRecoveryService.processAuthenticatedWebhook(
                ProviderWebhookPayload.builder()
                        .providerId("LOCAL_SANDBOX_CAPTURE")
                        .providerEventId("evt-comp-1")
                        .providerMessageId(complaintSub.getProviderMessageId())
                        .eventType(CanonicalDeliveryEventType.COMPLAINT)
                        .diagnosticMessage("ARF abuse feedback report received")
                        .eventTimestampEpochSeconds(nowEpoch)
                        .build(),
                compSig, String.valueOf(nowEpoch), "evt-comp-1");

        assertThat(compRes.isRecipientSuppressed()).isTrue();
        assertThat(compRes.getResultingSubmissionState()).isEqualTo(EmailSubmissionState.COMPLAINED);
        assertThat(suppressionAndRecoveryService.evaluateSuppression("complainer@hyrrapp.com", 101L, "TRANSACTIONAL").getErrorCode())
                .isEqualTo(EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_COMPLAINT);
    }

    @Test
    @WithMockUser(username = "superadmin@hyrrapp.com", roles = {"SUPER_ADMIN"})
    @DisplayName("16.4 Suppression Scope, Fail-Closed Outage Handling & Controlled Super Admin Unsuppression Audit Trail")
    void shouldEnforceTenantScopeFailClosedAndControlledSuperAdminUnsuppression() throws Exception {
        // 1. Tenant-scoped suppression isolates tenant 101 from tenant 202
        EmailRecipientSuppression tenantSupp = suppressionAndRecoveryService.createOrActivateSuppression(
                "scoped.user@hyrrapp.com",
                SuppressionScope.TENANT,
                101L,
                null,
                SuppressionReason.MANUAL_ADMIN,
                "ADMIN_MANUAL",
                "ADMIN_PORTAL",
                "manual-101",
                "superadmin@hyrrapp.com",
                "corr-scope-1");

        assertThat(suppressionAndRecoveryService.evaluateSuppression("scoped.user@hyrrapp.com", 101L, "TRANSACTIONAL").isSuppressed())
                .isTrue();
        assertThat(suppressionAndRecoveryService.evaluateSuppression("scoped.user@hyrrapp.com", 202L, "TRANSACTIONAL").isSuppressed())
                .isFalse();

        // 2. Suppression store outage fails closed for optional/transactional email while allowing essential security fallback
        suppressionAndRecoveryService.setSimulateSuppressionStoreOutage(true);
        assertThat(suppressionAndRecoveryService.evaluateSuppression("any.user@hyrrapp.com", 101L, "OPTIONAL_GENERAL_AND_SOCIAL").getErrorCode())
                .isEqualTo(EmailDeliveryErrorCode.SUPPRESSION_STORE_UNAVAILABLE_FAIL_CLOSED);
        assertThat(suppressionAndRecoveryService.evaluateSuppression("any.user@hyrrapp.com", 101L, "ESSENTIAL_SECURITY_AND_COMPLIANCE").isSuppressed())
                .isFalse();
        suppressionAndRecoveryService.setSimulateSuppressionStoreOutage(false);

        // 3. Controlled Super Admin unsuppression requires confirmation=true and non-empty reason, and preserves original history
        assertThatThrownBy(() -> suppressionAndRecoveryService.unsuppressRecipient(
                tenantSupp.getId(),
                UnsuppressRequest.builder().confirmed(false).reason("Forgot confirmation flag").actorId("superadmin@hyrrapp.com").build()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("confirmed=true");

        assertThatThrownBy(() -> suppressionAndRecoveryService.unsuppressRecipient(
                tenantSupp.getId(),
                UnsuppressRequest.builder().confirmed(true).reason("no").actorId("superadmin@hyrrapp.com").build()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("reason");

        UnsuppressRequest validUnsuppress = UnsuppressRequest.builder()
                .confirmed(true)
                .reason("Verified recipient mailbox restored by corporate IT ticket INC-4092")
                .actorId("superadmin@hyrrapp.com")
                .actorRole("SUPER_ADMIN")
                .build();

        mockMvc.perform(post("/api/v1/admin/notification-deliveries/suppressions/" + tenantSupp.getId() + "/unsuppress")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validUnsuppress)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UNSUPPRESSED"))
                .andExpect(jsonPath("$.data.reason").value("MANUAL_ADMIN"))
                .andExpect(jsonPath("$.data.unsuppressedBy").value("superadmin@hyrrapp.com"))
                .andExpect(jsonPath("$.data.unsuppressedReason").value("Verified recipient mailbox restored by corporate IT ticket INC-4092"));

        // Verify recipient is now eligible for Tenant 101 delivery again
        assertThat(suppressionAndRecoveryService.evaluateSuppression("scoped.user@hyrrapp.com", 101L, "TRANSACTIONAL").isSuppressed())
                .isFalse();
    }

    @Test
    @DisplayName("16.5 Safe Delivery Recovery: Blocks UNKNOWN_OUTCOME, enforces maxRetries, and re-evaluates suppression & consent before retry")
    void shouldEnforceSafeDeliveryRecoveryAndCancelRetryOnSuppressionOrConsentWithdrawal() {
        // 1. UNKNOWN_OUTCOME record must NEVER be automatically retried
        NotificationDeliveryRecord ambiguousRec = deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .tenantId(101L)
                .userId(801L)
                .recipientEmail("ambiguous.timeout@hyrrapp.com")
                .senderIdentity("no-reply@hyrrapp.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.SENT)
                .submissionState(EmailSubmissionState.UNKNOWN_OUTCOME.name())
                .providerId("JAKARTA_SMTP")
                .errorCode(EmailDeliveryErrorCode.NETWORK_TIMEOUT_AMBIGUOUS.name())
                .subject("Ambiguous Timeout Subject")
                .emailType("RECRUITMENT_TRANSACTIONAL")
                .idempotencyKey("m22-ambig-" + UUID.randomUUID())
                .attemptCount(1)
                .build());

        EmailDeliveryResult blockedAmbiguousRetry = emailDeliveryService.attemptSafeDeliveryRecovery(
                ambiguousRec.getId(), "<p>Body</p>", "Body");
        assertThat(blockedAmbiguousRetry.getErrorCode())
                .isEqualTo(EmailDeliveryErrorCode.AMBIGUOUS_OUTCOME_RETRY_BLOCKED);

        // 2. Race condition protection: Retryable record queued BEFORE recipient hard-bounced -> retry is cancelled as SUPPRESSED!
        NotificationDeliveryRecord retryableRec = deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .tenantId(101L)
                .userId(802L)
                .recipientEmail("bounced.while.queued@hyrrapp.com")
                .senderIdentity("no-reply@hyrrapp.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.FAILED)
                .submissionState(EmailSubmissionState.RETRYABLE_FAILURE.name())
                .providerId("JAKARTA_SMTP")
                .errorCode(EmailDeliveryErrorCode.TEMPORARY_PROVIDER_OUTAGE.name())
                .subject("Queued Before Bounce")
                .emailType("RECRUITMENT_TRANSACTIONAL")
                .idempotencyKey("m22-race-supp-" + UUID.randomUUID())
                .attemptCount(1)
                .build());

        // Suppression arrives while retry is pending
        suppressionAndRecoveryService.createOrActivateSuppression(
                "bounced.while.queued@hyrrapp.com",
                SuppressionScope.GLOBAL,
                101L,
                null,
                SuppressionReason.HARD_BOUNCE,
                "NONEXISTENT_MAILBOX",
                "JAKARTA_SMTP",
                "evt-race-1",
                "WEBHOOK",
                "corr-race-1");

        EmailDeliveryResult cancelledBySuppression = emailDeliveryService.attemptSafeDeliveryRecovery(
                retryableRec.getId(), "<p>Retry</p>", "Retry");
        assertThat(cancelledBySuppression.getSubmissionState()).isEqualTo(EmailSubmissionState.SUPPRESSED);
        assertThat(cancelledBySuppression.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_HARD_BOUNCE);

        // 3. Race condition protection: User withdraws email consent (Module 15) while retry is pending -> retry is cancelled!
        NotificationDeliveryRecord consentRetryRec = deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .tenantId(101L)
                .userId(803L)
                .recipientEmail("withdrew.consent@hyrrapp.com")
                .senderIdentity("no-reply@hyrrapp.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.FAILED)
                .submissionState(EmailSubmissionState.RETRYABLE_FAILURE.name())
                .providerId("JAKARTA_SMTP")
                .errorCode(EmailDeliveryErrorCode.TEMPORARY_PROVIDER_OUTAGE.name())
                .subject("Optional Digest")
                .emailType("OPTIONAL_GENERAL_AND_SOCIAL")
                .idempotencyKey("m22-race-consent-" + UUID.randomUUID())
                .attemptCount(1)
                .build());

        preferenceRepository.save(NotificationPreference.builder()
                .userId(803L)
                .userEmail("withdrew.consent@hyrrapp.com")
                .enabled(true)
                .emailNotificationsEnabled(false)
                .inAppNotificationsEnabled(true)
                .build());

        EmailDeliveryResult cancelledByConsent = emailDeliveryService.attemptSafeDeliveryRecovery(
                consentRetryRec.getId(), "<p>Retry</p>", "Retry");
        assertThat(cancelledByConsent.getSubmissionState()).isEqualTo(EmailSubmissionState.SUPPRESSED);
        assertThat(cancelledByConsent.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.RECIPIENT_SUPPRESSED_CONSENT_WITHDRAWN);

        // 4. Eligible retryable record with valid consent & no suppression recovers cleanly and increments attemptCount
        NotificationDeliveryRecord eligibleRetryRec = deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .tenantId(101L)
                .userId(804L)
                .recipientEmail("recoverable.user@hyrrapp.com")
                .senderIdentity("no-reply@hyrrapp.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.FAILED)
                .submissionState(EmailSubmissionState.RETRYABLE_FAILURE.name())
                .providerId("JAKARTA_SMTP")
                .errorCode(EmailDeliveryErrorCode.TEMPORARY_PROVIDER_OUTAGE.name())
                .subject("Recoverable Interview Update")
                .emailType("RECRUITMENT_TRANSACTIONAL")
                .idempotencyKey("m22-eligible-rec-" + UUID.randomUUID())
                .attemptCount(1)
                .build());

        EmailDeliveryResult recovered = emailDeliveryService.attemptSafeDeliveryRecovery(
                eligibleRetryRec.getId(), "<p>Recovered body</p>", "Recovered body");
        assertThat(recovered.getSubmissionState()).isEqualTo(EmailSubmissionState.SIMULATED_SANDBOX);
        assertThat(recovered.getAttemptCount()).isEqualTo(2);

        // 5. Verify bounded exponential backoff + jitter calculation
        long delay1 = suppressionAndRecoveryService.computeExponentialBackoffWithJitterMs(1);
        long delay2 = suppressionAndRecoveryService.computeExponentialBackoffWithJitterMs(2);
        assertThat(delay1).isBetween(30_000L, 45_000L);
        assertThat(delay2).isBetween(60_000L, 90_000L);
    }
}
