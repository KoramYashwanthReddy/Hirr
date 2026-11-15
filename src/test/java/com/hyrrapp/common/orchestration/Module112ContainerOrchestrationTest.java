package com.hyrrapp.common.orchestration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.orchestration.dto.*;
import com.hyrrapp.common.orchestration.entity.*;
import com.hyrrapp.common.orchestration.repository.*;
import com.hyrrapp.common.orchestration.service.impl.SupportContainerOrchestrationServiceImpl;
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
class Module112ContainerOrchestrationTest {

    @Mock
    private SupportOrchestrationClusterRepository clusterRepository;

    @Mock
    private SupportContainerServiceRepository serviceRepository;

    @Mock
    private SupportNetworkPolicyRepository networkPolicyRepository;

    @Mock
    private SupportEnvironmentPromotionRepository promotionRepository;

    @Mock
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    private SupportContainerOrchestrationServiceImpl orchestrationService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal devopsPrincipal;

    @BeforeEach
    void setUp() {
        orchestrationService = new SupportContainerOrchestrationServiceImpl(
                clusterRepository,
                serviceRepository,
                networkPolicyRepository,
                promotionRepository,
                meterRegistryProvider,
                objectMapper
        );

        securityEvaluator = new SupportSecurityEvaluator(null);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        devopsPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("devops@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_DEVOPS_ENGINEER")))
                .build();
    }

    @Test
    @DisplayName("INV-ORCH-01 & INV-ORCH-02: Registering container service with valid SHA-256 and non-root user succeeds")
    void testCreateService_ValidSha256NonRoot_Success() {
        CreateContainerServiceRequest request = CreateContainerServiceRequest.builder()
                .serviceId("SVC-TEST-001")
                .clusterId("CLUSTER-PROD-01")
                .serviceName("hyrrapp-backend")
                .imageReference("hyrrapp:1.25.0")
                .imageDigest("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .targetEnvironment("PRODUCTION")
                .containerPort(8080)
                .runAsUser("10001:10001")
                .cpuLimit("2000m")
                .memoryLimit("1536Mi")
                .replicas(2)
                .build();

        when(serviceRepository.existsByServiceId("SVC-TEST-001")).thenReturn(false);
        when(serviceRepository.save(any(SupportContainerServiceEntity.class))).thenAnswer(i -> i.getArgument(0));

        ContainerServiceDto result = orchestrationService.createService(request, "platform_engineer");

        assertNotNull(result);
        assertEquals("SVC-TEST-001", result.getServiceId());
        assertEquals("10001:10001", result.getRunAsUser());
        assertEquals("RUNNING", result.getStatus());
        assertEquals("HEALTHY", result.getHealthStatus());
    }

    @Test
    @DisplayName("INV-ORCH-01: Registering container service with invalid SHA-256 digest throws BadRequestException")
    void testCreateService_InvalidSha256_ThrowsBadRequest() {
        CreateContainerServiceRequest request = CreateContainerServiceRequest.builder()
                .serviceId("SVC-TEST-002")
                .clusterId("CLUSTER-PROD-01")
                .serviceName("hyrrapp-backend")
                .imageReference("hyrrapp:1.25.1")
                .imageDigest("invalid-digest-format") // Not 64 hex chars
                .targetEnvironment("PRODUCTION")
                .containerPort(8080)
                .build();

        when(serviceRepository.existsByServiceId("SVC-TEST-002")).thenReturn(false);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> orchestrationService.createService(request, "devops1"));
        assertTrue(ex.getMessage().contains("Invalid image digest (INV-ORCH-01)"));
    }

    @Test
    @DisplayName("INV-ORCH-02: Registering container service with root execution (UID 0) throws BadRequestException")
    void testCreateService_RootUserExecution_ThrowsBadRequest() {
        CreateContainerServiceRequest request = CreateContainerServiceRequest.builder()
                .serviceId("SVC-TEST-003")
                .clusterId("CLUSTER-PROD-01")
                .serviceName("hyrrapp-backend")
                .imageReference("hyrrapp:1.25.2")
                .imageDigest("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .targetEnvironment("PRODUCTION")
                .containerPort(8080)
                .runAsUser("0") // Root user
                .build();

        when(serviceRepository.existsByServiceId("SVC-TEST-003")).thenReturn(false);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> orchestrationService.createService(request, "devops1"));
        assertTrue(ex.getMessage().contains("Privilege Escalation Violation (INV-ORCH-02)"));
    }

    @Test
    @DisplayName("INV-ORCH-03: Attempting to expose PostgreSQL or Redis directly to public network throws BadRequestException")
    void testCreateNetworkPolicy_DatabasePublicExposure_ThrowsBadRequest() {
        CreateNetworkPolicyRequest invalidRequest = CreateNetworkPolicyRequest.builder()
                .policyId("NETPOL-INVALID-001")
                .name("Public DB Access")
                .targetServiceId("SVC-POSTGRES-PROD")
                .allowedPorts("5432")
                .isPublicExposure(true) // Violation: exposing stateful DB publicly
                .build();

        when(networkPolicyRepository.existsByPolicyId("NETPOL-INVALID-001")).thenReturn(false);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> orchestrationService.createNetworkPolicy(invalidRequest, "operator1"));
        assertTrue(ex.getMessage().contains("Network Isolation Violation (INV-ORCH-03)"));
    }

    @Test
    @DisplayName("INV-ORCH-03: Creating private network policy with TLS enforced succeeds")
    void testCreateNetworkPolicy_ValidPrivatePolicy_Success() {
        CreateNetworkPolicyRequest request = CreateNetworkPolicyRequest.builder()
                .policyId("NETPOL-TEST-001")
                .name("Internal API Boundary")
                .targetServiceId("SVC-BACKEND-PROD")
                .allowedPorts("8080")
                .allowedIngressSources("ingress-controller,prometheus")
                .allowedEgressDestinations("postgres,redis,kube-dns")
                .tlsRequired(true)
                .isPublicExposure(false)
                .build();

        when(networkPolicyRepository.existsByPolicyId("NETPOL-TEST-001")).thenReturn(false);
        when(networkPolicyRepository.save(any(SupportNetworkPolicyEntity.class))).thenAnswer(i -> i.getArgument(0));

        NetworkPolicyDto result = orchestrationService.createNetworkPolicy(request, "secops1");

        assertNotNull(result);
        assertEquals("NETPOL-TEST-001", result.getPolicyId());
        assertFalse(result.getIsPublicExposure());
        assertTrue(result.getTlsRequired());
        assertEquals("ENFORCED", result.getStatus());
    }

    @Test
    @DisplayName("INV-ORCH-06: Production environment promotion is queued for multi-person approval")
    void testTriggerPromotion_ProductionRequiresApproval() {
        TriggerPromotionRequest request = TriggerPromotionRequest.builder()
                .artifactId("ART-1.25.0")
                .imageDigest("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .sourceEnvironment("STAGING")
                .targetEnvironment("PRODUCTION")
                .promotionStrategy("ROLLING_UPDATE")
                .build();

        when(promotionRepository.existsByTargetEnvironmentAndStatusIn("PRODUCTION", List.of("IN_PROGRESS", "QUEUED"))).thenReturn(false);
        when(promotionRepository.save(any(SupportEnvironmentPromotionEntity.class))).thenAnswer(i -> i.getArgument(0));

        EnvironmentPromotionDto result = orchestrationService.triggerPromotion(request, "release_eng1");

        assertNotNull(result);
        assertEquals("QUEUED", result.getStatus());
        assertEquals("PRODUCTION", result.getTargetEnvironment());
        assertEquals("release_eng1", result.getInitiatedBy());
        assertNull(result.getApprovedBy());
    }

    @Test
    @DisplayName("INV-ORCH-06: Separation of duties prevents promotion initiator from approving their own production release")
    void testApprovePromotion_SeparationOfDuties_ThrowsBadRequest() {
        SupportEnvironmentPromotionEntity queuedPromotion = SupportEnvironmentPromotionEntity.builder()
                .promotionId("PROM-PROD-001")
                .artifactId("ART-1.25.0")
                .imageDigest("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .targetEnvironment("PRODUCTION")
                .status("QUEUED")
                .initiatedBy("engineer_carol")
                .build();

        ApprovePromotionRequest request = ApprovePromotionRequest.builder()
                .approved(true)
                .notes("Self approval attempt")
                .build();

        when(promotionRepository.findByPromotionId("PROM-PROD-001")).thenReturn(Optional.of(queuedPromotion));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> orchestrationService.approvePromotion("PROM-PROD-001", request, "engineer_carol"));
        assertTrue(ex.getMessage().contains("Separation of Duties Violation (INV-ORCH-06)"));
    }

    @Test
    @DisplayName("INV-ORCH-06: Independent approver approves production promotion, executing promotion flow")
    void testApprovePromotion_TwoPersonApproval_Success() {
        SupportEnvironmentPromotionEntity queuedPromotion = SupportEnvironmentPromotionEntity.builder()
                .promotionId("PROM-PROD-002")
                .artifactId("ART-1.25.0")
                .imageDigest("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .sourceEnvironment("STAGING")
                .targetEnvironment("PRODUCTION")
                .promotionStrategy("ROLLING_UPDATE")
                .status("QUEUED")
                .initiatedBy("engineer_carol")
                .correlationId("CORR-PROM-999")
                .build();

        ApprovePromotionRequest request = ApprovePromotionRequest.builder()
                .approved(true)
                .notes("Verified staging performance and smoke test evidence")
                .build();

        when(promotionRepository.findByPromotionId("PROM-PROD-002")).thenReturn(Optional.of(queuedPromotion));
        when(promotionRepository.save(any(SupportEnvironmentPromotionEntity.class))).thenAnswer(i -> i.getArgument(0));

        EnvironmentPromotionDto result = orchestrationService.approvePromotion("PROM-PROD-002", request, "engineer_dan");

        assertNotNull(result);
        assertEquals("SUCCESSFUL", result.getStatus());
        assertEquals("engineer_carol", result.getInitiatedBy());
        assertEquals("engineer_dan", result.getApprovedBy());
        assertTrue(result.getVerificationPassed());
        assertNotNull(result.getCompletedAt());
    }

    @Test
    @DisplayName("INV-ORCH-08: Emergency environment rollback restores previous validated image digest")
    void testRollbackPromotion_ControlledRollback_Success() {
        SupportEnvironmentPromotionEntity prevSuccess = SupportEnvironmentPromotionEntity.builder()
                .promotionId("PROM-PREV-VALID")
                .artifactId("ART-1.24.0")
                .imageDigest("a1b2c3d4e5f678901234567890abcdef1234567890abcdef1234567890abcdef")
                .previousImageDigest("00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff")
                .targetEnvironment("PRODUCTION")
                .status("SUCCESSFUL")
                .completedAt(OffsetDateTime.now().minusDays(1))
                .build();

        when(promotionRepository.findFirstByTargetEnvironmentAndStatusOrderByCompletedAtDesc("PRODUCTION", "SUCCESSFUL"))
                .thenReturn(Optional.of(prevSuccess));
        when(promotionRepository.save(any(SupportEnvironmentPromotionEntity.class))).thenAnswer(i -> i.getArgument(0));

        EnvironmentPromotionDto rollbackResult = orchestrationService.rollbackPromotion("PRODUCTION", "Elevated latency on checkout", "sre_oncall");

        assertNotNull(rollbackResult);
        assertEquals("ROLLED_BACK", rollbackResult.getStatus());
        assertEquals("PRODUCTION", rollbackResult.getTargetEnvironment());
        assertEquals("00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff", rollbackResult.getImageDigest());
    }

    @Test
    @DisplayName("INV-ORCH-07: Auditor Zero-Mutation Guard allows viewing dashboard but strictly denies mutation operations")
    void testSecurityEvaluator_AuditorZeroMutationGuard() {
        // Auditor can view dashboard
        assertTrue(securityEvaluator.canViewOrchestrationDashboard(auditorPrincipal), "Auditor must be allowed to view dashboard");

        // Auditor cannot mutate state
        assertFalse(securityEvaluator.canManageContainerServices(auditorPrincipal), "Auditor must NOT manage services");
        assertFalse(securityEvaluator.canPromoteEnvironment(auditorPrincipal), "Auditor must NOT promote environments");
        assertFalse(securityEvaluator.canApproveProductionPromotion(auditorPrincipal), "Auditor must NOT approve promotions");
        assertFalse(securityEvaluator.canTriggerOrchestrationRollback(auditorPrincipal), "Auditor must NOT trigger rollbacks");
        assertFalse(securityEvaluator.canUpdateNetworkPolicies(auditorPrincipal), "Auditor must NOT update network policies");

        // DevOps/Admin can execute operations
        assertTrue(securityEvaluator.canViewOrchestrationDashboard(adminPrincipal));
        assertTrue(securityEvaluator.canManageContainerServices(adminPrincipal));
        assertTrue(securityEvaluator.canPromoteEnvironment(adminPrincipal));
        assertTrue(securityEvaluator.canApproveProductionPromotion(adminPrincipal));
        assertTrue(securityEvaluator.canTriggerOrchestrationRollback(adminPrincipal));
        assertTrue(securityEvaluator.canUpdateNetworkPolicies(adminPrincipal));

        assertTrue(securityEvaluator.canManageContainerServices(devopsPrincipal));
        assertTrue(securityEvaluator.canPromoteEnvironment(devopsPrincipal));
        assertTrue(securityEvaluator.canTriggerOrchestrationRollback(devopsPrincipal));
        assertTrue(securityEvaluator.canUpdateNetworkPolicies(devopsPrincipal));
    }
}

