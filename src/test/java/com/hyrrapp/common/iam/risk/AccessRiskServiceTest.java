package com.hyrrapp.common.iam.risk;

import com.hyrrapp.common.contract.accessassignment.*;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentRepository;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityService;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.sod.SodRuleRepository;
import com.hyrrapp.common.iam.temporal.TemporalAccessRequestRepository;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import com.hyrrapp.common.processing.repository.ProcessingScheduledLockRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static com.hyrrapp.common.iam.risk.AccessRiskModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccessRiskServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-02T18:00:00Z");

    @Mock private RiskDetectionPolicyRepository policies;
    @Mock private AccessRiskScanRepository scans;
    @Mock private AccessRiskFindingRepository findings;
    @Mock private AccessRiskHistoryRepository history;
    @Mock private UserRepository users;
    @Mock private CompanyMemberRepository companyMembers;
    @Mock private RoleAssignmentRepository roleAssignments;
    @Mock private PermissionGrantRepository permissionGrants;
    @Mock private AccessAssignmentAuditRepository assignmentAudit;
    @Mock private TemporalAccessRequestRepository temporalRequests;
    @Mock private PrivilegedSessionRepository pamSessions;
    @Mock private SodRuleRepository sodRules;
    @Mock private PermissionRegistryService permissionRegistry;
    @Mock private RoleRegistryService roleRegistry;
    @Mock private GovernanceEnrollmentRepository governanceEnrollments;
    @Mock private GrantAuthorityService grantAuthority;
    @Mock private ProcessingOutboxEventRepository outboxEvents;
    @Mock private ProcessingScheduledLockRepository scheduledLocks;
    @Mock private TenantAuthorizationService tenantAuthorization;

    private AccessRiskService service;
    private UserPrincipal securityAdmin;
    private UserPrincipal secondSecurityAdmin;
    private UserPrincipal auditAdmin;

    @BeforeEach
    void setUp() {
        service = new AccessRiskService(
                policies, scans, findings, history, users, companyMembers,
                roleAssignments, permissionGrants, assignmentAudit, temporalRequests,
                pamSessions, sodRules, permissionRegistry, roleRegistry,
                governanceEnrollments, grantAuthority,
                outboxEvents, scheduledLocks, tenantAuthorization,
                Clock.fixed(NOW, ZoneOffset.UTC));
        securityAdmin = UserPrincipal.builder().id(10L).email("sec1@hyrr.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        secondSecurityAdmin = UserPrincipal.builder().id(11L).email("sec2@hyrr.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        auditAdmin = UserPrincipal.builder().id(12L).email("audit@hyrr.local").role(Role.AUDIT_ADMIN).enabled(true).build();
    }

    @Test
    void createPolicyRequiresExplicitThresholdsAndDisablesAutoRemediation() {
        assertThrows(BadRequestException.class, () -> service.createPolicy(
                new CreateRiskPolicyRequest("POL_INACT", RiskCategory.INACTIVE_ACCOUNT, RiskSeverity.MEDIUM,
                        RiskScopeType.PLATFORM, null, null, null, true, true),
                securityAdmin));

        when(policies.save(any())).thenAnswer(inv -> {
            RiskDetectionPolicyEntity e = inv.getArgument(0);
            e.setId(1L);
            return e;
        });

        RiskPolicyResponse created = service.createPolicy(
                new CreateRiskPolicyRequest("pol_inact_90", RiskCategory.INACTIVE_ACCOUNT, RiskSeverity.HIGH,
                        RiskScopeType.PLATFORM, null, 90, null, true, true),
                securityAdmin);

        assertEquals("POL_INACT_90", created.policyCode());
        assertFalse(created.autoRemediationEnabled());
        assertTrue(created.requireIndependentApproval());
        verify(history).save(any());
    }

    @Test
    void scanDetectsExpiredTerminatedAndDistinguishesInsufficientTelemetry() {
        RiskDetectionPolicyEntity unusedPolicy = RiskDetectionPolicyEntity.builder()
                .id(1L).policyCode("POL_UNUSED").riskCategory(RiskCategory.UNUSED_PERMISSION)
                .severity(RiskSeverity.MEDIUM).scopeType(RiskScopeType.COMPANY).tenantId(42L).build();
        RiskDetectionPolicyEntity inactivePolicy = RiskDetectionPolicyEntity.builder()
                .id(2L).policyCode("POL_INACTIVE").riskCategory(RiskCategory.INACTIVE_ACCOUNT)
                .severity(RiskSeverity.MEDIUM).scopeType(RiskScopeType.COMPANY).tenantId(42L)
                .inactivityDays(90).excludeServiceAccounts(true).build();

        when(policies.findActiveApplicable(PolicyStatus.ACTIVE, 42L)).thenReturn(List.of(unusedPolicy, inactivePolicy));
        when(roleRegistry.definitions()).thenReturn(List.of(
                new RoleRegistryDtos.RoleDefinition("COMPANY:RECRUITER", "RECRUITER", "COMPANY",
                        "COMPANY", "TENANT", "HUMAN", "IMPLEMENTED_UNVERIFIED", "test")));
        when(permissionRegistry.definitions()).thenReturn(List.of(
                new PermissionRegistryModels.PermissionDefinition(
                        "JOB:WRITE", "JOB", "WRITE", "Write jobs", "JOB", "WRITE", "Jobs",
                        PermissionRegistryModels.SourceType.VERIFIED_PERMISSION,
                        List.of(PermissionRegistryModels.ScopeType.COMPANY),
                        List.of(PermissionRegistryModels.PrincipalType.HUMAN),
                        PermissionRegistryModels.Sensitivity.STANDARD,
                        true, true, PermissionRegistryModels.Status.REGISTERED, "test")));
        when(governanceEnrollments.findAll()).thenReturn(List.of());
        when(sodRules.findActiveApplicable(any(), eq(42L))).thenReturn(List.of());
        when(temporalRequests.findAll()).thenReturn(List.of());
        when(pamSessions.findAll()).thenReturn(List.of());

        User svcUser = User.builder().id(101L).email("svc-worker@hyrr.local").active(true).deleted(false).role(Role.USER).build();
        User terminatedUser = User.builder().id(102L).email("former@hyrr.local").active(true).deleted(false).role(Role.USER).build();

        when(users.findById(101L)).thenReturn(Optional.of(svcUser));
        when(users.findById(102L)).thenReturn(Optional.of(terminatedUser));
        when(companyMembers.findByCompanyIdAndUserId(42L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().status(CompanyMemberStatus.ACTIVE).build()));
        when(companyMembers.findByCompanyIdAndUserId(42L, 102L))
                .thenReturn(Optional.of(CompanyMember.builder().status(CompanyMemberStatus.SUSPENDED).build()));

        RoleAssignmentEntity svcRole = RoleAssignmentEntity.builder()
                .id(501L).principalId(101L).tenantId(42L).canonicalRole("COMPANY:RECRUITER")
                .status(AssignmentStatus.ACTIVE).build();
        RoleAssignmentEntity expiredTerminatedRole = RoleAssignmentEntity.builder()
                .id(502L).principalId(102L).tenantId(42L).canonicalRole("COMPANY:RECRUITER")
                .status(AssignmentStatus.ACTIVE).expiresAt(NOW.minusSeconds(3600)).build();
        PermissionGrantEntity grant = PermissionGrantEntity.builder()
                .id(601L).principalId(101L).tenantId(42L).canonicalPermission("JOB:WRITE")
                .status(AssignmentStatus.ACTIVE).build();

        when(roleAssignments.findAll()).thenReturn(List.of(svcRole, expiredTerminatedRole));
        when(permissionGrants.findAll()).thenReturn(List.of(grant));

        when(scans.save(any())).thenAnswer(inv -> {
            AccessRiskScanEntity s = inv.getArgument(0);
            if (s.getId() == null) s.setId(900L);
            return s;
        });

        List<AccessRiskFindingEntity> savedFindings = new ArrayList<>();
        AtomicLong idSeq = new AtomicLong(1L);
        when(findings.existsByFindingFingerprintAndStatusIn(any(), any())).thenReturn(false);
        when(findings.save(any())).thenAnswer(inv -> {
            AccessRiskFindingEntity f = inv.getArgument(0);
            if (f.getId() == null) f.setId(idSeq.getAndIncrement());
            savedFindings.add(f);
            return f;
        });

        ScanResponse result = service.runScan(new RunScanRequest(RiskScopeType.COMPANY, 42L, "scan-1"), securityAdmin);

        assertEquals(ScanStatus.COMPLETED, result.status());
        assertEquals(4, result.findingsDetected());
        assertTrue(savedFindings.stream().anyMatch(f -> f.getRiskCategory() == RiskCategory.EXPIRED_STALE_AUTHORITY));
        assertTrue(savedFindings.stream().anyMatch(f -> f.getRiskCategory() == RiskCategory.TERMINATED_MEMBERSHIP));
        assertTrue(savedFindings.stream().anyMatch(f -> f.getRiskCategory() == RiskCategory.UNUSED_PERMISSION
                && f.getTelemetryStatus() == TelemetryStatus.INSUFFICIENT_TELEMETRY
                && f.getStatus() == FindingStatus.SUSPECTED));
        assertTrue(savedFindings.stream().anyMatch(f -> f.getRiskCategory() == RiskCategory.INACTIVE_ACCOUNT
                && f.getPrincipalId().equals(102L)
                && f.getTelemetryStatus() == TelemetryStatus.INSUFFICIENT_TELEMETRY
                && f.getStatus() == FindingStatus.SUSPECTED));
        assertFalse(savedFindings.stream().anyMatch(f -> f.getRiskCategory() == RiskCategory.INACTIVE_ACCOUNT
                && f.getPrincipalId().equals(101L)), "Service accounts must be excluded from inactivity detection");
    }

    @Test
    void remediationRequiresApprovalAndMakerCheckerSeparationAndWritesAudit() {
        AccessRiskFindingEntity finding = AccessRiskFindingEntity.builder()
                .id(77L).scanId(900L).riskCategory(RiskCategory.EXPIRED_STALE_AUTHORITY)
                .severity(RiskSeverity.HIGH).principalId(102L).tenantId(42L)
                .targetType("ROLE_ASSIGNMENT").sourceRecordId(502L).canonicalIdentifier("COMPANY:RECRUITER")
                .telemetryStatus(TelemetryStatus.SUFFICIENT).evidenceJson("{}")
                .recommendedAction("Revoke").status(FindingStatus.VERIFIED).version(1L).build();
        RoleAssignmentEntity ra = RoleAssignmentEntity.builder()
                .id(502L).principalId(102L).tenantId(42L).canonicalRole("COMPANY:RECRUITER")
                .status(AssignmentStatus.ACTIVE).build();

        when(findings.findByIdForUpdate(77L)).thenReturn(Optional.of(finding));
        when(findings.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(roleAssignments.findById(502L)).thenReturn(Optional.of(ra));

        // Cannot execute before approval
        assertThrows(BadRequestException.class, () -> service.executeRemediation(
                77L, new FindingActionRequest("Execute", null, 1L), securityAdmin));

        FindingResponse approved = service.approveRemediation(
                77L, new FindingActionRequest("Approved after verification", null, 1L), securityAdmin);
        assertEquals(FindingStatus.REMEDIATION_APPROVED, approved.status());

        // Same approver cannot execute (maker-checker)
        assertThrows(BadRequestException.class, () -> service.executeRemediation(
                77L, new FindingActionRequest("Self-execute", null, 1L), securityAdmin));

        FindingResponse remediated = service.executeRemediation(
                77L, new FindingActionRequest("Revoked expired assignment", null, 1L), secondSecurityAdmin);
        assertEquals(FindingStatus.REMEDIATED, remediated.status());
        assertEquals(AssignmentStatus.REVOKED, ra.getStatus());
        verify(assignmentAudit).save(any());
        verify(outboxEvents).save(any());
    }

    @Test
    void auditAdminBlockedFromMutationsAndInsufficientTelemetryBlockedFromDirectApproval() {
        assertThrows(AccessDeniedException.class, () -> service.runScan(
                new RunScanRequest(RiskScopeType.PLATFORM, null, "audit-scan"), auditAdmin));

        AccessRiskFindingEntity unverifiedTelemetry = AccessRiskFindingEntity.builder()
                .id(88L).scanId(900L).riskCategory(RiskCategory.UNUSED_PERMISSION)
                .severity(RiskSeverity.MEDIUM).principalId(101L).tenantId(42L)
                .targetType("PERMISSION_GRANT").sourceRecordId(601L).canonicalIdentifier("JOB:WRITE")
                .telemetryStatus(TelemetryStatus.INSUFFICIENT_TELEMETRY).evidenceJson("{}")
                .recommendedAction("Verify").status(FindingStatus.SUSPECTED).version(0L).build();

        when(findings.findByIdForUpdate(88L)).thenReturn(Optional.of(unverifiedTelemetry));
        assertThrows(BadRequestException.class, () -> service.requestRemediation(
                88L, new FindingActionRequest("Skip verification", null, 0L), securityAdmin));
    }
}
