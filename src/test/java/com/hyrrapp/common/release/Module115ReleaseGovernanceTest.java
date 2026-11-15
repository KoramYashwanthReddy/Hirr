package com.hyrrapp.common.release;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.release.dto.*;
import com.hyrrapp.common.release.entity.SupportReleaseAuditEventEntity;
import com.hyrrapp.common.release.entity.SupportReleaseDefinitionEntity;
import com.hyrrapp.common.release.entity.SupportReleaseDeploymentEntity;
import com.hyrrapp.common.release.entity.SupportReleaseRollbackEntity;
import com.hyrrapp.common.release.repository.SupportReleaseAuditRepository;
import com.hyrrapp.common.release.repository.SupportReleaseDefinitionRepository;
import com.hyrrapp.common.release.repository.SupportReleaseDeploymentRepository;
import com.hyrrapp.common.release.repository.SupportReleaseRollbackRepository;
import com.hyrrapp.common.release.service.impl.SupportReleaseGovernanceServiceImpl;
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
class Module115ReleaseGovernanceTest {

    @Mock
    private SupportReleaseDefinitionRepository releaseDefinitionRepository;

    @Mock
    private SupportReleaseDeploymentRepository deploymentRepository;

    @Mock
    private SupportReleaseRollbackRepository rollbackRepository;

    @Mock
    private SupportReleaseAuditRepository auditRepository;

    @Mock
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    private SupportReleaseGovernanceServiceImpl releaseGovernanceService;
    private SupportSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal srePrincipal;

    @BeforeEach
    void setUp() {
        releaseGovernanceService = new SupportReleaseGovernanceServiceImpl(
                releaseDefinitionRepository,
                deploymentRepository,
                rollbackRepository,
                auditRepository,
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

        srePrincipal = UserPrincipal.builder()
                .id(3L)
                .email("sre-lead@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SRE"), new SimpleGrantedAuthority("ROLE_RELEASE_MANAGER")))
                .build();
    }

    @Test
    @DisplayName("INV-REL-01 & INV-REL-02: Create Release Definition with SemVer, Commit SHA and Immutable SHA-256 Digest")
    void testAuthoritativeReleaseDefinitionAndProvenance_Success() {
        CreateReleaseRequest request = CreateReleaseRequest.builder()
                .version("2.14.0")
                .commitSha("a1b2c3d4e5f60011223344556677889900aabbcc")
                .buildArtifactDigest("sha256:e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .targetEnvironment("PRODUCTION")
                .deploymentStrategy("ROLLING")
                .changeSummary("Production feature release with verified provenance")
                .automatedTestsPassed(true)
                .contractCompatible(true)
                .dbMigrationCompatible(true)
                .build();

        when(releaseDefinitionRepository.save(any(SupportReleaseDefinitionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReleaseDefinitionDto result = releaseGovernanceService.createRelease(request, "sre-lead");

        assertNotNull(result);
        assertTrue(result.getReleaseId().startsWith("REL-"));
        assertEquals("2.14.0", result.getVersion());
        assertEquals("PRODUCTION", result.getTargetEnvironment());
        assertEquals("sha256:e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", result.getBuildArtifactDigest());
        assertEquals("CREATED", result.getStatus());

        // Verify audit event recorded (INV-REL-08)
        verify(auditRepository, times(1)).save(any(SupportReleaseAuditEventEntity.class));
    }

    @Test
    @DisplayName("INV-REL-01 & INV-REL-02: Enforce SemVer, Commit SHA and Digest Regex Validation")
    void testSemVerAndDigestValidation_ThrowsExceptionWhenInvalid() {
        // Invalid SemVer
        CreateReleaseRequest badVersion = CreateReleaseRequest.builder()
                .version("v2_invalid")
                .commitSha("a1b2c3d4e5f60011223344556677889900aabbcc")
                .buildArtifactDigest("sha256:e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .targetEnvironment("STAGING")
                .changeSummary("Test")
                .build();
        assertThrows(IllegalArgumentException.class, () -> releaseGovernanceService.createRelease(badVersion, "sre"));

        // Invalid Commit SHA
        CreateReleaseRequest badCommit = CreateReleaseRequest.builder()
                .version("2.14.0")
                .commitSha("xyz")
                .buildArtifactDigest("sha256:e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .targetEnvironment("STAGING")
                .changeSummary("Test")
                .build();
        assertThrows(IllegalArgumentException.class, () -> releaseGovernanceService.createRelease(badCommit, "sre"));

        // Invalid Artifact Digest (missing sha256: prefix or not 64 hex)
        CreateReleaseRequest badDigest = CreateReleaseRequest.builder()
                .version("2.14.0")
                .commitSha("a1b2c3d4e5f60011223344556677889900aabbcc")
                .buildArtifactDigest("md5:123456")
                .targetEnvironment("STAGING")
                .changeSummary("Test")
                .build();
        assertThrows(IllegalArgumentException.class, () -> releaseGovernanceService.createRelease(badDigest, "sre"));
    }

    @Test
    @DisplayName("INV-REL-03: Pre-Deployment Readiness Gates Evaluate to Overall Ready When All Checks Pass")
    void testPreDeploymentReadinessGates_AllPassed() {
        SupportReleaseDefinitionEntity release = SupportReleaseDefinitionEntity.builder()
                .releaseId("REL-TEST-001")
                .releaseVersion("2.14.0")
                .targetEnvironment("STAGING")
                .artifactDigest("sha256:e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .status("READY_FOR_APPROVAL")
                .approvedBy("sre-lead")
                .automatedTestsPassed(true)
                .contractCompatible(true)
                .databaseCompatibilityStatus("COMPATIBLE")
                .build();

        when(releaseDefinitionRepository.findByReleaseId("REL-TEST-001")).thenReturn(Optional.of(release));

        ReleaseReadinessEvaluationDto eval = releaseGovernanceService.evaluateReadiness("REL-TEST-001");

        assertNotNull(eval);
        assertTrue(eval.isOverallReady());
        assertTrue(eval.isBuildIntegrityValid());
        assertTrue(eval.isAutomatedTestsPassed());
        assertTrue(eval.isContractCompatible());
        assertTrue(eval.isDbMigrationCompatible());
        assertTrue(eval.isApprovalSatisfied());
        assertTrue(eval.getBlockingReasons().isEmpty());
    }

    @Test
    @DisplayName("INV-REL-03: Pre-Deployment Readiness Gates Block Deployment When Tests or Contracts Fail")
    void testPreDeploymentReadinessGates_FailsWhenTestsOrContractFail() {
        SupportReleaseDefinitionEntity release = SupportReleaseDefinitionEntity.builder()
                .releaseId("REL-TEST-FAIL")
                .releaseVersion("2.14.0")
                .targetEnvironment("STAGING")
                .artifactDigest("sha256:e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .status("CREATED")
                .automatedTestsPassed(false)
                .contractCompatible(false)
                .databaseCompatibilityStatus("COMPATIBLE")
                .build();

        when(releaseDefinitionRepository.findByReleaseId("REL-TEST-FAIL")).thenReturn(Optional.of(release));

        ReleaseReadinessEvaluationDto eval = releaseGovernanceService.evaluateReadiness("REL-TEST-FAIL");

        assertNotNull(eval);
        assertFalse(eval.isOverallReady());
        assertFalse(eval.isAutomatedTestsPassed());
        assertFalse(eval.isContractCompatible());
        assertFalse(eval.getBlockingReasons().isEmpty());
    }

    @Test
    @DisplayName("INV-REL-04: Multi-Environment Production Authorization Requires Two Distinct Approvers")
    void testProductionDeploymentAuthorization_RequiresTwoDistinctApprovers() {
        SupportReleaseDefinitionEntity release = SupportReleaseDefinitionEntity.builder()
                .releaseId("REL-PROD-001")
                .releaseVersion("2.14.0")
                .targetEnvironment("PRODUCTION")
                .artifactDigest("sha256:e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .status("CREATED")
                .build();

        when(releaseDefinitionRepository.findByReleaseId("REL-PROD-001")).thenReturn(Optional.of(release));
        when(releaseDefinitionRepository.save(any(SupportReleaseDefinitionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        // Missing twoPersonApprover for PRODUCTION
        ApproveReleaseRequest singleApprover = ApproveReleaseRequest.builder()
                .approver("sre-lead")
                .twoPersonApprover(null)
                .build();
        assertThrows(IllegalArgumentException.class, () -> releaseGovernanceService.approveRelease("REL-PROD-001", singleApprover, "sre-lead"));

        // Identical approver and twoPersonApprover (Separation of duties violation)
        ApproveReleaseRequest identicalApprover = ApproveReleaseRequest.builder()
                .approver("sre-lead")
                .twoPersonApprover("sre-lead")
                .build();
        assertThrows(IllegalArgumentException.class, () -> releaseGovernanceService.approveRelease("REL-PROD-001", identicalApprover, "sre-lead"));

        // Valid two distinct approvers
        ApproveReleaseRequest validTwoPerson = ApproveReleaseRequest.builder()
                .approver("sre-lead")
                .twoPersonApprover("vp-engineering")
                .notes("Production release signoff")
                .build();
        ReleaseDefinitionDto approved = releaseGovernanceService.approveRelease("REL-PROD-001", validTwoPerson, "sre-lead");

        assertEquals("APPROVED", approved.getStatus());
        assertEquals("sre-lead", approved.getApprovedBy());
        assertEquals("vp-engineering", approved.getTwoPersonApprover());
    }

    @Test
    @DisplayName("INV-REL-04: Non-Production Deployment Authorization Allows Single Approver")
    void testNonProductionDeploymentAuthorization_AllowsSingleApprover() {
        SupportReleaseDefinitionEntity release = SupportReleaseDefinitionEntity.builder()
                .releaseId("REL-STAGING-001")
                .releaseVersion("2.14.0")
                .targetEnvironment("STAGING")
                .status("CREATED")
                .build();

        when(releaseDefinitionRepository.findByReleaseId("REL-STAGING-001")).thenReturn(Optional.of(release));
        when(releaseDefinitionRepository.save(any(SupportReleaseDefinitionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ApproveReleaseRequest request = ApproveReleaseRequest.builder()
                .approver("staging-qa-lead")
                .build();
        ReleaseDefinitionDto approved = releaseGovernanceService.approveRelease("REL-STAGING-001", request, "staging-qa-lead");

        assertEquals("APPROVED", approved.getStatus());
        assertEquals("staging-qa-lead", approved.getApprovedBy());
        assertNull(approved.getTwoPersonApprover());
    }

    @Test
    @DisplayName("INV-REL-05: Deployment Execution Tracks Health Verification and Smoke Testing")
    void testDeploymentExecutionAndHealthVerification_Success() {
        SupportReleaseDefinitionEntity release = SupportReleaseDefinitionEntity.builder()
                .releaseId("REL-PROD-DEPLOY")
                .releaseVersion("2.14.0")
                .targetEnvironment("PRODUCTION")
                .artifactDigest("sha256:e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .status("APPROVED")
                .approvedBy("sre-lead")
                .twoPersonApprover("vp-engineering")
                .automatedTestsPassed(true)
                .contractCompatible(true)
                .databaseCompatibilityStatus("COMPATIBLE")
                .build();

        when(releaseDefinitionRepository.findByReleaseId("REL-PROD-DEPLOY")).thenReturn(Optional.of(release));
        when(deploymentRepository.save(any(SupportReleaseDeploymentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(releaseDefinitionRepository.save(any(SupportReleaseDefinitionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        TriggerDeploymentRequest deployReq = TriggerDeploymentRequest.builder()
                .strategy("ROLLING")
                .forceDeploy(false)
                .skipSmokeTests(false)
                .notes("Production rolling deployment")
                .build();

        DeploymentExecutionDto execution = releaseGovernanceService.executeDeployment("REL-PROD-DEPLOY", deployReq, "sre-runner");

        assertNotNull(execution);
        assertEquals("SUCCEEDED", execution.getStatus());
        assertEquals("HEALTHY", execution.getHealthCheckStatus());
        assertEquals("PASSED", execution.getSmokeTestStatus());
        assertTrue(execution.getExecutionLogs().contains("/actuator/health/readiness"));
        assertEquals("VERIFIED_HEALTHY", release.getStatus());
    }

    @Test
    @DisplayName("INV-REL-06: Decoupled Rollback Assessment Evaluates Database Compatibility")
    void testRollbackEligibilityAssessment_DecoupledDbSchemaCheck() {
        SupportReleaseDefinitionEntity currentRelease = SupportReleaseDefinitionEntity.builder()
                .releaseId("REL-PROD-v2.14.0")
                .releaseVersion("2.14.0")
                .previousReleaseId("REL-PROD-v2.13.0")
                .targetEnvironment("PRODUCTION")
                .databaseCompatibilityStatus("COMPATIBLE")
                .build();

        SupportReleaseDefinitionEntity previousRelease = SupportReleaseDefinitionEntity.builder()
                .releaseId("REL-PROD-v2.13.0")
                .releaseVersion("2.13.0")
                .targetEnvironment("PRODUCTION")
                .artifactDigest("sha256:1111222233334444555566667777888899990000aaaabbbbccccddddeeeeffff")
                .build();

        when(releaseDefinitionRepository.findByReleaseId("REL-PROD-v2.14.0")).thenReturn(Optional.of(currentRelease));
        when(releaseDefinitionRepository.findByReleaseId("REL-PROD-v2.13.0")).thenReturn(Optional.of(previousRelease));

        // Compatible DB
        RollbackEligibilityDto eligible = releaseGovernanceService.assessRollbackEligibility("REL-PROD-v2.14.0");
        assertTrue(eligible.isEligible());
        assertEquals("ELIGIBLE", eligible.getStatus());

        // Incompatible DB (destructive schema change)
        currentRelease.setDatabaseCompatibilityStatus("INCOMPATIBLE");
        RollbackEligibilityDto blocked = releaseGovernanceService.assessRollbackEligibility("REL-PROD-v2.14.0");
        assertFalse(blocked.isEligible());
        assertEquals("BLOCKED_DB_INCOMPATIBLE", blocked.getStatus());
    }

    @Test
    @DisplayName("INV-REL-06: Atomic Rollback Execution Restores Prior Binary with Two-Person Authorization")
    void testAtomicRollbackExecution_TwoPersonProductionApprovalAndStateRestoration() {
        SupportReleaseDefinitionEntity currentRelease = SupportReleaseDefinitionEntity.builder()
                .releaseId("REL-PROD-CURRENT")
                .releaseVersion("2.14.0")
                .previousReleaseId("REL-PROD-PREV")
                .targetEnvironment("PRODUCTION")
                .databaseCompatibilityStatus("COMPATIBLE")
                .status("VERIFIED_HEALTHY")
                .build();

        SupportReleaseDefinitionEntity prevRelease = SupportReleaseDefinitionEntity.builder()
                .releaseId("REL-PROD-PREV")
                .releaseVersion("2.13.0")
                .targetEnvironment("PRODUCTION")
                .artifactDigest("sha256:1111222233334444555566667777888899990000aaaabbbbccccddddeeeeffff")
                .status("ROLLED_BACK")
                .build();

        when(releaseDefinitionRepository.findByReleaseId("REL-PROD-CURRENT")).thenReturn(Optional.of(currentRelease));
        when(releaseDefinitionRepository.findByReleaseId("REL-PROD-PREV")).thenReturn(Optional.of(prevRelease));
        when(rollbackRepository.save(any(SupportReleaseRollbackEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        TriggerRollbackRequest rollbackReq = TriggerRollbackRequest.builder()
                .targetReleaseId("REL-PROD-PREV")
                .rollbackReason("Latency spike detected in payment service")
                .authorizer("sre-lead")
                .twoPersonAuthorizer("sre-director")
                .build();

        ReleaseRollbackDto rollback = releaseGovernanceService.executeRollback("REL-PROD-CURRENT", rollbackReq, "sre-lead");

        assertNotNull(rollback);
        assertEquals("COMPLETED", rollback.getExecutionStatus());
        assertEquals("HEALTHY", rollback.getHealthPostRollback());
        assertEquals("ROLLED_BACK", currentRelease.getStatus());
        assertEquals("VERIFIED_HEALTHY", prevRelease.getStatus());
    }

    @Test
    @DisplayName("INV-REL-07 & INV-REL-08: Enforce Auditor Zero-Mutation Guard and Audit Event Trail")
    void testAuditorZeroMutationGuard_AndAuditLogging() {
        // Auditor principal can view release dashboard
        assertTrue(securityEvaluator.canViewReleaseDashboard(auditorPrincipal));

        // Auditor principal cannot mutate releases, deployments, or rollbacks
        assertFalse(securityEvaluator.canManageReleases(auditorPrincipal));
        assertFalse(securityEvaluator.canApproveRelease(auditorPrincipal));
        assertFalse(securityEvaluator.canExecuteDeployment(auditorPrincipal));
        assertFalse(securityEvaluator.canTriggerReleaseRollback(auditorPrincipal));

        // Admin & SRE principals have permissions
        assertTrue(securityEvaluator.canManageReleases(adminPrincipal));
        assertTrue(securityEvaluator.canApproveRelease(srePrincipal));
        assertTrue(securityEvaluator.canExecuteDeployment(srePrincipal));
        assertTrue(securityEvaluator.canTriggerReleaseRollback(srePrincipal));

        // Audit Trail Retrieval (INV-REL-08)
        SupportReleaseAuditEventEntity audit1 = SupportReleaseAuditEventEntity.builder()
                .auditId("AUD-001")
                .releaseId("REL-001")
                .eventType("RELEASE_CREATED")
                .actor("admin")
                .details("Release definition created")
                .timestamp(OffsetDateTime.now())
                .build();

        when(auditRepository.findByReleaseIdOrderByTimestampDesc("REL-001")).thenReturn(List.of(audit1));
        List<ReleaseAuditDto> auditTrail = releaseGovernanceService.getAuditEvents("REL-001");
        assertEquals(1, auditTrail.size());
        assertEquals("AUD-001", auditTrail.get(0).getAuditId());
    }
}

