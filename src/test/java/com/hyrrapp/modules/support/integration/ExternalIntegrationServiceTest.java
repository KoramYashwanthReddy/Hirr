package com.hyrrapp.modules.support.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.integration.contract.EventContractRegistry;
import com.hyrrapp.modules.support.integration.dto.*;
import com.hyrrapp.modules.support.integration.entity.*;
import com.hyrrapp.modules.support.integration.repository.*;
import com.hyrrapp.modules.support.integration.security.SecretEncryptionUtil;
import com.hyrrapp.modules.support.integration.security.WebhookEndpointValidator;
import com.hyrrapp.modules.support.integration.security.WebhookHmacSigner;
import com.hyrrapp.modules.support.integration.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExternalIntegrationServiceTest {

    @Mock
    private ExternalIntegrationRepository integrationRepository;

    @Mock
    private WebhookSubscriptionRepository subscriptionRepository;

    @Mock
    private WebhookDeliveryRepository deliveryRepository;

    @Mock
    private InboundWebhookRecordRepository inboundRepository;

    @Mock
    private IntegrationAuditEventRepository auditRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private ObjectMapper objectMapper;
    private ExternalIntegrationServiceImpl integrationService;
    private WebhookSubscriptionServiceImpl subscriptionService;
    private WebhookDeliveryServiceImpl deliveryService;
    private InboundWebhookServiceImpl inboundWebhookService;
    private IntegrationDashboardServiceImpl dashboardService;
    private SupportSecurityEvaluator securityEvaluator;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();
        integrationService = new ExternalIntegrationServiceImpl(integrationRepository, subscriptionRepository, auditRepository, objectMapper);
        subscriptionService = new WebhookSubscriptionServiceImpl(subscriptionRepository, integrationRepository, auditRepository, objectMapper);
        deliveryService = new WebhookDeliveryServiceImpl(deliveryRepository, subscriptionRepository, integrationRepository, auditRepository, objectMapper);
        inboundWebhookService = new InboundWebhookServiceImpl(inboundRepository, integrationRepository, auditRepository, objectMapper);
        dashboardService = new IntegrationDashboardServiceImpl(integrationRepository, subscriptionRepository, deliveryRepository);
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);
    }

    @Test
    @DisplayName("Test 1: Create integration with masked secret generation and hashing")
    void testCreateIntegration_Success() {
        CreateIntegrationRequest request = CreateIntegrationRequest.builder()
                .integrationKey("int-test-siem")
                .name("SIEM Webhook Integration")
                .description("Publishes security and ticket events")
                .integrationType("OUTBOUND_WEBHOOK")
                .tenantId(101L)
                .build();

        when(integrationRepository.findByIntegrationKey("int-test-siem")).thenReturn(Optional.empty());
        when(integrationRepository.save(any(ExternalIntegrationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ExternalIntegrationDto result = integrationService.createIntegration(request, "admin@hyrrapp.com");

        assertNotNull(result);
        assertNotNull(result.getIntegrationId());
        assertEquals("int-test-siem", result.getIntegrationKey());
        assertEquals("ACTIVE", result.getStatus());
        assertTrue(result.getSigningSecretMasked().startsWith("whsec_"));
        assertTrue(result.getSigningSecretMasked().contains("*"));
        verify(integrationRepository, times(1)).save(any(ExternalIntegrationEntity.class));
        verify(auditRepository, times(1)).save(any(IntegrationAuditEventEntity.class));
    }

    @Test
    @DisplayName("Test 2: Create integration throws exception if integration key exists")
    void testCreateIntegration_DuplicateKey_Throws() {
        CreateIntegrationRequest request = CreateIntegrationRequest.builder()
                .integrationKey("existing-key")
                .name("Duplicate Test")
                .build();

        when(integrationRepository.findByIntegrationKey("existing-key"))
                .thenReturn(Optional.of(ExternalIntegrationEntity.builder().integrationId("INT-1").build()));

        assertThrows(IllegalArgumentException.class, () -> integrationService.createIntegration(request, "admin"));
    }

    @Test
    @DisplayName("Test 3: Rotate secret returns new plaintext secret and updates entity")
    void testRotateSecret_Success() {
        ExternalIntegrationEntity existing = ExternalIntegrationEntity.builder()
                .integrationId("INT-ROT-01")
                .status("ACTIVE")
                .secretHash("old-hash")
                .signingSecretMasked("whsec_old*****")
                .build();

        when(integrationRepository.findById("INT-ROT-01")).thenReturn(Optional.of(existing));
        when(integrationRepository.save(any(ExternalIntegrationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RotateSecretResponse response = integrationService.rotateSecret("INT-ROT-01", "admin");

        assertNotNull(response);
        assertEquals("INT-ROT-01", response.getIntegrationId());
        assertTrue(response.getPlaintextSecret().startsWith("whsec_"));
        assertTrue(response.getMaskedSecret().contains("*"));
        assertNotEquals("old-hash", existing.getSecretHash());
    }

    @Test
    @DisplayName("Test 4: Revoke integration sets status to REVOKED")
    void testRevokeIntegration_Success() {
        ExternalIntegrationEntity existing = ExternalIntegrationEntity.builder()
                .integrationId("INT-REV-01")
                .status("ACTIVE")
                .build();

        when(integrationRepository.findById("INT-REV-01")).thenReturn(Optional.of(existing));
        when(integrationRepository.save(any(ExternalIntegrationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ExternalIntegrationDto revoked = integrationService.revokeIntegration("INT-REV-01", "Decommissioned", "admin");

        assertNotNull(revoked);
        assertEquals("REVOKED", revoked.getStatus());
    }

    @Test
    @DisplayName("Test 5: Create subscription validates HTTPS endpoint and domain event types")
    void testCreateSubscription_Success() {
        ExternalIntegrationEntity integration = ExternalIntegrationEntity.builder()
                .integrationId("INT-SUB-01")
                .status("ACTIVE")
                .build();

        when(integrationRepository.findById("INT-SUB-01")).thenReturn(Optional.of(integration));
        when(subscriptionRepository.save(any(WebhookSubscriptionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateSubscriptionRequest request = CreateSubscriptionRequest.builder()
                .destinationUrl("https://api.partner.com/webhook/endpoint")
                .selectedEventTypes(List.of("TICKET_CREATED", "TICKET_RESOLVED"))
                .contractVersion("1.0")
                .build();

        WebhookSubscriptionDto sub = subscriptionService.createSubscription("INT-SUB-01", request, "admin");

        assertNotNull(sub);
        assertNotNull(sub.getSubscriptionId());
        assertEquals("ACTIVE", sub.getStatus());
        assertEquals(2, sub.getSelectedEventTypes().size());
        assertTrue(sub.getSelectedEventTypes().contains("TICKET_CREATED"));
    }

    @Test
    @DisplayName("Test 6: SSRF protection blocks loopback, private IPv4, and AWS cloud metadata")
    void testCreateSubscription_SSRFProtection_Blocks() {
        // Loopback
        assertThrows(IllegalArgumentException.class, () ->
                WebhookEndpointValidator.validateEndpoint("http://127.0.0.1:8080/webhook"));

        // Private 10.x IP
        assertThrows(IllegalArgumentException.class, () ->
                WebhookEndpointValidator.validateEndpoint("https://10.0.0.5/api/events"));

        // Private 192.168.x IP
        assertThrows(IllegalArgumentException.class, () ->
                WebhookEndpointValidator.validateEndpoint("https://192.168.1.1/events"));

        // AWS Metadata IP 169.254.169.254
        assertThrows(IllegalArgumentException.class, () ->
                WebhookEndpointValidator.validateEndpoint("http://169.254.169.254/latest/meta-data"));

        // User info credentials in URI
        assertThrows(IllegalArgumentException.class, () ->
                WebhookEndpointValidator.validateEndpoint("https://admin:pass@api.partner.com/webhook"));
    }

    @Test
    @DisplayName("Test 7: Create subscription rejects invalid or unapproved domain event types")
    void testCreateSubscription_InvalidEventType_Throws() {
        ExternalIntegrationEntity integration = ExternalIntegrationEntity.builder()
                .integrationId("INT-SUB-02")
                .status("ACTIVE")
                .build();

        when(integrationRepository.findById("INT-SUB-02")).thenReturn(Optional.of(integration));

        CreateSubscriptionRequest request = CreateSubscriptionRequest.builder()
                .destinationUrl("https://api.partner.com/webhook")
                .selectedEventTypes(List.of("UNKNOWN_SYSTEM_EVENT_TYPE"))
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                subscriptionService.createSubscription("INT-SUB-02", request, "admin"));
    }

    @Test
    @DisplayName("Test 8: Publish domain event fans out to matching active subscriptions")
    void testPublishDomainEvent_Success() {
        WebhookSubscriptionEntity sub1 = WebhookSubscriptionEntity.builder()
                .subscriptionId("SUB-01")
                .integrationId("INT-01")
                .destinationUrl("https://example.org/hook1")
                .selectedEventTypes("[\"TICKET_CREATED\",\"TICKET_ASSIGNED\"]")
                .status("ACTIVE")
                .build();

        WebhookSubscriptionEntity sub2 = WebhookSubscriptionEntity.builder()
                .subscriptionId("SUB-02")
                .integrationId("INT-02")
                .destinationUrl("https://example.org/hook2")
                .selectedEventTypes("[\"TICKET_RESOLVED\"]")
                .status("ACTIVE")
                .build();

        ExternalIntegrationEntity int1 = ExternalIntegrationEntity.builder()
                .integrationId("INT-01")
                .status("ACTIVE")
                .tenantId(1L)
                .build();

        when(subscriptionRepository.findByStatus("ACTIVE")).thenReturn(List.of(sub1, sub2));
        when(integrationRepository.findById("INT-01")).thenReturn(Optional.of(int1));
        when(deliveryRepository.save(any(WebhookDeliveryEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        List<WebhookDeliveryDto> deliveries = deliveryService.publishDomainEvent(
                "TICKET_CREATED", 1L, Map.of("ticketId", "T-100"), "corr-123");

        assertEquals(1, deliveries.size());
        assertEquals("TICKET_CREATED", deliveries.get(0).getEventType());
        assertEquals("QUEUED", deliveries.get(0).getStatus());
    }

    @Test
    @DisplayName("Test 9: Execute delivery simulates success for test endpoint")
    void testExecuteDelivery_SimulatedSuccess() {
        ExternalIntegrationEntity integration = ExternalIntegrationEntity.builder()
                .integrationId("INT-01")
                .status("ACTIVE")
                .tenantId(1L)
                .secretHash("sec-hash")
                .build();

        WebhookDeliveryEntity delivery = WebhookDeliveryEntity.builder()
                .deliveryId("DLV-TEST-01")
                .subscriptionId("SUB-01")
                .integrationId("INT-01")
                .eventId("EVT-1")
                .eventType("TICKET_RESOLVED")
                .contractVersion("1.0")
                .destinationUrl("https://example.org/mock-success/webhook")
                .status("QUEUED")
                .attemptCount(0)
                .maxAttempts(3)
                .build();

        when(deliveryRepository.findById("DLV-TEST-01")).thenReturn(Optional.of(delivery));
        when(integrationRepository.findById("INT-01")).thenReturn(Optional.of(integration));
        when(deliveryRepository.save(any(WebhookDeliveryEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WebhookDeliveryDto executed = deliveryService.executeDelivery("DLV-TEST-01");

        assertNotNull(executed);
        assertEquals("SUCCEEDED", executed.getStatus(), "Error summary: " + executed.getSafeErrorSummary() + " | category: " + executed.getErrorCategory());
        assertEquals(200, executed.getHttpStatusCode());
        assertNotNull(executed.getResponseDurationMs());
    }

    @Test
    @DisplayName("Test 10: HMAC-SHA256 signature calculation and verification")
    void testHmacSigner_ComputeAndVerify() {
        String secret = "whsec_super_secret_test_key_12345";
        long timestamp = Instant.now().getEpochSecond();
        String payload = "{\"eventId\":\"EVT-101\",\"eventType\":\"TICKET_CREATED\"}";

        String signature = WebhookHmacSigner.computeSignature(secret, timestamp, payload);
        assertNotNull(signature);
        assertTrue(signature.startsWith("v1="));

        // Verify valid signature
        boolean isValid = WebhookHmacSigner.verifySignature(secret, timestamp, payload, signature);
        assertTrue(isValid);

        // Verify altered payload fails
        String tamperedPayload = "{\"eventId\":\"EVT-101\",\"eventType\":\"TICKET_DELETED\"}";
        boolean isTamperedValid = WebhookHmacSigner.verifySignature(secret, timestamp, tamperedPayload, signature);
        assertFalse(isTamperedValid);

        // Verify replay outside 300s fails
        long expiredTimestamp = timestamp - 400; // 400 seconds ago
        boolean isExpiredValid = WebhookHmacSigner.verifySignature(secret, expiredTimestamp, payload, signature);
        assertFalse(isExpiredValid);
    }

    @Test
    @DisplayName("Test 11: Inbound webhook verification and idempotent deduplication")
    void testInboundWebhook_VerifiedAndDeduplicated() {
        ExternalIntegrationEntity integration = ExternalIntegrationEntity.builder()
                .integrationId("INT-INB-01")
                .status("ACTIVE")
                .secretHash("secret-inbound-hash")
                .build();

        long timestamp = Instant.now().getEpochSecond();
        String payloadJson = "{\"eventId\":\"INB-001\",\"eventType\":\"EXT_ALERT\"}";
        String signature = WebhookHmacSigner.computeSignature("secret-inbound-hash", timestamp, payloadJson);

        when(integrationRepository.findById("INT-INB-01")).thenReturn(Optional.of(integration));
        when(inboundRepository.findByIntegrationIdAndIdempotencyKey("INT-INB-01", "idemp-key-100"))
                .thenReturn(Optional.empty());
        when(inboundRepository.save(any(InboundWebhookRecordEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // First attempt: Accepted
        InboundWebhookResponse response1 = inboundWebhookService.processInboundWebhook(
                "INT-INB-01", signature, timestamp, "idemp-key-100", payloadJson, "198.51.100.1");

        assertNotNull(response1);
        assertEquals("ACCEPTED", response1.getStatus());

        // Second attempt with duplicate idempotency key
        InboundWebhookRecordEntity existing = InboundWebhookRecordEntity.builder()
                .recordId("INB-EXISTING-01")
                .integrationId("INT-INB-01")
                .idempotencyKey("idemp-key-100")
                .status("PROCESSED")
                .createdAt(Instant.now())
                .build();

        when(inboundRepository.findByIntegrationIdAndIdempotencyKey("INT-INB-01", "idemp-key-100"))
                .thenReturn(Optional.of(existing));

        InboundWebhookResponse response2 = inboundWebhookService.processInboundWebhook(
                "INT-INB-01", signature, timestamp, "idemp-key-100", payloadJson, "198.51.100.1");

        assertEquals("DUPLICATE", response2.getStatus());
        assertEquals("INB-EXISTING-01", response2.getRecordId());
    }

    @Test
    @DisplayName("Test 12: Auditor Zero-Mutation Guard enforces strict read-only for auditors")
    void testAuditorZeroMutationGuard() {
        UserPrincipal auditor = UserPrincipal.builder()
                .id(99L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        UserPrincipal admin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_ADMIN")))
                .build();

        // Auditor read permissions
        assertTrue(securityEvaluator.canViewIntegrations(auditor));

        // Auditor mutation permissions (strictly blocked)
        assertFalse(securityEvaluator.canManageIntegrations(auditor));
        assertFalse(securityEvaluator.canRotateIntegrationSecrets(auditor));
        assertFalse(securityEvaluator.canRevokeIntegration(auditor));
        assertFalse(securityEvaluator.canManageSubscriptions(auditor));
        assertFalse(securityEvaluator.canReplayWebhookDeliveries(auditor));

        // Admin has full permissions
        assertTrue(securityEvaluator.canViewIntegrations(admin));
        assertTrue(securityEvaluator.canManageIntegrations(admin));
        assertTrue(securityEvaluator.canRotateIntegrationSecrets(admin));
        assertTrue(securityEvaluator.canRevokeIntegration(admin));
        assertTrue(securityEvaluator.canManageSubscriptions(admin));
        assertTrue(securityEvaluator.canReplayWebhookDeliveries(admin));
    }
}

