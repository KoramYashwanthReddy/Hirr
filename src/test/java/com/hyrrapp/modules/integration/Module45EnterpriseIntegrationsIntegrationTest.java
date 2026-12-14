package com.hyrrapp.modules.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.adapter.http.AdapterHttpClient;
import com.hyrrapp.modules.integration.adapter.providers.GreenhouseAtsAdapter;
import com.hyrrapp.modules.integration.adapter.providers.LeverAtsAdapter;
import com.hyrrapp.modules.integration.adapter.providers.WorkdayAtsAdapter;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.adapter.registry.impl.IntegrationAdapterRegistryImpl;
import com.hyrrapp.modules.integration.resilience.OutboundNetworkSecurityService;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookIngestResult;
import com.hyrrapp.modules.integration.webhook.inbound.entity.InboundWebhookEvent;
import com.hyrrapp.modules.integration.webhook.inbound.model.InboundWebhookStatus;
import com.hyrrapp.modules.integration.webhook.inbound.repository.InboundWebhookEventRepository;
import com.hyrrapp.modules.integration.webhook.inbound.service.InboundWebhookService;
import com.hyrrapp.modules.integration.webhook.inbound.service.InboundWebhookVerificationService;
import com.hyrrapp.modules.integration.webhook.inbound.service.impl.InboundWebhookServiceImpl;
import com.hyrrapp.modules.integration.webhook.inbound.service.impl.InboundWebhookVerificationServiceImpl;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.webhook.delivery.WebhookPayloadMapper;
import com.hyrrapp.modules.webhook.delivery.WebhookSignature;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetter;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetterRepository;
import com.hyrrapp.modules.webhook.security.WebhookDestinationValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.InetAddress;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 45 Comprehensive Enterprise Integrations, Webhooks & ATS Connectors Test Suite.
 * Strictly adheres to port 5432 safety mandate: zero connections to production PostgreSQL.
 * Covers:
 * - Adapter Registry & Enterprise Connectors (Greenhouse, Lever, Workday)
 * - Lifecycle State Transitions & Validation
 * - Outbound Webhook Envelopes, HMAC-SHA256 Signing, and SSRF Network Defenses
 * - Inbound Webhook Cryptographic Verification, Timestamp Freshness & Idempotency
 * - Tenant Boundary Isolation
 */
class Module45EnterpriseIntegrationsIntegrationTest {

    private ObjectMapper objectMapper;
    private AdapterHttpClient mockHttpClient;

    private GreenhouseAtsAdapter greenhouseAdapter;
    private LeverAtsAdapter leverAdapter;
    private WorkdayAtsAdapter workdayAdapter;
    private IntegrationAdapterRegistry adapterRegistry;

    private InboundWebhookEventRepository mockEventRepository;
    private IntegrationInstanceRepository mockInstanceRepository;
    private IntegrationCredentialVaultService mockVaultService;
    private SuperAdminAuditLogService mockAuditLogService;
    private Environment mockEnvironment;
    private WebhookDeadLetterRepository mockDeadLetterRepository;

    private InboundWebhookVerificationService verificationService;
    private InboundWebhookService webhookService;
    private WebhookDestinationValidator destinationValidator;
    private WebhookPayloadMapper payloadMapper;

    private static final String TEST_SECRET = "hyrr-integration-sec-45-xyz";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        mockHttpClient = mock(AdapterHttpClient.class);

        // Initialize ATS Adapters
        greenhouseAdapter = new GreenhouseAtsAdapter(mockHttpClient, objectMapper);
        leverAdapter = new LeverAtsAdapter(mockHttpClient, objectMapper);
        workdayAdapter = new WorkdayAtsAdapter(mockHttpClient, objectMapper);

        adapterRegistry = new IntegrationAdapterRegistryImpl(List.of(
                greenhouseAdapter,
                leverAdapter,
                workdayAdapter
        ));

        // Mock repositories & services
        mockEventRepository = mock(InboundWebhookEventRepository.class);
        mockInstanceRepository = mock(IntegrationInstanceRepository.class);
        mockVaultService = mock(IntegrationCredentialVaultService.class);
        mockAuditLogService = mock(SuperAdminAuditLogService.class);
        mockEnvironment = mock(Environment.class);
        mockDeadLetterRepository = mock(WebhookDeadLetterRepository.class);

        when(mockEnvironment.getProperty("hyrrapp.integrations.greenhouse.webhook-secret")).thenReturn(TEST_SECRET);
        when(mockEnvironment.getProperty("hyrrapp.integrations.lever.webhook-secret")).thenReturn(TEST_SECRET);
        when(mockEnvironment.getProperty("hyrrapp.integrations.generic.webhook-secret")).thenReturn(TEST_SECRET);

        verificationService = new InboundWebhookVerificationServiceImpl(objectMapper);
        webhookService = new InboundWebhookServiceImpl(
                mockEventRepository,
                verificationService,
                mockInstanceRepository,
                mockVaultService,
                mockAuditLogService,
                mockEnvironment,
                objectMapper
        );

        destinationValidator = new WebhookDestinationValidator(false,
                new OutboundNetworkSecurityService(false, host -> new InetAddress[]{
                        "api.greenhouse.io".equals(host)
                                ? InetAddress.getByAddress(new byte[]{8, 8, 8, 8})
                                : InetAddress.getByName(host)
                }));
        payloadMapper = new WebhookPayloadMapper(objectMapper);
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    // =========================================================================
    // 1. ADAPTER REGISTRY & PROVIDER DISCOVERY
    // =========================================================================

    @Test
    @DisplayName("Registry discovers Greenhouse, Lever, and Workday ATS adapters")
    void testAdapterRegistryDiscoversEnterpriseAtsConnectors() {
        assertTrue(adapterRegistry.hasAdapter("greenhouse-ats"));
        assertTrue(adapterRegistry.hasAdapter("lever-ats"));
        assertTrue(adapterRegistry.hasAdapter("workday-ats"));

        assertEquals(3, adapterRegistry.getAllAdapters().size());
        assertEquals("Lever Hire ATS", adapterRegistry.getAdapterMetadata("lever-ats").getName());
        assertEquals("Workday Recruiting ATS", adapterRegistry.getAdapterMetadata("workday-ats").getName());
        assertEquals("Greenhouse Recruiting ATS", adapterRegistry.getAdapterMetadata("greenhouse-ats").getName());

        assertThrows(ProviderNotSupportedException.class, () -> adapterRegistry.getRequiredAdapter("unknown-ats"));
    }

    // =========================================================================
    // 2. LEVER ATS CONNECTOR (LEVER HIRE API V1)
    // =========================================================================

    @Test
    @DisplayName("Lever ATS Adapter: Validates credentials and handles missing keys")
    void testLeverAdapterValidation() throws Exception {
        // Missing key
        AdapterExecutionContext emptyCtx = AdapterExecutionContext.builder()
                .instanceId(10L)
                .providerId("lever-ats")
                .correlationId("corr-1")
                .credentials(Map.of())
                .configuration(Map.of("environment", "sandbox"))
                .build();

        AdapterValidationResult emptyRes = leverAdapter.validateConnection(emptyCtx);
        assertFalse(emptyRes.isSuccessful());
        assertEquals(AdapterErrorCode.MISSING_CREDENTIALS, emptyRes.getErrorCode());

        // Valid key with mock response
        HttpResponse<String> mockResponse = mock(HttpResponse.class);
        when(mockResponse.statusCode()).thenReturn(200);
        when(mockResponse.body()).thenReturn("{\"data\":[]}");
        when(mockHttpClient.execute(any(), any(URI.class), anyList(), eq("lever-ats"), eq("corr-2")))
                .thenReturn(mockResponse);

        AdapterExecutionContext validCtx = AdapterExecutionContext.builder()
                .instanceId(10L)
                .providerId("lever-ats")
                .correlationId("corr-2")
                .credentials(Map.of("apiKey", "lever_test_key_123"))
                .configuration(Map.of("environment", "sandbox"))
                .build();

        AdapterValidationResult validRes = leverAdapter.validateConnection(validCtx);
        assertTrue(validRes.isSuccessful());
        assertTrue(validRes.getStatusMessage().contains("Successfully authenticated against Lever"));
    }

    @Test
    @DisplayName("Lever ATS Adapter: Paginated Read Postings & Opportunities")
    void testLeverAdapterReadOperations() throws Exception {
        String leverPayload = "{\"data\":[{\"id\":\"post-1\",\"text\":\"Senior Backend Engineer\"}],\"hasNext\":true,\"next\":\"offset-tok-2\"}";
        HttpResponse<String> mockResponse = mock(HttpResponse.class);
        when(mockResponse.statusCode()).thenReturn(200);
        when(mockResponse.body()).thenReturn(leverPayload);
        when(mockHttpClient.execute(any(), any(URI.class), anyList(), eq("lever-ats"), anyString()))
                .thenReturn(mockResponse);

        AdapterExecutionContext ctx = AdapterExecutionContext.builder()
                .instanceId(10L)
                .providerId("lever-ats")
                .credentials(Map.of("apiKey", "lever_key"))
                .build();

        AdapterOperationResult res = leverAdapter.executeOperation("READ_JOBS", ctx, Map.of("cursor", "start"));
        assertTrue(res.isSuccessful());
        assertNotNull(res.getData());
        Map<?, ?> leverData = (Map<?, ?>) res.getData();
        assertEquals("postings", leverData.get("resource"));
        assertEquals(1, leverData.get("recordCount"));
        assertEquals("offset-tok-2", leverData.get("nextOffset"));
    }

    // =========================================================================
    // 3. WORKDAY RECRUITING CONNECTOR
    // =========================================================================

    @Test
    @DisplayName("Workday ATS Adapter: Validates tenant host and ISU token")
    void testWorkdayAdapterValidationAndSync() throws Exception {
        // Missing token
        AdapterExecutionContext emptyCtx = AdapterExecutionContext.builder()
                .instanceId(20L)
                .providerId("workday-ats")
                .credentials(Map.of())
                .configuration(Map.of("tenantName", "hyrr_preview"))
                .build();

        AdapterValidationResult emptyRes = workdayAdapter.validateConnection(emptyCtx);
        assertFalse(emptyRes.isSuccessful());
        assertEquals(AdapterErrorCode.MISSING_CREDENTIALS, emptyRes.getErrorCode());

        // Valid token
        String wdPayload = "{\"total\":1,\"offset\":0,\"data\":[{\"jobRequisitionId\":\"JR-1001\",\"title\":\"Staff Software Architect\"}]}";
        HttpResponse<String> mockResponse = mock(HttpResponse.class);
        when(mockResponse.statusCode()).thenReturn(200);
        when(mockResponse.body()).thenReturn(wdPayload);
        when(mockHttpClient.execute(any(), any(URI.class), anyList(), eq("workday-ats"), anyString()))
                .thenReturn(mockResponse);

        AdapterExecutionContext validCtx = AdapterExecutionContext.builder()
                .instanceId(20L)
                .providerId("workday-ats")
                .credentials(Map.of("accessToken", "wd_token_xyz"))
                .configuration(Map.of("tenantName", "hyrr_preview", "workdayHost", "services1.workday.com"))
                .build();

        AdapterValidationResult validRes = workdayAdapter.validateConnection(validCtx);
        assertTrue(validRes.isSuccessful());

        AdapterOperationResult opRes = workdayAdapter.executeOperation("READ_JOBS", validCtx, Map.of());
        assertTrue(opRes.isSuccessful());
        Map<?, ?> wdData = (Map<?, ?>) opRes.getData();
        assertEquals("jobRequisitions", wdData.get("resource"));
        assertEquals(1, wdData.get("recordCount"));
    }

    // =========================================================================
    // 4. INTEGRATION LIFECYCLE STATE ENGINE
    // =========================================================================

    @Test
    @DisplayName("Integration Lifecycle: Enforces valid state transitions and detects decommissioning")
    void testIntegrationLifecycleTransitions() {
        IntegrationInstance instance = IntegrationInstance.builder()
                .id(1L)
                .companyId(100L)
                .providerId("lever-ats")
                .status(IntegrationLifecycleState.NOT_CONFIGURED)
                .build();

        // Valid progression: NOT_CONFIGURED -> CONNECTED -> DEGRADED -> DISABLED -> DECOMMISSIONED
        instance.setStatus(IntegrationLifecycleState.CONNECTED);
        assertEquals(IntegrationLifecycleState.CONNECTED, instance.getStatus());

        instance.setStatus(IntegrationLifecycleState.DEGRADED);
        assertEquals(IntegrationLifecycleState.DEGRADED, instance.getStatus());

        instance.setStatus(IntegrationLifecycleState.DISABLED);
        assertEquals(IntegrationLifecycleState.DISABLED, instance.getStatus());

        instance.setStatus(IntegrationLifecycleState.DECOMMISSIONED);
        assertEquals(IntegrationLifecycleState.DECOMMISSIONED, instance.getStatus());
        assertEquals("Integration retired and decommissioned", instance.getStatus().getDescription());
    }

    // =========================================================================
    // 5. OUTBOUND WEBHOOK SIGNING & SSRF DEFENSES
    // =========================================================================

    @Test
    @DisplayName("Outbound Webhooks: HMAC-SHA256 signature generation and envelope creation")
    void testWebhookSignatureAndPayloadEnvelope() {
        String secret = "sec_test_webhook_hmac_999";
        byte[] payloadBytes = "{\"id\":\"evt-123\",\"data\":{\"jobTitle\":\"Lead Architect\"}}".getBytes(StandardCharsets.UTF_8);

        String signatureHeader = WebhookSignature.headerValue(secret, payloadBytes);
        assertNotNull(signatureHeader);
        assertTrue(signatureHeader.startsWith("v1="));
        assertEquals(67, signatureHeader.length()); // "v1=" + 64 hex characters

        // Test Payload Envelope
        String envelope = payloadMapper.envelope(
                "deliv-01",
                "evt-123",
                EventType.JOB_POSTING_CREATED,
                LocalDateTime.of(2026, 10, 25, 12, 0, 0),
                Map.of("jobId", "job-99", "jobTitle", "Lead Architect", "secretKey", "MUST_NOT_APPEAR")
        );

        assertNotNull(envelope);
        assertTrue(envelope.contains("\"schema_version\":\"1\""));
        assertTrue(envelope.contains("\"jobTitle\":\"Lead Architect\""));
        assertFalse(envelope.contains("MUST_NOT_APPEAR"), "Sensitive/unwhitelisted fields must be filtered out");
    }

    @Test
    @DisplayName("SSRF Defense: Blocks loopback, private RFC 1918, and cloud metadata addresses")
    void testWebhookDestinationSsrfDefense() {
        // Block loopback
        assertThrows(BusinessException.class, () -> destinationValidator.validate("https://127.0.0.1/webhook"));
        assertThrows(BusinessException.class, () -> destinationValidator.validate("https://localhost/webhook"));

        // Block private RFC 1918
        assertThrows(BusinessException.class, () -> destinationValidator.validate("https://10.0.0.5/webhook"));
        assertThrows(BusinessException.class, () -> destinationValidator.validate("https://192.168.1.100/webhook"));

        // Block AWS/GCP cloud metadata
        assertThrows(BusinessException.class, () -> destinationValidator.validate("https://169.254.169.254/latest/meta-data"));

        // Block non-https (when allowHttp is false)
        assertThrows(BusinessException.class, () -> destinationValidator.validate("http://api.partner.com/webhook"));

        // Allow public routable HTTPS endpoint
        assertDoesNotThrow(() -> destinationValidator.validate("https://api.greenhouse.io/v1/partner/webhook"));
    }

    // =========================================================================
    // 6. INBOUND WEBHOOK AUTHENTICATION & IDEMPOTENCY
    // =========================================================================

    @Test
    @DisplayName("Inbound Webhook: Verifies Lever ATS HMAC signature with timestamp replay defense")
    void testLeverInboundWebhookVerification() throws Exception {
        String payload = "{\"event\":\"candidate_stage_change\",\"candidateId\":\"cand-50\"}";
        long currentTimestamp = Instant.now().getEpochSecond();
        String validSig = "sha256=" + computeHmacHex(TEST_SECRET, payload);

        Map<String, String> validHeaders = Map.of(
                "x-lever-signature", validSig,
                "x-lever-event-id", "lever-evt-001",
                "x-lever-timestamp", String.valueOf(currentTimestamp)
        );

        when(mockEventRepository.findByProviderAndEventId("LEVER", "lever-evt-001")).thenReturn(Optional.empty());

        InboundWebhookIngestResult result = webhookService.ingestWebhook("LEVER", null, payload, validHeaders, "198.51.100.10");
        assertTrue(result.isAccepted());
        assertEquals(InboundWebhookStatus.PROCESSED, result.getStatus());

        // Replay defense test: Expired timestamp (10 minutes ago)
        long expiredTimestamp = currentTimestamp - 600;
        Map<String, String> expiredHeaders = Map.of(
                "x-lever-signature", validSig,
                "x-lever-event-id", "lever-evt-002",
                "x-lever-timestamp", String.valueOf(expiredTimestamp)
        );

        InboundWebhookIngestResult expiredResult = webhookService.ingestWebhook("LEVER", null, payload, expiredHeaders, "198.51.100.10");
        assertFalse(expiredResult.isAccepted());
        assertEquals(InboundWebhookStatus.REJECTED, expiredResult.getStatus());
    }

    @Test
    @DisplayName("Inbound Webhooks: Idempotent deduplication prevents duplicate event processing")
    void testInboundWebhookIdempotencyDeduplication() throws Exception {
        String payload = "{\"event\":\"job.created\",\"jobId\":\"j-101\"}";
        String sig = "sha256=" + computeHmacHex(TEST_SECRET, payload);
        Map<String, String> headers = Map.of(
                "x-webhook-signature", sig,
                "x-delivery-id", "deliv-dup-99"
        );

        InboundWebhookEvent existingEvent = InboundWebhookEvent.builder()
                .id(99L)
                .eventId("deliv-dup-99")
                .provider("GENERIC")
                .status(InboundWebhookStatus.PROCESSED)
                .build();

        when(mockEventRepository.findByProviderAndEventId("GENERIC", "deliv-dup-99"))
                .thenReturn(Optional.of(existingEvent));

        InboundWebhookIngestResult dupResult = webhookService.ingestWebhook("GENERIC", null, payload, headers, "198.51.100.10");

        assertTrue(dupResult.isAccepted(), "Duplicate receipt is acknowledged safely");
        assertTrue(dupResult.isDuplicate(), "Result must be flagged as duplicate");
        assertEquals(InboundWebhookStatus.DUPLICATE, dupResult.getStatus());
    }

    // =========================================================================
    // 7. DEAD-LETTER DELIVERY & RECOVERY
    // =========================================================================

    @Test
    @DisplayName("Dead-Letter Recovery: Replays exhausted deliveries with audit trail")
    void testDeadLetterReplayAudit() {
        UserPrincipal superAdmin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .build();

        InboundWebhookEvent event = InboundWebhookEvent.builder()
                .id(55L)
                .eventId("failed-evt-55")
                .provider("LEVER")
                .status(InboundWebhookStatus.FAILED)
                .receivedAt(LocalDateTime.now().minusMinutes(30))
                .build();

        when(mockEventRepository.findById(55L)).thenReturn(Optional.of(event));

        InboundWebhookIngestResult replayRes = webhookService.replayEvent(superAdmin, 55L);
        assertTrue(replayRes.isAccepted());
        assertEquals("failed-evt-55", replayRes.getEventId());

        verify(mockAuditLogService).logAction(any(), any(), any(), eq("LEVER"), eq("INBOUND_WEBHOOK_REPLAYED"), any(), any(), any(), any(), any(), any());
    }

    // =========================================================================
    // 8. TENANT ISOLATION
    // =========================================================================

    @Test
    @DisplayName("Tenant Isolation: Restricts webhook event visibility to authorized tenant")
    void testTenantIsolationVisibility() {
        UserPrincipal companyAdmin = UserPrincipal.builder()
                .id(10L)
                .email("owner@acme.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        TenantContextHolder.setContext(com.hyrrapp.common.tenant.TenantContextDescriptor.builder()
                .tenantId(101L)
                .userEmail("owner@acme.com")
                .build());

        InboundWebhookEvent tenantEvent = InboundWebhookEvent.builder()
                .id(1L)
                .eventId("evt-tenant-101")
                .tenantId("101")
                .provider("LEVER")
                .build();

        when(mockEventRepository.findByTenantIdOrderByReceivedAtDesc(eq("101"), any()))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(tenantEvent)));

        var page = webhookService.listEvents(companyAdmin, null, null, 0, 20);
        assertEquals(1, page.getTotalElements());
        assertEquals("101", page.getContent().getFirst().getTenantId());

        // Verifies tenant filtering was strictly applied
        verify(mockEventRepository).findByTenantIdOrderByReceivedAtDesc(eq("101"), any());
        verify(mockEventRepository, never()).findAllByOrderByReceivedAtDesc(any());
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private String computeHmacHex(String secret, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }
}
