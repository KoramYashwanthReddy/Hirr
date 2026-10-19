package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.InvalidBillingAccountConfigurationException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingAccountService;
import com.hyrrapp.modules.billing.service.impl.BillingAccountServiceImpl;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 06: Multi-Tenant Billing Account & Customer Ownership Tests")
class BillingAccountOwnershipTest {

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private Authentication mockAuthentication;

    private BillingAccountService billingAccountService;
    private BillingOwnershipGuard ownershipGuard;

    private User individualUserA;
    private User individualUserB;
    private User companyOwnerUser;
    private User companyRecruiterUser;
    private User superAdminUser;
    private Company testCompany;
    private BillingAccountEntity userAAccount;
    private BillingAccountEntity companyAccount;

    @BeforeEach
    void setUp() {
        billingAccountService = new BillingAccountServiceImpl(
                billingAccountRepository,
                subscriptionRepository,
                invoiceRepository,
                userRepository,
                companyRepository,
                companyMemberRepository,
                auditLogRepository
        );

        ownershipGuard = new BillingOwnershipGuard(
                userRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                invoiceRepository,
                auditLogRepository
        );

        individualUserA = User.builder()
                .id(101L)
                .email("usera@example.com")
                .firstName("Alice")
                .lastName("Smith")
                .role(Role.USER)
                .build();

        individualUserB = User.builder()
                .id(102L)
                .email("userb@example.com")
                .firstName("Bob")
                .lastName("Jones")
                .role(Role.USER)
                .build();

        companyOwnerUser = User.builder()
                .id(201L)
                .email("owner@acme.com")
                .firstName("Carol")
                .lastName("CEO")
                .role(Role.COMPANY_OWNER)
                .build();

        companyRecruiterUser = User.builder()
                .id(202L)
                .email("recruiter@acme.com")
                .firstName("Dan")
                .lastName("Recruiter")
                .role(Role.RECRUITER)
                .build();

        superAdminUser = User.builder()
                .id(999L)
                .email("superadmin@hyrrapp.com")
                .firstName("Root")
                .lastName("Admin")
                .role(Role.SUPER_ADMIN)
                .build();

        testCompany = Company.builder()
                .id(501L)
                .name("Acme Corporation")
                .domain("acme.com")
                .email("finance@acme.com")
                .phone("+1-555-0199")
                .address("100 Corporate Parkway, Suite 400")
                .build();

        userAAccount = BillingAccountEntity.builder()
                .id(1L)
                .accountNumber("BA-IND-101-ABCD1234")
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(101L)
                .companyId(null)
                .billingName("Alice Smith")
                .billingEmail("usera@example.com")
                .status(BillingAccountStatus.ACTIVE)
                .currency("INR")
                .build();

        companyAccount = BillingAccountEntity.builder()
                .id(2L)
                .accountNumber("BA-CMP-501-WXYZ5678")
                .accountType(BillingAccountType.COMPANY)
                .companyId(501L)
                .userId(null)
                .billingName("Acme Corporation")
                .billingEmail("finance@acme.com")
                .status(BillingAccountStatus.ACTIVE)
                .currency("INR")
                .build();
    }

    // ==========================================
    // 1. BILLING ACCOUNT PROVISIONING & INVARIANTS
    // ==========================================
    @Nested
    @DisplayName("Billing Account Provisioning & Invariants")
    class AccountProvisioningTests {

        @Test
        @DisplayName("Should auto-provision individual billing account when none exists")
        void shouldCreateIndividualBillingAccount() {
            when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                    .thenReturn(Optional.empty());
            when(userRepository.findById(101L)).thenReturn(Optional.of(individualUserA));
            when(billingAccountRepository.save(any(BillingAccountEntity.class)))
                    .thenAnswer(inv -> {
                        BillingAccountEntity e = inv.getArgument(0);
                        e.setId(10L);
                        return e;
                    });

            BillingAccountDto account = billingAccountService.getOrCreateIndividualAccount(101L, "usera@example.com");

            assertNotNull(account);
            assertEquals(BillingAccountType.INDIVIDUAL, account.getAccountType());
            assertEquals(101L, account.getUserId());
            assertNull(account.getCompanyId());
            assertEquals("Alice Smith", account.getBillingName());
            assertEquals("usera@example.com", account.getBillingEmail());
            assertTrue(account.getAccountNumber().startsWith("BA-IND-101-"));
            verify(auditLogRepository, times(1)).save(any());
        }

        @Test
        @DisplayName("Should auto-provision company billing account when none exists")
        void shouldCreateCompanyBillingAccount() {
            when(billingAccountRepository.findByCompanyIdAndAccountType(501L, BillingAccountType.COMPANY))
                    .thenReturn(Optional.empty());
            when(companyRepository.findById(501L)).thenReturn(Optional.of(testCompany));
            when(billingAccountRepository.save(any(BillingAccountEntity.class)))
                    .thenAnswer(inv -> {
                        BillingAccountEntity e = inv.getArgument(0);
                        e.setId(20L);
                        return e;
                    });

            BillingAccountDto account = billingAccountService.getOrCreateCompanyAccount(501L, "owner@acme.com");

            assertNotNull(account);
            assertEquals(BillingAccountType.COMPANY, account.getAccountType());
            assertEquals(501L, account.getCompanyId());
            assertNull(account.getUserId());
            assertEquals("Acme Corporation", account.getBillingName());
            assertEquals("finance@acme.com", account.getBillingEmail());
            assertTrue(account.getAccountNumber().startsWith("BA-CMP-501-"));
            verify(auditLogRepository, times(1)).save(any());
        }

        @Test
        @DisplayName("Should reject individual account creation with null userId")
        void shouldRejectIndividualAccountWithoutUserId() {
            assertThrows(InvalidBillingAccountConfigurationException.class, () ->
                    billingAccountService.getOrCreateIndividualAccount(null, "admin@hyrrapp.com"));
        }

        @Test
        @DisplayName("Should reject company account creation with null companyId")
        void shouldRejectCompanyAccountWithoutCompanyId() {
            assertThrows(InvalidBillingAccountConfigurationException.class, () ->
                    billingAccountService.getOrCreateCompanyAccount(null, "admin@hyrrapp.com"));
        }

        @Test
        @DisplayName("Should update billing contact details safely with audit log")
        void shouldUpdateBillingContactDetails() {
            when(billingAccountRepository.findById(2L)).thenReturn(Optional.of(companyAccount));
            when(billingAccountRepository.save(any(BillingAccountEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            UpdateBillingContactRequest req = UpdateBillingContactRequest.builder()
                    .billingName("Acme Global Corp")
                    .billingEmail("accounts-payable@acme.com")
                    .billingPhone("+1-555-9988")
                    .billingAddress("700 Financial Plaza, Floor 12")
                    .taxId("GSTIN29AAACA1234A1Z5")
                    .build();

            BillingAccountDto updated = billingAccountService.updateBillingContact(2L, req, "owner@acme.com");

            assertNotNull(updated);
            assertEquals("Acme Global Corp", updated.getBillingName());
            assertEquals("accounts-payable@acme.com", updated.getBillingEmail());
            assertEquals("GSTIN29AAACA1234A1Z5", updated.getTaxId());
            verify(auditLogRepository, times(1)).save(any());
        }

        @Test
        @DisplayName("Should reject updating billing contact with invalid email")
        void shouldRejectInvalidEmailOnUpdate() {
            when(billingAccountRepository.findById(2L)).thenReturn(Optional.of(companyAccount));

            UpdateBillingContactRequest req = UpdateBillingContactRequest.builder()
                    .billingName("Acme Global")
                    .billingEmail("not-an-email")
                    .build();

            assertThrows(InvalidBillingAccountConfigurationException.class, () ->
                    billingAccountService.updateBillingContact(2L, req, "owner@acme.com"));
        }
    }

    // ==========================================
    // 2. TENANT ISOLATION & IDOR SECURITY TESTS
    // ==========================================
    @Nested
    @DisplayName("Tenant Isolation & IDOR Security Defense")
    class TenantIsolationSecurityTests {

        @Test
        @DisplayName("User A must be forbidden from accessing User B's individual billing account")
        void shouldDenyUserAccessingAnotherUsersBillingAccount() {
            when(mockAuthentication.isAuthenticated()).thenReturn(true);
            when(mockAuthentication.getName()).thenReturn("usera@example.com");
            when(userRepository.findByEmail("usera@example.com")).thenReturn(Optional.of(individualUserA));

            BillingAccountEntity userBAccount = BillingAccountEntity.builder()
                    .id(55L)
                    .accountNumber("BA-IND-102-TEST")
                    .accountType(BillingAccountType.INDIVIDUAL)
                    .userId(102L) // Belongs to User B
                    .billingEmail("userb@example.com")
                    .build();

            when(billingAccountRepository.findById(55L)).thenReturn(Optional.of(userBAccount));

            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertCanAccessBillingAccount(mockAuthentication, 55L));
        }

        @Test
        @DisplayName("Company Recruiter must be denied access to Company Billing Account")
        void shouldDenyRecruiterFromAccessingCompanyBilling() {
            when(mockAuthentication.isAuthenticated()).thenReturn(true);
            when(mockAuthentication.getName()).thenReturn("recruiter@acme.com");
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(companyRecruiterUser));
            when(billingAccountRepository.findById(2L)).thenReturn(Optional.of(companyAccount));

            CompanyMember recruiterMember = CompanyMember.builder()
                    .user(companyRecruiterUser)
                    .company(testCompany)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 202L))
                    .thenReturn(Optional.of(recruiterMember));

            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertCanAccessBillingAccount(mockAuthentication, 2L));
        }

        @Test
        @DisplayName("Company Owner must be granted access to Company Billing Account")
        void shouldAllowCompanyOwnerToAccessCompanyBilling() {
            when(mockAuthentication.isAuthenticated()).thenReturn(true);
            when(mockAuthentication.getName()).thenReturn("owner@acme.com");
            when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(companyOwnerUser));
            when(billingAccountRepository.findById(2L)).thenReturn(Optional.of(companyAccount));

            CompanyMember ownerMember = CompanyMember.builder()
                    .user(companyOwnerUser)
                    .company(testCompany)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 201L))
                    .thenReturn(Optional.of(ownerMember));

            BillingAccountEntity authorized = ownershipGuard.assertCanAccessBillingAccount(mockAuthentication, 2L);
            assertNotNull(authorized);
            assertEquals(501L, authorized.getCompanyId());
        }

        @Test
        @DisplayName("IDOR: User A cannot access Invoice belonging to User B")
        void shouldDenyCrossTenantInvoiceAccess() {
            when(mockAuthentication.isAuthenticated()).thenReturn(true);
            when(mockAuthentication.getName()).thenReturn("usera@example.com");
            when(userRepository.findByEmail("usera@example.com")).thenReturn(Optional.of(individualUserA));

            InvoiceEntity userBInvoice = InvoiceEntity.builder()
                    .id(901L)
                    .invoiceNumber("INV-2026-901")
                    .userId(102L) // Belongs to User B
                    .subtotal(new BigDecimal("100.00"))
                    .totalAmount(new BigDecimal("118.00"))
                    .build();

            when(invoiceRepository.findById(901L)).thenReturn(Optional.of(userBInvoice));

            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertCanAccessInvoice(mockAuthentication, 901L));
        }

        @Test
        @DisplayName("IDOR: User A cannot access Subscription belonging to Company C")
        void shouldDenyCrossTenantSubscriptionAccess() {
            when(mockAuthentication.isAuthenticated()).thenReturn(true);
            when(mockAuthentication.getName()).thenReturn("usera@example.com");
            when(userRepository.findByEmail("usera@example.com")).thenReturn(Optional.of(individualUserA));

            SubscriptionEntity companySubscription = SubscriptionEntity.builder()
                    .id(801L)
                    .companyId(501L) // Belongs to Acme
                    .subscriberType(PlanAudience.COMPANY)
                    .currentPrice(new BigDecimal("499.00"))
                    .build();

            when(subscriptionRepository.findById(801L)).thenReturn(Optional.of(companySubscription));
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 101L)).thenReturn(Optional.empty());

            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertCanAccessSubscription(mockAuthentication, 801L));
        }

        @Test
        @DisplayName("Privileged SuperAdmin can access any billing account with audit logging")
        void shouldAllowSuperAdminCrossTenantAccess() {
            when(mockAuthentication.isAuthenticated()).thenReturn(true);
            when(mockAuthentication.getName()).thenReturn("superadmin@hyrrapp.com");
            when(userRepository.findByEmail("superadmin@hyrrapp.com")).thenReturn(Optional.of(superAdminUser));
            when(billingAccountRepository.findById(2L)).thenReturn(Optional.of(companyAccount));

            BillingAccountEntity account = ownershipGuard.assertCanAccessBillingAccount(mockAuthentication, 2L);
            assertNotNull(account);
            assertEquals(501L, account.getCompanyId());
        }
    }

    // ==========================================
    // 3. ZERO FAKE OWNERSHIP & RECONCILIATION TESTS
    // ==========================================
    @Nested
    @DisplayName("Zero Fake Ownership & Legacy Reconciliation")
    class ReconciliationTests {

        @Test
        @DisplayName("Reconciliation should link company subscriptions and invoices to company account")
        void shouldReconcileCompanySubscriptionsAndInvoices() {
            SubscriptionEntity sub1 = SubscriptionEntity.builder()
                    .id(1L)
                    .companyId(501L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingAccountId(null)
                    .build();

            InvoiceEntity inv1 = InvoiceEntity.builder()
                    .id(101L)
                    .companyId(501L)
                    .invoiceNumber("INV-001")
                    .billingAccountId(null)
                    .build();

            when(subscriptionRepository.findAll()).thenReturn(List.of(sub1));
            when(invoiceRepository.findAll()).thenReturn(List.of(inv1));

            when(billingAccountRepository.findByCompanyIdAndAccountType(501L, BillingAccountType.COMPANY))
                    .thenReturn(Optional.of(companyAccount));

            ReconciliationReportDto report = billingAccountService.reconcileLegacyOwnership("superadmin@hyrrapp.com");

            assertNotNull(report);
            assertEquals(1, report.getSubscriptionsLinkedToAccount());
            assertEquals(1, report.getInvoicesLinkedToAccount());
            assertEquals(0, report.getAmbiguousRecordsCount());
            assertEquals(2L, sub1.getBillingAccountId());
            assertEquals(2L, inv1.getBillingAccountId());
            verify(subscriptionRepository).save(sub1);
            verify(invoiceRepository).save(inv1);
        }

        @Test
        @DisplayName("Reconciliation must NOT invent fake owners for orphan records; must flag as ambiguous")
        void shouldFlagAmbiguousRecordsWithoutOwner() {
            SubscriptionEntity orphanSub = SubscriptionEntity.builder()
                    .id(99L)
                    .companyId(null)
                    .userId(null) // No owner!
                    .status(SubscriptionStatus.ACTIVE)
                    .build();

            InvoiceEntity orphanInv = InvoiceEntity.builder()
                    .id(999L)
                    .companyId(null)
                    .userId(null) // No owner!
                    .invoiceNumber("INV-ORPHAN")
                    .build();

            when(subscriptionRepository.findAll()).thenReturn(List.of(orphanSub));
            when(invoiceRepository.findAll()).thenReturn(List.of(orphanInv));

            ReconciliationReportDto report = billingAccountService.reconcileLegacyOwnership("superadmin@hyrrapp.com");

            assertNotNull(report);
            assertEquals(0, report.getSubscriptionsLinkedToAccount());
            assertEquals(0, report.getInvoicesLinkedToAccount());
            assertEquals(2, report.getAmbiguousRecordsCount());
            assertTrue(report.getAmbiguousRecordDetails().get(0).contains("Subscription #99"));
            assertTrue(report.getAmbiguousRecordDetails().get(1).contains("Invoice #999"));
            // Orphan entities must remain with null billing_account_id
            assertNull(orphanSub.getBillingAccountId());
            assertNull(orphanInv.getBillingAccountId());
        }
    }

    // ==========================================
    // 4. BILLING MEMBERSHIP & ROLE RESOLUTION
    // ==========================================
    @Nested
    @DisplayName("Billing Membership & Role Resolution")
    class BillingMembershipTests {

        @Test
        @DisplayName("Company billing account members must differentiate managers from regular members")
        void shouldDistinguishCompanyBillingManagers() {
            when(billingAccountRepository.findById(2L)).thenReturn(Optional.of(companyAccount));

            CompanyMember ownerMember = CompanyMember.builder()
                    .user(companyOwnerUser)
                    .company(testCompany)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            CompanyMember recruiterMember = CompanyMember.builder()
                    .user(companyRecruiterUser)
                    .company(testCompany)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyId(501L))
                    .thenReturn(List.of(ownerMember, recruiterMember));

            List<BillingMemberDto> members = billingAccountService.getBillingMembers(2L);

            assertEquals(2, members.size());

            BillingMemberDto ownerDto = members.stream()
                    .filter(m -> m.getUserId().equals(201L)).findFirst().orElseThrow();
            assertTrue(ownerDto.isCanManageBilling());
            assertTrue(ownerDto.isCanViewInvoices());

            BillingMemberDto recruiterDto = members.stream()
                    .filter(m -> m.getUserId().equals(202L)).findFirst().orElseThrow();
            assertFalse(recruiterDto.isCanManageBilling());
            assertFalse(recruiterDto.isCanViewInvoices());
        }
    }
}
