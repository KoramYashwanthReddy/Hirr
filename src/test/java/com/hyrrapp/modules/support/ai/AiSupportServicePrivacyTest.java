package com.hyrrapp.modules.support.ai;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.dto.*;
import com.hyrrapp.modules.support.ai.entity.AiPrivacyPolicyEntity;
import com.hyrrapp.modules.support.ai.entity.AiProviderConfigEntity;
import com.hyrrapp.modules.support.ai.privacy.AiPrivacyEnforcementService;
import com.hyrrapp.modules.support.ai.privacy.DataMinimizationSanitizer;
import com.hyrrapp.modules.support.ai.provider.AiModelProvider;
import com.hyrrapp.modules.support.ai.provider.AiProviderRegistry;
import com.hyrrapp.modules.support.ai.provider.AiRawRequest;
import com.hyrrapp.modules.support.ai.provider.AiRawResponse;
import com.hyrrapp.modules.support.ai.provider.impl.MockInternalAiProvider;
import com.hyrrapp.modules.support.ai.provider.impl.OpenAiModelProvider;
import com.hyrrapp.modules.support.ai.repository.*;
import com.hyrrapp.modules.support.ai.service.impl.AiConfigurationAdminServiceImpl;
import com.hyrrapp.modules.support.ai.service.impl.AiSupportServiceImpl;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
public class AiSupportServicePrivacyTest {

    @Mock
    private AiProviderConfigRepository providerConfigRepository;

    @Mock
    private AiPrivacyPolicyRepository privacyPolicyRepository;

    @Mock
    private AiUsageRecordRepository usageRecordRepository;

    @Mock
    private AiProviderHealthLogRepository healthLogRepository;

    @Mock
    private AiAuditLogRepository auditLogRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private DataMinimizationSanitizer sanitizer;
    private AiPrivacyEnforcementService privacyService;
    private AiProviderRegistry providerRegistry;
    private MockInternalAiProvider mockProvider;
    private OpenAiModelProvider openAiProvider;

    private AiSupportServiceImpl aiSupportService;
    private AiConfigurationAdminServiceImpl adminService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal adminPrincipal;
    private UserPrincipal managerPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal agentPrincipal;

    @BeforeEach
    void setUp() {
        sanitizer = new DataMinimizationSanitizer();
        privacyService = new AiPrivacyEnforcementService(privacyPolicyRepository, sanitizer);

        mockProvider = new MockInternalAiProvider();
        openAiProvider = new OpenAiModelProvider();

        providerRegistry = new AiProviderRegistry(List.of(mockProvider, openAiProvider), providerConfigRepository);

        aiSupportService = new AiSupportServiceImpl(
                providerRegistry,
                privacyService,
                usageRecordRepository,
                auditLogRepository
        );

        adminService = new AiConfigurationAdminServiceImpl(
                providerConfigRepository,
                privacyPolicyRepository,
                usageRecordRepository,
                healthLogRepository,
                auditLogRepository,
                providerRegistry
        );

        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        managerPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("manager@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("auditor@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        agentPrincipal = UserPrincipal.builder()
                .id(4L)
                .email("agent@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        // Default primary provider mock
        AiProviderConfigEntity primaryConfig = AiProviderConfigEntity.builder()
                .id(1L)
                .providerId("MOCK_INTERNAL")
                .providerName("Mock Provider")
                .modelIdentifier("hirr-mock-v1")
                .isEnabled(true)
                .isPrimary(true)
                .timeoutMs(5000)
                .build();
        when(providerConfigRepository.findFirstByIsPrimaryTrueAndIsEnabledTrue()).thenReturn(Optional.of(primaryConfig));
        when(providerConfigRepository.findByProviderId("MOCK_INTERNAL")).thenReturn(Optional.of(primaryConfig));
    }

    // =========================================================================
    // Test 1: Provider-Independent Abstraction & Deterministic Execution
    // =========================================================================
    @Test
    @DisplayName("AI-01: Provider-independent execution with mock internal provider succeeds")
    void testExecuteOperation_Success() {
        ExecuteAiOperationRequest req = ExecuteAiOperationRequest.builder()
                .operationType("TICKET_CLASSIFICATION")
                .prompt("Customer reports 500 error during checkout")
                .dataClassification("INTERNAL")
                .build();

        ExecuteAiOperationResponse response = aiSupportService.executeOperation(req, "101", "ROLE_SUPPORT_AGENT");

        assertNotNull(response);
        assertEquals("SUCCESS", response.getExecutionStatus());
        assertEquals("MOCK_INTERNAL", response.getProviderId());
        assertTrue(response.getContent().contains("predictedCategory"));
        assertNotNull(response.getConfidenceScore());
        verify(usageRecordRepository, times(1)).save(any());
    }

    // =========================================================================
    // Test 2: Data Minimization & Redaction
    // =========================================================================
    @Test
    @DisplayName("AI-02: Data minimization sanitizes emails, phones, and credit card numbers")
    void testDataMinimization_Redaction() {
        String raw = "Customer contact: alice.smith@example.com or +1-555-123-4567, card 4111222233334444.";
        String sanitized = sanitizer.sanitize(raw, true, true, true);

        assertFalse(sanitized.contains("alice.smith@example.com"));
        assertFalse(sanitized.contains("555-123-4567"));
        assertFalse(sanitized.contains("4111222233334444"));
        assertTrue(sanitized.contains("[REDACTED_EMAIL]"));
        assertTrue(sanitized.contains("[REDACTED_PHONE]"));
        assertTrue(sanitized.contains("[REDACTED_CREDIT_CARD]"));
    }

    // =========================================================================
    // Test 3: Privacy Policy Fail-Closed for RESTRICTED Data on External Provider
    // =========================================================================
    @Test
    @DisplayName("AI-03: Fail-Closed Guard: RESTRICTED data is strictly rejected for external provider")
    void testPrivacyFailClosed_RestrictedData() {
        ExecuteAiOperationRequest req = ExecuteAiOperationRequest.builder()
                .operationType("TICKET_CLASSIFICATION")
                .preferredProviderId("OPENAI")
                .prompt("Executive complaint with secret details")
                .dataClassification("RESTRICTED")
                .build();

        // Enable OpenAI
        AiProviderConfigEntity openAiConfig = AiProviderConfigEntity.builder()
                .providerId("OPENAI")
                .isEnabled(true)
                .build();
        when(providerConfigRepository.findByProviderId("OPENAI")).thenReturn(Optional.of(openAiConfig));

        ExecuteAiOperationResponse response = aiSupportService.executeOperation(req, "101", "ROLE_SUPPORT_AGENT");

        assertNotNull(response);
        assertEquals("REJECTED_PRIVACY", response.getExecutionStatus());
        assertTrue(response.getWarningMessage().contains("RESTRICTED"));
        assertNull(response.getContent());
    }

    // =========================================================================
    // Test 4: External Provider Controlled Fallback
    // =========================================================================
    @Test
    @DisplayName("AI-04: External provider failure triggers safe internal fallback")
    void testExternalProviderFailure_TriggersFallback() {
        // Mock active privacy policy allowing external processing
        AiPrivacyPolicyEntity policy = AiPrivacyPolicyEntity.builder()
                .policyCode("POL-TEST-PUBLIC")
                .operationType("AGENT_REPLY_ASSIST")
                .dataClassification("PUBLIC")
                .allowExternalProcessing(true)
                .redactionRequired(false)
                .isActive(true)
                .build();
        when(privacyPolicyRepository.findByOperationTypeAndDataClassificationAndIsActiveTrue("AGENT_REPLY_ASSIST", "PUBLIC"))
                .thenReturn(Optional.of(policy));

        // Request explicitly targeting OpenAI (which has no real API key set in test env)
        AiProviderConfigEntity openAiConfig = AiProviderConfigEntity.builder()
                .providerId("OPENAI")
                .isEnabled(true)
                .build();
        when(providerConfigRepository.findByProviderId("OPENAI")).thenReturn(Optional.of(openAiConfig));

        ExecuteAiOperationRequest req = ExecuteAiOperationRequest.builder()
                .operationType("AGENT_REPLY_ASSIST")
                .preferredProviderId("OPENAI")
                .prompt("Draft reply for delayed delivery")
                .dataClassification("PUBLIC")
                .build();

        ExecuteAiOperationResponse response = aiSupportService.executeOperation(req, "101", "ROLE_SUPPORT_AGENT");

        assertNotNull(response);
        // Falls back to internal mock provider
        assertEquals("FALLBACK", response.getExecutionStatus());
        assertTrue(response.isFallbackUsed());
        assertNotNull(response.getWarningMessage());
        assertNotNull(response.getContent());
    }

    // =========================================================================
    // Test 5: Diagnostic Probe Execution
    // =========================================================================
    @Test
    @DisplayName("AI-05: Diagnostic probe returns real health status and persists health log")
    void testTriggerDiagnostic_Success() {
        AiDiagnosticResultDto result = adminService.triggerDiagnostic("MOCK_INTERNAL", "101");

        assertNotNull(result);
        assertTrue(result.isSuccess());
        assertEquals("HEALTHY", result.getStatus());
        assertTrue(result.getMessage().contains("operational"));
        verify(healthLogRepository, times(1)).save(any());
        verify(auditLogRepository, times(1)).save(any());
    }

    // =========================================================================
    // Test 6: Security Evaluator — Auditor Zero-Mutation Guard
    // =========================================================================
    @Test
    @DisplayName("AI-06: Auditor Zero-Mutation Guard: Auditor has read-only access and cannot mutate AI config")
    void testAuditorZeroMutationGuard() {
        // View status allowed
        assertTrue(securityEvaluator.canViewAiStatus(adminPrincipal));
        assertTrue(securityEvaluator.canViewAiStatus(managerPrincipal));
        assertTrue(securityEvaluator.canViewAiStatus(auditorPrincipal));

        // Mutations forbidden for auditor
        assertTrue(securityEvaluator.canManageAiConfig(adminPrincipal));
        assertTrue(securityEvaluator.canManageAiConfig(managerPrincipal));
        assertFalse(securityEvaluator.canManageAiConfig(auditorPrincipal));

        // Privacy policy mutation forbidden for auditor and manager (admin only)
        assertTrue(securityEvaluator.canManageAiPrivacyPolicy(adminPrincipal));
        assertFalse(securityEvaluator.canManageAiPrivacyPolicy(managerPrincipal));
        assertFalse(securityEvaluator.canManageAiPrivacyPolicy(auditorPrincipal));

        // Diagnostics forbidden for auditor
        assertTrue(securityEvaluator.canRunAiDiagnostics(managerPrincipal));
        assertFalse(securityEvaluator.canRunAiDiagnostics(auditorPrincipal));
    }
}

