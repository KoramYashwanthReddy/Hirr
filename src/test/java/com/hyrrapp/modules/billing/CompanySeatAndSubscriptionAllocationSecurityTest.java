package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.seat.*;
import com.hyrrapp.modules.billing.seat.dto.*;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationHistoryRepository;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatPolicyRepository;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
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
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 32: Company Seats, Members & Subscription Allocation Engine Tests")
class CompanySeatAndSubscriptionAllocationSecurityTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyInvitationRepository companyInvitationRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private CompanySeatPolicyRepository seatPolicyRepository;

    @Mock
    private CompanySeatAllocationRepository seatAllocationRepository;

    @Mock
    private CompanySeatAllocationHistoryRepository seatAllocationHistoryRepository;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private UserRepository userRepository;

    @Mock
    private Authentication auth;

    @InjectMocks
    private CompanySeatServiceImpl companySeatService;

    private Company companyA;
    private Company companyB;
    private User ownerUser;
    private User adminUser;
    private User memberUser1;
    private User memberUser2;
    private CompanyMember companyMember1;
    private CompanyMember companyMember2;
    private SubscriptionPlanEntity proPlan;
    private SubscriptionPlanEntity enterprisePlan;
    private SubscriptionEntity activeSub;

    @BeforeEach
    void setUp() {
        companyA = Company.builder().id(100L).name("Acme Corp").domain("acme.com").expectedRecruiters(3).build();
        companyB = Company.builder().id(200L).name("Beta LLC").domain("beta.com").expectedRecruiters(1).build();

        ownerUser = User.builder().id(1L).email("owner@acme.com").firstName("Alice").lastName("Owner").build();
        adminUser = User.builder().id(2L).email("admin@acme.com").firstName("Bob").lastName("Admin").build();
        memberUser1 = User.builder().id(3L).email("recruiter1@acme.com").firstName("Charlie").lastName("Recruiter").build();
        memberUser2 = User.builder().id(4L).email("recruiter2@acme.com").firstName("David").lastName("Recruiter").build();

        companyMember1 = CompanyMember.builder()
                .id(10L)
                .company(companyA)
                .user(memberUser1)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        companyMember2 = CompanyMember.builder()
                .id(20L)
                .company(companyA)
                .user(memberUser2)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        proPlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .name("Pro Tier")
                .code("pro-annual")
                .build();

        enterprisePlan = SubscriptionPlanEntity.builder()
                .id(2L)
                .name("Enterprise Tier")
                .code("enterprise-unlimited")
                .build();

        activeSub = SubscriptionEntity.builder()
                .id(50L)
                .companyId(100L)
                .planId(1L)
                .status(SubscriptionStatus.ACTIVE)
                .build();
    }

    @Nested
    @DisplayName("1. Authoritative Seat Inventory Tests")
    class SeatInventoryTests {

        @Test
        @DisplayName("Scenario A: Organization with remaining capacity and pro plan (10 seats)")
        void testInventoryWithRemainingCapacity() {
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(seatPolicyRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(billingAccountRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(subscriptionRepository.findByCompanyIdAndStatus(100L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(activeSub));
            when(planRepository.findById(1L)).thenReturn(Optional.of(proPlan));
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.ALLOCATED)).thenReturn(3L);
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.SUSPENDED)).thenReturn(0L);
            when(companyInvitationRepository.findByCompanyIdAndStatus(100L, InvitationStatus.PENDING)).thenReturn(Collections.emptyList());

            CompanySeatInventoryDto inventory = companySeatService.getSeatInventory(100L, auth);

            assertThat(inventory).isNotNull();
            assertThat(inventory.getTotalSeats()).isEqualTo(10);
            assertThat(inventory.getAllocatedSeats()).isEqualTo(3);
            assertThat(inventory.getReservedSeats()).isEqualTo(0);
            assertThat(inventory.getAvailableSeats()).isEqualTo(7);
            assertThat(inventory.isOverAllocated()).isFalse();
            assertThat(inventory.getUtilizationPercentage()).isEqualTo(30.0);
            verify(billingOwnershipGuard).assertCanAccessCompanyBilling(auth, 100L);
        }

        @Test
        @DisplayName("Scenario B: Organization with pending invitation reservations")
        void testInventoryWithPendingInvitations() {
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            CompanySeatPolicyEntity policy = CompanySeatPolicyEntity.builder()
                    .company(companyA)
                    .reserveInvitationSeats(true)
                    .build();
            when(seatPolicyRepository.findByCompanyId(100L)).thenReturn(Optional.of(policy));
            when(billingAccountRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(subscriptionRepository.findByCompanyIdAndStatus(100L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(activeSub));
            when(planRepository.findById(1L)).thenReturn(Optional.of(proPlan));
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.ALLOCATED)).thenReturn(5L);
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.SUSPENDED)).thenReturn(0L);

            CompanyInvitation pendingInv = CompanyInvitation.builder()
                    .id(101L)
                    .company(companyA)
                    .status(InvitationStatus.PENDING)
                    .expiresAt(LocalDateTime.now().plusDays(2))
                    .build();
            when(companyInvitationRepository.findByCompanyIdAndStatus(100L, InvitationStatus.PENDING)).thenReturn(List.of(pendingInv));

            CompanySeatInventoryDto inventory = companySeatService.getSeatInventory(100L, auth);

            assertThat(inventory.getTotalSeats()).isEqualTo(10);
            assertThat(inventory.getAllocatedSeats()).isEqualTo(5);
            assertThat(inventory.getReservedSeats()).isEqualTo(1);
            assertThat(inventory.getAvailableSeats()).isEqualTo(4); // 10 - 5 - 1 = 4
            assertThat(inventory.getUtilizationPercentage()).isEqualTo(60.0);
        }

        @Test
        @DisplayName("Scenario C: Enterprise unlimited seat capacity")
        void testInventoryUnlimitedEnterprise() {
            SubscriptionEntity enterpriseSub = SubscriptionEntity.builder()
                    .id(51L)
                    .companyId(100L)
                    .planId(2L)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();

            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(seatPolicyRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(billingAccountRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(subscriptionRepository.findByCompanyIdAndStatus(100L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(enterpriseSub));
            when(planRepository.findById(2L)).thenReturn(Optional.of(enterprisePlan));
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.ALLOCATED)).thenReturn(42L);
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.SUSPENDED)).thenReturn(0L);
            when(companyInvitationRepository.findByCompanyIdAndStatus(100L, InvitationStatus.PENDING)).thenReturn(Collections.emptyList());

            CompanySeatInventoryDto inventory = companySeatService.getSeatInventory(100L, auth);

            assertThat(inventory.isUnlimited()).isTrue();
            assertThat(inventory.getTotalSeats()).isEqualTo(-1);
            assertThat(inventory.getAllocatedSeats()).isEqualTo(42);
            assertThat(inventory.getAvailableSeats()).isEqualTo(-1);
            assertThat(inventory.isOverAllocated()).isFalse();
        }

        @Test
        @DisplayName("Scenario D: Organization over-allocated after plan downgrade")
        void testInventoryOverAllocated() {
            // Suppose policy limit was set to 2 seats, but 4 active allocations exist
            CompanySeatPolicyEntity policy = CompanySeatPolicyEntity.builder()
                    .company(companyA)
                    .customSeatLimit(2)
                    .build();

            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(seatPolicyRepository.findByCompanyId(100L)).thenReturn(Optional.of(policy));
            when(billingAccountRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(subscriptionRepository.findByCompanyIdAndStatus(100L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.ALLOCATED)).thenReturn(4L);
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.SUSPENDED)).thenReturn(0L);
            when(companyInvitationRepository.findByCompanyIdAndStatus(100L, InvitationStatus.PENDING)).thenReturn(Collections.emptyList());

            CompanySeatInventoryDto inventory = companySeatService.getSeatInventory(100L, auth);

            assertThat(inventory.getTotalSeats()).isEqualTo(2);
            assertThat(inventory.getAllocatedSeats()).isEqualTo(4);
            assertThat(inventory.getAvailableSeats()).isEqualTo(0);
            assertThat(inventory.isOverAllocated()).isTrue();
            assertThat(inventory.getOverAllocatedCount()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("2. Allocation Lifecycle & Guard Tests")
    class AllocationLifecycleTests {

        @Test
        @DisplayName("Scenario A: Successful seat allocation persists entity and history")
        void testAllocateSeatSuccess() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(companyMemberRepository.findById(10L)).thenReturn(Optional.of(companyMember1));
            when(seatAllocationRepository.existsByCompanyIdAndCompanyMemberIdAndStatus(100L, 10L, SeatAllocationStatus.ALLOCATED)).thenReturn(false);
            when(seatAllocationRepository.existsByCompanyIdAndUserIdAndStatus(100L, 3L, SeatAllocationStatus.ALLOCATED)).thenReturn(false);

            // Mock inventory calculation
            when(seatPolicyRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(billingAccountRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(subscriptionRepository.findByCompanyIdAndStatus(100L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(activeSub));
            when(planRepository.findById(1L)).thenReturn(Optional.of(proPlan));
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.ALLOCATED)).thenReturn(2L);
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.SUSPENDED)).thenReturn(0L);
            when(companyInvitationRepository.findByCompanyIdAndStatus(100L, InvitationStatus.PENDING)).thenReturn(Collections.emptyList());

            CompanySeatAllocationEntity savedAlloc = CompanySeatAllocationEntity.builder()
                    .id(999L)
                    .company(companyA)
                    .companyMember(companyMember1)
                    .user(memberUser1)
                    .seatType("RECRUITER_SEAT")
                    .status(SeatAllocationStatus.ALLOCATED)
                    .allocatedAt(LocalDateTime.now())
                    .allocatedByUser(ownerUser)
                    .allocatedByEmail(ownerUser.getEmail())
                    .build();
            when(seatAllocationRepository.save(any(CompanySeatAllocationEntity.class))).thenReturn(savedAlloc);

            AllocateSeatRequest req = AllocateSeatRequest.builder()
                    .companyMemberId(10L)
                    .seatType("RECRUITER_SEAT")
                    .notes("Allocating recruiter seat")
                    .build();

            CompanySeatAllocationDto result = companySeatService.allocateSeat(100L, req, auth);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(999L);
            assertThat(result.getStatus()).isEqualTo(SeatAllocationStatus.ALLOCATED);
            verify(seatAllocationRepository).save(any(CompanySeatAllocationEntity.class));
            verify(seatAllocationHistoryRepository).save(any(CompanySeatAllocationHistoryEntity.class));
        }

        @Test
        @DisplayName("Scenario B: Duplicate seat allocation rejected")
        void testDuplicateAllocationRejected() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(companyMemberRepository.findById(10L)).thenReturn(Optional.of(companyMember1));
            when(seatAllocationRepository.existsByCompanyIdAndCompanyMemberIdAndStatus(100L, 10L, SeatAllocationStatus.ALLOCATED)).thenReturn(true);

            AllocateSeatRequest req = AllocateSeatRequest.builder().companyMemberId(10L).build();

            assertThatThrownBy(() -> companySeatService.allocateSeat(100L, req, auth))
                    .isInstanceOf(DuplicateSeatAllocationException.class)
                    .hasMessageContaining("already has an active seat allocation");

            verify(seatAllocationRepository, never()).save(any());
        }

        @Test
        @DisplayName("Scenario C: Seat capacity exhausted rejected")
        void testCapacityExhaustedRejected() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(companyMemberRepository.findById(10L)).thenReturn(Optional.of(companyMember1));
            when(seatAllocationRepository.existsByCompanyIdAndCompanyMemberIdAndStatus(100L, 10L, SeatAllocationStatus.ALLOCATED)).thenReturn(false);
            when(seatAllocationRepository.existsByCompanyIdAndUserIdAndStatus(100L, 3L, SeatAllocationStatus.ALLOCATED)).thenReturn(false);

            // Mock inventory: custom limit = 2, already allocated = 2
            CompanySeatPolicyEntity policy = CompanySeatPolicyEntity.builder().company(companyA).customSeatLimit(2).build();
            when(seatPolicyRepository.findByCompanyId(100L)).thenReturn(Optional.of(policy));
            when(billingAccountRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(subscriptionRepository.findByCompanyIdAndStatus(100L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.ALLOCATED)).thenReturn(2L);
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.SUSPENDED)).thenReturn(0L);
            when(companyInvitationRepository.findByCompanyIdAndStatus(100L, InvitationStatus.PENDING)).thenReturn(Collections.emptyList());

            AllocateSeatRequest req = AllocateSeatRequest.builder().companyMemberId(10L).build();

            assertThatThrownBy(() -> companySeatService.allocateSeat(100L, req, auth))
                    .isInstanceOf(SeatCapacityExceededException.class)
                    .hasMessageContaining("Seat capacity exceeded");

            verify(seatAllocationRepository, never()).save(any());
        }

        @Test
        @DisplayName("Scenario D: Ineligible member (different company) rejected")
        void testIneligibleMemberDifferentCompany() {
            CompanyMember foreignMember = CompanyMember.builder()
                    .id(99L)
                    .company(companyB)
                    .user(memberUser1)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(companyMemberRepository.findById(99L)).thenReturn(Optional.of(foreignMember));

            AllocateSeatRequest req = AllocateSeatRequest.builder().companyMemberId(99L).build();

            assertThatThrownBy(() -> companySeatService.allocateSeat(100L, req, auth))
                    .isInstanceOf(IneligibleSeatMemberException.class)
                    .hasMessageContaining("does not belong to this organization");
        }

        @Test
        @DisplayName("Scenario E: Ineligible member (suspended status) rejected")
        void testIneligibleMemberSuspended() {
            CompanyMember suspendedMember = CompanyMember.builder()
                    .id(10L)
                    .company(companyA)
                    .user(memberUser1)
                    .status(CompanyMemberStatus.SUSPENDED)
                    .build();

            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(companyMemberRepository.findById(10L)).thenReturn(Optional.of(suspendedMember));

            AllocateSeatRequest req = AllocateSeatRequest.builder().companyMemberId(10L).build();

            assertThatThrownBy(() -> companySeatService.allocateSeat(100L, req, auth))
                    .isInstanceOf(IneligibleSeatMemberException.class)
                    .hasMessageContaining("Only ACTIVE company members are eligible");
        }

        @Test
        @DisplayName("Scenario F: Release seat transitions status and records history")
        void testReleaseSeat() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            CompanySeatAllocationEntity existingAlloc = CompanySeatAllocationEntity.builder()
                    .id(500L)
                    .company(companyA)
                    .companyMember(companyMember1)
                    .user(memberUser1)
                    .status(SeatAllocationStatus.ALLOCATED)
                    .allocatedAt(LocalDateTime.now().minusDays(10))
                    .build();

            when(seatAllocationRepository.findByIdAndCompanyId(500L, 100L)).thenReturn(Optional.of(existingAlloc));
            when(seatAllocationRepository.save(any(CompanySeatAllocationEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            ReleaseSeatRequest req = ReleaseSeatRequest.builder().reason("No longer recruiting").build();
            CompanySeatAllocationDto released = companySeatService.releaseSeat(100L, 500L, req, auth);

            assertThat(released.getStatus()).isEqualTo(SeatAllocationStatus.RELEASED);
            assertThat(released.getReleaseReason()).isEqualTo("No longer recruiting");
            verify(seatAllocationHistoryRepository).save(any(CompanySeatAllocationHistoryEntity.class));
        }

        @Test
        @DisplayName("Scenario G: Reassign seat releases current and allocates target member")
        void testReassignSeat() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            CompanySeatAllocationEntity existingAlloc = CompanySeatAllocationEntity.builder()
                    .id(500L)
                    .company(companyA)
                    .companyMember(companyMember1)
                    .user(memberUser1)
                    .seatType("RECRUITER_SEAT")
                    .status(SeatAllocationStatus.ALLOCATED)
                    .allocatedAt(LocalDateTime.now().minusDays(5))
                    .build();

            when(seatAllocationRepository.findByIdAndCompanyId(500L, 100L)).thenReturn(Optional.of(existingAlloc));
            when(companyMemberRepository.findById(20L)).thenReturn(Optional.of(companyMember2));
            when(seatAllocationRepository.existsByCompanyIdAndCompanyMemberIdAndStatus(100L, 20L, SeatAllocationStatus.ALLOCATED)).thenReturn(false);
            when(seatAllocationRepository.existsByCompanyIdAndUserIdAndStatus(100L, 4L, SeatAllocationStatus.ALLOCATED)).thenReturn(false);

            when(seatAllocationRepository.save(any(CompanySeatAllocationEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            ReassignSeatRequest req = ReassignSeatRequest.builder()
                    .targetCompanyMemberId(20L)
                    .reason("Team re-org")
                    .build();

            CompanySeatAllocationDto reassigned = companySeatService.reassignSeat(100L, 500L, req, auth);

            assertThat(reassigned).isNotNull();
            assertThat(reassigned.getStatus()).isEqualTo(SeatAllocationStatus.ALLOCATED);
            assertThat(reassigned.getCompanyMemberId()).isEqualTo(20L);

            // Both release and new allocation history recorded
            verify(seatAllocationHistoryRepository, times(2)).save(any(CompanySeatAllocationHistoryEntity.class));
        }

        @Test
        @DisplayName("Scenario H: Member offboarding hook revokes allocation")
        void testOffboardingHookRevokesSeat() {
            CompanySeatAllocationEntity alloc = CompanySeatAllocationEntity.builder()
                    .id(777L)
                    .company(companyA)
                    .companyMember(companyMember1)
                    .user(memberUser1)
                    .status(SeatAllocationStatus.ALLOCATED)
                    .build();

            when(seatAllocationRepository.findByCompanyMemberIdAndStatus(10L, SeatAllocationStatus.ALLOCATED))
                    .thenReturn(List.of(alloc));

            companySeatService.releaseSeatForMember(100L, 10L, "Employee resigned");

            assertThat(alloc.getStatus()).isEqualTo(SeatAllocationStatus.REVOKED);
            assertThat(alloc.getReleaseReason()).contains("Employee resigned");
            verify(seatAllocationRepository).save(alloc);
            verify(seatAllocationHistoryRepository).save(any(CompanySeatAllocationHistoryEntity.class));
        }
    }

    @Nested
    @DisplayName("3. Security & Role Authorization Tests")
    class SecurityAuthorizationTests {

        @Test
        @DisplayName("Scenario A: Recruiter role denied seat inventory access")
        void testRecruiterDenied() {
            doThrow(new TenantAccessViolationException("Access denied: Only Company Owners or Admins can access billing"))
                    .when(billingOwnershipGuard).assertCanAccessCompanyBilling(auth, 100L);

            assertThatThrownBy(() -> companySeatService.getSeatInventory(100L, auth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Only Company Owners or Admins can access billing");
        }

        @Test
        @DisplayName("Scenario B: Cross-tenant company access rejected")
        void testCrossTenantAccessDenied() {
            doThrow(new TenantAccessViolationException("Access denied: You are not an active member of this company"))
                    .when(billingOwnershipGuard).assertCanAccessCompanyBilling(auth, 200L);

            assertThatThrownBy(() -> companySeatService.getSeatInventory(200L, auth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("not an active member of this company");
        }

        @Test
        @DisplayName("Scenario C: Non-superadmin denied custom limit adjustment")
        void testNonAdminDeniedLimitAdjustment() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(billingOwnershipGuard.isPlatformAdmin(ownerUser)).thenReturn(false);

            AdjustSeatLimitRequest req = AdjustSeatLimitRequest.builder().newSeatLimit(20).build();

            assertThatThrownBy(() -> companySeatService.adjustSeatLimit(100L, req, auth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Only Platform Super Admins can adjust custom seat limits");
        }

        @Test
        @DisplayName("Scenario D: SuperAdmin granted custom limit adjustment")
        void testSuperAdminLimitAdjustment() {
            User superAdmin = User.builder().id(999L).email("superadmin@hyrr.com").role(Role.ADMIN).build();
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(superAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(superAdmin)).thenReturn(true);
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(seatPolicyRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(seatPolicyRepository.save(any(CompanySeatPolicyEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            // For inventory calculation after save
            when(billingAccountRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(subscriptionRepository.findByCompanyIdAndStatus(100L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.ALLOCATED)).thenReturn(1L);
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.SUSPENDED)).thenReturn(0L);
            when(companyInvitationRepository.findByCompanyIdAndStatus(100L, InvitationStatus.PENDING)).thenReturn(Collections.emptyList());

            AdjustSeatLimitRequest req = AdjustSeatLimitRequest.builder().newSeatLimit(25).reason("Enterprise pilot contract").build();
            CompanySeatInventoryDto updated = companySeatService.adjustSeatLimit(100L, req, auth);

            assertThat(updated).isNotNull();
            assertThat(updated.getTotalSeats()).isEqualTo(25);
            verify(seatPolicyRepository).save(any(CompanySeatPolicyEntity.class));
            verify(seatAllocationHistoryRepository).save(any(CompanySeatAllocationHistoryEntity.class));
        }
    }

    @Nested
    @DisplayName("4. Concurrency & High-Contention Protection Tests")
    class ConcurrencyTests {

        @Test
        @DisplayName("Scenario A: Concurrent allocation requests with 1 seat remaining - exactly 1 succeeds")
        void testConcurrentAllocationContention() throws InterruptedException, ExecutionException {
            // Setup company with total limit = 1, current allocations = 0
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(seatPolicyRepository.findByCompanyId(100L)).thenReturn(Optional.of(
                    CompanySeatPolicyEntity.builder().company(companyA).customSeatLimit(1).build()
            ));
            when(billingAccountRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(subscriptionRepository.findByCompanyIdAndStatus(100L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());
            when(companyInvitationRepository.findByCompanyIdAndStatus(100L, InvitationStatus.PENDING)).thenReturn(Collections.emptyList());

            // Member 1 setup
            when(companyMemberRepository.findById(10L)).thenReturn(Optional.of(companyMember1));
            when(companyMemberRepository.findById(20L)).thenReturn(Optional.of(companyMember2));

            // Atomic counter to simulate stateful database count during concurrency
            AtomicInteger currentAllocated = new AtomicInteger(0);
            when(seatAllocationRepository.countByCompanyIdAndStatus(eq(100L), eq(SeatAllocationStatus.ALLOCATED)))
                    .thenAnswer(inv -> (long) currentAllocated.get());

            when(seatAllocationRepository.save(any(CompanySeatAllocationEntity.class))).thenAnswer(inv -> {
                currentAllocated.incrementAndGet();
                CompanySeatAllocationEntity alloc = inv.getArgument(0);
                alloc.setId(1001L);
                return alloc;
            });

            ExecutorService executor = Executors.newFixedThreadPool(2);
            CountDownLatch latch = new CountDownLatch(1);

            Callable<CompanySeatAllocationDto> task1 = () -> {
                latch.await();
                return companySeatService.allocateSeat(100L, AllocateSeatRequest.builder().companyMemberId(10L).build(), auth);
            };

            Callable<CompanySeatAllocationDto> task2 = () -> {
                latch.await();
                return companySeatService.allocateSeat(100L, AllocateSeatRequest.builder().companyMemberId(20L).build(), auth);
            };

            Future<CompanySeatAllocationDto> future1 = executor.submit(task1);
            Future<CompanySeatAllocationDto> future2 = executor.submit(task2);

            latch.countDown(); // Release both threads simultaneously

            int successes = 0;
            int failures = 0;

            try {
                future1.get();
                successes++;
            } catch (ExecutionException e) {
                if (e.getCause() instanceof SeatCapacityExceededException) {
                    failures++;
                }
            }

            try {
                future2.get();
                successes++;
            } catch (ExecutionException e) {
                if (e.getCause() instanceof SeatCapacityExceededException) {
                    failures++;
                }
            }

            executor.shutdown();

            assertThat(successes).isEqualTo(1);
            assertThat(failures).isEqualTo(1);
            assertThat(currentAllocated.get()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("5. Super Admin Directory & Details Tests")
    class SuperAdminOperationsTests {

        @Test
        @DisplayName("Scenario A: Directory lists companies with accurate utilization metrics")
        void testSuperAdminDirectory() {
            when(companyRepository.findAll(any(PageRequest.class)))
                    .thenReturn(new PageImpl<>(List.of(companyA, companyB)));

            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(companyRepository.findById(200L)).thenReturn(Optional.of(companyB));
            when(seatPolicyRepository.findByCompanyId(anyLong())).thenReturn(Optional.empty());
            when(billingAccountRepository.findByCompanyId(anyLong())).thenReturn(Optional.empty());
            when(subscriptionRepository.findByCompanyIdAndStatus(anyLong(), any())).thenReturn(Optional.empty());
            when(seatAllocationRepository.countByCompanyIdAndStatus(anyLong(), any())).thenReturn(0L);
            when(companyInvitationRepository.findByCompanyIdAndStatus(anyLong(), any())).thenReturn(Collections.emptyList());

            Page<SuperAdminSeatDirectoryItemDto> directory = companySeatService.getSuperAdminSeatDirectory(null, null, PageRequest.of(0, 10));

            assertThat(directory).isNotNull();
            assertThat(directory.getContent()).hasSize(2);
            assertThat(directory.getContent().get(0).getCompanyName()).isEqualTo("Acme Corp");
            assertThat(directory.getContent().get(1).getCompanyName()).isEqualTo("Beta LLC");
        }

        @Test
        @DisplayName("Scenario B: Super Admin details returns active allocations and recent audit history")
        void testSuperAdminSeatDetails() {
            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            when(seatPolicyRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(billingAccountRepository.findByCompanyId(100L)).thenReturn(Optional.empty());
            when(subscriptionRepository.findByCompanyIdAndStatus(100L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.ALLOCATED)).thenReturn(1L);
            when(seatAllocationRepository.countByCompanyIdAndStatus(100L, SeatAllocationStatus.SUSPENDED)).thenReturn(0L);
            when(companyInvitationRepository.findByCompanyIdAndStatus(100L, InvitationStatus.PENDING)).thenReturn(Collections.emptyList());

            CompanySeatAllocationEntity alloc = CompanySeatAllocationEntity.builder()
                    .id(100L)
                    .company(companyA)
                    .companyMember(companyMember1)
                    .user(memberUser1)
                    .status(SeatAllocationStatus.ALLOCATED)
                    .build();
            when(seatAllocationRepository.findByCompanyIdAndStatus(100L, SeatAllocationStatus.ALLOCATED)).thenReturn(List.of(alloc));

            CompanySeatAllocationHistoryEntity hist = CompanySeatAllocationHistoryEntity.builder()
                    .id(1L)
                    .company(companyA)
                    .user(memberUser1)
                    .action(SeatAllocationAction.ALLOCATED)
                    .actorEmail("admin@acme.com")
                    .details("Seat allocated")
                    .build();
            when(seatAllocationHistoryRepository.findByCompanyIdOrderByCreatedAtDesc(100L)).thenReturn(List.of(hist));

            SuperAdminSeatDetailsDto details = companySeatService.getSuperAdminSeatDetails(100L);

            assertThat(details).isNotNull();
            assertThat(details.getInventory()).isNotNull();
            assertThat(details.getActiveAllocations()).hasSize(1);
            assertThat(details.getRecentHistory()).hasSize(1);
            assertThat(details.getRecentHistory().get(0).getAction()).isEqualTo("ALLOCATED");
        }
    }
}
