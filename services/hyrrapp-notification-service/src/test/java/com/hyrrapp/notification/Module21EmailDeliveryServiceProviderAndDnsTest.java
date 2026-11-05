package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.delivery.EmailDeliveryErrorCode;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter.ProviderSubmissionResponse;
import com.hyrrapp.notification.delivery.EmailDeliveryRequest;
import com.hyrrapp.notification.delivery.EmailDeliveryResult;
import com.hyrrapp.notification.delivery.EmailDeliveryService;
import com.hyrrapp.notification.delivery.EmailSubmissionState;
import com.hyrrapp.notification.delivery.JakartaSmtpEmailProviderAdapter;
import com.hyrrapp.notification.delivery.SenderAuthenticationAndDnsVerifier;
import com.hyrrapp.notification.delivery.SenderAuthenticationAndDnsVerifier.DnsRecordEvaluation;
import com.hyrrapp.notification.delivery.SenderAuthenticationAndDnsVerifier.DomainAuthenticationReport;
import com.hyrrapp.notification.email.EmailRenderRequest;
import com.hyrrapp.notification.email.EmailRenderResult;
import com.hyrrapp.notification.email.EmailTemplateRenderingEngine;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.net.ssl.SSLHandshakeException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 21: Comprehensive Automated Verification Suite for Email Delivery Service,
 * Provider Integration, Sender Identity Authorization & SPF/DKIM/DMARC Verification.
 */
@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
class Module21EmailDeliveryServiceProviderAndDnsTest {

    private static final String INTERNAL_SERVICE_KEY = "internal-service-secret-key-min-32-chars-long";

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private EmailDeliveryService emailDeliveryService;

    @Autowired
    private JakartaSmtpEmailProviderAdapter smtpAdapter;

    @Autowired
    private SenderAuthenticationAndDnsVerifier dnsVerifier;

    @Autowired
    private EmailTemplateRenderingEngine renderingEngine;

    @Autowired
    private NotificationEmailProperties emailProperties;

    @Autowired
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        emailProperties.setEnabled(false);
        emailProperties.setEnvironmentMode("SANDBOX");
        emailProperties.setRequireTls(true);
        emailProperties.setVerifyServerCertificate(true);
        emailProperties.setEnforceTestRecipientAllowlist(false);
    }

    @AfterEach
    void tearDown() {
        emailProperties.setEnabled(false);
        emailProperties.setEnvironmentMode("SANDBOX");
        emailProperties.setRequireTls(true);
        emailProperties.setVerifyServerCertificate(true);
        emailProperties.setEnforceTestRecipientAllowlist(false);
        deliveryRecordRepository.deleteAll();
        notificationRepository.deleteAll();
    }

    @Test
    @DisplayName("1. Canonical Module 18 Render -> Module 21 Delivery Submission: truthful SIMULATED_SANDBOX state and persistence")
    void canonicalRenderToDeliverySubmissionTruthfulState() {
        EmailRenderResult rendered = renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_INTERVIEW_SCHEDULE)
                .locale("en")
                .recipientName("Ananya Sharma")
                .title("Technical Interview Scheduled")
                .message("Your system design interview is scheduled for 14:00 UTC.")
                .primaryCtaLabel("Open Interview Portal")
                .primaryCtaUrl("/candidate/interviews")
                .build());

        String idempKey = "m21-deliv-" + UUID.randomUUID();
        EmailDeliveryResult result = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .notificationId(9101L)
                .tenantId(40L)
                .userId(7001L)
                .recipientEmail("ananya.sharma@hirrapp.com")
                .subject(rendered.getSubject())
                .htmlBody(rendered.getHtmlBody())
                .plainTextBody(rendered.getPlainTextBody())
                .locale(rendered.getResolvedLocale())
                .templateId(rendered.getTemplateId())
                .templateVersion(rendered.getTemplateVersion())
                .correlationId("corr-m21-1")
                .idempotencyKey(idempKey)
                .build());

        assertThat(result.getDeliveryRecordId()).isNotNull();
        assertThat(result.isDeduplicated()).isFalse();
        assertThat(result.getSubmissionState()).isEqualTo(EmailSubmissionState.SIMULATED_SANDBOX);
        // Never misrepresent submission as CONFIRMED_DELIVERED
        assertThat(result.getLegacyStatus()).isEqualTo(NotificationDeliveryRecord.DeliveryStatus.SENT);
        assertThat(result.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.NONE);
        assertThat(result.getProviderId()).isEqualTo("LOCAL_SANDBOX_CAPTURE");
        assertThat(result.getProviderMessageId()).startsWith("sandbox-capture-");
        assertThat(result.getSenderIdentityUsed()).isEqualTo(emailProperties.getFrom());
    }

    @Test
    @DisplayName("2. Validation & Security Gate: rejects invalid recipient, unauthorized sender, header injection, placeholders, and client flags")
    void validationAndSecurityGateEnforcesStrictRules() {
        // 2a. Invalid recipient syntax
        EmailDeliveryResult badRecipient = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .recipientEmail("not-an-email")
                .subject("Valid Subject")
                .htmlBody("<p>Valid HTML</p>")
                .plainTextBody("Valid Text")
                .build());
        assertThat(badRecipient.getSubmissionState()).isEqualTo(EmailSubmissionState.REJECTED);
        assertThat(badRecipient.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.INVALID_RECIPIENT);

        // 2b. Bulk comma-separated recipient list rejected
        EmailDeliveryResult bulkRecipients = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .recipientEmail("user1@hirrapp.com, user2@hirrapp.com")
                .subject("Valid Subject")
                .htmlBody("<p>Valid HTML</p>")
                .plainTextBody("Valid Text")
                .build());
        assertThat(bulkRecipients.getSubmissionState()).isEqualTo(EmailSubmissionState.REJECTED);
        assertThat(bulkRecipients.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.INVALID_RECIPIENT);

        // 2c. Unauthorized From sender identity rejected
        EmailDeliveryResult badSender = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .recipientEmail("candidate@hirrapp.com")
                .requestedFromAddress("spoofed-ceo@evil-domain.org")
                .subject("Valid Subject")
                .htmlBody("<p>Valid HTML</p>")
                .plainTextBody("Valid Text")
                .build());
        assertThat(badSender.getSubmissionState()).isEqualTo(EmailSubmissionState.REJECTED);
        assertThat(badSender.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.UNAUTHORIZED_SENDER);

        // 2d. Header injection (CR/LF) in subject rejected
        EmailDeliveryResult headerInjection = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .recipientEmail("candidate@hirrapp.com")
                .subject("Subject\r\nBcc: attacker@evil.org")
                .htmlBody("<p>Valid HTML</p>")
                .plainTextBody("Valid Text")
                .build());
        assertThat(headerInjection.getSubmissionState()).isEqualTo(EmailSubmissionState.REJECTED);
        assertThat(headerInjection.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.HEADER_INJECTION_DETECTED);

        // 2e. Unresolved placeholder token rejected
        EmailDeliveryResult unresolvedPlaceholder = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .recipientEmail("candidate@hirrapp.com")
                .subject("Welcome to HirrApp")
                .htmlBody("<p>Hello {{candidateName}}</p>")
                .plainTextBody("Hello {{candidateName}}")
                .build());
        assertThat(unresolvedPlaceholder.getSubmissionState()).isEqualTo(EmailSubmissionState.REJECTED);
        assertThat(unresolvedPlaceholder.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.UNRESOLVED_PLACEHOLDER_DETECTED);

        // 2f. Client-supplied flag attempting to disable sandbox restrictions rejected
        EmailDeliveryResult clientFlagAttempt = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .recipientEmail("candidate@hirrapp.com")
                .subject("Valid Subject")
                .htmlBody("<p>Valid HTML</p>")
                .plainTextBody("Valid Text")
                .clientOverrideDisableSandboxRestrictions(Boolean.TRUE)
                .build());
        assertThat(clientFlagAttempt.getSubmissionState()).isEqualTo(EmailSubmissionState.REJECTED);
        assertThat(clientFlagAttempt.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.CLIENT_TEST_MODE_OVERRIDE_REJECTED);

        // 2g. Non-production test recipient allowlist restriction
        emailProperties.setEnforceTestRecipientAllowlist(true);
        EmailDeliveryResult restrictedRecipient = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .recipientEmail("real-external-candidate@gmail.com")
                .subject("Valid Subject")
                .htmlBody("<p>Valid HTML</p>")
                .plainTextBody("Valid Text")
                .build());
        assertThat(restrictedRecipient.getSubmissionState()).isEqualTo(EmailSubmissionState.REJECTED);
        assertThat(restrictedRecipient.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.SANDBOX_RECIPIENT_RESTRICTED);

        EmailDeliveryResult allowlistedRecipient = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .recipientEmail("qa-sandbox@hirrapp.com")
                .subject("Valid Subject")
                .htmlBody("<p>Valid HTML</p>")
                .plainTextBody("Valid Text")
                .build());
        assertThat(allowlistedRecipient.getSubmissionState()).isEqualTo(EmailSubmissionState.SIMULATED_SANDBOX);
    }

    @Test
    @DisplayName("3. Provider Exception Classification, TLS Enforcement & Secret Redaction")
    void providerExceptionClassificationAndTlsEnforcement() {
        // 3a. Fail-closed TLS check in PRODUCTION mode
        emailProperties.setEnvironmentMode("PRODUCTION");
        emailProperties.setRequireTls(false);
        EmailDeliveryResult unsafeTls = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .recipientEmail("user@hirrapp.com")
                .subject("Security Alert")
                .htmlBody("<p>Body</p>")
                .plainTextBody("Body")
                .build());
        assertThat(unsafeTls.getSubmissionState()).isEqualTo(EmailSubmissionState.PERMANENT_FAILURE);
        assertThat(unsafeTls.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.TLS_CONFIGURATION_UNSAFE);
        assertThat(unsafeTls.isSafelyRetryable()).isFalse();

        // 3b. MailAuthenticationException (535)
        ProviderSubmissionResponse authFail = smtpAdapter.classifyProviderException(
                new MailAuthenticationException("535 5.7.8 Authentication credentials invalid"), 42L);
        assertThat(authFail.getSubmissionState()).isEqualTo(EmailSubmissionState.PERMANENT_FAILURE);
        assertThat(authFail.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.INVALID_PROVIDER_CREDENTIALS);
        assertThat(authFail.isSafelyRetryable()).isFalse();

        // 3c. SSLHandshakeException (TLS certificate failure)
        ProviderSubmissionResponse tlsFail = smtpAdapter.classifyProviderException(
                new MailSendException("TLS failed", new SSLHandshakeException("PKIX path building failed")), 35L);
        assertThat(tlsFail.getSubmissionState()).isEqualTo(EmailSubmissionState.PERMANENT_FAILURE);
        assertThat(tlsFail.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.TLS_VERIFICATION_FAILURE);
        assertThat(tlsFail.isSafelyRetryable()).isFalse();

        // 3d. Pre-send ConnectException (safely retryable)
        ProviderSubmissionResponse connTimeout = smtpAdapter.classifyProviderException(
                new MailSendException("Connect failed", new ConnectException("Connect timed out")), 5000L);
        assertThat(connTimeout.getSubmissionState()).isEqualTo(EmailSubmissionState.RETRYABLE_FAILURE);
        assertThat(connTimeout.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.CONNECTION_TIMEOUT_BEFORE_SEND);
        assertThat(connTimeout.isSafelyRetryable()).isTrue();

        // 3e. Post-write SocketTimeoutException -> UNKNOWN_OUTCOME (NOT blindly retryable)
        ProviderSubmissionResponse ambiguousTimeout = smtpAdapter.classifyProviderException(
                new MailSendException("Timeout after DATA", new SocketTimeoutException("Read timed out")), 5005L);
        assertThat(ambiguousTimeout.getSubmissionState()).isEqualTo(EmailSubmissionState.UNKNOWN_OUTCOME);
        assertThat(ambiguousTimeout.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.NETWORK_TIMEOUT_AMBIGUOUS);
        assertThat(ambiguousTimeout.isSafelyRetryable()).isFalse();

        // 3f. Rate limit (421)
        ProviderSubmissionResponse rateLimited = smtpAdapter.classifyProviderException(
                new MailSendException("421 4.7.0 Too many connections / rate limit exceeded"), 18L);
        assertThat(rateLimited.getSubmissionState()).isEqualTo(EmailSubmissionState.RETRYABLE_FAILURE);
        assertThat(rateLimited.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.PROVIDER_RATE_LIMITED);
        assertThat(rateLimited.isSafelyRetryable()).isTrue();
        assertThat(rateLimited.getRetryAfterSeconds()).isEqualTo(60);

        // 3g. Permanent 550 rejection with secret redaction
        ProviderSubmissionResponse permReject = smtpAdapter.classifyProviderException(
                new MailSendException("550 5.1.1 Mailbox unavailable; debug password=MySecretSmtpPass!99"), 22L);
        assertThat(permReject.getSubmissionState()).isEqualTo(EmailSubmissionState.PERMANENT_FAILURE);
        assertThat(permReject.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.PERMANENT_PROVIDER_REJECTION);
        assertThat(permReject.getSanitizedDiagnosticMessage())
                .doesNotContain("MySecretSmtpPass!99")
                .contains("password=[REDACTED]");
    }

    @Test
    @DisplayName("4. Idempotency, Payload Mismatch Conflict & Ambiguous UNKNOWN_OUTCOME Replay Protection")
    void idempotencyPayloadConflictAndUnknownOutcomeProtection() {
        String idempKey = "m21-idemp-" + UUID.randomUUID();
        EmailDeliveryRequest req = EmailDeliveryRequest.builder()
                .notificationId(9200L)
                .tenantId(55L)
                .userId(7100L)
                .recipientEmail("candidate7100@hirrapp.com")
                .subject("HirrApp: Application Received")
                .htmlBody("<p>Your application was received.</p>")
                .plainTextBody("Your application was received.")
                .idempotencyKey(idempKey)
                .build();

        EmailDeliveryResult first = emailDeliveryService.submitDelivery(req);
        assertThat(first.isDeduplicated()).isFalse();
        assertThat(first.getSubmissionState()).isEqualTo(EmailSubmissionState.SIMULATED_SANDBOX);

        // Identical retry -> deduplicated without re-sending
        EmailDeliveryResult duplicate = emailDeliveryService.submitDelivery(req);
        assertThat(duplicate.isDeduplicated()).isTrue();
        assertThat(duplicate.getDeliveryRecordId()).isEqualTo(first.getDeliveryRecordId());
        assertThat(duplicate.getProviderMessageId()).isEqualTo(first.getProviderMessageId());

        // Same idempotencyKey with different recipient/subject -> PAYLOAD_MISMATCH_IDEMPOTENCY_CONFLICT
        EmailDeliveryResult conflict = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .recipientEmail("different-recipient@hirrapp.com")
                .subject("Different Subject")
                .htmlBody("<p>Your application was received.</p>")
                .plainTextBody("Your application was received.")
                .idempotencyKey(idempKey)
                .build());
        assertThat(conflict.getSubmissionState()).isEqualTo(EmailSubmissionState.REJECTED);
        assertThat(conflict.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.PAYLOAD_MISMATCH_IDEMPOTENCY_CONFLICT);

        // Simulate an UNKNOWN_OUTCOME record and verify automatic retry is blocked
        String unknownKey = "m21-unknown-" + UUID.randomUUID();
        NotificationDeliveryRecord unknownRecord = deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .notificationId(9205L)
                .tenantId(55L)
                .userId(7105L)
                .recipientEmail("ambiguous@hirrapp.com")
                .senderIdentity(emailProperties.getFrom())
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.SENT)
                .submissionState(EmailSubmissionState.UNKNOWN_OUTCOME.name())
                .providerId("JAKARTA_SMTP")
                .errorCode(EmailDeliveryErrorCode.NETWORK_TIMEOUT_AMBIGUOUS.name())
                .subject("Ambiguous Timeout Subject")
                .idempotencyKey(unknownKey)
                .attemptCount(1)
                .build());

        EmailDeliveryResult retryOnUnknown = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .recipientEmail("ambiguous@hirrapp.com")
                .subject("Ambiguous Timeout Subject")
                .htmlBody("<p>Ambiguous Body</p>")
                .plainTextBody("Ambiguous Body")
                .idempotencyKey(unknownKey)
                .build());

        assertThat(retryOnUnknown.isDeduplicated()).isTrue();
        assertThat(retryOnUnknown.getSubmissionState()).isEqualTo(EmailSubmissionState.UNKNOWN_OUTCOME);
        assertThat(retryOnUnknown.getDeliveryRecordId()).isEqualTo(unknownRecord.getId());
        assertThat(retryOnUnknown.getAttemptCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("5. Tenant Isolation: prevents cross-tenant inspection of delivery records")
    void tenantIsolationOnDeliveryRecords() {
        EmailDeliveryResult submitted = emailDeliveryService.submitDelivery(EmailDeliveryRequest.builder()
                .notificationId(9300L)
                .tenantId(101L)
                .userId(7200L)
                .recipientEmail("tenant101user@hirrapp.com")
                .subject("Tenant 101 Notification")
                .htmlBody("<p>Tenant 101 content</p>")
                .plainTextBody("Tenant 101 content")
                .idempotencyKey("m21-tenant-101-" + UUID.randomUUID())
                .build());

        // Same tenant (101) can inspect
        EmailDeliveryResult sameTenant = emailDeliveryService.getDeliveryStatus(
                submitted.getDeliveryRecordId(), 101L, false);
        assertThat(sameTenant.getDeliveryRecordId()).isEqualTo(submitted.getDeliveryRecordId());

        // Different tenant (202) is denied with AccessDeniedException
        assertThatThrownBy(() -> emailDeliveryService.getDeliveryStatus(
                submitted.getDeliveryRecordId(), 202L, false))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cross-tenant access");
    }

    @Test
    @DisplayName("6. SPF, DKIM, and DMARC Verification Logic: detects valid, missing, conflicting, and unsafe records")
    void spfDkimDmarcParsingAndVerification() {
        // SPF: valid single record
        DnsRecordEvaluation validSpf = dnsVerifier.evaluateSpfRecords(
                "hyrrapp.com", List.of("v=spf1 include:_spf.google.com -all"));
        assertThat(validSpf.getStatus()).isEqualTo("VALID");

        // SPF: missing record
        DnsRecordEvaluation missingSpf = dnsVerifier.evaluateSpfRecords(
                "hyrrapp.com", Collections.emptyList());
        assertThat(missingSpf.getStatus()).isEqualTo("MISSING_RECORD");

        // SPF: multiple conflicting v=spf1 records -> PERMERROR_MULTIPLE_SPF
        DnsRecordEvaluation conflictingSpf = dnsVerifier.evaluateSpfRecords(
                "hyrrapp.com", List.of("v=spf1 include:spf1.example.com ~all", "v=spf1 include:spf2.example.com -all"));
        assertThat(conflictingSpf.getStatus()).isEqualTo("PERMERROR_MULTIPLE_SPF");

        // SPF: unsafe +all rejected
        DnsRecordEvaluation unsafeSpf = dnsVerifier.evaluateSpfRecords(
                "hyrrapp.com", List.of("v=spf1 +all"));
        assertThat(unsafeSpf.getStatus()).isEqualTo("MALFORMED_OR_UNSAFE");

        // DKIM: valid public key record
        DnsRecordEvaluation validDkim = dnsVerifier.evaluateDkimRecords(
                "hyrrapp.com", "hirrapp-s1", List.of("v=DKIM1; k=rsa; p=MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8A"));
        assertThat(validDkim.getStatus()).isEqualTo("VALID");

        // DKIM: empty p= (revoked key)
        DnsRecordEvaluation revokedDkim = dnsVerifier.evaluateDkimRecords(
                "hyrrapp.com", "hirrapp-s1", List.of("v=DKIM1; k=rsa; p="));
        assertThat(revokedDkim.getStatus()).isEqualTo("MALFORMED_OR_UNSAFE");

        // DKIM: accidental private key leak detected
        DnsRecordEvaluation privateKeyLeakDkim = dnsVerifier.evaluateDkimRecords(
                "hyrrapp.com", "hirrapp-s1", List.of("v=DKIM1; -----BEGIN RSA PRIVATE KEY-----"));
        assertThat(privateKeyLeakDkim.getStatus()).isEqualTo("MALFORMED_OR_UNSAFE");

        // DMARC: valid quarantine policy
        DnsRecordEvaluation validDmarc = dnsVerifier.evaluateDmarcRecords(
                "hyrrapp.com", List.of("v=DMARC1; p=quarantine; adkim=s; aspf=s; rua=mailto:dmarc-reports@hyrrapp.com"));
        assertThat(validDmarc.getStatus()).isEqualTo("VALID");

        // DMARC: multiple records rejected
        DnsRecordEvaluation multiDmarc = dnsVerifier.evaluateDmarcRecords(
                "hyrrapp.com", List.of("v=DMARC1; p=none", "v=DMARC1; p=reject"));
        assertThat(multiDmarc.getStatus()).isEqualTo("MALFORMED_OR_UNSAFE");

        // Live DNS inspection returns structured report without throwing
        DomainAuthenticationReport liveReport = dnsVerifier.inspectLiveDomainAuthentication();
        assertThat(liveReport.getSendingDomain()).isEqualTo("hyrrapp.com");
        assertThat(liveReport.getSpfEvaluation()).isNotNull();
        assertThat(liveReport.getDkimEvaluation()).isNotNull();
        assertThat(liveReport.getDmarcEvaluation()).isNotNull();
    }

    @Test
    @DisplayName("7. Internal Delivery API & Health Endpoints: enforce X-Internal-Service-Key and return safe diagnostics")
    void internalDeliveryApiAndHealthEndpoints() throws Exception {
        // Unauthenticated call is blocked (403)
        mockMvc.perform(get("/internal/v1/notifications/email-delivery/health"))
                .andExpect(status().isForbidden());

        // Authenticated internal health check succeeds without sending an email
        mockMvc.perform(get("/internal/v1/notifications/email-delivery/health")
                        .header("X-Internal-Service-Key", INTERNAL_SERVICE_KEY)
                        .header("X-Internal-Service-Name", "hyrrapp-identity-service"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.liveness").value("UP"))
                .andExpect(jsonPath("$.data.providerReadiness.operationalStatus").value("SANDBOX_CAPTURE_ACTIVE"));

        // Submit delivery via internal endpoint
        EmailDeliveryRequest apiReq = EmailDeliveryRequest.builder()
                .notificationId(9400L)
                .tenantId(77L)
                .userId(7300L)
                .recipientEmail("api-recipient@hirrapp.com")
                .subject("Internal API Delivery Test")
                .htmlBody("<p>Hello from internal API</p>")
                .plainTextBody("Hello from internal API")
                .idempotencyKey("m21-api-" + UUID.randomUUID())
                .build();

        mockMvc.perform(post("/internal/v1/notifications/email-delivery/submit")
                        .header("X-Internal-Service-Key", INTERNAL_SERVICE_KEY)
                        .header("X-Internal-Service-Name", "hyrrapp-identity-service")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(apiReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.submissionState").value("SIMULATED_SANDBOX"))
                .andExpect(jsonPath("$.data.errorCode").value("NONE"));
    }
}

