package com.hyrrapp.notification.delivery;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.NotificationServiceApplication;
import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter.ProviderSubmissionCommand;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter.ProviderSubmissionResponse;
import com.hyrrapp.notification.delivery.adapter.DefaultSendGridHttpClient;
import com.hyrrapp.notification.delivery.adapter.MockSandboxEmailProviderAdapter;
import com.hyrrapp.notification.delivery.adapter.SendGridEmailProviderAdapter;
import com.hyrrapp.notification.delivery.adapter.SendGridHttpClient;
import com.hyrrapp.notification.delivery.adapter.SendGridHttpClient.SendGridHttpResponse;
import com.hyrrapp.notification.delivery.capabilities.EmailProviderCapabilities;
import com.hyrrapp.notification.delivery.capabilities.ProviderDiagnosticsResult;
import com.hyrrapp.notification.delivery.capabilities.ProviderLifecycleState;
import com.hyrrapp.notification.delivery.registry.EmailProviderRegistry;
import com.hyrrapp.notification.delivery.registry.EmailProviderRouter;
import com.hyrrapp.notification.delivery.registry.EmailProviderRouter.RoutingDecision;
import com.hyrrapp.notification.featureflag.NotificationFeatureFlagService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 44: Comprehensive Automated Test Suite for Email Provider Adapter Framework,
 * Provider Registry, Capabilities Negotiation, Dynamic Routing, SendGrid API Connector & Lifecycle Controls.
 */
@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
public class Module44EmailProviderAdapterFrameworkTest {

    private static final String JWT_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";
    private static final String JWT_ISSUER = "hyrrapp-identity-service";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private EmailProviderRegistry providerRegistry;

    @Autowired
    private EmailProviderRouter providerRouter;

    @Autowired
    private NotificationEmailProperties emailProperties;

    @Autowired
    private JakartaSmtpEmailProviderAdapter smtpAdapter;

    @Autowired
    private SendGridEmailProviderAdapter sendGridAdapter;

    @Autowired
    private MockSandboxEmailProviderAdapter mockSandboxAdapter;

    @Autowired
    private EmailDeliveryService emailDeliveryService;

    @Autowired(required = false)
    private NotificationFeatureFlagService featureFlagService;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;
    private SendGridHttpClient originalHttpClient;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        this.originalHttpClient = sendGridAdapter.getHttpClient();
        mockSandboxAdapter.clear();
        providerRegistry.setProviderEnabled("JAKARTA_SMTP", true, "SETUP", "Test setup");
        providerRegistry.setProviderEnabled("SENDGRID", true, "SETUP", "Test setup");
        providerRegistry.setProviderEnabled("MOCK_SANDBOX", true, "SETUP", "Test setup");

        if (featureFlagService != null) {
            featureFlagService.restoreFromEmergency("notification.channel.email.enabled", "SETUP", "Test setup");
        }
    }

    @AfterEach
    void tearDown() {
        sendGridAdapter.setHttpClient(originalHttpClient);
        mockSandboxAdapter.clear();
        providerRegistry.setProviderEnabled("JAKARTA_SMTP", true, "TEARDOWN", "Test reset");
        providerRegistry.setProviderEnabled("SENDGRID", false, "TEARDOWN", "Test reset");
        emailProperties.setEnabled(false);
        emailProperties.setProviderId("JAKARTA_SMTP");
        emailProperties.setSecondaryProviderId("");
        emailProperties.setSendgridEnabled(false);

        if (featureFlagService != null) {
            featureFlagService.restoreFromEmergency("notification.channel.email.enabled", "TEARDOWN", "Test reset");
        }
    }

    private String generateToken(String subject, Long userId, String email, String role, Long companyId) {
        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject(subject)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .claim("companyId", companyId)
                .issuer(JWT_ISSUER)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key)
                .compact();
    }

    // =========================================================================
    // 1. Canonical Contract and Capabilities Declarations
    // =========================================================================
    @Nested
    @DisplayName("1. Canonical Provider Contract & Capabilities")
    class CanonicalContractAndCapabilitiesTests {

        @Test
        @DisplayName("SMTP provider declares compliant capabilities and readiness")
        void testSmtpCapabilities() {
            EmailProviderCapabilities caps = smtpAdapter.getCapabilities();
            assertThat(caps.isHtmlSupported()).isTrue();
            assertThat(caps.isPlainTextSupported()).isTrue();
            assertThat(caps.isCustomHeadersSupported()).isTrue();
            assertThat(caps.isAttachmentsSupported()).isFalse();
            assertThat(caps.isIdempotencySupported()).isFalse();

            ProviderDiagnosticsResult diag = smtpAdapter.checkHealthAndDiagnostics();
            assertThat(diag.getProviderId()).isNotNull();
            assertThat(diag.getCheckedAt()).isNotNull();
            assertThat(diag.getDetails()).containsKey("tlsRequired");
        }

        @Test
        @DisplayName("SendGrid provider declares rich capabilities and rate limits")
        void testSendGridCapabilities() {
            EmailProviderCapabilities caps = sendGridAdapter.getCapabilities();
            assertThat(caps.isHtmlSupported()).isTrue();
            assertThat(caps.isPlainTextSupported()).isTrue();
            assertThat(caps.isCustomHeadersSupported()).isTrue();
            assertThat(caps.isAttachmentsSupported()).isTrue();
            assertThat(caps.isIdempotencySupported()).isTrue();
            assertThat(caps.isDeliveryStatusWebhooksSupported()).isTrue();
            assertThat(caps.getRateLimitPerMinute()).isEqualTo(600);

            ProviderDiagnosticsResult diag = sendGridAdapter.checkHealthAndDiagnostics();
            assertThat(diag.getProviderId()).isEqualTo("SENDGRID");
            assertThat(diag.getDetails()).containsKey("validEndpointUri");
        }

        @Test
        @DisplayName("Mock Sandbox provider declares full development capabilities")
        void testMockSandboxCapabilities() {
            EmailProviderCapabilities caps = mockSandboxAdapter.getCapabilities();
            assertThat(caps.isHtmlSupported()).isTrue();
            assertThat(caps.isIdempotencySupported()).isTrue();
            assertThat(caps.getRateLimitPerMinute()).isEqualTo(10000);
        }
    }

    // =========================================================================
    // 2. Provider Registry and Lifecycle Management
    // =========================================================================
    @Nested
    @DisplayName("2. Provider Registry & Lifecycle Operations")
    class ProviderRegistryAndLifecycleTests {

        @Test
        @DisplayName("Registry discovers all configured adapters and enforces ID uniqueness")
        void testRegistryDiscovery() {
            List<EmailDeliveryProviderAdapter> all = providerRegistry.getAllAdapters();
            assertThat(all).hasSizeGreaterThanOrEqualTo(3);

            assertThat(providerRegistry.getAdapter("JAKARTA_SMTP")).isPresent();
            assertThat(providerRegistry.getAdapter("SENDGRID")).isPresent();
            assertThat(providerRegistry.getAdapter("MOCK_SANDBOX")).isPresent();
            assertThat(providerRegistry.getAdapter("NON_EXISTENT")).isEmpty();
        }

        @Test
        @DisplayName("Lifecycle mutations transition states and record tamper-evident audit history")
        void testLifecycleStateMutations() {
            String pid = "SENDGRID";

            // Initial state
            providerRegistry.setProviderEnabled(pid, true, "SRE_LEAD", "Initial enable");
            assertThat(providerRegistry.isProviderEnabled(pid)).isTrue();
            assertThat(providerRegistry.getLifecycleState(pid)).isEqualTo(ProviderLifecycleState.ENABLED);

            // Disable provider
            providerRegistry.setProviderEnabled(pid, false, "INCIDENT_COMMANDER", "Degraded downstream API");
            assertThat(providerRegistry.isProviderEnabled(pid)).isFalse();
            assertThat(providerRegistry.getLifecycleState(pid)).isEqualTo(ProviderLifecycleState.DISABLED);

            // Audit verification
            List<EmailProviderRegistry.ProviderLifecycleAuditEvent> audits = providerRegistry.getAuditHistory(pid);
            assertThat(audits).isNotEmpty();
            EmailProviderRegistry.ProviderLifecycleAuditEvent latest = audits.get(audits.size() - 1);
            assertThat(latest.getAction()).isEqualTo("DISABLE");
            assertThat(latest.getActor()).isEqualTo("INCIDENT_COMMANDER");
            assertThat(latest.getReason()).isEqualTo("Degraded downstream API");
        }

        @Test
        @DisplayName("Diagnostics checks non-sending configuration without real email dispatch")
        void testDiagnosticsReport() {
            ProviderDiagnosticsResult res = providerRegistry.runDiagnostics("SENDGRID");
            assertThat(res.getProviderId()).isEqualTo("SENDGRID");
            assertThat(res.getDetails()).containsKey("endpoint");
            assertThat(res.getDetails().get("keyMasked")).isNotNull();

            ProviderDiagnosticsResult notFound = providerRegistry.runDiagnostics("UNKNOWN_PROVIDER");
            assertThat(notFound.isHealthy()).isFalse();
            assertThat(notFound.getStatus()).isEqualTo("NOT_FOUND");
        }
    }

    // =========================================================================
    // 3. Provider Selection & Routing Engine
    // =========================================================================
    @Nested
    @DisplayName("3. Deterministic Provider Selection & Failover Routing")
    class ProviderRouterTests {

        @Test
        @DisplayName("Router resolves primary provider according to configuration")
        void testRouterResolvesPrimary() {
            emailProperties.setProviderId("MOCK_SANDBOX");
            emailProperties.setSecondaryProviderId("SENDGRID");

            ProviderSubmissionCommand cmd = ProviderSubmissionCommand.builder()
                    .recipientEmail("user@example.com")
                    .fromAddress("no-reply@hyrrapp.com")
                    .subject("Welcome to HirrApp")
                    .htmlBody("<p>Hello</p>")
                    .build();

            RoutingDecision decision = providerRouter.resolveProviders(cmd, 100L);
            assertThat(decision.isEligible()).isTrue();
            assertThat(decision.getPrimaryAdapter().getProviderId()).isEqualTo("MOCK_SANDBOX");
            assertThat(decision.getSecondaryAdapter()).isNotNull();
            assertThat(decision.getSecondaryAdapter().getProviderId()).isEqualTo("SENDGRID");
        }

        @Test
        @DisplayName("Router excludes disabled provider and falls back safely")
        void testRouterExcludesDisabledProvider() {
            emailProperties.setProviderId("SENDGRID");
            emailProperties.setSecondaryProviderId("MOCK_SANDBOX");

            // Disable SendGrid
            providerRegistry.setProviderEnabled("SENDGRID", false, "ADMIN", "Maintenance");

            ProviderSubmissionCommand cmd = ProviderSubmissionCommand.builder()
                    .recipientEmail("user@example.com")
                    .fromAddress("no-reply@hyrrapp.com")
                    .subject("System Alert")
                    .htmlBody("<p>Alert</p>")
                    .build();

            RoutingDecision decision = providerRouter.resolveProviders(cmd, 100L);
            assertThat(decision.isEligible()).isTrue();
            // Falls back to eligible secondary
            assertThat(decision.getPrimaryAdapter().getProviderId()).isEqualTo("MOCK_SANDBOX");
        }

        @Test
        @DisplayName("Router respects Module 43 operational feature flag kill switch")
        void testRouterRespectsFeatureFlagKillSwitch() {
            if (featureFlagService != null) {
                featureFlagService.emergencyDisable("notification.channel.email.enabled", "SRE", "Outage triage");

                ProviderSubmissionCommand cmd = ProviderSubmissionCommand.builder()
                        .recipientEmail("user@example.com")
                        .fromAddress("no-reply@hyrrapp.com")
                        .subject("System Alert")
                        .htmlBody("<p>Alert</p>")
                        .build();

                RoutingDecision decision = providerRouter.resolveProviders(cmd, 100L);
                assertThat(decision.isEligible()).isFalse();
                assertThat(decision.getRejectionReason()).contains("disabled by operational feature flag");

                featureFlagService.restoreFromEmergency("notification.channel.email.enabled", "SRE", "Recovered");
            }
        }
    }

    // =========================================================================
    // 4. SendGrid HTTP Adapter Execution & Error Normalization
    // =========================================================================
    @Nested
    @DisplayName("4. SendGrid Connector Execution & Error Classification")
    class SendGridAdapterExecutionTests {

        @Test
        @DisplayName("SendGrid parses 202 Accepted and extracts X-Message-Id header")
        void testSendGridSuccess202() {
            emailProperties.setEnabled(true);
            emailProperties.setSendgridEnabled(true);
            emailProperties.setSendgridApiKey("SG.mock-test-key-valid-12345");

            sendGridAdapter.setHttpClient((endpoint, apiKey, jsonPayload, headers, cTimeout, rTimeout) ->
                    SendGridHttpResponse.builder()
                            .statusCode(202)
                            .headers(Map.of("X-Message-Id", "sg-msg-test-998877"))
                            .responseBody("")
                            .build()
            );

            ProviderSubmissionCommand cmd = ProviderSubmissionCommand.builder()
                    .recipientEmail("candidate@hyrrapp.com")
                    .fromAddress("no-reply@hyrrapp.com")
                    .fromName("HirrApp Hiring")
                    .subject("Interview Scheduled")
                    .plainTextBody("Your interview is confirmed.")
                    .htmlBody("<p>Your interview is confirmed.</p>")
                    .correlationId("corr-sg-1")
                    .build();

            ProviderSubmissionResponse response = sendGridAdapter.submit(cmd);

            assertThat(response.getSubmissionState()).isEqualTo(EmailSubmissionState.ACCEPTED);
            assertThat(response.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.NONE);
            assertThat(response.getProviderMessageId()).isEqualTo("sg-msg-test-998877");
            assertThat(response.isSafelyRetryable()).isFalse();
        }

        @Test
        @DisplayName("SendGrid normalizes 401/403 to INVALID_PROVIDER_CREDENTIALS")
        void testSendGridAuthenticationFailure() {
            emailProperties.setEnabled(true);
            emailProperties.setSendgridEnabled(true);
            emailProperties.setSendgridApiKey("SG.invalid-or-revoked-key");

            sendGridAdapter.setHttpClient((endpoint, apiKey, jsonPayload, headers, cTimeout, rTimeout) ->
                    SendGridHttpResponse.builder()
                            .statusCode(401)
                            .responseBody("{\"errors\":[{\"message\":\"The provided authorization grant is invalid\"}]}")
                            .build()
            );

            ProviderSubmissionCommand cmd = ProviderSubmissionCommand.builder()
                    .recipientEmail("user@example.com")
                    .fromAddress("no-reply@hyrrapp.com")
                    .subject("Test")
                    .htmlBody("<p>Test</p>")
                    .build();

            ProviderSubmissionResponse response = sendGridAdapter.submit(cmd);

            assertThat(response.getSubmissionState()).isEqualTo(EmailSubmissionState.PERMANENT_FAILURE);
            assertThat(response.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.INVALID_PROVIDER_CREDENTIALS);
            assertThat(response.isSafelyRetryable()).isFalse();
        }

        @Test
        @DisplayName("SendGrid normalizes 429 Rate Limit and parses Retry-After header")
        void testSendGridRateLimiting() {
            emailProperties.setEnabled(true);
            emailProperties.setSendgridEnabled(true);
            emailProperties.setSendgridApiKey("SG.rate-limited-account");

            sendGridAdapter.setHttpClient((endpoint, apiKey, jsonPayload, headers, cTimeout, rTimeout) ->
                    SendGridHttpResponse.builder()
                            .statusCode(429)
                            .headers(Map.of("Retry-After", "120"))
                            .responseBody("{\"errors\":[{\"message\":\"Too many requests\"}]}")
                            .build()
            );

            ProviderSubmissionCommand cmd = ProviderSubmissionCommand.builder()
                    .recipientEmail("user@example.com")
                    .fromAddress("no-reply@hyrrapp.com")
                    .subject("Test")
                    .htmlBody("<p>Test</p>")
                    .build();

            ProviderSubmissionResponse response = sendGridAdapter.submit(cmd);

            assertThat(response.getSubmissionState()).isEqualTo(EmailSubmissionState.RETRYABLE_FAILURE);
            assertThat(response.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.PROVIDER_RATE_LIMITED);
            assertThat(response.isSafelyRetryable()).isTrue();
            assertThat(response.getRetryAfterSeconds()).isEqualTo(120);
        }

        @Test
        @DisplayName("SendGrid maps 500 Outage to TEMPORARY_PROVIDER_OUTAGE")
        void testSendGrid500Outage() {
            emailProperties.setEnabled(true);
            emailProperties.setSendgridEnabled(true);
            emailProperties.setSendgridApiKey("SG.some-key");

            sendGridAdapter.setHttpClient((endpoint, apiKey, jsonPayload, headers, cTimeout, rTimeout) ->
                    SendGridHttpResponse.builder()
                            .statusCode(503)
                            .responseBody("{\"errors\":[{\"message\":\"Service unavailable\"}]}")
                            .build()
            );

            ProviderSubmissionCommand cmd = ProviderSubmissionCommand.builder()
                    .recipientEmail("user@example.com")
                    .fromAddress("no-reply@hyrrapp.com")
                    .subject("Test")
                    .htmlBody("<p>Test</p>")
                    .build();

            ProviderSubmissionResponse response = sendGridAdapter.submit(cmd);

            assertThat(response.getSubmissionState()).isEqualTo(EmailSubmissionState.RETRYABLE_FAILURE);
            assertThat(response.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.TEMPORARY_PROVIDER_OUTAGE);
            assertThat(response.isSafelyRetryable()).isTrue();
        }

        @Test
        @DisplayName("SendGrid maps connection timeout before send to CONNECTION_TIMEOUT_BEFORE_SEND")
        void testSendGridConnectTimeout() {
            emailProperties.setEnabled(true);
            emailProperties.setSendgridEnabled(true);
            emailProperties.setSendgridApiKey("SG.some-key");

            sendGridAdapter.setHttpClient((endpoint, apiKey, jsonPayload, headers, cTimeout, rTimeout) -> {
                throw new ConnectException("Connection refused to api.sendgrid.com:443");
            });

            ProviderSubmissionCommand cmd = ProviderSubmissionCommand.builder()
                    .recipientEmail("user@example.com")
                    .fromAddress("no-reply@hyrrapp.com")
                    .subject("Test")
                    .htmlBody("<p>Test</p>")
                    .build();

            ProviderSubmissionResponse response = sendGridAdapter.submit(cmd);

            assertThat(response.getSubmissionState()).isEqualTo(EmailSubmissionState.RETRYABLE_FAILURE);
            assertThat(response.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.CONNECTION_TIMEOUT_BEFORE_SEND);
            assertThat(response.isSafelyRetryable()).isTrue();
        }

        @Test
        @DisplayName("SendGrid maps socket read timeout to UNKNOWN_OUTCOME to avoid duplicate dispatch")
        void testSendGridReadTimeoutAmbiguous() {
            emailProperties.setEnabled(true);
            emailProperties.setSendgridEnabled(true);
            emailProperties.setSendgridApiKey("SG.some-key");

            sendGridAdapter.setHttpClient((endpoint, apiKey, jsonPayload, headers, cTimeout, rTimeout) -> {
                throw new SocketTimeoutException("Read timed out waiting for SendGrid response");
            });

            ProviderSubmissionCommand cmd = ProviderSubmissionCommand.builder()
                    .recipientEmail("user@example.com")
                    .fromAddress("no-reply@hyrrapp.com")
                    .subject("Test")
                    .htmlBody("<p>Test</p>")
                    .build();

            ProviderSubmissionResponse response = sendGridAdapter.submit(cmd);

            assertThat(response.getSubmissionState()).isEqualTo(EmailSubmissionState.UNKNOWN_OUTCOME);
            assertThat(response.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.NETWORK_TIMEOUT_AMBIGUOUS);
            assertThat(response.isSafelyRetryable()).isFalse();
        }

        @Test
        @DisplayName("SendGrid simulates sandbox capture when disabled outside production")
        void testSendGridSimulatedSandbox() {
            emailProperties.setEnabled(false);
            emailProperties.setSendgridEnabled(false);
            emailProperties.setEnvironmentMode("SANDBOX");

            ProviderSubmissionCommand cmd = ProviderSubmissionCommand.builder()
                    .recipientEmail("user@example.com")
                    .fromAddress("no-reply@hyrrapp.com")
                    .subject("Test")
                    .htmlBody("<p>Test</p>")
                    .build();

            ProviderSubmissionResponse response = sendGridAdapter.submit(cmd);

            assertThat(response.getSubmissionState()).isEqualTo(EmailSubmissionState.SIMULATED_SANDBOX);
            assertThat(response.getErrorCode()).isEqualTo(EmailDeliveryErrorCode.NONE);
            assertThat(response.getProviderMessageId()).startsWith("sg-sandbox-");
        }
    }

    // =========================================================================
    // 5. Spring Security RBAC on Administrative Endpoints
    // =========================================================================
    @Nested
    @DisplayName("5. Administrative API Security & RBAC")
    class AdministrativeApiSecurityTests {

        @Test
        @DisplayName("Unauthenticated request to email provider management receives 401 Unauthorized")
        void testUnauthenticatedAccessRejected() throws Exception {
            mockMvc.perform(get("/api/admin/email-providers"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Standard tenant user lacks administrative roles and receives 403 Forbidden")
        void testStandardUserForbidden() throws Exception {
            String token = generateToken("user@tenant10.com", 101L, "user@tenant10.com", "CANDIDATE", 10L);

            mockMvc.perform(get("/api/admin/email-providers")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Superadmin can inspect providers, run diagnostics, and toggle enablement")
        void testSuperAdminPermitted() throws Exception {
            String token = generateToken("superadmin@hyrrapp.internal", 999L, "superadmin@hyrrapp.internal", "SUPER_ADMIN", 1L);

            // 1. List providers
            mockMvc.perform(get("/api/admin/email-providers")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success", is(true)))
                    .andExpect(jsonPath("$.count").isNumber());

            // 2. Get specific provider detail
            mockMvc.perform(get("/api/admin/email-providers/SENDGRID")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success", is(true)))
                    .andExpect(jsonPath("$.provider.providerId", is("SENDGRID")));

            // 3. Run diagnostics
            mockMvc.perform(post("/api/admin/email-providers/SENDGRID/diagnostics")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success", is(true)))
                    .andExpect(jsonPath("$.diagnostics.providerId", is("SENDGRID")));

            // 4. Toggle enablement
            mockMvc.perform(post("/api/admin/email-providers/SENDGRID/disable")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\": \"Admin automated test disable\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.enabled", is(false)));

            // Restore
            mockMvc.perform(post("/api/admin/email-providers/SENDGRID/enable")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\": \"Admin automated test enable\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.enabled", is(true)));
        }
    }
}
