package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.BillingAccountDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.organization.*;
import com.hyrrapp.modules.billing.organization.dto.*;
import com.hyrrapp.modules.billing.quota.QuotaEvaluationService;
import com.hyrrapp.modules.billing.quota.dto.AccountQuotaSummaryDto;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingAccountService;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 31: Organization Billing & Tenant Isolation Engine Tests")
class OrganizationBillingAndTenantIsolationSecurityTest {

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private BillingAccountService billingAccountService;

    @Mock
    private OrganizationBillingProfileRepository profileRepository;

    @Mock
    private BillingOwnershipTransferRepository transferRepository;

    @Mock
    private TenantDiagnosticsLogRepository diagnosticsLogRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private QuotaEvaluationService quotaEvaluationService;

    @Mock
    private Authentication auth;

    @InjectMocks
    private OrganizationBillingServiceImpl organizationBillingService;

    private User ownerUser;
    private User adminUser;
    private User recruiterUser;
    private User otherTenantUser;
    private User targetOwnerUser;
    private User superAdminUser;

    private Company companyA;
    private Company companyB;

    private BillingAccountEntity accountA;
    private BillingAccountDto accountDtoA;

    private OrganizationBillingProfileEntity profileA;

    @BeforeEach
    void setUp() {
        ownerUser = User.builder().id(101L).email("owner@companya.com").role(Role.USER).firstName("Owner").lastName("Acme").name("Company A Owner").build();
        adminUser = User.builder().id(102L).email("admin@companya.com").role(Role.USER).firstName("Admin").lastName("Acme").name("Company A Admin").build();
        recruiterUser = User.builder().id(103L).email("recruiter@companya.com").role(Role.USER).firstName("Recruiter").lastName("Acme").name("Company A Recruiter").build();
        otherTenantUser = User.builder().id(201L).email("user@companyb.com").role(Role.USER).firstName("Globex").lastName("User").name("Company B User").build();
        targetOwnerUser = User.builder().id(104L).email("successor@companya.com").role(Role.USER).firstName("Successor").lastName("User").name("Successor User").build();
        superAdminUser = User.builder().id(1L).email("superadmin@hyrr.com").role(Role.SUPER_ADMIN).firstName("Platform").lastName("SuperAdmin").name("Platform Super Admin").build();


        companyA = Company.builder().id(10L).name("Acme Corp").domain("companya.com").build();
        companyB = Company.builder().id(20L).name("Globex Inc").domain("companyb.com").build();

        accountA = BillingAccountEntity.builder()
                .id(501L)
                .accountNumber("BA-COMP-10")
                .accountType(BillingAccountType.COMPANY)
                .companyId(10L)
                .billingName("Acme Corp Legal")
                .billingEmail("billing@companya.com")
                .currency("INR")
                .status(BillingAccountStatus.ACTIVE)
                .build();

        accountDtoA = BillingAccountDto.builder()
                .id(501L)
                .accountNumber("BA-COMP-10")
                .accountType(BillingAccountType.COMPANY)
                .companyId(10L)
                .billingName("Acme Corp Legal")
                .billingEmail("billing@companya.com")
                .status(BillingAccountStatus.ACTIVE)
                .build();

        profileA = OrganizationBillingProfileEntity.builder()
                .id(601L)
                .company(companyA)
                .billingAccount(accountA)
                .legalCompanyName("Acme Corporation Private Limited")
                .taxId("29AAAAA0000A1Z5")
                .taxIdType("GSTIN")
                .billingContactName("Company A Owner")
                .billingContactEmail("owner@companya.com")
                .billingAddressLine1("100 Innovation Blvd")
                .city("Bangalore")
                .stateOrProvince("Karnataka")
                .postalCode("560001")
                .countryCode("IN")
                .currency("INR")
                .status("ACTIVE")
                .build();
    }

    @Nested
    @DisplayName("1. Multi-Tenant Isolation Tests")
    class MultiTenantIsolationTests {

        @Test
        @DisplayName("Organization A user cannot access Organization B's billing overview (403 IDOR rejection)")
        void testCrossTenantOverviewAccessRejected() {
            doThrow(new TenantAccessViolationException("Access denied: You are not an active member of this company"))
                    .when(billingOwnershipGuard).assertCanAccessCompanyBilling(auth, 20L);

            assertThatThrownBy(() -> organizationBillingService.getOrganizationBillingOverview(20L, auth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Access denied");

            verify(companyRepository, never()).findById(any());
        }

        @Test
        @DisplayName("Organization A user cannot update Organization B's billing profile")
        void testCrossTenantProfileUpdateRejected() {
            doThrow(new TenantAccessViolationException("Access denied: You are not an active member of this company"))
                    .when(billingOwnershipGuard).assertCanAccessCompanyBilling(auth, 20L);

            OrganizationBillingProfileRequest req = OrganizationBillingProfileRequest.builder()
                    .legalCompanyName("Hacked Corp")
                    .billingContactName("Attacker")
                    .billingContactEmail("attacker@evil.com")
                    .billingAddressLine1("Street 1")
                    .city("City")
                    .postalCode("12345")
                    .countryCode("IN")
                    .build();

            assertThatThrownBy(() -> organizationBillingService.updateOrganizationBillingProfile(20L, req, auth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Access denied");

            verify(profileRepository, never()).save(any());
        }

        @Test
        @DisplayName("Organization A user cannot retrieve Organization B's subscriptions")
        void testCrossTenantSubscriptionsAccessRejected() {
            doThrow(new TenantAccessViolationException("Access denied: You are not an active member of this company"))
                    .when(billingOwnershipGuard).assertCanAccessCompanyBilling(auth, 20L);

            assertThatThrownBy(() -> organizationBillingService.getOrganizationSubscriptions(20L, auth))
                    .isInstanceOf(TenantAccessViolationException.class);

            verify(subscriptionRepository, never()).findByCompanyId(any());
        }

        @Test
        @DisplayName("Organization A user cannot retrieve Organization B's invoices")
        void testCrossTenantInvoicesAccessRejected() {
            doThrow(new TenantAccessViolationException("Access denied: You are not an active member of this company"))
                    .when(billingOwnershipGuard).assertCanAccessCompanyBilling(auth, 20L);

            assertThatThrownBy(() -> organizationBillingService.getOrganizationInvoices(20L, auth))
                    .isInstanceOf(TenantAccessViolationException.class);

            verify(invoiceRepository, never()).findByCompanyIdOrderByCreatedAtDesc(any());
        }

        @Test
        @DisplayName("Organization A user cannot retrieve Organization B's usage quota")
        void testCrossTenantUsageAccessRejected() {
            doThrow(new TenantAccessViolationException("Access denied: You are not an active member of this company"))
                    .when(billingOwnershipGuard).assertCanAccessCompanyBilling(auth, 20L);

            assertThatThrownBy(() -> organizationBillingService.getOrganizationUsage(20L, auth))
                    .isInstanceOf(TenantAccessViolationException.class);

            verify(quotaEvaluationService, never()).getAccountQuotaSummary(any(), any());
        }
    }

    @Nested
    @DisplayName("2. Role-Based Permissions & Guard Enforcement")
    class RoleBasedPermissionsTests {

        @Test
        @DisplayName("Recruiter or Interviewer role is denied access to company billing")
        void testRecruiterRoleAccessDenied() {
            doThrow(new TenantAccessViolationException("Access denied: Only Company Owners or Admins can access billing"))
                    .when(billingOwnershipGuard).assertCanAccessCompanyBilling(auth, 10L);

            assertThatThrownBy(() -> organizationBillingService.getOrganizationBillingOverview(10L, auth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Only Company Owners or Admins can access billing");
        }

        @Test
        @DisplayName("Company Admin is denied when attempting to initiate ownership transfer (Requires OWNER)")
        void testCompanyAdminDeniedOwnershipTransfer() {
            doThrow(new TenantAccessViolationException("Access denied: Only the Company Owner can perform this billing action"))
                    .when(billingOwnershipGuard).assertCompanyOwner(auth, 10L);

            OwnershipTransferRequest req = OwnershipTransferRequest.builder()
                    .targetOwnerUserId(104L)
                    .targetOwnerEmail("successor@companya.com")
                    .reason("Admin trying to transfer")
                    .build();

            assertThatThrownBy(() -> organizationBillingService.initiateOwnershipTransfer(10L, req, auth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Only the Company Owner can perform this billing action");

            verify(transferRepository, never()).save(any());
        }

        @Test
        @DisplayName("Company Owner can retrieve overview and see all available actions including transfer")
        void testCompanyOwnerOverviewPermissions() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
            when(billingAccountService.getOrCreateCompanyAccount(10L, ownerUser.getEmail())).thenReturn(accountDtoA);
            when(billingAccountRepository.findById(501L)).thenReturn(Optional.of(accountA));
            when(profileRepository.findByCompanyId(10L)).thenReturn(Optional.of(profileA));
            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 101L))
                    .thenReturn(Optional.of(CompanyMember.builder().role(CompanyRole.COMPANY_OWNER).build()));

            OrganizationBillingOverviewDto overview = organizationBillingService.getOrganizationBillingOverview(10L, auth);

            assertThat(overview).isNotNull();
            assertThat(overview.getCompanyName()).isEqualTo("Acme Corp");
            assertThat(overview.getCallerRole()).isEqualTo("COMPANY_OWNER");
            assertThat(overview.getAvailableActions()).contains("CAN_VIEW_OVERVIEW", "CAN_UPDATE_PROFILE", "CAN_TRANSFER_OWNERSHIP", "CAN_MANAGE_SUBSCRIPTION");
        }

        @Test
        @DisplayName("Company Admin can retrieve overview but does not receive CAN_TRANSFER_OWNERSHIP action")
        void testCompanyAdminOverviewPermissions() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(adminUser);
            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
            when(billingAccountService.getOrCreateCompanyAccount(10L, adminUser.getEmail())).thenReturn(accountDtoA);
            when(billingAccountRepository.findById(501L)).thenReturn(Optional.of(accountA));
            when(profileRepository.findByCompanyId(10L)).thenReturn(Optional.of(profileA));
            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 102L))
                    .thenReturn(Optional.of(CompanyMember.builder().role(CompanyRole.COMPANY_ADMIN).build()));

            OrganizationBillingOverviewDto overview = organizationBillingService.getOrganizationBillingOverview(10L, auth);

            assertThat(overview).isNotNull();
            assertThat(overview.getCallerRole()).isEqualTo("COMPANY_ADMIN");
            assertThat(overview.getAvailableActions()).contains("CAN_VIEW_OVERVIEW", "CAN_UPDATE_PROFILE");
            assertThat(overview.getAvailableActions()).doesNotContain("CAN_TRANSFER_OWNERSHIP");
        }
    }

    @Nested
    @DisplayName("3. Organization Billing Profile Management")
    class BillingProfileManagementTests {

        @Test
        @DisplayName("Updating organization profile synchronizes both profile and billing account contact details")
        void testUpdateProfileSynchronizesAccount() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
            when(billingAccountService.getOrCreateCompanyAccount(10L, ownerUser.getEmail())).thenReturn(accountDtoA);
            when(billingAccountRepository.findById(501L)).thenReturn(Optional.of(accountA));
            when(profileRepository.findByCompanyId(10L)).thenReturn(Optional.of(profileA));
            when(profileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            OrganizationBillingProfileRequest req = OrganizationBillingProfileRequest.builder()
                    .legalCompanyName("Acme Global Holdings Ltd")
                    .taxId("GSTIN987654321")
                    .taxIdType("GSTIN")
                    .billingContactName("Finance Team")
                    .billingContactEmail("finance@companya.com")
                    .billingContactPhone("+919876543210")
                    .billingAddressLine1("Level 5, Tower B, Electronic City")
                    .city("Bangalore")
                    .stateOrProvince("Karnataka")
                    .postalCode("560100")
                    .countryCode("IN")
                    .currency("INR")
                    .notes("Primary corporate account")
                    .build();

            OrganizationBillingProfileDto result = organizationBillingService.updateOrganizationBillingProfile(10L, req, auth);

            assertThat(result).isNotNull();
            assertThat(result.getLegalCompanyName()).isEqualTo("Acme Global Holdings Ltd");
            assertThat(result.getBillingContactEmail()).isEqualTo("finance@companya.com");

            verify(billingAccountRepository).save(argThat(acc ->
                    "Acme Global Holdings Ltd".equals(acc.getBillingName()) &&
                    "finance@companya.com".equals(acc.getBillingEmail())
            ));
            verify(auditLogRepository).save(any());
        }
    }

    @Nested
    @DisplayName("4. Billing Ownership Transfer Workflow")
    class OwnershipTransferWorkflowTests {

        @Test
        @DisplayName("Owner can initiate ownership transfer to another active company member")
        void testInitiateOwnershipTransferSuccess() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
            when(billingAccountService.getOrCreateCompanyAccount(10L, ownerUser.getEmail())).thenReturn(accountDtoA);
            when(billingAccountRepository.findById(501L)).thenReturn(Optional.of(accountA));
            when(userRepository.findById(104L)).thenReturn(Optional.of(targetOwnerUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 104L))
                    .thenReturn(Optional.of(CompanyMember.builder().status(CompanyMemberStatus.ACTIVE).role(CompanyRole.COMPANY_ADMIN).build()));
            when(transferRepository.findByCompanyIdAndStatus(10L, BillingOwnershipTransferStatus.PENDING))
                    .thenReturn(Collections.emptyList());
            when(transferRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            OwnershipTransferRequest req = OwnershipTransferRequest.builder()
                    .targetOwnerUserId(104L)
                    .targetOwnerEmail("successor@companya.com")
                    .reason("Executive leadership transition")
                    .build();

            OwnershipTransferResponseDto response = organizationBillingService.initiateOwnershipTransfer(10L, req, auth);

            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(BillingOwnershipTransferStatus.PENDING);
            assertThat(response.getTargetOwnerEmail()).isEqualTo("successor@companya.com");
            assertThat(response.getTransferToken()).isNotBlank();
            verify(auditLogRepository).save(any());
        }

        @Test
        @DisplayName("Cannot initiate ownership transfer to oneself")
        void testCannotTransferToSelf() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(ownerUser);
            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
            when(billingAccountService.getOrCreateCompanyAccount(10L, ownerUser.getEmail())).thenReturn(accountDtoA);
            when(billingAccountRepository.findById(501L)).thenReturn(Optional.of(accountA));
            when(userRepository.findById(101L)).thenReturn(Optional.of(ownerUser));

            OwnershipTransferRequest req = OwnershipTransferRequest.builder()
                    .targetOwnerUserId(101L)
                    .targetOwnerEmail("owner@companya.com")
                    .build();

            assertThatThrownBy(() -> organizationBillingService.initiateOwnershipTransfer(10L, req, auth))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Cannot transfer ownership to yourself");
        }

        @Test
        @DisplayName("Accepting ownership transfer promotes target user to OWNER and former owner to ADMIN")
        void testAcceptOwnershipTransferSuccess() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(targetOwnerUser);

            BillingOwnershipTransferEntity transfer = BillingOwnershipTransferEntity.builder()
                    .id(901L)
                    .company(companyA)
                    .billingAccount(accountA)
                    .transferToken("valid-token-123")
                    .currentOwnerUser(ownerUser)
                    .targetOwnerUser(targetOwnerUser)
                    .targetOwnerEmail(targetOwnerUser.getEmail())
                    .status(BillingOwnershipTransferStatus.PENDING)
                    .expiresAt(LocalDateTime.now().plusDays(5))
                    .build();

            when(transferRepository.findByTransferToken("valid-token-123")).thenReturn(Optional.of(transfer));

            CompanyMember targetMember = CompanyMember.builder()
                    .user(targetOwnerUser)
                    .company(companyA)
                    .role(CompanyRole.COMPANY_ADMIN)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            CompanyMember prevOwnerMember = CompanyMember.builder()
                    .user(ownerUser)
                    .company(companyA)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 104L)).thenReturn(Optional.of(targetMember));
            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 101L)).thenReturn(Optional.of(prevOwnerMember));
            when(transferRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            OwnershipTransferResponseDto accepted = organizationBillingService.acceptOwnershipTransfer("valid-token-123", auth);

            assertThat(accepted.getStatus()).isEqualTo(BillingOwnershipTransferStatus.ACCEPTED);
            assertThat(targetMember.getRole()).isEqualTo(CompanyRole.COMPANY_OWNER);
            assertThat(prevOwnerMember.getRole()).isEqualTo(CompanyRole.COMPANY_ADMIN);
            verify(companyMemberRepository).save(targetMember);
            verify(companyMemberRepository).save(prevOwnerMember);
        }

        @Test
        @DisplayName("Non-target user cannot accept ownership transfer meant for someone else")
        void testNonRecipientCannotAcceptTransfer() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(otherTenantUser);

            BillingOwnershipTransferEntity transfer = BillingOwnershipTransferEntity.builder()
                    .id(901L)
                    .company(companyA)
                    .transferToken("token-for-successor")
                    .currentOwnerUser(ownerUser)
                    .targetOwnerUser(targetOwnerUser)
                    .status(BillingOwnershipTransferStatus.PENDING)
                    .expiresAt(LocalDateTime.now().plusDays(5))
                    .build();

            when(transferRepository.findByTransferToken("token-for-successor")).thenReturn(Optional.of(transfer));

            assertThatThrownBy(() -> organizationBillingService.acceptOwnershipTransfer("token-for-successor", auth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("You are not the designated recipient");
        }
    }

    @Nested
    @DisplayName("5. Super Admin Directory & Tenant Diagnostics")
    class SuperAdminOperationsTests {

        @Test
        @DisplayName("Super Admin directory returns mapped companies, accounts, and subscription indicators")
        void testSuperAdminDirectory() {
            when(companyRepository.findAll(any(PageRequest.class)))
                    .thenReturn(new PageImpl<>(List.of(companyA, companyB)));
            when(billingAccountRepository.findByCompanyIdAndAccountType(10L, BillingAccountType.COMPANY))
                    .thenReturn(Optional.of(accountA));
            when(billingAccountRepository.findByCompanyIdAndAccountType(20L, BillingAccountType.COMPANY))
                    .thenReturn(Optional.empty());

            Page<SuperAdminOrganizationDirectoryItemDto> dir = organizationBillingService.getSuperAdminOrganizationDirectory(null, null, PageRequest.of(0, 20));

            assertThat(dir.getContent()).hasSize(2);
            assertThat(dir.getContent().get(0).getCompanyName()).isEqualTo("Acme Corp");
            assertThat(dir.getContent().get(0).getAccountStatus()).isEqualTo("ACTIVE");
            assertThat(dir.getContent().get(1).getCompanyName()).isEqualTo("Globex Inc");
            assertThat(dir.getContent().get(1).getAccountStatus()).isEqualTo("UNMAPPED");
            assertThat(dir.getContent().get(1).getInconsistenciesCount()).isGreaterThan(0);
        }

        @Test
        @DisplayName("Tenant diagnostics detects unmapped billing accounts and subscription mismatches")
        void testTenantDiagnosticsExecution() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(superAdminUser);
            when(companyRepository.findAll()).thenReturn(List.of(companyA, companyB));

            // Company A has account 501, but a subscription with mismatched billingAccountId 999
            when(billingAccountRepository.findByCompanyIdAndAccountType(10L, BillingAccountType.COMPANY))
                    .thenReturn(Optional.of(accountA));
            SubscriptionEntity mismatchedSub = SubscriptionEntity.builder()
                    .id(888L)
                    .companyId(10L)
                    .billingAccountId(999L)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findByCompanyId(10L)).thenReturn(List.of(mismatchedSub));
            when(invoiceRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());

            // Company B has NO billing account
            when(billingAccountRepository.findByCompanyIdAndAccountType(20L, BillingAccountType.COMPANY))
                    .thenReturn(Optional.empty());

            TenantDiagnosticsResultDto result = organizationBillingService.runOwnershipDiagnostics(auth);

            assertThat(result).isNotNull();
            verify(diagnosticsLogRepository).saveAll(argThat(list -> {
                List<TenantDiagnosticsLogEntity> issues = (List<TenantDiagnosticsLogEntity>) list;
                boolean hasMissingAccount = issues.stream().anyMatch(i -> i.getIssueCategory() == DiagnosticsIssueCategory.MISSING_BILLING_ACCOUNT);
                boolean hasUnmappedSub = issues.stream().anyMatch(i -> i.getIssueCategory() == DiagnosticsIssueCategory.UNMAPPED_SUBSCRIPTION);
                return hasMissingAccount && hasUnmappedSub;
            }));
            verify(auditLogRepository).save(any());
        }

        @Test
        @DisplayName("Super Admin can resolve a detected tenant diagnostic issue")
        void testResolveDiagnosticIssue() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(superAdminUser);

            TenantDiagnosticsLogEntity issue = TenantDiagnosticsLogEntity.builder()
                    .id(301L)
                    .companyId(10L)
                    .status("OPEN")
                    .remediationSuggestion("Update subscription billingAccountId to 501")
                    .build();

            when(diagnosticsLogRepository.findById(301L)).thenReturn(Optional.of(issue));
            when(diagnosticsLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            ResolveDiagnosticIssueRequest req = ResolveDiagnosticIssueRequest.builder()
                    .resolutionNotes("Manually reconciled subscription #888 to billing account #501")
                    .build();

            TenantDiagnosticsLogEntity resolved = organizationBillingService.resolveDiagnosticIssue(301L, req, auth);

            assertThat(resolved.getStatus()).isEqualTo("RESOLVED");
            assertThat(resolved.getResolvedBy()).isEqualTo("superadmin@hyrr.com");
            assertThat(resolved.getResolvedAt()).isNotNull();
            assertThat(resolved.getRemediationSuggestion()).contains("Manually reconciled");
        }
    }
}
