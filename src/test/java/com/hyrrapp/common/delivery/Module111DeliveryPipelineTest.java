package com.hyrrapp.common.delivery;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.delivery.dto.*;
import com.hyrrapp.common.delivery.entity.*;
import com.hyrrapp.common.delivery.repository.*;
import com.hyrrapp.common.delivery.service.impl.SupportDeliveryPipelineServiceImpl;
import com.hyrrapp.common.exception.BadRequestException;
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
class Module111DeliveryPipelineTest {

    @Mock
    private SupportDeliveryPipelineRepository pipelineRepository;

    @Mock
    private SupportBuildArtifactRepository artifactRepository;

    @Mock
    private SupportDeploymentExecutionRepository executionRepository;

    @Mock
    private SupportDeploymentVerificationRepository verificationRepository;

    @Mock
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    private SupportDeliveryPipelineServiceImpl deliveryService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal devopsPrincipal;

    @BeforeEach
    void setUp() {
        deliveryService = new SupportDeliveryPipelineServiceImpl(
                pipelineRepository,
                artifactRepository,
                executionRepository,
                verificationRepository,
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
    @DisplayName("INV-CICD-02: Registering artifact with valid 64-char SHA-256 succeeds with VALIDATED status")
    void testRegisterArtifact_ValidSha256_Success() {
        RegisterArtifactRequest request = RegisterArtifactRequest.builder()
                .artifactId("ART-TEST-001")
                .versionTag("1.25.0-RELEASE")
                .commitSha("a1b2c3d4e5f678901234567890abcdef12345678")
                .branch("main")
                .artifactPath("target/hyrrapp-1.25.0.jar")
                .artifactSizeBytes(85942100L)
                .checksumSha256("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .build();

        when(artifactRepository.existsByArtifactId("ART-TEST-001")).thenReturn(false);
        when(artifactRepository.existsByVersionTag("1.25.0-RELEASE")).thenReturn(false);
        when(artifactRepository.save(any(SupportBuildArtifactEntity.class))).thenAnswer(i -> i.getArgument(0));

        BuildArtifactDto result = deliveryService.registerArtifact(request);

        assertNotNull(result);
        assertEquals("ART-TEST-001", result.getArtifactId());
        assertEquals("1.25.0-RELEASE", result.getVersionTag());
        assertEquals("VALIDATED", result.getStatus());
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", result.getChecksumSha256());
    }

    @Test
    @DisplayName("INV-CICD-02: Registering artifact with invalid SHA-256 throws BadRequestException")
    void testRegisterArtifact_InvalidSha256_ThrowsBadRequest() {
        RegisterArtifactRequest request = RegisterArtifactRequest.builder()
                .artifactId("ART-TEST-002")
                .versionTag("1.25.1-RELEASE")
                .commitSha("a1b2c3d4e5f678901234567890abcdef12345678")
                .branch("main")
                .artifactPath("target/hyrrapp-1.25.1.jar")
                .artifactSizeBytes(85942100L)
                .checksumSha256("invalid-sha-checksum") // Not 64 hex chars
                .build();

        when(artifactRepository.existsByArtifactId("ART-TEST-002")).thenReturn(false);
        when(artifactRepository.existsByVersionTag("1.25.1-RELEASE")).thenReturn(false);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> deliveryService.registerArtifact(request));
        assertTrue(ex.getMessage().contains("Invalid SHA-256 checksum"));
    }

    @Test
    @DisplayName("INV-CICD-02: Registering artifact with invalid Git commit SHA format throws BadRequestException")
    void testRegisterArtifact_InvalidCommitSha_ThrowsBadRequest() {
        RegisterArtifactRequest request = RegisterArtifactRequest.builder()
                .artifactId("ART-TEST-003")
                .versionTag("1.25.2-RELEASE")
                .commitSha("invalid!sha*nothex") // Invalid characters
                .branch("main")
                .artifactPath("target/hyrrapp-1.25.2.jar")
                .artifactSizeBytes(85942100L)
                .checksumSha256("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .build();

        when(artifactRepository.existsByArtifactId("ART-TEST-003")).thenReturn(false);
        when(artifactRepository.existsByVersionTag("1.25.2-RELEASE")).thenReturn(false);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> deliveryService.registerArtifact(request));
        assertTrue(ex.getMessage().contains("Invalid Git commit SHA"));
    }

    @Test
    @DisplayName("INV-CICD-01: Triggering deployment with unvalidated artifact throws BadRequestException")
    void testTriggerDeployment_UnvalidatedArtifact_ThrowsBadRequest() {
        SupportDeliveryPipelineEntity pipeline = SupportDeliveryPipelineEntity.builder()
                .pipelineId("PIPE-STAGING")
                .name("Staging Pipeline")
                .targetEnvironment("STAGING")
                .enabled(true)
                .build();

        SupportBuildArtifactEntity failedArtifact = SupportBuildArtifactEntity.builder()
                .artifactId("ART-FAILED-001")
                .versionTag("1.25.3-SNAPSHOT")
                .status("FAILED_QUALITY_GATE")
                .build();

        TriggerDeploymentRequest request = TriggerDeploymentRequest.builder()
                .pipelineId("PIPE-STAGING")
                .artifactId("ART-FAILED-001")
                .build();

        when(pipelineRepository.findByPipelineId("PIPE-STAGING")).thenReturn(Optional.of(pipeline));
        when(artifactRepository.findByArtifactId("ART-FAILED-001")).thenReturn(Optional.of(failedArtifact));

        BadRequestException ex = assertThrows(BadRequestException.class, () -> deliveryService.triggerDeployment(request, "developer1"));
        assertTrue(ex.getMessage().contains("Quality Gate Failure (INV-CICD-01)"));
    }

    @Test
    @DisplayName("INV-CICD-06: Concurrency conflict detected when deployment already active on target environment")
    void testTriggerDeployment_ConcurrencyConflict_ThrowsBadRequest() {
        SupportDeliveryPipelineEntity pipeline = SupportDeliveryPipelineEntity.builder()
                .pipelineId("PIPE-STAGING")
                .name("Staging Pipeline")
                .targetEnvironment("STAGING")
                .enabled(true)
                .build();

        SupportBuildArtifactEntity validArtifact = SupportBuildArtifactEntity.builder()
                .artifactId("ART-VALID-001")
                .versionTag("1.25.4-RELEASE")
                .status("VALIDATED")
                .build();

        TriggerDeploymentRequest request = TriggerDeploymentRequest.builder()
                .pipelineId("PIPE-STAGING")
                .artifactId("ART-VALID-001")
                .build();

        when(pipelineRepository.findByPipelineId("PIPE-STAGING")).thenReturn(Optional.of(pipeline));
        when(artifactRepository.findByArtifactId("ART-VALID-001")).thenReturn(Optional.of(validArtifact));
        when(executionRepository.existsByTargetEnvironmentAndStatusIn("STAGING", List.of("IN_PROGRESS", "VERIFYING"))).thenReturn(true);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> deliveryService.triggerDeployment(request, "developer1"));
        assertTrue(ex.getMessage().contains("Concurrency Conflict (INV-CICD-06)"));
    }

    @Test
    @DisplayName("INV-CICD-03: Production deployment is queued for two-person approval")
    void testTriggerDeployment_ProductionRequiresApproval() {
        SupportDeliveryPipelineEntity prodPipeline = SupportDeliveryPipelineEntity.builder()
                .pipelineId("PIPE-PROD")
                .name("Production Pipeline")
                .targetEnvironment("PRODUCTION")
                .enabled(true)
                .build();

        SupportBuildArtifactEntity validArtifact = SupportBuildArtifactEntity.builder()
                .artifactId("ART-PROD-001")
                .versionTag("1.25.5-RELEASE")
                .status("VALIDATED")
                .build();

        TriggerDeploymentRequest request = TriggerDeploymentRequest.builder()
                .pipelineId("PIPE-PROD")
                .artifactId("ART-PROD-001")
                .build();

        when(pipelineRepository.findByPipelineId("PIPE-PROD")).thenReturn(Optional.of(prodPipeline));
        when(artifactRepository.findByArtifactId("ART-PROD-001")).thenReturn(Optional.of(validArtifact));
        when(executionRepository.existsByTargetEnvironmentAndStatusIn("PRODUCTION", List.of("IN_PROGRESS", "VERIFYING"))).thenReturn(false);
        when(executionRepository.save(any(SupportDeploymentExecutionEntity.class))).thenAnswer(i -> i.getArgument(0));

        DeploymentExecutionDto result = deliveryService.triggerDeployment(request, "initiator1");

        assertNotNull(result);
        assertEquals("QUEUED", result.getStatus());
        assertEquals("PRODUCTION", result.getTargetEnvironment());
        assertEquals("initiator1", result.getInitiatedBy());
        assertNull(result.getApprovedBy());
    }

    @Test
    @DisplayName("INV-CICD-03: Separation of duties prevents initiator from approving their own production release")
    void testApproveDeployment_SeparationOfDuties_ThrowsBadRequest() {
        SupportDeploymentExecutionEntity queuedExecution = SupportDeploymentExecutionEntity.builder()
                .deploymentId("DEP-PROD-001")
                .pipelineId("PIPE-PROD")
                .artifactId("ART-PROD-001")
                .targetEnvironment("PRODUCTION")
                .status("QUEUED")
                .initiatedBy("engineer_alice")
                .build();

        ApproveDeploymentRequest request = ApproveDeploymentRequest.builder()
                .approved(true)
                .notes("Self-approval attempt")
                .build();

        when(executionRepository.findByDeploymentId("DEP-PROD-001")).thenReturn(Optional.of(queuedExecution));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> deliveryService.approveDeployment("DEP-PROD-001", request, "engineer_alice"));
        assertTrue(ex.getMessage().contains("Separation of Duties Violation (INV-CICD-03)"));
    }

    @Test
    @DisplayName("INV-CICD-03 & INV-CICD-04: Independent approver approves production release and executes post-deployment verification")
    void testApproveDeployment_TwoPersonApproval_Success() {
        SupportDeploymentExecutionEntity queuedExecution = SupportDeploymentExecutionEntity.builder()
                .deploymentId("DEP-PROD-002")
                .pipelineId("PIPE-PROD")
                .artifactId("ART-PROD-002")
                .targetEnvironment("PRODUCTION")
                .status("QUEUED")
                .initiatedBy("engineer_alice")
                .correlationId("CORR-12345")
                .build();

        SupportBuildArtifactEntity artifact = SupportBuildArtifactEntity.builder()
                .artifactId("ART-PROD-002")
                .versionTag("1.25.6-RELEASE")
                .status("VALIDATED")
                .build();

        ApproveDeploymentRequest request = ApproveDeploymentRequest.builder()
                .approved(true)
                .notes("Approved after reviewing change verification checklist")
                .build();

        when(executionRepository.findByDeploymentId("DEP-PROD-002")).thenReturn(Optional.of(queuedExecution));
        when(artifactRepository.findByArtifactId("ART-PROD-002")).thenReturn(Optional.of(artifact));
        when(executionRepository.save(any(SupportDeploymentExecutionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(verificationRepository.save(any(SupportDeploymentVerificationEntity.class))).thenAnswer(i -> i.getArgument(0));

        DeploymentExecutionDto result = deliveryService.approveDeployment("DEP-PROD-002", request, "engineer_bob");

        assertNotNull(result);
        assertEquals("SUCCESSFUL", result.getStatus());
        assertEquals("engineer_alice", result.getInitiatedBy());
        assertEquals("engineer_bob", result.getApprovedBy());
        assertNotNull(result.getCompletedAt());
        verify(verificationRepository, times(1)).save(any(SupportDeploymentVerificationEntity.class));
    }

    @Test
    @DisplayName("INV-CICD-05: Controlled atomic rollback restores previous validated release cleanly")
    void testTriggerRollback_ControlledAtomicRollback_Success() {
        SupportDeploymentExecutionEntity prevSuccessful = SupportDeploymentExecutionEntity.builder()
                .deploymentId("DEP-PROD-PREV")
                .artifactId("ART-PREV-VALID")
                .targetEnvironment("PRODUCTION")
                .status("SUCCESSFUL")
                .completedAt(OffsetDateTime.now().minusHours(2))
                .build();

        SupportBuildArtifactEntity prevArtifact = SupportBuildArtifactEntity.builder()
                .artifactId("ART-PREV-VALID")
                .versionTag("1.25.0-RELEASE")
                .status("DEPLOYED")
                .build();

        TriggerRollbackRequest request = TriggerRollbackRequest.builder()
                .targetEnvironment("PRODUCTION")
                .reason("Elevated 5xx error rate detected on checkout flow")
                .build();

        when(executionRepository.existsByTargetEnvironmentAndStatusIn("PRODUCTION", List.of("IN_PROGRESS", "VERIFYING"))).thenReturn(false);
        when(executionRepository.findFirstByTargetEnvironmentAndStatusOrderByCompletedAtDesc("PRODUCTION", "SUCCESSFUL"))
                .thenReturn(Optional.of(prevSuccessful));
        when(artifactRepository.findByArtifactId("ART-PREV-VALID")).thenReturn(Optional.of(prevArtifact));
        when(executionRepository.save(any(SupportDeploymentExecutionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(verificationRepository.save(any(SupportDeploymentVerificationEntity.class))).thenAnswer(i -> i.getArgument(0));

        DeploymentExecutionDto rollbackResult = deliveryService.triggerRollback(request, "sre_oncall");

        assertNotNull(rollbackResult);
        assertEquals("ROLLED_BACK", rollbackResult.getStatus());
        assertEquals("PRODUCTION", rollbackResult.getTargetEnvironment());
        assertEquals("ART-PREV-VALID", rollbackResult.getRollbackTargetArtifactId());
        verify(verificationRepository, times(1)).save(any(SupportDeploymentVerificationEntity.class));
    }

    @Test
    @DisplayName("INV-CICD-07: Auditor Zero-Mutation Guard permits viewing dashboard but strictly denies mutation operations")
    void testSecurityEvaluator_AuditorZeroMutationGuard() {
        // Auditor can view dashboard
        assertTrue(securityEvaluator.canViewDeliveryDashboard(auditorPrincipal), "Auditor must be allowed to view delivery dashboard");

        // Auditor cannot mutate delivery state
        assertFalse(securityEvaluator.canManagePipelines(auditorPrincipal), "Auditor must NOT manage pipelines");
        assertFalse(securityEvaluator.canTriggerDeployment(auditorPrincipal), "Auditor must NOT trigger deployments");
        assertFalse(securityEvaluator.canApproveProductionDeployment(auditorPrincipal), "Auditor must NOT approve deployments");
        assertFalse(securityEvaluator.canTriggerRollback(auditorPrincipal), "Auditor must NOT trigger rollbacks");

        // DevOps/Admin can execute operations
        assertTrue(securityEvaluator.canViewDeliveryDashboard(adminPrincipal));
        assertTrue(securityEvaluator.canManagePipelines(adminPrincipal));
        assertTrue(securityEvaluator.canTriggerDeployment(adminPrincipal));
        assertTrue(securityEvaluator.canApproveProductionDeployment(adminPrincipal));
        assertTrue(securityEvaluator.canTriggerRollback(adminPrincipal));

        assertTrue(securityEvaluator.canManagePipelines(devopsPrincipal));
        assertTrue(securityEvaluator.canTriggerDeployment(devopsPrincipal));
        assertTrue(securityEvaluator.canTriggerRollback(devopsPrincipal));
    }
}

