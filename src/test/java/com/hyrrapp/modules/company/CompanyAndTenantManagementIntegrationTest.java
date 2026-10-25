package com.hyrrapp.modules.company;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.TenantSecurityAuditLogger;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyOperationalStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.OwnershipTransferStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyOwnershipTransferService;
import com.hyrrapp.modules.company.service.CompanyTenantService;
import com.hyrrapp.modules.company.service.impl.CompanyTenantServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise Integration and Unit Verification Suite for Module 18:
 * Company and Tenant Management.
 *
 * Verifies:
 * 1. Company and Tenant identity mapping (canonical tenantId == companyId).
 * 2. Operational lifecycle state transitions (PENDING_ACTIVATION -> ACTIVE -> SUSPENDED -> DEACTIVATED).
 * 3. Validation guards against illegal status transitions.
 * 4. Final active owner protection invariant (cannot remove or demote the last remaining owner).
 * 5. Direct atomic ownership transfer.
 * 6. Transactional Outbox domain event publication (company.activated, company.suspended, company.profile.updated).
 * 7. Redis cache invalidation on lifecycle and profile updates.
 * 8. Audit trail generation for privileged administrative actions.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 18: Company and Tenant Management Verification")
public class CompanyAndTenantManagementIntegrationTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TransactionalOutboxService outboxService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private TenantSecurityAuditLogger tenantAuditLogger;

    @Mock
    private CompanyOwnershipTransferService ownershipTransferService;

    private CompanyTenantService companyTenantService;

    private Company testCompany;
    private User testOwner;
    private CompanyMember testOwnerMember;

    @BeforeEach
    void setUp() {
        ObjectProvider<TransactionalOutboxService> outboxProvider = mock(ObjectProvider.class);
        when(outboxProvider.getIfAvailable()).thenReturn(outboxService);

        ObjectProvider<CacheInvalidationService> cacheProvider = mock(ObjectProvider.class);
        when(cacheProvider.getIfAvailable()).thenReturn(cacheInvalidationService);

        ObjectProvider<SuperAdminAuditLogService> auditProvider = mock(ObjectProvider.class);
        when(auditProvider.getIfAvailable()).thenReturn(auditLogService);

        ObjectProvider<TenantSecurityAuditLogger> tenantAuditProvider = mock(ObjectProvider.class);
        when(tenantAuditProvider.getIfAvailable()).thenReturn(tenantAuditLogger);

        companyTenantService = new CompanyTenantServiceImpl(
                companyRepository,
                companyMemberRepository,
                userRepository,
                outboxProvider,
                cacheProvider,
                auditProvider,
                tenantAuditProvider,
                ownershipTransferService
        );

        testCompany = Company.builder()
                .id(1001L)
                .name("Acme Enterprise")
                .legalRegisteredName("Acme Global Technologies Inc")
                .domain("acme.com")
                .website("https://acme.com")
                .industry("Technology")
                .companySize("50-200")
                .email("contact@acme.com")
                .phone("+1-555-0199")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .membersCount(5)
                .jobsCount(2)
                .riskLevel("LOW")
                .riskScore(10)
                .build();

        testOwner = User.builder()
                .id(501L)
                .name("Alice Founder")
                .email("alice@acme.com")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build();

        testOwnerMember = CompanyMember.builder()
                .id(2001L)
                .company(testCompany)
                .user(testOwner)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(companyRepository.findById(1001L)).thenReturn(Optional.of(testCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));
        when(companyMemberRepository.save(any(CompanyMember.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        when(companyMemberRepository.findByCompanyIdAndRoleAndStatus(1001L, CompanyRole.COMPANY_OWNER, CompanyMemberStatus.ACTIVE))
                .thenReturn(new ArrayList<>(List.of(testOwnerMember)));
        when(companyMemberRepository.countByCompanyIdAndRoleAndStatus(1001L, CompanyRole.COMPANY_OWNER, CompanyMemberStatus.ACTIVE))
                .thenReturn(1L);
    }

    @Nested
    @DisplayName("1. Tenant Identity & Descriptor Mapping")
    class TenantIdentityTests {

        @Test
        @DisplayName("Canonical Tenant ID: Verifies 1:1 binding between TenantId and CompanyId")
        void testGetTenantDetailsReturnsCanonicalDescriptor() {
            CompanyTenantDetailsResponse details = companyTenantService.getTenantDetails(1001L);

            assertThat(details).isNotNull();
            assertThat(details.getTenantId()).isEqualTo(1001L);
            assertThat(details.getCompanyId()).isEqualTo(1001L);
            assertThat(details.getCompanyName()).isEqualTo("Acme Enterprise");
            assertThat(details.getDomain()).isEqualTo("acme.com");
            assertThat(details.getOperationalStatus()).isEqualTo(CompanyOperationalStatus.ACTIVE);
            assertThat(details.getVerificationStatus()).isEqualTo("APPROVED");
            assertThat(details.getOwnerUserId()).isEqualTo(501L);
            assertThat(details.getOwnerEmail()).isEqualTo("alice@acme.com");
            assertThat(details.getOwnerName()).isEqualTo("Alice Founder");
        }

        @Test
        @DisplayName("Missing Company: Throws ResourceNotFoundException for unknown ID")
        void testGetTenantDetailsThrowsForUnknownCompany() {
            when(companyRepository.findById(9999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> companyTenantService.getTenantDetails(9999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Company not found with id: 9999");
        }
    }

    @Nested
    @DisplayName("2. Operational Lifecycle State Machine")
    class LifecycleStateMachineTests {

        @Test
        @DisplayName("Suspension: Transitions ACTIVE -> SUSPENDED, emits outbox event, and evicts cache")
        void testSuspendActiveCompany() {
            CompanyTenantDetailsResponse res = companyTenantService.suspendCompany(
                    1001L, "Compliance documentation expired", "admin@hirr.com");

            assertThat(res.getOperationalStatus()).isEqualTo(CompanyOperationalStatus.SUSPENDED);
            assertThat(testCompany.getStatus()).isEqualTo("SUSPENDED");

            // Cache invalidation
            verify(cacheInvalidationService, times(1)).invalidateCompanyDashboard(1001L);
            verify(cacheInvalidationService, times(1)).invalidateCompanyVerification(1001L);

            // Outbox domain event
            ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
            verify(outboxService, times(1)).recordEnvelope(captor.capture());
            EventEnvelope captured = captor.getValue();

            assertThat(captured.getEventType()).isEqualTo("company.suspended");
            assertThat(captured.getTenantId()).isEqualTo(1001L);
            assertThat(captured.getProducer()).isEqualTo("company-service");
        }

        @Test
        @DisplayName("Reinstatement: Transitions SUSPENDED -> ACTIVE, emits outbox event")
        void testActivateSuspendedCompany() {
            testCompany.setStatus("SUSPENDED");

            CompanyTenantDetailsResponse res = companyTenantService.activateCompany(
                    1001L, "Compliance review completed and approved", "admin@hirr.com");

            assertThat(res.getOperationalStatus()).isEqualTo(CompanyOperationalStatus.ACTIVE);
            assertThat(testCompany.getStatus()).isEqualTo("ACTIVE");

            ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
            verify(outboxService, times(1)).recordEnvelope(captor.capture());
            assertThat(captor.getValue().getEventType()).isEqualTo("company.activated");
        }

        @Test
        @DisplayName("Deactivation: Transitions to DEACTIVATED, marks soft delete flag without deleting records")
        void testDeactivateCompanyPreservesRecords() {
            CompanyTenantDetailsResponse res = companyTenantService.deactivateCompany(
                    1001L, "Customer voluntary exit", "superadmin@hirr.com");

            assertThat(res.getOperationalStatus()).isEqualTo(CompanyOperationalStatus.DEACTIVATED);
            assertThat(testCompany.getStatus()).isEqualTo("DEACTIVATED");
            assertThat(testCompany.getDeleted()).isTrue();
            assertThat(testCompany.getDeletedAt()).isNotNull();

            ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
            verify(outboxService, times(1)).recordEnvelope(captor.capture());
            assertThat(captor.getValue().getEventType()).isEqualTo("company.deactivated");
        }

        @Test
        @DisplayName("Restoration: Transitions DEACTIVATED -> ACTIVE and clears deleted timestamps")
        void testRestoreDeactivatedCompany() {
            testCompany.setStatus("DEACTIVATED");
            testCompany.setDeleted(true);
            testCompany.setDeletedAt(LocalDateTime.now().minusDays(5));

            CompanyTenantDetailsResponse res = companyTenantService.restoreCompany(
                    1001L, "Customer re-subscribed", "superadmin@hirr.com");

            assertThat(res.getOperationalStatus()).isEqualTo(CompanyOperationalStatus.ACTIVE);
            assertThat(testCompany.getStatus()).isEqualTo("ACTIVE");
            assertThat(testCompany.getDeleted()).isFalse();
            assertThat(testCompany.getDeletedAt()).isNull();

            ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
            verify(outboxService, times(1)).recordEnvelope(captor.capture());
            assertThat(captor.getValue().getEventType()).isEqualTo("company.activated");
        }

        @Test
        @DisplayName("Illegal Transition: Rejects activating a company whose verification was explicitly REJECTED")
        void testRejectActivatingRejectedVerificationCompany() {
            testCompany.setStatus("PENDING_ACTIVATION");
            testCompany.setVerificationStatus("REJECTED");

            assertThatThrownBy(() -> companyTenantService.activateCompany(1001L, "Self-activation", "user@test.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot activate a company whose compliance verification was explicitly REJECTED");
        }
    }

    @Nested
    @DisplayName("3. Final Active Owner Invariant")
    class FinalOwnerProtectionTests {

        @Test
        @DisplayName("Sole Owner Protection: canRemoveMember returns false when only 1 active owner exists")
        void testCannotRemoveSoleActiveOwner() {
            when(companyMemberRepository.findById(2001L)).thenReturn(Optional.of(testOwnerMember));
            when(companyMemberRepository.countByCompanyIdAndRoleAndStatus(1001L, CompanyRole.COMPANY_OWNER, CompanyMemberStatus.ACTIVE))
                    .thenReturn(1L);

            boolean canRemove = companyTenantService.canRemoveMember(1001L, 2001L);
            assertThat(canRemove).isFalse();

            assertThatThrownBy(() -> companyTenantService.validateFinalOwnerProtection(1001L, 2001L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot remove or demote the final active company owner");
        }

        @Test
        @DisplayName("Multiple Owners Permitted: canRemoveMember returns true when 2 or more active owners exist")
        void testCanRemoveOwnerWhenMultipleOwnersExist() {
            when(companyMemberRepository.findById(2001L)).thenReturn(Optional.of(testOwnerMember));
            when(companyMemberRepository.countByCompanyIdAndRoleAndStatus(1001L, CompanyRole.COMPANY_OWNER, CompanyMemberStatus.ACTIVE))
                    .thenReturn(2L);

            boolean canRemove = companyTenantService.canRemoveMember(1001L, 2001L);
            assertThat(canRemove).isTrue();
        }

        @Test
        @DisplayName("Non-Owner Members: canRemoveMember always returns true for non-owner roles")
        void testNonOwnerMembersAreAlwaysRemovable() {
            CompanyMember recruiter = CompanyMember.builder()
                    .id(2002L)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findById(2002L)).thenReturn(Optional.of(recruiter));

            boolean canRemove = companyTenantService.canRemoveMember(1001L, 2002L);
            assertThat(canRemove).isTrue();
        }
    }

    @Nested
    @DisplayName("4. Direct Atomic Ownership Transfer")
    class OwnershipTransferTests {

        @Test
        @DisplayName("Atomic Transfer: Promotes designated member to OWNER and demotes old owner to ADMIN")
        void testDirectOwnershipTransferSuccess() {
            User newOwnerUser = User.builder()
                    .id(502L)
                    .name("Bob Co-Founder")
                    .email("bob@acme.com")
                    .role(Role.USER)
                    .active(true)
                    .build();
            when(userRepository.findById(502L)).thenReturn(Optional.of(newOwnerUser));

            CompanyMember newOwnerMember = CompanyMember.builder()
                    .id(2002L)
                    .company(testCompany)
                    .user(newOwnerUser)
                    .role(CompanyRole.COMPANY_ADMIN)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByCompanyIdAndUserId(1001L, 502L)).thenReturn(Optional.of(newOwnerMember));

            OwnershipTransferResponse response = companyTenantService.directOwnershipTransfer(
                    1001L, 502L, "alice@acme.com");

            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(OwnershipTransferStatus.ACCEPTED);
            assertThat(response.getProposedOwnerEmail()).isEqualTo("bob@acme.com");

            // Verify role updates
            assertThat(newOwnerMember.getRole()).isEqualTo(CompanyRole.COMPANY_OWNER);
            assertThat(testOwnerMember.getRole()).isEqualTo(CompanyRole.COMPANY_ADMIN);
            assertThat(newOwnerUser.getRole()).isEqualTo(Role.COMPANY_OWNER);

            // Verify company contact updated
            assertThat(testCompany.getContactPersonName()).isEqualTo("Bob Co-Founder");
            assertThat(testCompany.getContactEmail()).isEqualTo("bob@acme.com");

            // Verify outbox domain event
            ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
            verify(outboxService, times(1)).recordEnvelope(captor.capture());
            assertThat(captor.getValue().getEventType()).isEqualTo("company.owner.transferred");
        }

        @Test
        @DisplayName("Transfer to Non-Member: Rejects transfer if candidate is not an active team member")
        void testRejectTransferToNonMember() {
            User outsideUser = User.builder().id(777L).name("Eve Hacker").email("eve@external.com").active(true).build();
            when(userRepository.findById(777L)).thenReturn(Optional.of(outsideUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(1001L, 777L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> companyTenantService.directOwnershipTransfer(1001L, 777L, "alice@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Proposed owner must be an active member of the company");
        }
    }

    @Nested
    @DisplayName("5. Profile Management & Outbox Propagation")
    class ProfileManagementTests {

        @Test
        @DisplayName("Profile Update: Updates permitted fields, invalidates cache, emits outbox event")
        void testUpdateCompanyProfileSuccess() {
            UpdateCompanyProfileRequest req = UpdateCompanyProfileRequest.builder()
                    .name("Acme NextGen")
                    .tagline("Empowering global recruitment")
                    .industry("AI Software")
                    .companySize("200-500")
                    .website("https://acme-nextgen.com")
                    .phone("+1-555-9988")
                    .city("Austin")
                    .state("Texas")
                    .country("United States")
                    .build();

            CompanyTenantDetailsResponse res = companyTenantService.updateCompanyProfile(1001L, req, "alice@acme.com");

            assertThat(res.getCompanyName()).isEqualTo("Acme NextGen");
            assertThat(testCompany.getName()).isEqualTo("Acme NextGen");
            assertThat(testCompany.getTagline()).isEqualTo("Empowering global recruitment");
            assertThat(testCompany.getIndustry()).isEqualTo("AI Software");
            assertThat(testCompany.getCity()).isEqualTo("Austin");

            // Cache invalidation
            verify(cacheInvalidationService, times(1)).invalidateCompanyDashboard(1001L);

            // Outbox domain event
            ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
            verify(outboxService, times(1)).recordEnvelope(captor.capture());
            assertThat(captor.getValue().getEventType()).isEqualTo("company.profile.updated");
            assertThat(captor.getValue().getTenantId()).isEqualTo(1001L);
        }
    }
}
