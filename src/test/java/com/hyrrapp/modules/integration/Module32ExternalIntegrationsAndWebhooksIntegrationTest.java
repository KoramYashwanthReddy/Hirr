package com.hyrrapp.modules.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookEventDto;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookIngestResult;
import com.hyrrapp.modules.integration.webhook.inbound.entity.InboundWebhookEvent;
import com.hyrrapp.modules.integration.webhook.inbound.model.InboundWebhookStatus;
import com.hyrrapp.modules.integration.webhook.inbound.repository.InboundWebhookEventRepository;
import com.hyrrapp.modules.integration.webhook.inbound.service.InboundWebhookService;
import com.hyrrapp.modules.integration.webhook.inbound.service.InboundWebhookVerificationService;
import com.hyrrapp.modules.integration.webhook.inbound.service.impl.InboundWebhookServiceImpl;
import com.hyrrapp.modules.integration.webhook.inbound.service.impl.InboundWebhookVerificationServiceImpl;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.webhook.security.WebhookDestinationValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class Module32ExternalIntegrationsAndWebhooksIntegrationTest {

    private InboundWebhookEventRepository eventRepository;
    private IntegrationInstanceRepository instanceRepository;
    private IntegrationCredentialVaultService vaultService;
    private SuperAdminAuditLogService auditLogService;
    private Environment environment;
    private ObjectMapper objectMapper;

    private InboundWebhookVerificationService verificationService;
    private InboundWebhookService webhookService;
    private WebhookDestinationValidator destinationValidator;

    private static final String TEST_SECRET = "test-webhook-secret-32-xyz";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        eventRepository = mock(InboundWebhookEventRepository.class);
        instanceRepository = mock(IntegrationInstanceRepository.class);
        vaultService = mock(IntegrationCredentialVaultService.class);
        auditLogService = mock(SuperAdminAuditLogService.class);
        environment = mock(Environment.class);

        when(environment.getProperty("hyrrapp.integrations.github.webhook-secret")).thenReturn(TEST_SECRET);
        when(environment.getProperty("hyrrapp.integrations.slack.webhook-secret")).thenReturn(TEST_SECRET);
        when(environment.getProperty("hyrrapp.integrations.greenhouse.webhook-secret")).thenReturn(TEST_SECRET);
        when(environment.getProperty("hyrrapp.integrations.generic.webhook-secret")).thenReturn(TEST_SECRET);

        verificationService = new InboundWebhookVerificationServiceImpl(objectMapper);
        webhookService = new InboundWebhookServiceImpl(
                eventRepository,
                verificationService,
                instanceRepository,
                vaultService,
                auditLogService,
                environment,
                objectMapper
        );

        destinationValidator = new WebhookDestinationValidator(false);
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    void testGitHubWebhookVerificationValid() throws Exception {
        String payload = "{\"action\":\"push\",\"ref\":\"refs/heads/main\"}";
        String sig = "sha256=" + computeHmacHex(TEST_SECRET, payload);

        Map<String, String> headers = Map.of(
                "X-Hub-Signature-256", sig,
                "X-GitHub-Delivery", "gh-deliv-001",
                "X-GitHub-Event", "push"
        );

        when(eventRepository.findByProviderAndEventId("GITHUB", "gh-deliv-001")).thenReturn(Optional.empty());

        InboundWebhookIngestResult result = webhookService.ingestWebhook("GITHUB", null, payload, headers, "192.0.2.1");

        assertTrue(result.isAccepted());
        assertFalse(result.isDuplicate());
        assertEquals(InboundWebhookStatus.PROCESSED, result.getStatus());
        assertEquals("gh-deliv-001", result.getEventId());

        verify(eventRepository).save(argThat(event ->
                "GITHUB".equals(event.getProvider())
                        && "gh-deliv-001".equals(event.getEventId())
                        && event.isSignatureVerified()
                        && InboundWebhookStatus.PROCESSED == event.getStatus()
        ));
        verify(auditLogService).logAction(any(), any(), any(), eq("GITHUB"), eq("INBOUND_WEBHOOK_RECEIVED"), any(), any(), any(), any(), any(), any());
    }

    @Test
    void testGitHubWebhookVerificationInvalidSignature() {
        String payload = "{\"action\":\"push\"}";
        Map<String, String> headers = Map.of(
                "X-Hub-Signature-256", "sha256=invalidhexdigest1234567890",
                "X-GitHub-Delivery", "gh-deliv-002"
        );

        when(eventRepository.findByProviderAndEventId("GITHUB", "gh-deliv-002")).thenReturn(Optional.empty());

        InboundWebhookIngestResult result = webhookService.ingestWebhook("GITHUB", null, payload, headers, "192.0.2.1");

        assertFalse(result.isAccepted());
        assertEquals(InboundWebhookStatus.REJECTED, result.getStatus());

        verify(eventRepository).save(argThat(event ->
                "GITHUB".equals(event.getProvider())
                        && !event.isSignatureVerified()
                        && InboundWebhookStatus.REJECTED == event.getStatus()
        ));
        verify(auditLogService).logAction(any(), any(), any(), eq("GITHUB"), eq("INBOUND_WEBHOOK_SIGNATURE_FAILED"), any(), any(), any(), any(), any(), any());
    }

    @Test
    void testSlackWebhookVerificationValidWithTimestamp() throws Exception {
        String payload = "{\"type\":\"app_mention\",\"user\":\"U1234\"}";
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String base = "v0:" + timestamp + ":" + payload;
        String sig = "v0=" + computeHmacHex(TEST_SECRET, base);

        Map<String, String> headers = Map.of(
                "X-Slack-Signature", sig,
                "X-Slack-Request-Timestamp", timestamp,
                "X-Slack-Event-Id", "slack-ev-101"
        );

        when(eventRepository.findByProviderAndEventId("SLACK", "slack-ev-101")).thenReturn(Optional.empty());

        InboundWebhookIngestResult result = webhookService.ingestWebhook("SLACK", null, payload, headers, "192.0.2.2");

        assertTrue(result.isAccepted());
        assertEquals(InboundWebhookStatus.PROCESSED, result.getStatus());
        assertEquals("slack-ev-101", result.getEventId());
    }

    @Test
    void testSlackWebhookVerificationRejectsExpiredTimestamp() throws Exception {
        String payload = "{\"type\":\"app_mention\"}";
        // Timestamp 10 minutes (600s) in the past -> exceeds 300s window
        String expiredTimestamp = String.valueOf(Instant.now().getEpochSecond() - 600);
        String base = "v0:" + expiredTimestamp + ":" + payload;
        String sig = "v0=" + computeHmacHex(TEST_SECRET, base);

        Map<String, String> headers = Map.of(
                "X-Slack-Signature", sig,
                "X-Slack-Request-Timestamp", expiredTimestamp,
                "X-Slack-Event-Id", "slack-ev-expired"
        );

        InboundWebhookIngestResult result = webhookService.ingestWebhook("SLACK", null, payload, headers, "192.0.2.2");

        assertFalse(result.isAccepted());
        assertEquals(InboundWebhookStatus.REJECTED, result.getStatus());
    }

    @Test
    void testInboundWebhookIdempotentDeduplication() throws Exception {
        String payload = "{\"event\":\"candidate.updated\"}";
        String sig = computeHmacHex(TEST_SECRET, payload);

        Map<String, String> headers = Map.of(
                "X-Webhook-Signature", sig,
                "X-Event-Id", "generic-dup-99"
        );

        InboundWebhookEvent previous = InboundWebhookEvent.builder()
                .id(99L)
                .eventId("generic-dup-99")
                .provider("GENERIC")
                .status(InboundWebhookStatus.PROCESSED)
                .signatureVerified(true)
                .receivedAt(LocalDateTime.now().minusMinutes(5))
                .build();

        when(eventRepository.findByProviderAndEventId("GENERIC", "generic-dup-99")).thenReturn(Optional.of(previous));

        InboundWebhookIngestResult result = webhookService.ingestWebhook("GENERIC", null, payload, headers, "192.0.2.3");

        assertTrue(result.isAccepted());
        assertTrue(result.isDuplicate());
        assertEquals(InboundWebhookStatus.DUPLICATE, result.getStatus());
        assertEquals("Event already received and processed", result.getMessage());

        verify(auditLogService).logAction(any(), any(), any(), eq("GENERIC"), eq("INBOUND_WEBHOOK_DUPLICATE"), any(), any(), any(), any(), any(), any());
    }

    @Test
    void testWebhookDestinationValidatorSsrfProtection() {
        // Localhost and loopback must be rejected
        assertThrows(BusinessException.class, () -> destinationValidator.validate("http://localhost/webhook"));
        assertThrows(BusinessException.class, () -> destinationValidator.validate("http://127.0.0.1:8080/webhook"));
        assertThrows(BusinessException.class, () -> destinationValidator.validate("http://[::1]/webhook"));

        // Cloud metadata destination must be rejected
        assertThrows(BusinessException.class, () -> destinationValidator.validate("http://169.254.169.254/latest/meta-data"));

        // Non-http schemes must be rejected
        assertThrows(BusinessException.class, () -> destinationValidator.validate("ftp://api.example.com/webhook"));
        assertThrows(BusinessException.class, () -> destinationValidator.validate("file:///etc/passwd"));

        // HTTPS requirement enforcement
        assertThrows(BusinessException.class, () -> destinationValidator.validate("http://public-webhook.example.com/notify"));
    }

    @Test
    void testTenantIsolationInboundEventsListing() {
        UserPrincipal tenantAdmin = UserPrincipal.builder()
                .id(45L)
                .email("admin@tenant101.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        TenantContextHolder.setContext(TenantContextDescriptor.builder()
                .tenantId(101L)
                .userEmail("admin@tenant101.com")
                .build());

        InboundWebhookEvent event101 = InboundWebhookEvent.builder()
                .id(1L)
                .eventId("ev-101")
                .provider("GITHUB")
                .tenantId("101")
                .status(InboundWebhookStatus.PROCESSED)
                .build();

        when(eventRepository.findByTenantIdOrderByReceivedAtDesc(eq("101"), any()))
                .thenReturn(new PageImpl<>(List.of(event101)));

        Page<InboundWebhookEventDto> page = webhookService.listEvents(tenantAdmin, null, null, 0, 20);

        assertEquals(1, page.getTotalElements());
        assertEquals("ev-101", page.getContent().getFirst().getEventId());
        assertEquals("101", page.getContent().getFirst().getTenantId());

        verify(eventRepository).findByTenantIdOrderByReceivedAtDesc(eq("101"), any());
        verify(eventRepository, never()).findAllByOrderByReceivedAtDesc(any());
    }

    @Test
    void testControlledReplayOfProcessedEvent() {
        UserPrincipal superAdmin = UserPrincipal.builder()
                .id(1L)
                .email("super@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .build();

        InboundWebhookEvent event = InboundWebhookEvent.builder()
                .id(77L)
                .eventId("ev-replay-77")
                .provider("GREENHOUSE")
                .status(InboundWebhookStatus.PROCESSED)
                .signatureVerified(true)
                .receivedAt(LocalDateTime.now().minusHours(1))
                .build();

        when(eventRepository.findById(77L)).thenReturn(Optional.of(event));

        InboundWebhookIngestResult result = webhookService.replayEvent(superAdmin, 77L);

        assertTrue(result.isAccepted());
        assertEquals("ev-replay-77", result.getEventId());
        verify(eventRepository).save(event);
        verify(auditLogService).logAction(any(), any(), any(), eq("GREENHOUSE"), eq("INBOUND_WEBHOOK_REPLAYED"), any(), any(), any(), any(), any(), any());
    }

    private String computeHmacHex(String secret, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }
}
