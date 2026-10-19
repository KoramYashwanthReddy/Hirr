package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.permission.*;
import com.hyrrapp.modules.billing.permission.dto.*;
import com.hyrrapp.modules.billing.permission.repository.BillingPermissionAssignmentRepository;
import com.hyrrapp.modules.billing.permission.repository.BillingPermissionAuditLogRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 33: Role-Based Billing Permissions & Delegated Administration Tests")
class BillingPermissionsAndDelegatedAdministrationSecurityTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BillingPermissionAssignmentRepository assignmentRepository;

    @Mock
    private BillingPermissionAuditLogRepository auditLogRepository;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private Authentication auth;

    @InjectMocks
    private BillingPermissionServiceImpl billingPermissionService;

    private Company companyA;
    private Company companyB;
    private User ownerUser;
    private User adminUser;
    private User recruiterUser;
    private User foreignUser;
    private CompanyMember ownerMember;
    private CompanyMember adminMember;
    private CompanyMember recruiterMember;
    private CompanyMember foreignMember;

    @BeforeEach
    void setUp() {
        companyA = Company.builder().id(100L).name("Acme Corp").domain("acme.com").build();
        companyB = Company.builder().id(200L).name("Beta LLC").domain("beta.com").build();

        ownerUser = User.builder().id(1L).email("owner@acme.com").role(Role.COMPANY_OWNER).build();
        adminUser = User.builder().id(2L).email("admin@acme.com").role(Role.COMPANY_ADMIN).build();
        recruiterUser = User.builder().id(3L).email("recruiter@acme.com").role(Role.RECRUITER).build();
        foreignUser = User.builder().id(4L).email("user@beta.com").role(Role.USER).build();

        ownerMember = CompanyMember.builder()
                .id(10L)
                .company(companyA)
                .user(ownerUser)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        adminMember = CompanyMember.builder()
                .id(20L)
                .company(companyA)
                .user(adminUser)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        recruiterMember = CompanyMember.builder()
                .id(30L)
                .company(companyA)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        foreignMember = CompanyMember.builder()
                .id(40L)
                .company(companyB)
                .user(foreignUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
    }

    @Nested
    @DisplayName("1. Permission Catalog & Default Role Evaluation Tests")
    class CatalogAndDefaultRolesTests {

        @Test
        @DisplayName("Scenario A: Catalog exposes all standard fine-grained billing permissions")
        void testPermissionCatalog() {
            List<BillingPermissionCatalogItemDto> catalog = billingPermissionService.getPermissionCatalog();
            assertThat(catalog).isNotNull().hasSize(BillingPermission.values().length);

            Set<String> perms = catalog.stream().map(BillingPermissionCatalogItemDto::getPermission).collect(java.util.stream.Collectors.toSet());
            assertThat(perms).contains(
                    "BILLING_OVERVIEW_VIEW",
                    "BILLING_INVOICE_VIEW",
                    "BILLING_INVOICE_DOWNLOAD",
                    "BILLING_SUBSCRIPTION_CHANGE",
                    "BILLING_PERMISSIONS_MANAGE"
            );
        }

        @Test
        @DisplayName("Scenario B: Company Owner has all billing permissions by default")
        void testCompanyOwnerDefaultPermissions() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(ownerUser));
            when(billingOwnershipGuard.isPlatformAdmin(ownerUser)).thenReturn(false);
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 1L)).thenReturn(Optional.of(ownerMember));

            Set<BillingPermission> effective = billingPermissionService.resolveEffectivePermissions(100L, 1L);

            assertThat(effective).containsAll(EnumSet.allOf(BillingPermission.class));
            assertThat(billingPermissionService.hasPermission(100L, 1L, BillingPermission.BILLING_SUBSCRIPTION_CHANGE)).isTrue();
            assertThat(billingPermissionService.hasPermission(100L, 1L, BillingPermission.BILLING_PERMISSIONS_MANAGE)).isTrue();
        }

        @Test
        @DisplayName("Scenario C: Company Admin has standard view/contact permissions but lacks high-risk permissions")
        void testCompanyAdminDefaultPermissions() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(adminUser));
            when(billingOwnershipGuard.isPlatformAdmin(adminUser)).thenReturn(false);
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 2L)).thenReturn(Optional.of(adminMember));
            when(assignmentRepository.findByCompanyIdAndUserIdAndStatus(100L, 2L, BillingPermissionAssignmentStatus.ACTIVE))
                    .thenReturn(Collections.emptyList());

            Set<BillingPermission> effective = billingPermissionService.resolveEffectivePermissions(100L, 2L);

            assertThat(effective).contains(BillingPermission.BILLING_INVOICE_VIEW, BillingPermission.BILLING_INVOICE_DOWNLOAD);
            // High risk permissions NOT granted by default to Company Admin
            assertThat(effective).doesNotContain(BillingPermission.BILLING_SUBSCRIPTION_CANCEL);
            assertThat(effective).doesNotContain(BillingPermission.BILLING_PERMISSIONS_MANAGE);
            assertThat(effective).doesNotContain(BillingPermission.BILLING_ACCOUNT_OWNERSHIP_TRANSFER);
        }

        @Test
        @DisplayName("Scenario D: Recruiter / Member has zero billing permissions by default (default-deny)")
        void testRecruiterDefaultDeny() {
            when(userRepository.findById(3L)).thenReturn(Optional.of(recruiterUser));
            when(billingOwnershipGuard.isPlatformAdmin(recruiterUser)).thenReturn(false);
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 3L)).thenReturn(Optional.of(recruiterMember));
            when(assignmentRepository.findByCompanyIdAndUserIdAndStatus(100L, 3L, BillingPermissionAssignmentStatus.ACTIVE))
                    .thenReturn(Collections.emptyList());

            Set<BillingPermission> effective = billingPermissionService.resolveEffectivePermissions(100L, 3L);
            assertThat(effective).isEmpty();
            assertThat(billingPermissionService.hasPermission(100L, 3L, BillingPermission.BILLING_INVOICE_VIEW)).isFalse();
        }
    }

    @Nested
    @DisplayName("2. Delegated Permission Lifecycle & Least Privilege Tests")
    class DelegationLifecycleTests {

        @Test
        @DisplayName("Scenario A: Owner delegates invoice-view permissions to Recruiter; Recruiter can view invoices but cannot change subscription")
        void testDelegateInvoicePermissions() {
            // Setup Owner granting permissions
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(userRepository.findById(1L)).thenReturn(Optional.of(ownerUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 1L)).thenReturn(Optional.of(ownerMember));

            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(companyMemberRepository.findById(30L)).thenReturn(Optional.of(recruiterMember));
            when(assignmentRepository.save(any(BillingPermissionAssignmentEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            GrantBillingPermissionRequest grantReq = GrantBillingPermissionRequest.builder()
                    .companyMemberId(30L)
                    .permissions(Set.of(BillingPermission.BILLING_INVOICE_VIEW, BillingPermission.BILLING_INVOICE_DOWNLOAD))
                    .reason("Finance accounting delegate")
                    .build();

            List<BillingPermissionAssignmentDto> granted = billingPermissionService.grantPermissions(100L, grantReq, auth);

            assertThat(granted).hasSize(2);
            verify(assignmentRepository, times(2)).save(any(BillingPermissionAssignmentEntity.class));
            verify(auditLogRepository, times(2)).save(any(BillingPermissionAuditLogEntity.class));

            // Now evaluate Recruiter effective permissions
            when(userRepository.findById(3L)).thenReturn(Optional.of(recruiterUser));
            when(billingOwnershipGuard.isPlatformAdmin(recruiterUser)).thenReturn(false);
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 3L)).thenReturn(Optional.of(recruiterMember));

            BillingPermissionAssignmentEntity assign1 = BillingPermissionAssignmentEntity.builder()
                    .company(companyA)
                    .companyMember(recruiterMember)
                    .user(recruiterUser)
                    .permission(BillingPermission.BILLING_INVOICE_VIEW)
                    .status(BillingPermissionAssignmentStatus.ACTIVE)
                    .build();

            BillingPermissionAssignmentEntity assign2 = BillingPermissionAssignmentEntity.builder()
                    .company(companyA)
                    .companyMember(recruiterMember)
                    .user(recruiterUser)
                    .permission(BillingPermission.BILLING_INVOICE_DOWNLOAD)
                    .status(BillingPermissionAssignmentStatus.ACTIVE)
                    .build();

            when(assignmentRepository.findByCompanyIdAndUserIdAndStatus(100L, 3L, BillingPermissionAssignmentStatus.ACTIVE))
                    .thenReturn(List.of(assign1, assign2));

            Set<BillingPermission> effective = billingPermissionService.resolveEffectivePermissions(100L, 3L);

            // Permitted actions
            assertThat(effective).contains(BillingPermission.BILLING_INVOICE_VIEW, BillingPermission.BILLING_INVOICE_DOWNLOAD);

            // Unauthorized action check throws TenantAccessViolationException
            assertThatThrownBy(() -> billingPermissionService.assertPermission(100L, 3L, BillingPermission.BILLING_SUBSCRIPTION_CHANGE))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Missing required billing permission BILLING_SUBSCRIPTION_CHANGE");
        }

        @Test
        @DisplayName("Scenario B: Administrator cannot grant billing permissions to themselves (self-escalation defense)")
        void testSelfEscalationPrevention() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(userRepository.findById(1L)).thenReturn(Optional.of(ownerUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 1L)).thenReturn(Optional.of(ownerMember));
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(companyMemberRepository.findById(10L)).thenReturn(Optional.of(ownerMember));

            GrantBillingPermissionRequest req = GrantBillingPermissionRequest.builder()
                    .companyMemberId(10L)
                    .permissions(Set.of(BillingPermission.BILLING_SUBSCRIPTION_CHANGE))
                    .build();

            assertThatThrownBy(() -> billingPermissionService.grantPermissions(100L, req, auth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Privilege escalation prevented");
        }

        @Test
        @DisplayName("Scenario C: High-risk BILLING_ACCOUNT_OWNERSHIP_TRANSFER cannot be delegated")
        void testCannotDelegateOwnershipTransfer() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(userRepository.findById(1L)).thenReturn(Optional.of(ownerUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 1L)).thenReturn(Optional.of(ownerMember));
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(companyMemberRepository.findById(30L)).thenReturn(Optional.of(recruiterMember));

            GrantBillingPermissionRequest req = GrantBillingPermissionRequest.builder()
                    .companyMemberId(30L)
                    .permissions(Set.of(BillingPermission.BILLING_ACCOUNT_OWNERSHIP_TRANSFER))
                    .build();

            assertThatThrownBy(() -> billingPermissionService.grantPermissions(100L, req, auth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("BILLING_ACCOUNT_OWNERSHIP_TRANSFER cannot be delegated");
        }

        @Test
        @DisplayName("Scenario D: Expired delegated assignments are not active in effective permissions")
        void testExpiredAssignmentsNotEffective() {
            when(userRepository.findById(3L)).thenReturn(Optional.of(recruiterUser));
            when(billingOwnershipGuard.isPlatformAdmin(recruiterUser)).thenReturn(false);
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 3L)).thenReturn(Optional.of(recruiterMember));

            BillingPermissionAssignmentEntity expiredAssign = BillingPermissionAssignmentEntity.builder()
                    .company(companyA)
                    .companyMember(recruiterMember)
                    .user(recruiterUser)
                    .permission(BillingPermission.BILLING_INVOICE_VIEW)
                    .status(BillingPermissionAssignmentStatus.ACTIVE)
                    .expiresAt(LocalDateTime.now().minusHours(2)) // Expired 2 hours ago
                    .build();

            when(assignmentRepository.findByCompanyIdAndUserIdAndStatus(100L, 3L, BillingPermissionAssignmentStatus.ACTIVE))
                    .thenReturn(List.of(expiredAssign));

            Set<BillingPermission> effective = billingPermissionService.resolveEffectivePermissions(100L, 3L);
            assertThat(effective).isEmpty();
        }

        @Test
        @DisplayName("Scenario E: Revoked assignment immediately invalidates access and logs audit trail")
        void testRevocationLifecycle() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(userRepository.findById(1L)).thenReturn(Optional.of(ownerUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 1L)).thenReturn(Optional.of(ownerMember));

            BillingPermissionAssignmentEntity activeAssign = BillingPermissionAssignmentEntity.builder()
                    .id(501L)
                    .company(companyA)
                    .companyMember(recruiterMember)
                    .user(recruiterUser)
                    .permission(BillingPermission.BILLING_PAYMENT_HISTORY_VIEW)
                    .status(BillingPermissionAssignmentStatus.ACTIVE)
                    .build();

            when(assignmentRepository.findByIdAndCompanyId(501L, 100L)).thenReturn(Optional.of(activeAssign));

            RevokeBillingPermissionRequest revokeReq = RevokeBillingPermissionRequest.builder()
                    .reason("Audit cycle rotation")
                    .build();

            billingPermissionService.revokeAssignment(100L, 501L, revokeReq, auth);

            assertThat(activeAssign.getStatus()).isEqualTo(BillingPermissionAssignmentStatus.REVOKED);
            assertThat(activeAssign.getRevocationReason()).isEqualTo("Audit cycle rotation");
            verify(assignmentRepository).save(activeAssign);
            verify(auditLogRepository).save(any(BillingPermissionAuditLogEntity.class));
        }

        @Test
        @DisplayName("Scenario F: Member offboarding revokes all delegated billing permissions")
        void testOffboardingInvalidatesPermissions() {
            BillingPermissionAssignmentEntity a1 = BillingPermissionAssignmentEntity.builder()
                    .id(1L)
                    .company(companyA)
                    .companyMember(recruiterMember)
                    .user(recruiterUser)
                    .permission(BillingPermission.BILLING_INVOICE_VIEW)
                    .status(BillingPermissionAssignmentStatus.ACTIVE)
                    .build();

            when(assignmentRepository.findByCompanyMemberIdAndStatus(30L, BillingPermissionAssignmentStatus.ACTIVE))
                    .thenReturn(List.of(a1));

            billingPermissionService.invalidateMemberBillingPermissions(100L, 30L, "Employee departed");

            assertThat(a1.getStatus()).isEqualTo(BillingPermissionAssignmentStatus.REVOKED);
            verify(assignmentRepository).save(a1);
            verify(auditLogRepository).save(any(BillingPermissionAuditLogEntity.class));
        }
    }

    @Nested
    @DisplayName("3. Cross-Tenant Isolation Tests")
    class CrossTenantIsolationTests {

        @Test
        @DisplayName("Scenario A: Cannot delegate permissions for a member of another company")
        void testCannotDelegateForeignMember() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(userRepository.findById(1L)).thenReturn(Optional.of(ownerUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 1L)).thenReturn(Optional.of(ownerMember));
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(companyMemberRepository.findById(40L)).thenReturn(Optional.of(foreignMember));

            GrantBillingPermissionRequest req = GrantBillingPermissionRequest.builder()
                    .companyMemberId(40L)
                    .permissions(Set.of(BillingPermission.BILLING_INVOICE_VIEW))
                    .build();

            assertThatThrownBy(() -> billingPermissionService.grantPermissions(100L, req, auth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("does not belong to this organization");
        }

        @Test
        @DisplayName("Scenario B: Delegated permission in Company A does not grant access in Company B")
        void testCrossTenantPermissionIsolation() {
            when(userRepository.findById(3L)).thenReturn(Optional.of(recruiterUser));
            when(billingOwnershipGuard.isPlatformAdmin(recruiterUser)).thenReturn(false);
            // User is not a member of Company B
            when(companyMemberRepository.findByCompanyIdAndUserId(200L, 3L)).thenReturn(Optional.empty());

            Set<BillingPermission> permsInCompanyB = billingPermissionService.resolveEffectivePermissions(200L, 3L);
            assertThat(permsInCompanyB).isEmpty();

            assertThatThrownBy(() -> billingPermissionService.assertPermission(200L, 3L, BillingPermission.BILLING_INVOICE_VIEW))
                    .isInstanceOf(TenantAccessViolationException.class);
        }
    }

    @Nested
    @DisplayName("4. Platform Super Admin Oversight Tests")
    class SuperAdminOversightTests {

        @Test
        @DisplayName("Scenario A: Platform Admin has all permissions automatically")
        void testPlatformAdminAllPermissions() {
            User platformAdmin = User.builder().id(99L).email("super@hyrr.com").role(Role.ADMIN).build();
            when(userRepository.findById(99L)).thenReturn(Optional.of(platformAdmin));
            when(billingOwnershipGuard.isPlatformAdmin(platformAdmin)).thenReturn(true);

            Set<BillingPermission> perms = billingPermissionService.resolveEffectivePermissions(100L, 99L);
            assertThat(perms).containsAll(EnumSet.allOf(BillingPermission.class));
        }

        @Test
        @DisplayName("Scenario B: Super Admin can list delegates directory across organizations")
        void testSuperAdminDelegatesDirectory() {
            when(companyRepository.findAll(any(PageRequest.class)))
                    .thenReturn(new PageImpl<>(List.of(companyA)));

            BillingPermissionAssignmentEntity a1 = BillingPermissionAssignmentEntity.builder()
                    .company(companyA)
                    .companyMember(recruiterMember)
                    .user(recruiterUser)
                    .permission(BillingPermission.BILLING_INVOICE_VIEW)
                    .status(BillingPermissionAssignmentStatus.ACTIVE)
                    .build();

            when(assignmentRepository.findByCompanyIdAndStatus(100L, BillingPermissionAssignmentStatus.ACTIVE))
                    .thenReturn(List.of(a1));

            Page<SuperAdminBillingDelegateDto> directory = billingPermissionService.getSuperAdminDelegatesDirectory(null, null, PageRequest.of(0, 10));

            assertThat(directory).isNotNull();
            assertThat(directory.getContent()).hasSize(1);
            assertThat(directory.getContent().get(0).getUserEmail()).isEqualTo("recruiter@acme.com");
            assertThat(directory.getContent().get(0).getTotalActivePermissions()).isEqualTo(1);
        }
    }
}
