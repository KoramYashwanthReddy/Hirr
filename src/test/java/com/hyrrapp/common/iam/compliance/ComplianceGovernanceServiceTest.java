package com.hyrrapp.common.iam.compliance;

import com.hyrrapp.common.contract.governance.GovernanceEnrollmentRepository;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.certification.CertificationCampaignRepository;
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.risk.AccessRiskFindingRepository;
import com.hyrrapp.common.iam.sod.SodRuleRepository;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestRepository;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.processing.repository.ProcessingScheduledLockRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.compliance.ComplianceGovernanceModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ComplianceGovernanceServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-02T19:00:00Z");

    @Mock private CompliancePolicyRepository policies;
    @Mock private ComplianceControlRepository controls;
    @Mock private ComplianceEvidenceRepository evidenceRepo;
    @Mock private ComplianceAssessmentRepository assessments;
    @Mock private ComplianceAuditHistoryRepository history;
    @Mock private UserRepository users;
    @Mock private RoleRegistryService roleRegistry;
    @Mock private PermissionRegistryService permissionRegistry;
    @Mock private GovernanceEnrollmentRepository governanceEnrollments;
    @Mock private TemporalAccessRequestRepository temporalRequests;
    @Mock private PrivilegedSessionRepository pamSessions;
    @Mock private SodRuleRepository sodRules;
    @Mock private CertificationCampaignRepository certCampaigns;
    @Mock private AccessRiskFindingRepository riskFindings;
    @Mock private ProcessingOutboxEventRepository outboxEvents;
    @Mock private ProcessingScheduledLockRepository scheduledLocks;
    @Mock private TenantAuthorizationService tenantAuthorization;

    private ComplianceGovernanceService service;
    private UserPrincipal complianceAdmin;
    private UserPrincipal securityAdmin;
    private UserPrincipal auditAdmin;

    @BeforeEach
    void setUp() {
        service = new ComplianceGovernanceService(
                policies, controls, evidenceRepo, assessments, history, users,
                roleRegistry, permissionRegistry, governanceEnrollments, temporalRequests,
                pamSessions, sodRules, certCampaigns, riskFindings, outboxEvents,
                scheduledLocks, tenantAuthorization, Clock.fixed(NOW, ZoneOffset.UTC));
        complianceAdmin = UserPrincipal.builder().id(20L).email("comp@hyrr.local").role(Role.COMPLIANCE_ADMIN).enabled(true).build();
        securityAdmin = UserPrincipal.builder().id(21L).email("sec@hyrr.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        auditAdmin = UserPrincipal.builder().id(22L).email("audit@hyrr.local").role(Role.AUDIT_ADMIN).enabled(true).build();
    }

    @Test
    void policyApprovalRequiresIndependentReviewerAndAuditAdminIsReadOnly() {
        CompliancePolicyEntity draft = CompliancePolicyEntity.builder()
                .id(1L).policyCode("COMP_AC").title("Access Policy").policyVersion("1.0.0")
                .scopeType(ComplianceScopeType.PLATFORM).status(PolicyStatus.DRAFT).ownerId(20L).version(0L).build();
        when(policies.findByIdForUpdate(1L)).thenReturn(Optional.of(draft));
        when(policies.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(AccessDeniedException.class, () -> service.approvePolicy(1L, 0L, complianceAdmin));
        assertThrows(AccessDeniedException.class, () -> service.approvePolicy(1L, 0L, auditAdmin));

        PolicyResponse approved = service.approvePolicy(1L, 0L, securityAdmin);
        assertEquals(PolicyStatus.ACTIVE, approved.status());
        assertEquals(21L, approved.approvedBy());
    }

    @Test
    void automatedCollectionMarksUnverifiedIamRegistryIncomplete() {
        ComplianceControlEntity control = ComplianceControlEntity.builder()
                .id(10L).controlCode("CTRL-1").frameworkCode(FrameworkCode.ISO_27001).frameworkVersion("2022")
                .requirementRef("A.5.15").title("Access Control").description("Desc").controlDomain("IAM_ACCESS")
                .scopeType(ComplianceScopeType.PLATFORM).ownerId(20L).implementationState(ImplementationState.CONFIGURED).build();
        when(controls.findByIdForUpdate(10L)).thenReturn(Optional.of(control));
        when(roleRegistry.definitions()).thenReturn(List.of());
        when(permissionRegistry.definitions()).thenReturn(List.of());
        when(roleRegistry.policy()).thenReturn(new RoleRegistryDtos.Policy("1.0", "READ_ONLY", List.of(), List.of(), false, "NO_GO"));
        when(permissionRegistry.policy()).thenReturn(new PermissionRegistryModels.Policy("1.0", "READ_ONLY", false, false, List.of(), List.of("NO_GO")));
        when(evidenceRepo.save(any())).thenAnswer(inv -> {
            ComplianceEvidenceEntity e = inv.getArgument(0);
            e.setId(50L);
            return e;
        });

        EvidenceResponse ev = service.collectAutomatedEvidence(
                new CollectEvidenceRequest(10L, SourceModule.IAM_REGISTRY, 30), complianceAdmin);
        assertEquals(EvidenceStatus.INCOMPLETE, ev.evidenceStatus());
    }

    @Test
    void evidenceIntegrityTamperingBlocksValidationAndLegalHoldBlocksDeletion() throws Exception {
        ComplianceControlEntity control = ComplianceControlEntity.builder()
                .id(10L).controlCode("CTRL-1").frameworkCode(FrameworkCode.SOC_2).frameworkVersion("2017")
                .requirementRef("CC6.1").title("Logical Access").description("Desc").controlDomain("ACCESS")
                .scopeType(ComplianceScopeType.PLATFORM).ownerId(20L).build();
        ComplianceEvidenceEntity tampered = ComplianceEvidenceEntity.builder()
                .id(60L).evidenceCode("EVD-1").controlId(10L).collectionMode(CollectionMode.MANUAL_SUBMISSION)
                .sourceModule(SourceModule.MANUAL).provenanceRef("doc://1").payloadJson("{\"tampered\":true}")
                .sha256Digest("0000000000000000000000000000000000000000000000000000000000000000")
                .evidenceStatus(EvidenceStatus.COLLECTED).submittedBy(20L).legalHold(true).version(0L).build();

        when(evidenceRepo.findByIdForUpdate(60L)).thenReturn(Optional.of(tampered));
        when(controls.findById(10L)).thenReturn(Optional.of(control));

        // Self-certification blocked
        assertThrows(AccessDeniedException.class, () -> service.validateEvidence(
                60L, new ValidateEvidenceRequest(true, "self", 0L), complianceAdmin));

        // Integrity mismatch fails closed
        assertThrows(BadRequestException.class, () -> service.validateEvidence(
                60L, new ValidateEvidenceRequest(true, "check", 0L), securityAdmin));
        assertEquals(EvidenceStatus.FAILED, tampered.getEvidenceStatus());

        // Legal hold blocks deletion
        assertThrows(AccessDeniedException.class, () -> service.deleteEvidence(60L, securityAdmin));
    }

    @Test
    void assessmentFailsClosedWithoutValidatedEvidenceAndAllowsVerifiedWhenValid() throws Exception {
        ComplianceControlEntity control = ComplianceControlEntity.builder()
                .id(11L).controlCode("CTRL-DPDP").frameworkCode(FrameworkCode.DPDP_ACT).frameworkVersion("2023")
                .requirementRef("Sec-8").title("Safeguards").description("Desc").controlDomain("CERTIFICATION")
                .scopeType(ComplianceScopeType.PLATFORM).ownerId(20L)
                .implementationState(ImplementationState.IMPLEMENTED).build();

        when(controls.findByIdForUpdate(11L)).thenReturn(Optional.of(control));
        when(evidenceRepo.findByControlIdOrderByCollectedAtDescIdDesc(11L)).thenReturn(List.of());
        when(roleRegistry.policy()).thenReturn(new RoleRegistryDtos.Policy("1.0", "ACTIVE", List.of(), List.of(), true, "READY"));
        when(permissionRegistry.policy()).thenReturn(new PermissionRegistryModels.Policy("1.0", "ACTIVE", true, true, List.of(), List.of()));
        when(assessments.save(any())).thenAnswer(inv -> {
            ComplianceAssessmentEntity a = inv.getArgument(0);
            a.setId(99L);
            return a;
        });

        // Owner cannot self-assess
        assertThrows(AccessDeniedException.class, () -> service.assessControl(
                new AssessControlRequest(11L, EffectivenessStatus.EFFECTIVE, null, null, "k0"), complianceAdmin));

        // Missing evidence forces GAP_OPEN / UNVERIFIED
        AssessmentResponse gap = service.assessControl(
                new AssessControlRequest(11L, EffectivenessStatus.EFFECTIVE, null, null, "k1"), securityAdmin);
        assertEquals(AssessmentStatus.GAP_OPEN, gap.assessmentStatus());
        assertEquals(EffectivenessStatus.GAP_IDENTIFIED, gap.effectivenessResult());
        assertEquals(ImplementationState.UNVERIFIED, control.getImplementationState());

        // Validated fresh evidence allows EFFECTIVE / VERIFIED
        String payload = "{\"campaigns\":2}";
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] d = md.digest(payload.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : d) hex.append(String.format("%02x", b));

        ComplianceEvidenceEntity validEv = ComplianceEvidenceEntity.builder()
                .id(61L).evidenceCode("EVD-OK").controlId(11L).collectionMode(CollectionMode.AUTOMATED_IAM)
                .sourceModule(SourceModule.CERTIFICATION_M47).provenanceRef("iam://cert")
                .payloadJson(payload).sha256Digest(hex.toString()).evidenceStatus(EvidenceStatus.VALIDATED)
                .expiresAt(NOW.plusSeconds(3600)).build();
        when(evidenceRepo.findByControlIdOrderByCollectedAtDescIdDesc(11L)).thenReturn(List.of(validEv));

        AssessmentResponse verified = service.assessControl(
                new AssessControlRequest(11L, EffectivenessStatus.EFFECTIVE, null, null, "k2"), securityAdmin);
        assertEquals(AssessmentStatus.COMPLETED, verified.assessmentStatus());
        assertEquals(EffectivenessStatus.EFFECTIVE, verified.effectivenessResult());
        assertEquals(ImplementationState.VERIFIED, control.getImplementationState());
    }
}
