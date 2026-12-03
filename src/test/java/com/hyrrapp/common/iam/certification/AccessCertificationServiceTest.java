package com.hyrrapp.common.iam.certification;

import com.hyrrapp.common.contract.accessassignment.*;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.governance.GovernanceEnrollmentRepository;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityService;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.contract.rolehierarchy.RoleHierarchyService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.pam.PrivilegedSessionRepository;
import com.hyrrapp.common.iam.sod.SodModels.EnforcementMode;
import com.hyrrapp.common.iam.sod.SodModels.SodRuleStatus;
import com.hyrrapp.common.iam.sod.SodRuleEntity;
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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static com.hyrrapp.common.iam.certification.CertificationModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccessCertificationServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-02T17:00:00Z");

    @Mock private CertificationCampaignRepository campaigns;
    @Mock private CertificationItemRepository items;
    @Mock private CertificationHistoryRepository history;
    @Mock private UserRepository users;
    @Mock private CompanyMemberRepository companyMembers;
    @Mock private RoleAssignmentRepository roleAssignments;
    @Mock private PermissionGrantRepository permissionGrants;
    @Mock private AccessAssignmentAuditRepository assignmentAudit;
    @Mock private RoleHierarchyService roleHierarchy;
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

    private AtomicReference<Instant> clockNow;
    private AccessCertificationService service;
    private UserPrincipal admin;
    private UserPrincipal reviewer;
    private UserPrincipal targetPrincipal;

    @BeforeEach
    void setUp() {
        clockNow = new AtomicReference<>(NOW);
        Clock mutableClock = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return clockNow.get(); }
        };
        service = new AccessCertificationService(
                campaigns, items, history, users, companyMembers, roleAssignments, permissionGrants,
                assignmentAudit, roleHierarchy, temporalRequests, pamSessions, sodRules,
                permissionRegistry, roleRegistry, governanceEnrollments, grantAuthority,
                outboxEvents, scheduledLocks, tenantAuthorization, mutableClock);
        admin = UserPrincipal.builder().id(10L).email("admin@test.local").role(Role.ADMIN).enabled(true).build();
        reviewer = UserPrincipal.builder().id(20L).email("rev@test.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        targetPrincipal = UserPrincipal.builder().id(99L).email("target@test.local").role(Role.USER).enabled(true).build();
    }

    @Test
    void launchCapturesSnapshotsAndRevokeRemediatesAndBlocksSelfCertification() throws Exception {
        CertificationCampaignEntity camp = CertificationCampaignEntity.builder()
                .id(1L).campaignCode("CERT-1").title("Q4 Review").campaignType(CampaignType.PERIODIC)
                .scopeType(CertScopeType.COMPANY).tenantId(42L).status(CampaignStatus.DRAFT)
                .scheduledStartAt(NOW).dueAt(NOW.plusSeconds(86400)).createdBy(10L).version(0L).build();
        when(campaigns.findByIdForUpdate(1L)).thenReturn(Optional.of(camp));
        when(campaigns.findById(1L)).thenReturn(Optional.of(camp));
        when(campaigns.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(users.findById(20L)).thenReturn(Optional.of(User.builder().id(20L).enabled(true).active(true).deleted(false).build()));
        when(companyMembers.findByCompanyIdAndUserId(42L, 20L)).thenReturn(Optional.of(
                CompanyMember.builder().companyId(42L).userId(20L).status(CompanyMemberStatus.ACTIVE).build()));

        RoleAssignmentEntity role = RoleAssignmentEntity.builder().id(50L).principalId(99L).tenantId(42L)
                .canonicalRole("COMPANY:RECRUITER").status(AssignmentStatus.ACTIVE).securityRevision(1L).build();
        when(roleAssignments.findAll()).thenReturn(List.of(role));
        when(roleAssignments.findById(50L)).thenReturn(Optional.of(role));
        when(permissionGrants.findAll()).thenReturn(List.of());
        when(pamSessions.findAll()).thenReturn(List.of());

        CampaignResponse launched = service.launchCampaign(1L, new LaunchCampaignRequest(20L, 99L, 0L), admin);
        assertEquals(CampaignStatus.ACTIVE, launched.status());

        String digest = sha256("ROLE|50|99|COMPANY:RECRUITER|ACTIVE|1");
        CertificationItemEntity item = CertificationItemEntity.builder()
                .id(500L).campaignId(1L).principalId(99L).reviewerId(20L).tenantId(42L)
                .itemType(CertItemType.ROLE_ASSIGNMENT).sourceRecordId(50L).canonicalIdentifier("COMPANY:RECRUITER")
                .snapshotDigest(digest).snapshotCapturedAt(NOW).decision(ReviewDecision.UNREVIEWED).version(0L).build();
        when(items.findByIdForUpdate(500L)).thenReturn(Optional.of(item));
        when(items.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Self-certification rejected
        assertThrows(AccessDeniedException.class, () -> service.decideItem(
                500L, new ItemDecisionRequest(ReviewDecision.RETAIN, "Self retain", null, 0L), targetPrincipal));

        // Legitimate REVOKE triggers remediation and revokes underlying role assignment
        CertificationItemResponse revoked = service.decideItem(
                500L, new ItemDecisionRequest(ReviewDecision.REVOKE, "No longer needed", null, 0L), reviewer);
        assertEquals(ReviewDecision.REVOKE, revoked.decision());
        assertEquals(RemediationStatus.REMEDIATED, revoked.remediationStatus());
        assertEquals(AssignmentStatus.REVOKED, role.getStatus());
        verify(assignmentAudit).save(any());
    }

    @Test
    void detectsPostSnapshotDriftRejectsSodRetentionAndNeverAutoRetainsOnComplete() {
        CertificationCampaignEntity camp = CertificationCampaignEntity.builder()
                .id(2L).campaignCode("CERT-2").scopeType(CertScopeType.COMPANY).tenantId(42L)
                .status(CampaignStatus.ACTIVE).build();
        when(campaigns.findById(2L)).thenReturn(Optional.of(camp));
        when(campaigns.findByIdForUpdate(2L)).thenReturn(Optional.of(camp));

        // Complete with unreviewed items -> rejected (never auto-retains)
        when(items.countByCampaignIdAndDecision(2L, ReviewDecision.UNREVIEWED)).thenReturn(1L);
        assertThrows(BadRequestException.class, () -> service.completeCampaign(2L, admin));

        // Drift detection: underlying role mutated after snapshot
        RoleAssignmentEntity mutated = RoleAssignmentEntity.builder().id(51L).principalId(99L).tenantId(42L)
                .canonicalRole("COMPANY:RECRUITER").status(AssignmentStatus.ACTIVE).securityRevision(9L).build();
        when(roleAssignments.findById(51L)).thenReturn(Optional.of(mutated));

        CertificationItemEntity driftedItem = CertificationItemEntity.builder()
                .id(501L).campaignId(2L).principalId(99L).reviewerId(20L).tenantId(42L)
                .itemType(CertItemType.ROLE_ASSIGNMENT).sourceRecordId(51L).canonicalIdentifier("COMPANY:RECRUITER")
                .snapshotDigest("old-digest-before-mutation").snapshotCapturedAt(NOW).decision(ReviewDecision.UNREVIEWED).version(0L).build();
        when(items.findByIdForUpdate(501L)).thenReturn(Optional.of(driftedItem));
        assertThrows(BadRequestException.class, () -> service.decideItem(
                501L, new ItemDecisionRequest(ReviewDecision.RETAIN, "Try retain drifted", null, 0L), reviewer));
    }

    @Test
    void blocksProtectedPermissionRetentionAndSodConflictRetention() {
        CertificationCampaignEntity camp = CertificationCampaignEntity.builder()
                .id(3L).campaignCode("CERT-3").scopeType(CertScopeType.COMPANY).tenantId(42L)
                .status(CampaignStatus.ACTIVE).build();
        when(campaigns.findById(3L)).thenReturn(Optional.of(camp));

        CertificationItemEntity protectedItem = CertificationItemEntity.builder()
                .id(502L).campaignId(3L).principalId(99L).reviewerId(20L).tenantId(42L)
                .itemType(CertItemType.DIRECT_PERMISSION).protectedPermission(true)
                .canonicalIdentifier("iam.root.override").snapshotDigest("d").decision(ReviewDecision.UNREVIEWED).version(0L).build();
        when(items.findByIdForUpdate(502L)).thenReturn(Optional.of(protectedItem));
        assertThrows(AccessDeniedException.class, () -> service.decideItem(
                502L, new ItemDecisionRequest(ReviewDecision.RETAIN, "Retain protected", null, 0L), reviewer));

        CertificationItemEntity sodItem = CertificationItemEntity.builder()
                .id(503L).campaignId(3L).principalId(99L).reviewerId(20L).tenantId(42L)
                .itemType(CertItemType.DIRECT_PERMISSION).protectedPermission(false)
                .canonicalIdentifier("billing.approve").snapshotDigest("d").decision(ReviewDecision.UNREVIEWED).version(0L).build();
        when(items.findByIdForUpdate(503L)).thenReturn(Optional.of(sodItem));
        when(sodRules.findActiveApplicable(SodRuleStatus.ACTIVE, 42L)).thenReturn(List.of(
                SodRuleEntity.builder().ruleCode("SOD-FIN").subjectA("COMPANY:BILLING_ADMIN").subjectB("COMPANY:AUDIT_ADMIN").enforcementMode(EnforcementMode.BLOCK).build()));
        when(roleAssignments.findByPrincipalIdOrderByIdAsc(99L)).thenReturn(List.of(
                RoleAssignmentEntity.builder().canonicalRole("COMPANY:BILLING_ADMIN").status(AssignmentStatus.ACTIVE).build(),
                RoleAssignmentEntity.builder().canonicalRole("COMPANY:AUDIT_ADMIN").status(AssignmentStatus.ACTIVE).build()));
        assertThrows(BadRequestException.class, () -> service.decideItem(
                503L, new ItemDecisionRequest(ReviewDecision.RETAIN, "Retain SoD conflict", null, 0L), reviewer));
    }

    private String sha256(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    }
}
