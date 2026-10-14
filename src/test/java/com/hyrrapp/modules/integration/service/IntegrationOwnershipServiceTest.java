package com.hyrrapp.modules.integration.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.integration.dto.IntegrationOwnershipDto;
import com.hyrrapp.modules.integration.dto.TransferOwnershipRequest;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.*;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.impl.IntegrationOwnershipServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationOwnershipServiceTest {

    @Mock
    private IntegrationInstanceRepository instanceRepository;

    @Mock
    private IntegrationActivityLogRepository activityLogRepository;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private UserRepository userRepository;

    private IntegrationOwnershipService ownershipService;

    private UserPrincipal platformAdminPrincipal;
    private UserPrincipal companyOwnerPrincipal;
    private UserPrincipal regularUserPrincipal;

    private Company companyA;
    private Company companyB;

    @BeforeEach
    void setUp() {
        ownershipService = new IntegrationOwnershipServiceImpl(
                instanceRepository,
                activityLogRepository,
                authorizationService,
                companyRepository,
                companyMemberRepository,
                userRepository
        );

        User superAdmin = User.builder().id(1L).email("superadmin@hyrrapp.com").role(Role.SUPER_ADMIN).active(true).build();
        platformAdminPrincipal = UserPrincipal.create(superAdmin);

        User companyOwner = User.builder().id(2L).email("owner@acme.com").role(Role.USER).active(true).build();
        companyOwnerPrincipal = UserPrincipal.create(companyOwner);

        User regularUser = User.builder().id(3L).email("dev@gmail.com").role(Role.USER).active(true).build();
        regularUserPrincipal = UserPrincipal.create(regularUser);

        companyA = Company.builder().id(101L).name("Acme Corp").status("ACTIVE").deleted(false).build();
        companyB = Company.builder().id(202L).name("Beta Logistics").status("ACTIVE").deleted(false).build();
    }

    // ==========================================
    // 1. INVARIANT VALIDATION TESTS
    // ==========================================

    @Test
    @DisplayName("Company scope with null companyId violates invariants")
    void testCompanyScopeNullCompanyIdViolatesInvariants() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .scope(IntegrationScope.COMPANY)
                .companyId(null)
                .build();

        assertThatThrownBy(() -> ownershipService.validateInvariants(inst))
                .isInstanceOf(OwnershipInvariantException.class)
                .hasMessageContaining("must reference a non-null companyId");
    }

    @Test
    @DisplayName("Company scope with personal userId violates invariants")
    void testCompanyScopeWithUserIdViolatesInvariants() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .userId(5L)
                .build();

        assertThatThrownBy(() -> ownershipService.validateInvariants(inst))
                .isInstanceOf(OwnershipInvariantException.class)
                .hasMessageContaining("must not contain a personal userId");
    }

    @Test
    @DisplayName("Personal scope with null userId violates invariants")
    void testPersonalScopeNullUserIdViolatesInvariants() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .scope(IntegrationScope.PERSONAL_USER)
                .userId(null)
                .build();

        assertThatThrownBy(() -> ownershipService.validateInvariants(inst))
                .isInstanceOf(OwnershipInvariantException.class)
                .hasMessageContaining("must reference a non-null userId");
    }

    @Test
    @DisplayName("Personal scope with companyId violates invariants")
    void testPersonalScopeWithCompanyIdViolatesInvariants() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .scope(IntegrationScope.PERSONAL_USER)
                .userId(3L)
                .companyId(101L)
                .build();

        assertThatThrownBy(() -> ownershipService.validateInvariants(inst))
                .isInstanceOf(OwnershipInvariantException.class)
                .hasMessageContaining("must not contain a companyId");
    }

    @Test
    @DisplayName("Platform scope with companyId or userId violates invariants")
    void testPlatformScopeWithTenantRefViolatesInvariants() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .scope(IntegrationScope.PLATFORM)
                .companyId(101L)
                .build();

        assertThatThrownBy(() -> ownershipService.validateInvariants(inst))
                .isInstanceOf(OwnershipInvariantException.class)
                .hasMessageContaining("must not be bound to individual companyId or userId");
    }

    // ==========================================
    // 2. TENANT ISOLATION & ACCESS CONTROL TESTS
    // ==========================================

    @Test
    @DisplayName("Cross-company access attempt returns 404 (zero information leakage)")
    void testCrossCompanyAccessDeniedWithNotFound() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(99L)
                .scope(IntegrationScope.COMPANY)
                .companyId(202L) // Owned by Beta
                .build();

        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 202L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ownershipService.verifyAccess(companyOwnerPrincipal, inst, IntegrationCapability.VIEW_DETAILS))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Integration instance not found");
    }

    @Test
    @DisplayName("Mutating integration on deleted company is blocked with OwnershipViolationException")
    void testDeletedCompanyBlocked() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(100L)
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .build();

        Company deletedCompany = Company.builder().id(101L).name("Acme Corp").status("DELETED").deleted(true).build();
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().status(CompanyMemberStatus.ACTIVE).build()));
        when(companyRepository.findById(101L)).thenReturn(Optional.of(deletedCompany));

        assertThatThrownBy(() -> ownershipService.verifyAccess(companyOwnerPrincipal, inst, IntegrationCapability.CONFIGURE_INTEGRATION))
                .isInstanceOf(OwnershipViolationException.class)
                .hasMessageContaining("is deleted");
    }

    @Test
    @DisplayName("Mutating integration on suspended company is blocked with OwnershipViolationException")
    void testSuspendedCompanyMutationBlocked() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(101L)
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .build();

        Company suspendedCompany = Company.builder().id(101L).name("Acme Corp").status("SUSPENDED").deleted(false).build();
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().status(CompanyMemberStatus.ACTIVE).build()));
        when(companyRepository.findById(101L)).thenReturn(Optional.of(suspendedCompany));

        assertThatThrownBy(() -> ownershipService.verifyAccess(companyOwnerPrincipal, inst, IntegrationCapability.CONFIGURE_INTEGRATION))
                .isInstanceOf(OwnershipViolationException.class)
                .hasMessageContaining("is suspended");
    }

    @Test
    @DisplayName("Reading ownership metadata on suspended company is permitted for audit review")
    void testSuspendedCompanyReadPermitted() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(102L)
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .build();

        Company suspendedCompany = Company.builder().id(101L).name("Acme Corp").status("SUSPENDED").deleted(false).build();
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().status(CompanyMemberStatus.ACTIVE).build()));
        when(companyRepository.findById(101L)).thenReturn(Optional.of(suspendedCompany));
        when(authorizationService.hasCapability(companyOwnerPrincipal, IntegrationCapability.VIEW_OWNERSHIP_METADATA, IntegrationScope.COMPANY, 101L))
                .thenReturn(true);

        ownershipService.verifyAccess(companyOwnerPrincipal, inst, IntegrationCapability.VIEW_OWNERSHIP_METADATA);
        // Does not throw
    }

    // ==========================================
    // 3. OWNERSHIP TRANSFER TESTS
    // ==========================================

    @Test
    @DisplayName("Platform Admin successfully transfers company integration to another company")
    void testPlatformAdminTransfersCompanyOwnership() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(301L)
                .providerId("slack")
                .name("Acme Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .build();

        when(instanceRepository.findById(301L)).thenReturn(Optional.of(inst));
        when(companyRepository.findById(202L)).thenReturn(Optional.of(companyB));
        when(instanceRepository.save(any(IntegrationInstance.class))).thenAnswer(inv -> inv.getArgument(0));

        TransferOwnershipRequest req = TransferOwnershipRequest.builder()
                .targetScope(IntegrationScope.COMPANY)
                .targetCompanyId(202L)
                .reason("Corporate merger of Acme into Beta")
                .build();

        IntegrationOwnershipDto result = ownershipService.transferOwnership(platformAdminPrincipal, 301L, req);

        assertThat(result.getScope()).isEqualTo(IntegrationScope.COMPANY);
        assertThat(result.getCompanyId()).isEqualTo(202L);
        assertThat(result.isInvariantsValid()).isTrue();

        verify(activityLogRepository).save(any(IntegrationActivityLog.class));
    }

    @Test
    @DisplayName("Unauthorized user cannot transfer personal integration to another user")
    void testUserCannotTransferToAnotherUser() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(401L)
                .scope(IntegrationScope.PERSONAL_USER)
                .userId(3L) // Belongs to dev@gmail.com
                .build();

        when(instanceRepository.findById(401L)).thenReturn(Optional.of(inst));
        when(authorizationService.hasCapability(regularUserPrincipal, IntegrationCapability.TRANSFER_OWNERSHIP, IntegrationScope.PERSONAL_USER, null))
                .thenReturn(true);
        when(userRepository.findById(99L)).thenReturn(Optional.of(User.builder().id(99L).active(true).build()));

        TransferOwnershipRequest req = TransferOwnershipRequest.builder()
                .targetScope(IntegrationScope.PERSONAL_USER)
                .targetUserId(99L) // Trying to assign to another user
                .build();

        assertThatThrownBy(() -> ownershipService.transferOwnership(regularUserPrincipal, 401L, req))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("cannot transfer integration ownership to another user");
    }

    @Test
    @DisplayName("Non-platform admin cannot transfer integration to PLATFORM scope")
    void testNonAdminCannotTransferToPlatformScope() {
        IntegrationInstance inst = IntegrationInstance.builder()
                .id(501L)
                .scope(IntegrationScope.COMPANY)
                .companyId(101L)
                .build();

        when(instanceRepository.findById(501L)).thenReturn(Optional.of(inst));
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().status(CompanyMemberStatus.ACTIVE).build()));
        when(companyRepository.findById(101L)).thenReturn(Optional.of(companyA));
        when(authorizationService.hasCapability(companyOwnerPrincipal, IntegrationCapability.TRANSFER_OWNERSHIP, IntegrationScope.COMPANY, 101L))
                .thenReturn(true);

        TransferOwnershipRequest req = TransferOwnershipRequest.builder()
                .targetScope(IntegrationScope.PLATFORM)
                .build();

        assertThatThrownBy(() -> ownershipService.transferOwnership(companyOwnerPrincipal, 501L, req))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Only platform administrators can transfer integrations to PLATFORM scope");
    }
}
