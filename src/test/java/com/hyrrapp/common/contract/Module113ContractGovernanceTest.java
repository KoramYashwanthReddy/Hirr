package com.hyrrapp.common.contract;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.contract.dto.*;
import com.hyrrapp.common.contract.entity.*;
import com.hyrrapp.common.contract.repository.*;
import com.hyrrapp.common.contract.service.impl.SupportContractGovernanceServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module113ContractGovernanceTest {

    @Mock
    private SupportApiContractRepository apiContractRepository;

    @Mock
    private SupportEventContractRepository eventContractRepository;

    @Mock
    private SupportContractVerificationRepository verificationRepository;

    @Mock
    private SupportContractBaselineRepository baselineRepository;

    @Mock
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    private SupportContractGovernanceServiceImpl contractGovernanceService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal srePrincipal;

    @BeforeEach
    void setUp() {
        contractGovernanceService = new SupportContractGovernanceServiceImpl(
                apiContractRepository,
                eventContractRepository,
                verificationRepository,
                baselineRepository,
                meterRegistryProvider,
                objectMapper
        );

        securityEvaluator = new SupportSecurityEvaluator(null);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        srePrincipal = UserPrincipal.builder()
                .id(2L)
                .email("sre@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SRE"), new SimpleGrantedAuthority("ROLE_PLATFORM_ENGINEER")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    @Test
    @DisplayName("Test 1: Register API Contract with Valid Schema auto-creates Baseline (INV-CONTRACT-01)")
    void testRegisterApiContract_ValidSchema_Success() {
        String schema = "{\"type\":\"object\",\"properties\":{\"ticketId\":{\"type\":\"string\"}},\"required\":[\"ticketId\"]}";

        CreateApiContractRequest request = CreateApiContractRequest.builder()
                .contractId("CTR-TEST-001")
                .name("Test Service Contract")
                .apiPath("/api/v1/test/items")
                .httpMethod("POST")
                .contractVersion("1.0.0")
                .schemaDefinition(schema)
                .classification("REST_JSON")
                .build();

        when(apiContractRepository.existsByContractId("CTR-TEST-001")).thenReturn(false);
        when(apiContractRepository.save(any(SupportApiContractEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ApiContractDto result = contractGovernanceService.registerApiContract(request, "lead-dev");

        assertNotNull(result);
        assertEquals("CTR-TEST-001", result.getContractId());
        assertEquals("POST", result.getHttpMethod());
        verify(apiContractRepository, times(1)).save(any(SupportApiContractEntity.class));
        verify(baselineRepository, times(1)).save(any(SupportContractBaselineEntity.class));
    }

    @Test
    @DisplayName("Test 2: Register API Contract with Malformed JSON fails with Syntax Error (INV-CONTRACT-01)")
    void testRegisterApiContract_InvalidJson_ThrowsException() {
        CreateApiContractRequest request = CreateApiContractRequest.builder()
                .contractId("CTR-MALFORMED-001")
                .name("Malformed Contract")
                .apiPath("/api/v1/test/broken")
                .httpMethod("GET")
                .schemaDefinition("{ unclosed json: ")
                .build();

        when(apiContractRepository.existsByContractId("CTR-MALFORMED-001")).thenReturn(false);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                contractGovernanceService.registerApiContract(request, "lead-dev")
        );
        assertTrue(ex.getMessage().contains("not valid JSON"));
    }

    @Test
    @DisplayName("Test 3: Register Event Contract with Idempotency Key succeeds (INV-CONTRACT-05)")
    void testRegisterEventContract_WithIdempotencyKey_Success() {
        String eventSchema = "{\"type\":\"object\",\"properties\":{\"idempotencyKey\":{\"type\":\"string\"},\"payload\":{\"type\":\"string\"}},\"required\":[\"idempotencyKey\"]}";

        CreateEventContractRequest request = CreateEventContractRequest.builder()
                .contractId("EVT-TEST-001")
                .eventCode("EVT-001")
                .eventName("TestEvent")
                .eventType("com.hyrrapp.test.event")
                .idempotencyKeyField("idempotencyKey")
                .schemaDefinition(eventSchema)
                .build();

        when(eventContractRepository.existsByContractId("EVT-TEST-001")).thenReturn(false);
        when(eventContractRepository.save(any(SupportEventContractEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EventContractDto result = contractGovernanceService.registerEventContract(request, "lead-dev");

        assertNotNull(result);
        assertEquals("EVT-TEST-001", result.getContractId());
        assertEquals("idempotencyKey", result.getIdempotencyKeyField());
        verify(eventContractRepository, times(1)).save(any(SupportEventContractEntity.class));
        verify(baselineRepository, times(1)).save(any(SupportContractBaselineEntity.class));
    }

    @Test
    @DisplayName("Test 4: Register Event Contract lacking Idempotency Key throws INV-CONTRACT-05 violation")
    void testRegisterEventContract_MissingIdempotencyKey_ThrowsException() {
        String eventSchema = "{\"type\":\"object\",\"properties\":{\"data\":{\"type\":\"string\"}}}";

        CreateEventContractRequest request = CreateEventContractRequest.builder()
                .contractId("EVT-INVALID-001")
                .eventCode("EVT-002")
                .eventName("InvalidEvent")
                .eventType("com.hyrrapp.invalid.event")
                .idempotencyKeyField("idempotencyKey")
                .schemaDefinition(eventSchema)
                .build();

        when(eventContractRepository.existsByContractId("EVT-INVALID-001")).thenReturn(false);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                contractGovernanceService.registerEventContract(request, "lead-dev")
        );
        assertTrue(ex.getMessage().contains("INV-CONTRACT-05 Violation"));
    }

    @Test
    @DisplayName("Test 5: Compatibility Analyzer identifies Additive Optional Fields as COMPATIBLE")
    void testAnalyzeCompatibility_AdditiveChanges_Compatible() {
        String base = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\"}},\"required\":[\"id\"]}";
        String candidate = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\"},\"notes\":{\"type\":\"string\"}},\"required\":[\"id\"]}";

        CompatibilityAnalysisRequest req = CompatibilityAnalysisRequest.builder()
                .baseSchema(base)
                .candidateSchema(candidate)
                .build();

        CompatibilityAnalysisResultDto result = contractGovernanceService.analyzeCompatibility(req);

        assertEquals("COMPATIBLE", result.getStatus());
        assertTrue(result.getIsAllowedInCiCd());
        assertFalse(result.getCompatibleChanges().isEmpty());
        assertTrue(result.getBreakingChanges().isEmpty());
    }

    @Test
    @DisplayName("Test 6: Compatibility Analyzer identifies Removed Field as BREAKING_CHANGE (INV-CONTRACT-02)")
    void testAnalyzeCompatibility_RemovedField_BreakingChange() {
        String base = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\"},\"legacyField\":{\"type\":\"string\"}},\"required\":[\"id\"]}";
        String candidate = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\"}},\"required\":[\"id\"]}";

        CompatibilityAnalysisRequest req = CompatibilityAnalysisRequest.builder()
                .baseSchema(base)
                .candidateSchema(candidate)
                .build();

        CompatibilityAnalysisResultDto result = contractGovernanceService.analyzeCompatibility(req);

        assertEquals("BREAKING_CHANGE", result.getStatus());
        assertFalse(result.getIsAllowedInCiCd());
        assertTrue(result.getBreakingChanges().stream().anyMatch(b -> b.contains("REMOVED_FIELD") && b.contains("legacyField")));
    }

    @Test
    @DisplayName("Test 7: Compatibility Analyzer identifies Changed Field Type as BREAKING_CHANGE")
    void testAnalyzeCompatibility_ChangedFieldType_BreakingChange() {
        String base = "{\"type\":\"object\",\"properties\":{\"count\":{\"type\":\"string\"}},\"required\":[]}";
        String candidate = "{\"type\":\"object\",\"properties\":{\"count\":{\"type\":\"integer\"}},\"required\":[]}";

        CompatibilityAnalysisRequest req = CompatibilityAnalysisRequest.builder()
                .baseSchema(base)
                .candidateSchema(candidate)
                .build();

        CompatibilityAnalysisResultDto result = contractGovernanceService.analyzeCompatibility(req);

        assertEquals("BREAKING_CHANGE", result.getStatus());
        assertFalse(result.getIsAllowedInCiCd());
        assertTrue(result.getBreakingChanges().stream().anyMatch(b -> b.contains("CHANGED_FIELD_TYPE")));
    }

    @Test
    @DisplayName("Test 8: Compatibility Analyzer identifies Added Required Field as BREAKING_CHANGE")
    void testAnalyzeCompatibility_AddedRequiredField_BreakingChange() {
        String base = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\"}},\"required\":[\"id\"]}";
        String candidate = "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\"},\"mandatoryCode\":{\"type\":\"string\"}},\"required\":[\"id\",\"mandatoryCode\"]}";

        CompatibilityAnalysisRequest req = CompatibilityAnalysisRequest.builder()
                .baseSchema(base)
                .candidateSchema(candidate)
                .build();

        CompatibilityAnalysisResultDto result = contractGovernanceService.analyzeCompatibility(req);

        assertEquals("BREAKING_CHANGE", result.getStatus());
        assertFalse(result.getIsAllowedInCiCd());
        assertTrue(result.getBreakingChanges().stream().anyMatch(b -> b.contains("ADDED_REQUIRED_FIELD")));
    }

    @Test
    @DisplayName("Test 9: Trigger Verification validates Security & Tenant Isolation Contract (INV-CONTRACT-06)")
    void testTriggerVerification_SecurityScope_TenantAndRolesVerified() {
        SupportApiContractEntity api = SupportApiContractEntity.builder()
                .contractId("CTR-SEC-001")
                .name("Secure Tenant API")
                .apiPath("/api/v1/support/tenant-items")
                .httpMethod("GET")
                .authRequirement("AUTHENTICATED")
                .requiredRoles("ROLE_ADMIN,ROLE_SUPPORT_ADMIN")
                .tenantIsolationRequired(true)
                .schemaDefinition("{}")
                .build();

        when(apiContractRepository.findByContractId("CTR-SEC-001")).thenReturn(Optional.of(api));
        when(verificationRepository.save(any(SupportContractVerificationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TriggerVerificationRequest req = TriggerVerificationRequest.builder()
                .contractId("CTR-SEC-001")
                .contractType("API")
                .verificationType("SECURITY")
                .triggeredBy("ci-security-gate")
                .build();

        ContractVerificationDto verif = contractGovernanceService.triggerVerification(req, "ci-security-gate");

        assertNotNull(verif);
        assertEquals("PASSED", verif.getStatus());
        assertTrue(verif.getFindings().contains("Security contract verified"));
        assertTrue(verif.getFindings().contains("ENFORCED (X-Tenant-Id)"));
    }

    @Test
    @DisplayName("Test 10: SupportSecurityEvaluator enforces Auditor Zero-Mutation Guard (INV-CONTRACT-07)")
    void testSecurityEvaluator_AuditorZeroMutationGuard() {
        // Auditor has read-only access to dashboard
        assertTrue(securityEvaluator.canViewContractDashboard(auditorPrincipal), "Auditor must be able to view contract dashboard");

        // INV-CONTRACT-07: Auditor strictly DENIED any mutation operations
        assertFalse(securityEvaluator.canManageContracts(auditorPrincipal), "Auditor must be denied contract management (INV-CONTRACT-07)");
        assertFalse(securityEvaluator.canExecuteContractVerification(auditorPrincipal), "Auditor must be denied contract verification trigger (INV-CONTRACT-07)");
        assertFalse(securityEvaluator.canApproveContractBaseline(auditorPrincipal), "Auditor must be denied baseline approval (INV-CONTRACT-07)");

        // SRE and Super Admin are permitted
        assertTrue(securityEvaluator.canViewContractDashboard(adminPrincipal));
        assertTrue(securityEvaluator.canManageContracts(adminPrincipal));
        assertTrue(securityEvaluator.canExecuteContractVerification(adminPrincipal));
        assertTrue(securityEvaluator.canApproveContractBaseline(adminPrincipal));

        assertTrue(securityEvaluator.canViewContractDashboard(srePrincipal));
        assertTrue(securityEvaluator.canManageContracts(srePrincipal));
        assertTrue(securityEvaluator.canExecuteContractVerification(srePrincipal));
        assertTrue(securityEvaluator.canApproveContractBaseline(srePrincipal));
    }
}

